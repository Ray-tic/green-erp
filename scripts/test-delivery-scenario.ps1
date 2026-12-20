param(
    [string]$CoreUrl = "http://localhost:8080/api/core",
    [string]$ProcurementUrl = "http://localhost:8080/api/procurement",
    [string]$AnalyticsUrl = "http://localhost:8080/api/analytics"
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

function Get-CoreTotal($productId) {
    $levels = Invoke-Api Get "$CoreUrl/stock/levels?productId=$productId"
    ($levels | Measure-Object -Property quantity -Sum).Sum
}

function Find-Criterion($evaluation, $code) {
    $evaluation.criteria | Where-Object { $_.code -eq $code }
}

try {
    Show-Step "Préparation : produit (seuil 10, stock 12), deux fournisseurs"
    $category = Invoke-Api Post "$CoreUrl/categories" @{ name = "Livraisons $suffix" }
    $warehouse = Invoke-Api Post "$CoreUrl/warehouses" @{ code = "WH-L-$suffix"; name = "Entrepôt livraisons" }
    $product = Invoke-Api Post "$CoreUrl/products" @{
        reference = "LIV-$suffix"; name = "Caisse plastique"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 10
    }
    Invoke-Api Post "$CoreUrl/stock/entries" @{
        productId = $product.id; warehouseId = $warehouse.id; quantity = 12; reason = "Stock initial"
    } | Out-Null
    $supplier = Invoke-Api Post "$ProcurementUrl/suppliers" @{ name = "PlastiTunis $suffix"; country = "Tunisie" }
    $other = Invoke-Api Post "$ProcurementUrl/suppliers" @{ name = "AutreFournisseur $suffix"; country = "Maroc" }

    Show-Step "Réapprovisionnement : sortie de 5, demande d'achat, offre, commande envoyée"
    Invoke-Api Post "$CoreUrl/stock/exits" @{
        productId = $product.id; warehouseId = $warehouse.id; quantity = 5; reason = "Commande client"
    } | Out-Null
    $purchaseRequest = Wait-Until "demande d'achat créée par LowStockDetected" {
        Invoke-Api Get "$ProcurementUrl/purchase-requests?productId=$($product.id)" | Select-Object -First 1
    }
    Invoke-Api Patch "$ProcurementUrl/purchase-requests/$($purchaseRequest.id)/validate" | Out-Null
    $offer = Invoke-Api Post "$ProcurementUrl/purchase-requests/$($purchaseRequest.id)/offers" @{
        supplierId = $supplier.id; unitPrice = 3.20; currency = "EUR"; leadTimeDays = 7; originCountry = "Tunisie"
        transportMode = "ROAD"; co2ePerUnitKg = 0.50; dataQuality = "VERIFIED"
    }
    $order = Invoke-Api Post "$ProcurementUrl/purchase-orders" @{ offerId = $offer.id; destinationWarehouseId = $warehouse.id }
    Assert-That ($order.leadTimeDays -eq 7 -and $null -eq $order.expectedDeliveryOn) "commande créée : délai de 7 jours copié, date prévue pas encore calculée"
    $order = Invoke-Api Patch "$ProcurementUrl/purchase-orders/$($order.id)/send"
    $sentOn = ([datetime]$order.sentAt).ToUniversalTime().Date
    Assert-That (([datetime]$order.expectedDeliveryOn).Date -eq $sentOn.AddDays(7)) "date prévue = date d'envoi + 7 jours"

    Show-Step "Livraisons : planification, contrôle de quantité, expédition"
    $first = Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/deliveries" @{
        quantity = 5; carrier = "Aramex"; trackingReference = "TRK-$suffix"
    }
    Assert-That ($first.status -eq "PLANNED" -and ([datetime]$first.expectedOn).Date -eq ([datetime]$order.expectedDeliveryOn).Date) "livraison 1 planifiée à la date de la commande"
    Assert-Rejected "annonce supérieure au reste à livrer" {
        Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/deliveries" @{ quantity = $order.quantity }
    }
    $remaining = $order.quantity - 5
    $second = Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/deliveries" @{ quantity = $remaining }
    $shipped = Invoke-Api Patch "$ProcurementUrl/deliveries/$($first.id)/ship"
    Assert-That ($shipped.status -eq "IN_TRANSIT" -and $null -ne $shipped.shippedAt) "livraison 1 en transit"
    $replay = Invoke-Api Patch "$ProcurementUrl/deliveries/$($first.id)/ship"
    Assert-That ($replay.shippedAt -eq $shipped.shippedAt) "expédition rejouée sans changer la date"

    Show-Step "Retard : une date prévue dans le passé rend la livraison en retard"
    $yesterday = (Get-Date).ToUniversalTime().Date.AddDays(-1).ToString("yyyy-MM-dd")
    $late = Invoke-Api Patch "$ProcurementUrl/deliveries/$($second.id)/reschedule" @{ expectedOn = $yesterday }
    Assert-That ($late.late -and $late.delayDays -ge 1) "livraison 2 signalée en retard de $($late.delayDays) jour(s)"
    $cancelled = Invoke-Api Patch "$ProcurementUrl/deliveries/$($second.id)/cancel"
    Assert-That ($cancelled.status -eq "CANCELLED" -and -not $cancelled.late) "livraison 2 annulée, plus en retard"
    Assert-Rejected "replanification d'une livraison annulée" {
        Invoke-Api Patch "$ProcurementUrl/deliveries/$($second.id)/reschedule" @{ expectedOn = $yesterday }
    }

    Show-Step "Réceptions liées aux livraisons (avec numéro de lot)"
    Assert-Rejected "réception d'une livraison annulée" {
        Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/receptions" @{ quantity = 1; deliveryId = $second.id }
    }
    Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/receptions" @{
        quantity = 5; clientReference = "BL-$suffix-1"; deliveryId = $first.id; lotReference = "LOT-$suffix-A"
    } | Out-Null
    $delivered = Invoke-Api Get "$ProcurementUrl/deliveries/$($first.id)"
    Assert-That ($delivered.status -eq "DELIVERED" -and $null -ne $delivered.deliveredAt) "livraison 1 passée à Livrée par la réception"
    $third = Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/deliveries" @{ quantity = $remaining }
    Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/receptions" @{
        quantity = $remaining; clientReference = "BL-$suffix-2"; deliveryId = $third.id; lotReference = "LOT-$suffix-B"
    } | Out-Null
    $order = Invoke-Api Get "$ProcurementUrl/purchase-orders/$($order.id)"
    Assert-That ($order.status -eq "RECEIVED") "commande entièrement reçue"
    $deliveries = Invoke-Api Get "$ProcurementUrl/purchase-orders/$($order.id)/deliveries"
    Assert-That (@($deliveries).Count -eq 3) "trois livraisons historisées pour la commande"

    Show-Step "Core : le stock est mis à jour par GoodsReceived"
    $expectedStock = 7 + $order.quantity
    Wait-Until "stock mis à jour (attendu : $expectedStock)" { (Get-CoreTotal $product.id) -ge $expectedStock } | Out-Null
    Assert-That ((Get-CoreTotal $product.id) -eq $expectedStock) "stock = 7 + quantité commandée"

    Show-Step "Provenance du produit"
    $provenance = Invoke-Api Get "$ProcurementUrl/products/$($product.id)/provenance"
    Assert-That ([decimal]$provenance.totalReceived -eq [decimal]$order.quantity) "quantité reçue totale = $($order.quantity)"
    Assert-That ($provenance.byOrigin.Count -eq 1 -and $provenance.byOrigin[0].originCountry -eq "Tunisie" -and [decimal]$provenance.byOrigin[0].sharePercent -eq 100) "100 % d'origine Tunisie"
    $lots = @($provenance.lines[0].lotReferences)
    Assert-That ($lots -contains "LOT-$suffix-A" -and $lots -contains "LOT-$suffix-B") "les deux lots sont tracés"

    Show-Step "Évaluation du fournisseur : ponctualité et fiabilité CO2e, qualité manquante"
    $evaluation = Invoke-Api Get "$ProcurementUrl/suppliers/$($supplier.id)/evaluation"
    Assert-That ([decimal](Find-Criterion $evaluation "PUNCTUALITY").score -eq 100) "commande reçue avant la date prévue : ponctualité 100"
    Assert-That ([decimal](Find-Criterion $evaluation "ENVIRONMENTAL_DATA_RELIABILITY").score -eq 100) "donnée CO2e vérifiée : fiabilité 100"
    Assert-That ($null -eq (Find-Criterion $evaluation "QUALITY").score -and $evaluation.missingCriteria -contains "QUALITY") "qualité absente, non comptée comme zéro"
    Assert-That ($null -ne $evaluation.overallScore) "score global calculé sur les critères disponibles"

    Show-Step "Notation du fournisseur"
    Assert-Rejected "note pour une commande d'un autre fournisseur" {
        Invoke-Api Post "$ProcurementUrl/suppliers/$($other.id)/ratings" @{ purchaseOrderId = $order.id; rating = 5 }
    }
    Invoke-Api Post "$ProcurementUrl/suppliers/$($supplier.id)/ratings" @{ purchaseOrderId = $order.id; rating = 4; comment = "Livraison conforme" } | Out-Null
    Assert-Rejected "seconde note pour la même commande" {
        Invoke-Api Post "$ProcurementUrl/suppliers/$($supplier.id)/ratings" @{ purchaseOrderId = $order.id; rating = 2 }
    } -ExpectedStatus 409
    Assert-Rejected "note hors de l'échelle 1 à 5" {
        Invoke-Api Post "$ProcurementUrl/suppliers/$($supplier.id)/ratings" @{ rating = 9 }
    } -ExpectedStatus 400
    $evaluation = Invoke-Api Get "$ProcurementUrl/suppliers/$($supplier.id)/evaluation"
    Assert-That ([decimal](Find-Criterion $evaluation "QUALITY").score -eq 75) "note 4/5 : qualité 75"
    Assert-That ($evaluation.missingCriteria.Count -eq 0) "plus aucun critère manquant"
    $noData = Invoke-Api Get "$ProcurementUrl/suppliers/$($other.id)/evaluation"
    Assert-That ($null -eq $noData.overallScore) "fournisseur sans donnée : pas de score inventé"
} catch {
    Write-Host "ÉCHEC : $($_.Exception.Message)" -ForegroundColor Red
    if ($_.Exception.Response) {
        Write-Host (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd()
    }
    exit 1
}

Show-Step "Analytics : indicateurs de livraison et d'évaluation"
Invoke-Api Post "$AnalyticsUrl/snapshots/refresh" | Out-Null
$sections = (Invoke-Api Get "$AnalyticsUrl/dashboard").sections
$procurementKpis = ($sections | Where-Object { $_.section -eq "PROCUREMENT" }).kpis
$supplierKpis = ($sections | Where-Object { $_.section -eq "SUPPLIERS" }).kpis
Assert-That ($null -ne ($procurementKpis | Where-Object { $_.metric -eq "procurement.deliveries_by_status" -and $_.dimension -eq "DELIVERED" })) "livraisons par statut publiées"
Assert-That ($null -ne ($procurementKpis | Where-Object { $_.metric -eq "procurement.deliveries_late" })) "livraisons en retard publiées"
$score = $supplierKpis | Where-Object { $_.metric -eq "suppliers.evaluation_score" -and $_.dimension -eq $supplier.name }
Assert-That ($null -ne $score -and $null -ne $score.value) "note d'évaluation du fournisseur publiée"
Write-Host ""
Write-Host "Scénario de livraison et d'évaluation validé." -ForegroundColor Green
