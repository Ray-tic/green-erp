param(
    [string]$GatewayUrl = "http://localhost:8080",
    [string]$AllowedOrigin = "http://localhost:3000"
)

$ErrorActionPreference = "Stop"
$script:failures = 0

function Send-Request {
    param([string]$Method, [string]$Path, [hashtable]$Headers = @{}, [string]$Body = $null)
    $arguments = @{ Method = $Method; Uri = "$GatewayUrl$Path"; Headers = $Headers; UseBasicParsing = $true }
    if ($Body) {
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes($Body)
        $arguments.ContentType = "application/json; charset=utf-8"
    }
    elseif ($Method -in @("Post", "Put", "Patch")) {
        $arguments.ContentType = "application/json"
    }
    try {
        $response = Invoke-WebRequest @arguments
        return [pscustomobject]@{
            Status = [int]$response.StatusCode
            Headers = $response.Headers
            Body = [Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
        }
    }
    catch {
        $response = $_.Exception.Response
        if ($null -eq $response) { throw }
        $body = ""
        try {
            $body = (New-Object IO.StreamReader($response.GetResponseStream(), [Text.Encoding]::UTF8)).ReadToEnd()
        }
        catch {
            $body = ""
        }
        if ([string]::IsNullOrEmpty($body) -and $null -ne $_.ErrorDetails) {
            $body = $_.ErrorDetails.Message
        }
        return [pscustomobject]@{
            Status = [int]$response.StatusCode
            Headers = $response.Headers
            Body = $body
        }
    }
}

function Show-Step($title) {
    Write-Host ""
    Write-Host "== $title" -ForegroundColor Cyan
}

function Check($label, [bool]$condition, $detail = "") {
    if ($condition) {
        Write-Host "  OK  $label" -ForegroundColor Green
    }
    else {
        Write-Host "  KO  $label $detail" -ForegroundColor Red
        $script:failures++
    }
}

Show-Step "Routage vers les quatre services (le préfixe /api/<service> est retiré)"
$routes = @(
    @{ Path = "/api/core/products"; Service = "core-management" },
    @{ Path = "/api/procurement/suppliers"; Service = "procurement-management" },
    @{ Path = "/api/sustainability/resource-types"; Service = "sustainability-management" },
    @{ Path = "/api/analytics/dashboard"; Service = "analytics-reporting" }
)
foreach ($route in $routes) {
    $result = Send-Request Get $route.Path
    Check "$($route.Path) -> $($route.Service)" ($result.Status -eq 200) "(statut $($result.Status) : $($result.Body))"
    Check "   identifiant de requête renvoyé" (-not [string]::IsNullOrEmpty($result.Headers["X-Request-Id"]))
}

Show-Step "Identifiant de requête fourni par le client"
$result = Send-Request Get "/api/core/products" @{ "X-Request-Id" = "demo-123" }
Check "X-Request-Id conservé" ($result.Headers["X-Request-Id"] -eq "demo-123")

Show-Step "CORS : origine autorisée et origine refusée"
$preflight = Send-Request Options "/api/core/products" @{
    "Origin" = $AllowedOrigin; "Access-Control-Request-Method" = "POST"; "Access-Control-Request-Headers" = "content-type"
}
Check "pré-requête acceptée" ($preflight.Status -eq 200 -or $preflight.Status -eq 204) "(statut $($preflight.Status))"
Check "origine autorisée renvoyée" ($preflight.Headers["Access-Control-Allow-Origin"] -eq $AllowedOrigin)
$denied = Send-Request Options "/api/core/products" @{ "Origin" = "http://evil.example"; "Access-Control-Request-Method" = "POST" }
Check "origine inconnue refusée" ($denied.Status -eq 403) "(statut $($denied.Status))"

Show-Step "Les erreurs des services traversent la passerelle sans être modifiées"
$invalid = Send-Request Post "/api/core/stock/exits" @{} '{"productId":1,"warehouseId":1,"quantity":-1}'
Check "validation : statut 400" ($invalid.Status -eq 400) "(statut $($invalid.Status))"
Check "validation : message et champ conservés" ($invalid.Body -like "*strictement positive*" -and $invalid.Body -like "*quantity*")

Show-Step "Erreur produite par la passerelle : route inconnue"
$unknown = Send-Request Get "/api/inconnu/test"
Check "statut 404" ($unknown.Status -eq 404) "(statut $($unknown.Status))"
$unknownBody = [string]$unknown.Body
Check "même format que les services" ($unknownBody.Contains('"message":"Ressource introuvable"') -and $unknownBody.Contains('"violations":[]')) "(corps reçu : $unknownBody)"
Check "identifiant de requête dans l'erreur" ($unknownBody.Contains('"requestId":"')) "(corps reçu : $unknownBody)"

Show-Step "Téléchargement d'un rapport CSV via la passerelle (en-tête Content-Disposition exposé au navigateur)"
$report = Send-Request Post "/api/analytics/reports" @{ "Origin" = $AllowedOrigin }
Check "rapport généré" ($report.Status -eq 201) "(statut $($report.Status) : $($report.Body))"
if ($report.Status -eq 201) {
    $id = ($report.Body | ConvertFrom-Json).id
    $download = Send-Request Get "/api/analytics/reports/$id/download" @{ "Origin" = $AllowedOrigin }
    Check "fichier reçu" ($download.Status -eq 200)
    Check "Content-Disposition présent" ($download.Headers["Content-Disposition"] -like "attachment*")
    Check "Content-Disposition exposé par CORS" ($download.Headers["Access-Control-Expose-Headers"] -like "*Content-Disposition*")
}

Write-Host ""
if ($script:failures -eq 0) {
    Write-Host "Scénario Gateway terminé avec succès." -ForegroundColor Green
    Write-Host "Test de résilience : arrêtez un service (par exemple le Procurement) puis appelez /api/procurement/suppliers :" -ForegroundColor DarkGray
    Write-Host "la passerelle doit répondre 503 avec un message indiquant la route concernée." -ForegroundColor DarkGray
}
else {
    Write-Host "$($script:failures) contrôle(s) en échec." -ForegroundColor Red
    exit 1
}
