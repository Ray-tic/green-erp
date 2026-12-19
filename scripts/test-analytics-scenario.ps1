param(
    [string]$AnalyticsUrl = "http://localhost:8084"
)

$ErrorActionPreference = "Stop"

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
    Show-Step "Collecte d'un instantané auprès du Core, du Procurement et de Sustainability"
    $snapshot = Invoke-Api Post "$AnalyticsUrl/snapshots/refresh"
    Write-Host "Instantané $($snapshot.id) du $($snapshot.takenAt), période $($snapshot.periodFrom) / $($snapshot.periodTo)"
    $snapshot.sections | Format-Table section, status, source, kpiCount, error -AutoSize

    Show-Step "Tableau de bord"
    $dashboard = Invoke-Api Get "$AnalyticsUrl/dashboard"
    foreach ($section in $dashboard.sections) {
        Write-Host ""
        Write-Host "$($section.title) : $($section.status) (source : $($section.source), période : $($section.periodFrom) / $($section.periodTo))" -ForegroundColor White
        if ($section.message) { Write-Host "   $($section.message)" -ForegroundColor Yellow }
        $section.kpis | Where-Object { $_.metric -notlike "*threshold_by_product" } |
            Format-Table metric, dimension, value, unit, note -AutoSize
    }

    Show-Step "Historique : un second instantané puis l'évolution du nombre de produits actifs"
    Invoke-Api Post "$AnalyticsUrl/snapshots/refresh" | Out-Null
    Invoke-Api Get "$AnalyticsUrl/kpis/history?metric=stock.active_products" | Format-Table takenAt, value, unit -AutoSize

    Show-Step "Rapport CSV du mois"
    $report = Invoke-Api Post "$AnalyticsUrl/reports"
    Write-Host "Rapport $($report.id) : $($report.fileName) ($($report.sizeBytes) octets)"
    $path = Join-Path (Get-Location) $report.fileName
    Invoke-WebRequest "$AnalyticsUrl/reports/$($report.id)/download" -OutFile $path -UseBasicParsing
    Write-Host "Enregistré dans $path"
    Get-Content $path -Encoding UTF8 -TotalCount 14

    Write-Host ""
    Write-Host "Scénario Analytics terminé avec succès." -ForegroundColor Green
    Write-Host "Test de résilience : arrêtez le Sustainability, relancez POST /snapshots/refresh puis GET /dashboard :" -ForegroundColor DarkGray
    Write-Host "la section Environnement passe en UNAVAILABLE avec ses dernières valeurs marquées stale." -ForegroundColor DarkGray
}
catch {
    Write-Host ""
    Write-Host "Échec : $(Get-ErrorBody $_)" -ForegroundColor Red
    exit 1
}
