param(
    [switch]$SkipBuild,
    [switch]$Force,
    [string]$Tag = "0.1.0"
)

$ErrorActionPreference = "Stop"
$root = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $root

function Show-Step($title) {
    Write-Host ""
    Write-Host "== $title" -ForegroundColor Cyan
}

Show-Step "Vérifications"
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker Desktop n'est pas démarré" }
$context = (kubectl config current-context)
if ($context -ne "docker-desktop") {
    throw "Le contexte Kubernetes actif est '$context' : lancez kubectl config use-context docker-desktop"
}
if (-not (Test-Path "deploy\helm\green-erp\values-light.yaml")) {
    throw "deploy\helm\green-erp\values-light.yaml est introuvable (mots de passe PostgreSQL et RabbitMQ)"
}

$busy = Get-NetTCPConnection -State Listen -LocalPort 3000, 8080, 8081, 8082, 8083, 8084 -ErrorAction SilentlyContinue
if ($busy -and -not $Force) {
    Write-Host "Des processus locaux écoutent déjà sur les ports du projet :" -ForegroundColor Yellow
    $busy | ForEach-Object {
        $name = (Get-Process -Id $_.OwningProcess -ErrorAction SilentlyContinue).ProcessName
        Write-Host "  port $($_.LocalPort) : $name (PID $($_.OwningProcess))"
    }
    throw "Arrêtez les services lancés avec mvnw : ils consommeraient les mêmes messages RabbitMQ que le cluster et occupent la mémoire. Relancez avec -Force pour ignorer ce contrôle."
}

if (-not $SkipBuild) {
    Show-Step "Construction des images"
    & "$PSScriptRoot\build-images.ps1" -Tag $Tag
}

Show-Step "Contrôle du chart Helm"
helm lint deploy/helm/green-erp -f deploy/helm/green-erp/values-light.yaml
if ($LASTEXITCODE -ne 0) { throw "helm lint a échoué" }

Show-Step "Déploiement (helm upgrade --install, attente de la disponibilité)"
helm upgrade --install green-erp deploy/helm/green-erp -f deploy/helm/green-erp/values-light.yaml --wait --timeout 15m
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "Le déploiement n'est pas devenu disponible à temps. État des pods :" -ForegroundColor Yellow
    kubectl get pods -n green-erp
    Write-Host "Diagnostic : kubectl describe pod <nom> -n green-erp  puis  kubectl logs <nom> -n green-erp" -ForegroundColor Yellow
    throw "Échec du déploiement"
}

Show-Step "État du cluster"
kubectl get pods -n green-erp
Write-Host ""
Write-Host "Accès à l'interface (dans un terminal dédié) :" -ForegroundColor Green
Write-Host "  kubectl port-forward -n green-erp svc/frontend 3000:3000"
Write-Host "  puis http://localhost:3000"
Write-Host "Accès direct à la passerelle : kubectl port-forward -n green-erp svc/api-gateway 8080:8080"
