param(
    [string]$Namespace = "green-erp",
    [string]$Destination = "backups"
)

$ErrorActionPreference = "Stop"
$databases = "green_core", "green_procurement", "green_sustainability", "green_analytics"
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$folder = Join-Path $Destination $stamp
New-Item -ItemType Directory -Force $folder | Out-Null

foreach ($database in $databases) {
    $remote = "/tmp/$database.dump"
    kubectl exec -n $Namespace postgres-0 -- sh -c "pg_dump -U greenerp -Fc $database > $remote"
    if ($LASTEXITCODE -ne 0) { throw "Échec de la sauvegarde de $database" }
    kubectl cp "${Namespace}/postgres-0:$remote" (Join-Path $folder "$database.dump")
    if ($LASTEXITCODE -ne 0) { throw "Échec de la copie de $database" }
    kubectl exec -n $Namespace postgres-0 -- rm $remote
    Write-Host "Sauvegardé : $folder\$database.dump"
}
