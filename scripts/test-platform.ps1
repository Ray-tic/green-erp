param(
    [string]$Namespace = "green-erp",
    [string]$Tag = "0.1.0",
    [string]$NewTag = "0.1.1",
    [switch]$Upgrade,
    [switch]$Persistence
)

$ErrorActionPreference = "Stop"
$root = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $root
$script:failures = 0
$script:forwards = @()

if (-not $env:GREENERP_TEST_SECRET) { throw "Définissez `$env:GREENERP_TEST_SECRET (secret du client greenerp-tests)" }
$previousDefaults = $global:PSDefaultParameterValues.Clone()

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

function Start-Forwards {
    $script:forwards = @(
        (Start-Process kubectl -ArgumentList @("port-forward", "-n", $Namespace, "svc/api-gateway", "8080:8080") -PassThru -WindowStyle Hidden),
        (Start-Process kubectl -ArgumentList @("port-forward", "-n", $Namespace, "svc/frontend", "3000:3000", "3443:3443") -PassThru -WindowStyle Hidden)
    )
}

function Stop-Forwards {
    $script:forwards | ForEach-Object { Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue }
    $script:forwards = @()
}

function Wait-Http($url, [int]$timeoutSeconds = 60) {
    $deadline = (Get-Date).AddSeconds($timeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $response = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
            if ($response.StatusCode -eq 200) { return $true }
        }
        catch { Start-Sleep -Seconds 2 }
    }
    return $false
}

function Get-Count($url) {
    $response = Invoke-WebRequest -Uri $url -UseBasicParsing
    $items = [Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray()) | ConvertFrom-Json
    return @($items).Count
}

