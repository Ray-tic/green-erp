param(
    [string]$CoreUrl = "http://localhost:8081",
    [string]$ProcurementUrl = "http://localhost:8082",
    [string]$SustainabilityUrl = "http://localhost:8083"
)

$ErrorActionPreference = "Stop"
$suffix = Get-Random -Maximum 99999

function Invoke-Api {
    param([string]$Method, [string]$Url, $Body = $null)
    $arguments = @{ Method = $Method; Uri = $Url; ContentType = "application/json; charset=utf-8"; UseBasicParsing = $true }
    if ($null -ne $Body) {
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json))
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

function Get-ErrorBody($errorRecord) {
    $response = $errorRecord.Exception.Response
    if ($null -eq $response) { return $errorRecord.Exception.Message }
    (New-Object IO.StreamReader($response.GetResponseStream())).ReadToEnd()
}

function Get-CoreTotal($productId) {
    $levels = Invoke-Api Get "$CoreUrl/stock/levels?productId=$productId"
    ($levels | Measure-Object -Property quantity -Sum).Sum
}

try {
    Show-Step "Core : catalogue et stock initial (seuil minimal = 10, stock = 12)"
    $category = Invoke-Api Post "$CoreUrl/categories" @{ name = "Réappro $suffix" }
    $warehouse = Invoke-Api Post "$CoreUrl/warehouses" @{ code = "WH-R-$suffix"; name = "Entrepôt réappro" }
    $product = Invoke-Api Post "$CoreUrl/products" @{
        reference = "REA-$suffix"; name = "Carton 40x30"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 10
    }
    Invoke-Api Post "$CoreUrl/stock/entries" @{
        productId = $product.id; warehouseId = $warehouse.id; quantity = 12; reason = "Stock initial"
    } | Out-Null
    Write-Host "Produit $($product.reference) (id $($product.id)), entrepôt $($warehouse.code) (id $($warehouse.id))"

    Show-Step "Procurement : trois fournisseurs"
    $alpha = Invoke-Api Post "$ProcurementUrl/suppliers" @{ name = "EcoPack $suffix"; country = "Tunisie"; email = "contact@ecopack.example" }
    $bravo = Invoke-Api Post "$ProcurementUrl/suppliers" @{ name = "RapidCarton $suffix"; country = "Espagne" }
    $charlie = Invoke-Api Post "$ProcurementUrl/suppliers" @{ name = "AsiaBox $suffix"; country = "Chine" }
    Write-Host "Fournisseurs créés : $($alpha.name), $($bravo.name), $($charlie.name)"

    Show-Step "Core : sortie de 5 unités, le total passe de 12 à 7 (sous le seuil de 10)"
    Invoke-Api Post "$CoreUrl/stock/exits" @{
        productId = $product.id; warehouseId = $warehouse.id; quantity = 5; reason = "Commande client"
    } | Format-List type, quantity, balanceAfter

    Show-Step "Procurement : la demande d'achat doit apparaître grâce à LowStockDetected"
    $purchaseRequest = Wait-Until "demande d'achat créée par LowStockDetected" {
        Invoke-Api Get "$ProcurementUrl/purchase-requests?productId=$($product.id)" | Select-Object -First 1
    }
    $purchaseRequest | Format-List id, productReference, requestedQuantity, unit, status, reason

    Show-Step "Validation de la demande d'achat"
    $purchaseRequest = Invoke-Api Patch "$ProcurementUrl/purchase-requests/$($purchaseRequest.id)/validate"
    Write-Host "Statut : $($purchaseRequest.status)"

    Show-Step "Trois offres (EcoPack : CO2e vérifié, RapidCarton : rapide sans donnée CO2e, AsiaBox : moins cher mais lent)"
    $requestId = $purchaseRequest.id
    Invoke-Api Post "$ProcurementUrl/purchase-requests/$requestId/offers" @{
        supplierId = $alpha.id; unitPrice = 2.10; currency = "EUR"; leadTimeDays = 7; originCountry = "Tunisie"
        transportMode = "ROAD"; co2ePerUnitKg = 0.40; dataQuality = "VERIFIED"
    } | Out-Null
    Invoke-Api Post "$ProcurementUrl/purchase-requests/$requestId/offers" @{
        supplierId = $bravo.id; unitPrice = 2.40; currency = "EUR"; leadTimeDays = 3; originCountry = "Espagne"
        transportMode = "ROAD"
    } | Out-Null
    Invoke-Api Post "$ProcurementUrl/purchase-requests/$requestId/offers" @{
        supplierId = $charlie.id; unitPrice = 1.60; currency = "EUR"; leadTimeDays = 35; originCountry = "Chine"
        transportMode = "SEA"; co2ePerUnitKg = 1.90; dataQuality = "ESTIMATED"
    } | Out-Null

    Show-Step "Comparaison des offres (poids : prix 0.5, délai 0.3, environnement 0.2)"
    $comparison = Invoke-Api Get "$ProcurementUrl/purchase-requests/$requestId/offers/comparison"
    $comparison.entries | ForEach-Object {
        [pscustomobject]@{
            Rang = $_.rank
            Fournisseur = $_.offer.supplierName
            Prix = $_.offer.unitPrice
            Délai = $_.offer.leadTimeDays
            CO2e = $_.offer.co2ePerUnitKg
            Fiabilité = $_.offer.dataQuality
            Score = $_.weightedScore
            Manquant = ($_.missingCriteria -join ",")
        }
    } | Format-Table -AutoSize

    Show-Step "Commande auprès de la meilleure offre, puis envoi"
    $best = $comparison.entries[0].offer
    $order = Invoke-Api Post "$ProcurementUrl/purchase-orders" @{ offerId = $best.id; destinationWarehouseId = $warehouse.id }
    $order = Invoke-Api Patch "$ProcurementUrl/purchase-orders/$($order.id)/send"
    Write-Host "Commande $($order.id) auprès de $($order.supplierName) : $($order.quantity) $($order.unit), statut $($order.status)"

    Show-Step "Réception partielle de 5 unités, rejouée une seconde fois (aucun doublon attendu)"
    $totalBefore = Get-CoreTotal $product.id
    $partial = @{ quantity = 5; clientReference = "BL-$suffix-1"; note = "Premier camion" }
    Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/receptions" $partial | Out-Null
    Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/receptions" $partial | Out-Null
    $receptions = Invoke-Api Get "$ProcurementUrl/purchase-orders/$($order.id)/receptions"
    Write-Host "Réceptions enregistrées : $(@($receptions).Count) (attendu : 1)"

    Show-Step "Réception du solde"
    $remaining = $order.quantity - 5
    Invoke-Api Post "$ProcurementUrl/purchase-orders/$($order.id)/receptions" @{
        quantity = $remaining; clientReference = "BL-$suffix-2"; note = "Second camion"
    } | Out-Null
    $order = Invoke-Api Get "$ProcurementUrl/purchase-orders/$($order.id)"
    Write-Host "Statut de la commande : $($order.status), reçu $($order.receivedQuantity) / $($order.quantity)"

    Show-Step "Core : le stock doit être mis à jour via GoodsReceived (relais toutes les 5 s)"
    $expected = $totalBefore + $order.quantity
    Wait-Until "mise à jour du stock par GoodsReceived (attendu : $expected)" {
        (Get-CoreTotal $product.id) -ge $expected
    } | Out-Null
    Invoke-Api Get "$CoreUrl/stock/levels?productId=$($product.id)" | Format-Table warehouseCode, quantity, unit
    (Invoke-Api Get "$CoreUrl/stock/movements?productId=$($product.id)").content |
        Format-Table type, quantity, balanceAfter, externalReference, performedBy

    Show-Step "Sustainability : l'empreinte carbone de l'achat doit apparaître (GoodsReceived v2)"
    $purchaseEmissions = Wait-Until "émissions d'achat calculées par Sustainability" {
        $items = Invoke-Api Get "$SustainabilityUrl/purchase-emissions?productReference=$($product.reference)"
        if (@($items).Count -ge 2) { $items }
    }
    $purchaseEmissions | Sort-Object receptionId |
        Format-Table receptionId, supplierName, quantity, co2ePerUnitKg, dataQuality, resultKgCo2e, estimate, status
    $totalCo2 = ($purchaseEmissions | Measure-Object -Property resultKgCo2e -Sum).Sum
    Write-Host "Empreinte carbone de l'achat : $totalCo2 kgCO2e"
    Write-Host "Méthode : $(@($purchaseEmissions)[0].method)"
    Write-Host "Source : $(@($purchaseEmissions)[0].source)"

    Show-Step "Indicateurs Sustainability : émissions d'achats incluses dans la synthèse du mois"
    $from = (Get-Date -Day 1).ToString("yyyy-MM-dd")
    $to = (Get-Date).ToString("yyyy-MM-dd")
    $summary = Invoke-Api Get "$SustainabilityUrl/indicators/summary?from=$from&to=$to"
    $summary.total | Format-List purchaseEmissionsKgCo2e, purchaseReceptionsWithoutEmissionData
    $summary.warnings | ForEach-Object { Write-Host "Avertissement : $_" -ForegroundColor Yellow }

    Write-Host ""
    Write-Host "Scénario de réapprovisionnement terminé avec succès." -ForegroundColor Green
}
catch {
    Write-Host ""
    Write-Host "Échec : $(Get-ErrorBody $_)" -ForegroundColor Red
    exit 1
}
