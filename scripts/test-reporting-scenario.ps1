param(
    [string]$CoreUrl = "http://localhost:8080/api/core",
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

function Get-Download($url) {
    $response = Invoke-WebRequest -Method Get -Uri $url -UseBasicParsing
    [pscustomobject]@{
        Bytes = $response.RawContentStream.ToArray()
        Disposition = [string]$response.Headers["Content-Disposition"]
        ContentType = [string]$response.Headers["Content-Type"]
    }
}

try {
    Show-Step "Préparation : un produit en stock bas (3 / seuil 10) et un produit sans stock (seuil 5)"
    $category = Invoke-Api Post "$CoreUrl/categories" @{ name = "Reporting $suffix" }
    $warehouse = Invoke-Api Post "$CoreUrl/warehouses" @{ code = "WH-R-$suffix"; name = "Entrepôt reporting" }
    $low = Invoke-Api Post "$CoreUrl/products" @{ reference = "RPT-LOW-$suffix"; name = "Etiquette"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 10 }
    $empty = Invoke-Api Post "$CoreUrl/products" @{ reference = "RPT-EMPTY-$suffix"; name = "Ruban"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 5 }
    Invoke-Api Post "$CoreUrl/stock/entries" @{ productId = $low.id; warehouseId = $warehouse.id; quantity = 3; reason = "Stock initial" } | Out-Null

    Show-Step "Alertes consolidées"
    $alerts = Invoke-Api Get "$AnalyticsUrl/alerts"
    Assert-That ($alerts.unavailableSources.Count -eq 0) "toutes les sources répondent"
    $lowAlert = $alerts.alerts | Where-Object { $_.title -eq "Stock sous le seuil : $($low.reference)" }
    $emptyAlert = $alerts.alerts | Where-Object { $_.title -eq "Stock sous le seuil : $($empty.reference)" }
    Assert-That ($null -ne $lowAlert -and $lowAlert.severity -eq "WARNING") "stock bas : alerte d'attention"
    Assert-That ($null -ne $emptyAlert -and $emptyAlert.severity -eq "CRITICAL") "stock vide : alerte critique"
    $firstWarning = [array]::IndexOf(@($alerts.alerts.severity), "WARNING")
    $lastCritical = [array]::LastIndexOf(@($alerts.alerts.severity), "CRITICAL")
    Assert-That ($firstWarning -lt 0 -or $lastCritical -lt $firstWarning) "alertes critiques classées avant les autres"
    $filtered = Invoke-Api Get "$AnalyticsUrl/alerts?type=LOW_STOCK"
    Assert-That (@($filtered.alerts | Where-Object { $_.type -ne "LOW_STOCK" }).Count -eq 0 -and $filtered.alerts.Count -ge 2) "filtre par type"

    Show-Step "Évolution : deux collectes donnent deux points d'historique"
    Invoke-Api Post "$AnalyticsUrl/snapshots/refresh" | Out-Null
    Start-Sleep -Seconds 2
    Invoke-Api Post "$AnalyticsUrl/snapshots/refresh" | Out-Null
    $history = Invoke-Api Get "$AnalyticsUrl/kpis/history?metric=stock.quantity_by_product&dimension=$($low.reference)"
    $points = @($history | Where-Object { $null -ne $_ })
    Assert-That ($points.Count -ge 2) "au moins deux points pour $($low.reference) ($($points.Count) trouvé(s))"
    Assert-That (@($points | Where-Object { [decimal]$_.value -ne 3 }).Count -eq 0) "valeur 3 conservée à chaque collecte"

    Show-Step "Rapports : CSV et PDF du même rapport"
    $report = Invoke-Api Post "$AnalyticsUrl/reports"
    $csv = Get-Download "$AnalyticsUrl/reports/$($report.id)/download"
    Assert-That ($csv.Disposition -like "*.csv*" -and $csv.ContentType -like "text/csv*") "téléchargement CSV par défaut"
    $pdf = Get-Download "$AnalyticsUrl/reports/$($report.id)/download?format=pdf"
    $header = [Text.Encoding]::ASCII.GetString($pdf.Bytes, 0, 5)
    Assert-That ($header -eq "%PDF-" -and $pdf.ContentType -like "application/pdf*") "le PDF commence par l'en-tête PDF"
    Assert-That ($pdf.Disposition -like "*.pdf*") "nom de fichier en .pdf ($($pdf.Disposition))"
    Assert-That ($pdf.Bytes.Length -gt 1500) "PDF de $($pdf.Bytes.Length) octets"
    $pdfText = [Text.Encoding]::GetEncoding(28591).GetString($pdf.Bytes)
    Assert-That ($pdfText.Contains("Rapport GreenERP") -and $pdfText.Contains($low.reference)) "le PDF contient le titre et les indicateurs de stock"
    Assert-That ($pdfText.Contains("%%EOF")) "PDF complet (marqueur de fin présent)"
    Assert-Rejected "format de rapport inconnu" { Get-Download "$AnalyticsUrl/reports/$($report.id)/download?format=docx" }
} catch {
    Write-Host "ÉCHEC : $($_.Exception.Message)" -ForegroundColor Red
    if ($_.Exception.Response) {
        Write-Host (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd()
    }
    exit 1
}
Write-Host ""
Write-Host "Scénario de reporting validé." -ForegroundColor Green
