param(
    [string]$CoreUrl = "http://localhost:8080/api/core",
    [string]$AnalyticsUrl = "http://localhost:8080/api/analytics"
)

$ErrorActionPreference = "Stop"
$suffix = Get-Random -Maximum 99999

function Invoke-Raw {
    param([string]$Method, [string]$Url, $Body = $null)
    $arguments = @{ Method = $Method; Uri = $Url; ContentType = "application/json; charset=utf-8"; UseBasicParsing = $true }
    if ($null -ne $Body) {
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 5))
    }
    $response = Invoke-WebRequest @arguments
    $text = [Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
    [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $(if ($text) { $text | ConvertFrom-Json }) }
}

function Invoke-Api {
    param([string]$Method, [string]$Url, $Body = $null)
    (Invoke-Raw $Method $Url $Body).Body
}

function Show-Step($title) {
    Write-Host ""
    Write-Host "== $title" -ForegroundColor Cyan
}

function Assert-That {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) { throw "Contrôle échoué : $Message" }
    Write-Host "OK : $Message" -ForegroundColor Green
}

function Assert-Rejected {
    param([string]$Description, [scriptblock]$Action, [int]$ExpectedStatus = 422)
    try {
        & $Action | Out-Null
    } catch {
        $status = [int]$_.Exception.Response.StatusCode
        Assert-That ($status -eq $ExpectedStatus) "$Description (HTTP $status)"
        return
    }
    throw "Contrôle échoué : $Description devait être refusé"
}

function New-DeliveredOrder($customerId, $warehouseId, $productId, $quantity, $unitPrice) {
    $order = Invoke-Api Post "$CoreUrl/customer-orders" @{
        customerId = $customerId; warehouseId = $warehouseId; currency = "EUR"
        lines = @(@{ productId = $productId; quantity = $quantity; unitPrice = $unitPrice })
    }
    Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/confirm" | Out-Null
    Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/deliver"
}

