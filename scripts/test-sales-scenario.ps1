param(
    [string]$CoreUrl = "http://localhost:8081",
    [string]$ProcurementUrl = "http://localhost:8082",
    [string]$AnalyticsUrl = "http://localhost:8084"
)

$ErrorActionPreference = "Stop"
$suffix = Get-Random -Maximum 99999

function Invoke-Api {
    param([string]$Method, [string]$Url, $Body = $null)
    $arguments = @{ Method = $Method; Uri = $Url; ContentType = "application/json; charset=utf-8"; UseBasicParsing = $true }
    if ($null -ne $Body) {
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 5))
    }
    $response = Invoke-WebRequest @arguments
    $text = [Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
    if ($text) { $text | ConvertFrom-Json }
}

function Wait-Until {
    param([string]$Description, [scriptblock]$Condition, [int]$TimeoutSeconds = 60)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $result = & $Condition
        if ($result) { return $result }
        Start-Sleep -Seconds 2
    }
    throw "Délai dépassé : $Description"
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

function Get-StockTotal($productId) {
    $levels = Invoke-Api Get "$CoreUrl/stock/levels?productId=$productId"
    ($levels | Measure-Object -Property quantity -Sum).Sum
}

function New-OrderBody($customerId, $warehouseId, $productId, $quantity, $unitPrice) {
    @{
        customerId = $customerId; warehouseId = $warehouseId; currency = "EUR"
        lines = @(@{ productId = $productId; quantity = $quantity; unitPrice = $unitPrice })
    }
}

