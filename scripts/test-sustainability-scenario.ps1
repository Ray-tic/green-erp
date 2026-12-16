param(
    [string]$SustainabilityUrl = "http://localhost:8083"
)

$ErrorActionPreference = "Stop"
$suffix = Get-Random -Maximum 99999
$siteName = "Site-$suffix"
$monthStart = (Get-Date -Day 1).ToString("yyyy-MM-dd")
$today = (Get-Date).ToString("yyyy-MM-dd")

function Invoke-Api {
    param([string]$Method, [string]$Path, $Body = $null)
    $arguments = @{ Method = $Method; Uri = "$SustainabilityUrl$Path"; ContentType = "application/json; charset=utf-8" }
    if ($null -ne $Body) {
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json))
    }
    Invoke-RestMethod @arguments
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

try {
    Show-Step "Facteurs d'émission disponibles (les valeurs de démonstration sont marquées demoData = true)"
    Invoke-Api Get "/emission-factors" | Format-Table activityType, subjectCode, valueKgCo2ePerUnit, unit, validFrom, demoData

    Show-Step "Seuil : 1000 kWh d'électricité par mois sur $siteName"
    $threshold = Invoke-Api Post "/thresholds" @{
        name = "Électricité mensuelle $siteName"; metric = "CONSUMPTION"; subjectCode = "ELECTRICITY"; site = $siteName; limitValue = 1000
    }
    Write-Host "Seuil $($threshold.id) : $($threshold.limitValue) $($threshold.unit)"

    Show-Step "Consommations : électricité 1200 kWh (déclarée) et eau 45 m3 (vérifiée)"
    $electricity = Invoke-Api Post "/consumptions" @{
        resourceTypeCode = "ELECTRICITY"; quantity = 1200; periodStart = $monthStart; periodEnd = $today
        site = $siteName; activity = "Production"; dataQuality = "DECLARED"; source = "Facture fictive"
    }
    $water = Invoke-Api Post "/consumptions" @{
        resourceTypeCode = "WATER"; quantity = 45; periodStart = $monthStart; periodEnd = $today
        site = $siteName; activity = "Production"; dataQuality = "VERIFIED"; source = "Compteur"
    }
    foreach ($item in @($electricity, $water)) {
        Write-Host "$($item.resourceTypeCode) $($item.quantity) $($item.unit) : $($item.emissionStatus)"
        $e = $item.emission
        Write-Host ("   {0} x {1} {2}/{3} = {4} kgCO2e (estimation : {5}, méthode {6})" -f `
            $e.inputQuantity, $e.factorValueKgCo2ePerUnit, "kgCO2e", $e.factorUnit, $e.resultKgCo2e, $e.estimate, $e.method)
        Write-Host "   source du facteur : $($e.factorSource)"
    }

    Show-Step "Déchets : carton 80 kg, plastique 20 kg ; recyclage : carton 50 kg"
    Invoke-Api Post "/waste-records" @{
        wasteType = "CARDBOARD"; quantityKg = 80; periodStart = $monthStart; periodEnd = $today
        site = $siteName; activity = "Conditionnement"; dataQuality = "DECLARED"
    } | Out-Null
    Invoke-Api Post "/waste-records" @{
        wasteType = "PLASTIC"; quantityKg = 20; periodStart = $monthStart; periodEnd = $today
        site = $siteName; activity = "Conditionnement"; dataQuality = "ESTIMATED"
    } | Out-Null
    Invoke-Api Post "/recycling-records" @{
        wasteType = "CARDBOARD"; quantityKg = 50; treatment = "RECYCLED"; periodStart = $monthStart; periodEnd = $today
        site = $siteName; activity = "Conditionnement"; dataQuality = "DECLARED"
    } | Out-Null
    Write-Host "Enregistrés."

    Show-Step "Donnée sans facteur : une ressource GAS_$suffix créée sans facteur d'émission"
    $gasCode = "GAS_$suffix"
    Invoke-Api Post "/resource-types" @{ code = $gasCode; name = "Gaz naturel"; unit = "m3" } | Out-Null
    $gas = Invoke-Api Post "/consumptions" @{
        resourceTypeCode = $gasCode; quantity = 30; periodStart = $monthStart; periodEnd = $today
        site = $siteName; activity = "Production"; dataQuality = "ESTIMATED"
    }
    Write-Host "Consommation $($gas.id) : $($gas.emissionStatus) (aucune valeur n'est inventée)"

    Show-Step "Indicateurs du mois : le total des émissions est signalé comme partiel"
    $summary = Invoke-Api Get "/indicators/summary?from=$monthStart&to=$today&site=$siteName"
    $summary.total | Format-List wasteKg, recycledKg, recyclingRatePercent, emissionsKgCo2e, recordsWithoutEmissionCalculation, recordsNotVerified
    Write-Host "Consommations : $(($summary.total.consumptionByResource | ConvertTo-Json -Compress))"
    Write-Host "Émissions estimées : $($summary.emissionsAreEstimates)"
    $summary.warnings | ForEach-Object { Write-Host "Avertissement : $_" -ForegroundColor Yellow }

    Show-Step "Ajout d'un facteur pour $gasCode puis recalcul des émissions manquantes"
    Invoke-Api Post "/emission-factors" @{
        activityType = "RESOURCE"; subjectCode = $gasCode; valueKgCo2ePerUnit = 2.0; unit = "m3"
        source = "Facteur de test saisi pour la démonstration"; validFrom = "2026-01-01"
    } | Out-Null
    $recalculation = Invoke-Api Post "/emission-calculations/recalculate-missing"
    Write-Host "Calculs ajoutés : $($recalculation.calculated), toujours sans facteur : $($recalculation.stillWithoutFactor)"
    $gas = Invoke-Api Get "/consumptions/$($gas.id)"
    Write-Host "Gaz : $($gas.emission.resultKgCo2e) kgCO2e ($($gas.emissionStatus))"

    Show-Step "Historique des calculs de l'électricité"
    Invoke-Api Get "/emission-calculations?sourceType=CONSUMPTION&sourceId=$($electricity.id)" |
        Format-Table id, resultKgCo2e, factorValueKgCo2ePerUnit, estimate, supersededAt

    Show-Step "Alertes : le seuil d'électricité doit être dépassé (1200 kWh pour 1000)"
    $alerts = Invoke-Api Get "/alerts?status=OPEN" | Where-Object { $_.thresholdId -eq $threshold.id }
    $alerts | Format-List id, status, observedValue, limitValue, unit, message
    if (-not $alerts) { throw "Aucune alerte attendue n'a été générée" }
    $acknowledged = Invoke-Api Patch "/alerts/$(@($alerts)[0].id)/acknowledge"
    Write-Host "Alerte acquittée par $($acknowledged.acknowledgedBy), statut $($acknowledged.status)"

    Show-Step "Contrôle de cohérence : période dans le futur (erreur 422 attendue)"
    try {
        Invoke-Api Post "/consumptions" @{
            resourceTypeCode = "WATER"; quantity = 10; periodStart = $today
            periodEnd = (Get-Date).AddDays(10).ToString("yyyy-MM-dd"); dataQuality = "DECLARED"
        } | Out-Null
        throw "La période future aurait dû être refusée"
    } catch {
        Write-Host (Get-ErrorBody $_) -ForegroundColor Yellow
    }

    Write-Host ""
    Write-Host "Scénario Sustainability terminé avec succès." -ForegroundColor Green
}
catch {
    Write-Host ""
    Write-Host "Échec : $(Get-ErrorBody $_)" -ForegroundColor Red
    exit 1
}