try {
    Show-Step "État des pods du namespace $Namespace"
    $pods = (kubectl get pods -n $Namespace -o json | ConvertFrom-Json).items | Where-Object { $_.status.phase -ne "Succeeded" }
    foreach ($pod in $pods) {
        $ready = @($pod.status.containerStatuses | Where-Object { -not $_.ready }).Count -eq 0
        $restarts = ($pod.status.containerStatuses | Measure-Object -Property restartCount -Sum).Sum
        Check "$($pod.metadata.name) prêt" $ready "(phase $($pod.status.phase), redémarrages $restarts)"
    }

    Show-Step "Accès par port-forward (passerelle 8080, interface 3000 et 3443)"
    Start-Forwards
    Check "passerelle en bonne santé" (Wait-Http "http://localhost:8080/actuator/health" 90)
    Check "interface servie" (Wait-Http "http://localhost:3000/healthz" 60)
    Check "Keycloak joignable en HTTPS" (Wait-Http "https://localhost:3443/auth/realms/greenerp/.well-known/openid-configuration" 120)

    $anonymousStatus = 200
    try { Invoke-WebRequest -Uri "http://localhost:8080/api/core/products" -UseBasicParsing | Out-Null }
    catch { $anonymousStatus = [int]$_.Exception.Response.StatusCode }
    Check "accès sans jeton refusé" ($anonymousStatus -eq 401) "(HTTP $anonymousStatus)"

    $token = (Invoke-RestMethod -Method Post -Uri "https://localhost:3443/auth/realms/greenerp/protocol/openid-connect/token" -Body @{
        grant_type = "client_credentials"; client_id = "greenerp-tests"; client_secret = $env:GREENERP_TEST_SECRET
    }).access_token
    $global:PSDefaultParameterValues["Invoke-WebRequest:Headers"] = @{ Authorization = "Bearer $token" }
    $global:PSDefaultParameterValues["Invoke-RestMethod:Headers"] = @{ Authorization = "Bearer $token" }

    $index = Invoke-WebRequest -Uri "https://localhost:3443/" -UseBasicParsing
    Check "page d'accueil de l'application" ($index.Content -like '*id="root"*')
    Check "en-têtes de sécurité (X-Frame-Options, CSP)" ($index.Headers["X-Frame-Options"] -eq "DENY" -and $index.Headers["Content-Security-Policy"])
    $viaFrontend = Invoke-WebRequest -Uri "https://localhost:3443/api/core/products" -UseBasicParsing
    Check "interface -> passerelle -> Core (/api/core/products)" ($viaFrontend.StatusCode -eq 200)
    $spa = Invoke-WebRequest -Uri "https://localhost:3443/approvisionnement" -UseBasicParsing
    Check "navigation directe vers une page de l'application" ($spa.Content -like '*id="root"*')

    Show-Step "Scénario de réapprovisionnement complet à travers la passerelle déployée"
    & "$PSScriptRoot\test-replenishment-scenario.ps1" `
        -CoreUrl "http://localhost:8080/api/core" `
        -ProcurementUrl "http://localhost:8080/api/procurement" `
        -SustainabilityUrl "http://localhost:8080/api/sustainability"
    Check "scénario de réapprovisionnement" ($LASTEXITCODE -eq 0)

    Show-Step "Collecte Analytics et rapport via la passerelle"
    $refresh = Invoke-WebRequest -Method Post -Uri "http://localhost:8080/api/analytics/snapshots/refresh" -UseBasicParsing -ContentType "application/json"
    $snapshot = [Text.Encoding]::UTF8.GetString($refresh.RawContentStream.ToArray()) | ConvertFrom-Json
    foreach ($section in $snapshot.sections) {
        Check "section $($section.section)" ($section.status -eq "AVAILABLE") "($($section.error))"
    }

    if ($Persistence) {
        Show-Step "Persistance : redémarrage des pods PostgreSQL et RabbitMQ"
        $before = Get-Count "http://localhost:8080/api/core/products"
        kubectl delete pod postgres-0 rabbitmq-0 -n $Namespace | Out-Null
        kubectl wait --for=condition=ready pod/postgres-0 pod/rabbitmq-0 -n $Namespace --timeout=240s | Out-Null
        Check "pods PostgreSQL et RabbitMQ de nouveau prêts" ($LASTEXITCODE -eq 0)
        $recovered = $false
        $deadline = (Get-Date).AddSeconds(120)
        while ((Get-Date) -lt $deadline -and -not $recovered) {
            try { $recovered = (Get-Count "http://localhost:8080/api/core/products") -eq $before } catch { Start-Sleep -Seconds 3 }
        }
        Check "les $before produits sont toujours présents (volumes persistants)" $recovered
    }

    if ($Upgrade) {
        Show-Step "Mise à jour Helm : passerelle en version $NewTag, puis retour arrière"
        Stop-Forwards
        docker tag "green-erp/api-gateway:$Tag" "green-erp/api-gateway:$NewTag"
        helm upgrade green-erp deploy/helm/green-erp -f deploy/helm/green-erp/values-light.yaml `
            --set "applications.api-gateway.tag=$NewTag" --wait --timeout 10m
        Check "helm upgrade terminé" ($LASTEXITCODE -eq 0)
        $image = kubectl get deployment api-gateway -n $Namespace -o jsonpath="{.spec.template.spec.containers[0].image}"
        Check "image de la passerelle mise à jour ($image)" ($image -eq "green-erp/api-gateway:$NewTag")
        Start-Forwards
        Check "passerelle en bonne santé après mise à jour" (Wait-Http "http://localhost:8080/actuator/health" 90)
        Check "Core joignable après mise à jour" (Wait-Http "http://localhost:8080/api/core/products" 30)
        helm history green-erp | Select-Object -Last 4

        Stop-Forwards
        helm rollback green-erp --wait --timeout 10m
        Check "retour arrière terminé" ($LASTEXITCODE -eq 0)
        $image = kubectl get deployment api-gateway -n $Namespace -o jsonpath="{.spec.template.spec.containers[0].image}"
        Check "image restaurée ($image)" ($image -eq "green-erp/api-gateway:$Tag")
        Start-Forwards
        Check "passerelle en bonne santé après retour arrière" (Wait-Http "http://localhost:8080/actuator/health" 90)
    }
}
finally {
    Stop-Forwards
    $global:PSDefaultParameterValues = $previousDefaults
}

Write-Host ""
if ($script:failures -eq 0) {
    Write-Host "Validation de la plateforme terminée avec succès." -ForegroundColor Green
}
else {
    Write-Host "$($script:failures) contrôle(s) en échec." -ForegroundColor Red
    exit 1
}