try {
    Show-Step "Core : catalogue, stock initial (20) et client"
    $category = Invoke-Api Post "$CoreUrl/categories" @{ name = "Ventes $suffix" }
    $warehouse = Invoke-Api Post "$CoreUrl/warehouses" @{ code = "WH-V-$suffix"; name = "Entrepôt ventes" }
    $product = Invoke-Api Post "$CoreUrl/products" @{
        reference = "VTE-$suffix"; name = "Caisse bois"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 10
    }
    Invoke-Api Post "$CoreUrl/stock/entries" @{
        productId = $product.id; warehouseId = $warehouse.id; quantity = 20; reason = "Stock initial"
    } | Out-Null
    $customer = Invoke-Api Post "$CoreUrl/customers" @{ code = "CLI-$suffix"; name = "Atelier $suffix"; email = "contact@atelier.example" }
    Write-Host "Produit $($product.reference), client $($customer.code)"

    Show-Step "Commande : brouillon (8 x 12,50) puis modification à 12 unités"
    $order = Invoke-Api Post "$CoreUrl/customer-orders" (New-OrderBody $customer.id $warehouse.id $product.id 8 12.50)
    Assert-That ($order.status -eq "DRAFT" -and [decimal]$order.totalAmount -eq 100) "brouillon créé, total 100"
    $order = Invoke-Api Put "$CoreUrl/customer-orders/$($order.id)" (New-OrderBody $customer.id $warehouse.id $product.id 12 12.50)
    Assert-That ([decimal]$order.totalAmount -eq 150) "brouillon modifié, total 150"
    Assert-Rejected "livraison d'un brouillon" { Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/deliver" }

    Show-Step "Confirmation puis livraison : le stock passe de 20 à 8 (sous le seuil de 10)"
    $order = Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/confirm"
    Assert-That ($order.status -eq "CONFIRMED") "commande confirmée"
    Assert-Rejected "modification d'une commande confirmée" {
        Invoke-Api Put "$CoreUrl/customer-orders/$($order.id)" (New-OrderBody $customer.id $warehouse.id $product.id 1 12.50)
    }
    $order = Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/deliver"
    Assert-That ($order.status -eq "DELIVERED") "commande livrée"
    Assert-That ((Get-StockTotal $product.id) -eq 8) "stock diminué de 12 unités"

    Show-Step "Idempotence : rejouer la livraison ne touche pas au stock"
    $replay = Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/deliver"
    Assert-That ($replay.status -eq "DELIVERED") "la livraison rejouée renvoie la commande livrée"
    Assert-That ((Get-StockTotal $product.id) -eq 8) "stock inchangé après rejeu"
    $movements = Invoke-Api Get "$CoreUrl/stock/movements?productId=$($product.id)&size=50"
    $exits = @($movements.content | Where-Object { $_.externalReference -eq "ORDER-$($order.number)" })
    Assert-That ($exits.Count -eq 1) "une seule sortie de stock enregistrée pour $($order.number)"

    Show-Step "Procurement : la sortie sous le seuil déclenche une demande d'achat"
    $purchaseRequest = Wait-Until "demande d'achat créée par LowStockDetected" {
        Invoke-Api Get "$ProcurementUrl/purchase-requests?productId=$($product.id)" | Select-Object -First 1
    }
    Write-Host "Demande d'achat $($purchaseRequest.id) : $($purchaseRequest.requestedQuantity) $($purchaseRequest.unit)"

    Show-Step "Stock insuffisant : la livraison est refusée et la commande reste confirmée"
    $big = Invoke-Api Post "$CoreUrl/customer-orders" (New-OrderBody $customer.id $warehouse.id $product.id 50 12.50)
    Invoke-Api Patch "$CoreUrl/customer-orders/$($big.id)/confirm" | Out-Null
    Assert-Rejected "livraison avec stock insuffisant" { Invoke-Api Patch "$CoreUrl/customer-orders/$($big.id)/deliver" }
    Assert-That ((Invoke-Api Get "$CoreUrl/customer-orders/$($big.id)").status -eq "CONFIRMED") "commande toujours confirmée"
    Assert-That ((Get-StockTotal $product.id) -eq 8) "stock inchangé"

    Show-Step "Annulations et désactivation du client"
    Assert-Rejected "annulation d'une commande livrée" { Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/cancel" }
    Assert-Rejected "désactivation d'un client avec commande en cours" { Invoke-Api Patch "$CoreUrl/customers/$($customer.id)/deactivate" }
    $cancelled = Invoke-Api Patch "$CoreUrl/customer-orders/$($big.id)/cancel"
    Assert-That ($cancelled.status -eq "CANCELLED") "commande confirmée annulée"
    $inactive = Invoke-Api Patch "$CoreUrl/customers/$($customer.id)/deactivate"
    Assert-That (-not $inactive.active) "client désactivé une fois ses commandes terminées"
} catch {
    Write-Host "ÉCHEC : $($_.Exception.Message)" -ForegroundColor Red
    if ($_.Exception.Response) {
        Write-Host (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd()
    }
    exit 1
}

Show-Step "Core : synthèse des ventes du mois"
$summary = Invoke-Api Get "$CoreUrl/sales/summary"
$eur = $summary.revenueByCurrency | Where-Object { $_.currency -eq "EUR" }
Assert-That ($null -ne $eur -and [decimal]$eur.revenue -ge 150) "chiffre d'affaires EUR d'au moins 150"
Assert-That ($summary.topProducts.Count -ge 1) "au moins un meilleur produit"

Show-Step "Analytics : la section Commercial est alimentée"
Invoke-Api Post "$AnalyticsUrl/snapshots/refresh" | Out-Null
$dashboard = Invoke-Api Get "$AnalyticsUrl/dashboard"
$commercial = $dashboard.sections | Where-Object { $_.section -eq "COMMERCIAL" }
Assert-That ($commercial.status -eq "AVAILABLE") "section Commercial disponible"
$revenueKpi = $commercial.kpis | Where-Object { $_.metric -eq "sales.revenue" -and $_.dimension -eq "EUR" }
Assert-That ($null -ne $revenueKpi -and [decimal]$revenueKpi.value -ge 150) "indicateur de chiffre d'affaires publié"
Write-Host ""
Write-Host "Scénario de ventes validé." -ForegroundColor Green
