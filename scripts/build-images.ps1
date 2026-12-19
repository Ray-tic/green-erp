param(
    [string]$Tag = "0.1.0"
)

$ErrorActionPreference = "Stop"
$root = Resolve-Path (Join-Path $PSScriptRoot "..")
$services = "core-management", "procurement-management", "sustainability-management", "analytics-reporting", "api-gateway"

foreach ($service in $services) {
    Write-Host ""
    Write-Host "== Image green-erp/${service}:$Tag" -ForegroundColor Cyan
    docker build -f "$root\deploy\docker\java-service.Dockerfile" -t "green-erp/${service}:$Tag" "$root\$service"
    if ($LASTEXITCODE -ne 0) { throw "Échec de la construction de l'image $service" }
}

Write-Host ""
Write-Host "== Image green-erp/frontend:$Tag" -ForegroundColor Cyan
docker build -t "green-erp/frontend:$Tag" "$root\frontend"
if ($LASTEXITCODE -ne 0) { throw "Échec de la construction de l'image frontend" }

Write-Host ""
docker images "green-erp/*" --format "table {{.Repository}}\t{{.Tag}}\t{{.Size}}"
