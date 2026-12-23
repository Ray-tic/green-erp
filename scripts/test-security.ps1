param(
    [string]$GatewayUrl = "http://localhost:8080",
    [string]$KeycloakUrl = "https://localhost:3443/auth"
)

$ErrorActionPreference = "Stop"
if (-not $env:GREENERP_READER_SECRET) { throw "Définissez `$env:GREENERP_READER_SECRET (secret du client greenerp-reader)" }

function Assert-Status([string]$Method, [string]$Path, [int]$Expected, [hashtable]$Headers = @{}) {
    try {
        $status = [int](Invoke-WebRequest -Method $Method -Uri "$GatewayUrl$Path" -Headers $Headers -ContentType "application/json" -UseBasicParsing).StatusCode
    } catch {
        if (-not $_.Exception.Response) { throw }
        $status = [int]$_.Exception.Response.StatusCode
    }
    if ($status -ne $Expected) { throw "Échec : $Method $Path renvoie $status au lieu de $Expected" }
    Write-Host "OK : $Method $Path -> $status" -ForegroundColor Green
}

$token = (Invoke-RestMethod -Method Post -Uri "$KeycloakUrl/realms/greenerp/protocol/openid-connect/token" -Body @{
    grant_type = "client_credentials"; client_id = "greenerp-reader"; client_secret = $env:GREENERP_READER_SECRET
}).access_token
$reader = @{ Authorization = "Bearer $token" }

$checks = @(
    @{ Read = "/api/core/products"; Write = "/api/core/products" },
    @{ Read = "/api/procurement/suppliers"; Write = "/api/procurement/suppliers" },
    @{ Read = "/api/sustainability/consumptions"; Write = "/api/sustainability/consumptions" },
    @{ Read = "/api/analytics/dashboard"; Write = "/api/analytics/snapshots/refresh" }
)
foreach ($check in $checks) {
    Assert-Status Get $check.Read 401
    Assert-Status Get $check.Read 200 $reader
    Assert-Status Post $check.Write 403 $reader
}