try {
    Show-Step "Préparation : produit, stock (50), client"
    $category = Invoke-Api Post "$CoreUrl/categories" @{ name = "Facturation $suffix" }
    $warehouse = Invoke-Api Post "$CoreUrl/warehouses" @{ code = "WH-F-$suffix"; name = "Entrepôt facturation" }
    $product = Invoke-Api Post "$CoreUrl/products" @{
        reference = "FAC-$suffix"; name = "Etagère"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 0
    }
    Invoke-Api Post "$CoreUrl/stock/entries" @{
        productId = $product.id; warehouseId = $warehouse.id; quantity = 50; reason = "Stock initial"
    } | Out-Null
    $customer = Invoke-Api Post "$CoreUrl/customers" @{ code = "CLF-$suffix"; name = "Boutique $suffix" }

    Show-Step "Facturation : refusée avant la livraison, acceptée après"
    $draft = Invoke-Api Post "$CoreUrl/customer-orders" @{
        customerId = $customer.id; warehouseId = $warehouse.id
        lines = @(@{ productId = $product.id; quantity = 4; unitPrice = 25 })
    }
    Assert-Rejected "facturation d'un brouillon" { Invoke-Api Post "$CoreUrl/invoices" @{ orderId = $draft.id } }
    Invoke-Api Patch "$CoreUrl/customer-orders/$($draft.id)/confirm" | Out-Null
    Assert-Rejected "facturation d'une commande confirmée non livrée" { Invoke-Api Post "$CoreUrl/invoices" @{ orderId = $draft.id } }
    $orderA = Invoke-Api Patch "$CoreUrl/customer-orders/$($draft.id)/deliver"
    $created = Invoke-Raw Post "$CoreUrl/invoices" @{ orderId = $orderA.id }
    $invoice = $created.Body
    Assert-That ($created.Status -eq 201) "facture créée (HTTP 201)"
    Assert-That ($invoice.status -eq "ISSUED" -and [decimal]$invoice.totalAmount -eq 100) "facture $($invoice.number) émise, total 100"
    Assert-That ((([datetime]$invoice.dueOn) - ([datetime]$invoice.issuedOn)).Days -eq 30) "échéance à 30 jours par défaut"
    Assert-That ($invoice.lines.Count -eq 1 -and $invoice.lines[0].productReference -eq $product.reference) "ligne figée copiée de la commande"

    Show-Step "Idempotence : refacturer la même commande renvoie la facture existante"
    $replay = Invoke-Raw Post "$CoreUrl/invoices" @{ orderId = $orderA.id }
    Assert-That ($replay.Status -eq 200 -and $replay.Body.id -eq $invoice.id) "même facture renvoyée (HTTP 200)"

    Show-Step "Un client avec une facture non payée ne peut pas être désactivé"
    Assert-Rejected "désactivation du client" { Invoke-Api Patch "$CoreUrl/customers/$($customer.id)/deactivate" }

    Show-Step "Paiement : enregistré une fois, le rejeu ne change pas la date"
    $paid = Invoke-Api Patch "$CoreUrl/invoices/$($invoice.id)/pay"
    Assert-That ($paid.status -eq "PAID" -and $null -ne $paid.paidAt) "facture payée"
    $paidAgain = Invoke-Api Patch "$CoreUrl/invoices/$($invoice.id)/pay"
    Assert-That ($paidAgain.paidAt -eq $paid.paidAt) "date de paiement inchangée au rejeu"
    Assert-Rejected "annulation d'une facture payée" { Invoke-Api Patch "$CoreUrl/invoices/$($invoice.id)/cancel" }

    Show-Step "Annulation puis nouvelle facture pour la même commande"
    $orderB = New-DeliveredOrder $customer.id $warehouse.id $product.id 2 25
    $first = Invoke-Api Post "$CoreUrl/invoices" @{ orderId = $orderB.id; paymentTermsDays = 15 }
    Assert-That ((([datetime]$first.dueOn) - ([datetime]$first.issuedOn)).Days -eq 15) "échéance personnalisée à 15 jours"
    $cancelled = Invoke-Api Patch "$CoreUrl/invoices/$($first.id)/cancel"
    Assert-That ($cancelled.status -eq "CANCELLED") "facture annulée"
    $second = Invoke-Raw Post "$CoreUrl/invoices" @{ orderId = $orderB.id }
    Assert-That ($second.Status -eq 201 -and $second.Body.id -ne $first.id) "nouvelle facture $($second.Body.number) après annulation"
    Assert-Rejected "paiement d'une facture annulée" { Invoke-Api Patch "$CoreUrl/invoices/$($first.id)/pay" }

    Show-Step "Liste des factures"
    $issued = Invoke-Api Get "$CoreUrl/invoices?status=ISSUED&size=100"
    Assert-That (@($issued.content | Where-Object { $_.id -eq $second.Body.id }).Count -eq 1) "la facture émise apparaît dans la liste filtrée"
} catch {
    Write-Host "ÉCHEC : $($_.Exception.Message)" -ForegroundColor Red
    if ($_.Exception.Response) {
        Write-Host (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd()
    }
    exit 1
}

Show-Step "Core : synthèse des ventes du mois"
$summary = Invoke-Api Get "$CoreUrl/sales/summary"
$invoiced = $summary.invoicedByCurrency | Where-Object { $_.currency -eq "EUR" }
$collected = $summary.paidByCurrency | Where-Object { $_.currency -eq "EUR" }
$outstanding = $summary.outstandingByCurrency | Where-Object { $_.currency -eq "EUR" }
Assert-That ($null -ne $invoiced -and [decimal]$invoiced.amount -ge 150) "montant facturé EUR d'au moins 150 (annulée exclue)"
Assert-That ($null -ne $collected -and [decimal]$collected.amount -ge 100) "montant encaissé EUR d'au moins 100"
Assert-That ($null -ne $outstanding -and [decimal]$outstanding.amount -ge 50) "reste à encaisser EUR d'au moins 50"

Show-Step "Analytics : indicateurs de facturation"
Invoke-Api Post "$AnalyticsUrl/snapshots/refresh" | Out-Null
$commercial = (Invoke-Api Get "$AnalyticsUrl/dashboard").sections | Where-Object { $_.section -eq "COMMERCIAL" }
Assert-That ($commercial.status -eq "AVAILABLE") "section Commercial disponible"
foreach ($metric in "sales.invoiced_amount", "sales.paid_amount", "sales.outstanding_amount") {
    $kpi = $commercial.kpis | Where-Object { $_.metric -eq $metric -and $_.dimension -eq "EUR" }
    Assert-That ($null -ne $kpi -and $null -ne $kpi.value) "indicateur $metric publié"
}
Write-Host ""
Write-Host "Scénario de facturation validé." -ForegroundColor Green
