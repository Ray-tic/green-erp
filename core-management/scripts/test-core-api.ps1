param(
    [string]$CoreUrl = "http://localhost:8081"
)

$ErrorActionPreference = "Stop"
$suffix = Get-Random -Maximum 99999

function Invoke-Core {
    param([string]$Method, [string]$Path, $Body = $null)
    $arguments = @{ Method = $Method; Uri = "$CoreUrl$Path"; ContentType = "application/json; charset=utf-8" }
    if ($null -ne $Body) {
        $arguments.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json))
    }
    Invoke-RestMethod @arguments
}

function Show-Step($title) {
    Write-Host ""
    Write-Host "== $title" -ForegroundColor Cyan
}

Show-Step "Création catégorie, entrepôts et produit (seuil minimal = 10)"
$category = Invoke-Core Post "/categories" @{ name = "Palettes $suffix"; description = "Catégorie de test" }
$main = Invoke-Core Post "/warehouses" @{ code = "WH-A-$suffix"; name = "Entrepôt A" }
$secondary = Invoke-Core Post "/warehouses" @{ code = "WH-B-$suffix"; name = "Entrepôt B" }
$product = Invoke-Core Post "/products" @{
    reference = "PAL-$suffix"; name = "Palette bois"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 10
}
Write-Host "Produit créé : $($product.reference) (id $($product.id))"

Show-Step "Entrée de 12 unités dans l'entrepôt A"
$entryBody = @{ productId = $product.id; warehouseId = $main.id; quantity = 12; reason = "Stock initial"; externalReference = "TEST-$suffix" }
Invoke-Core Post "/stock/entries" $entryBody | Format-List type, quantity, balanceAfter

Show-Step "Rejeu de la même entrée (idempotence : aucun doublon attendu)"
Invoke-Core Post "/stock/entries" $entryBody | Out-Null
(Invoke-Core Get "/stock/levels?productId=$($product.id)") | Format-Table warehouseCode, quantity, unit

Show-Step "Transfert de 2 unités A vers B"
Invoke-Core Post "/stock/transfers" @{
    productId = $product.id; sourceWarehouseId = $main.id; destinationWarehouseId = $secondary.id; quantity = 2; reason = "Rééquilibrage"
} | Format-Table type, warehouseCode, quantity, balanceAfter

Show-Step "Sortie de 5 unités : le total passe de 12 à 7, sous le seuil de 10 (LowStockDetected attendu)"
Invoke-Core Post "/stock/exits" @{ productId = $product.id; warehouseId = $main.id; quantity = 5; reason = "Commande client" } |
    Format-List type, quantity, balanceAfter

Show-Step "Sortie trop importante (erreur métier 422 attendue)"
try {
    Invoke-Core Post "/stock/exits" @{ productId = $product.id; warehouseId = $main.id; quantity = 999 } | Out-Null
} catch {
    Write-Host (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd() -ForegroundColor Yellow
}

Show-Step "Validation (erreur 400 attendue : quantité négative)"
try {
    Invoke-Core Post "/stock/exits" @{ productId = $product.id; warehouseId = $main.id; quantity = -1 } | Out-Null
} catch {
    Write-Host (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd() -ForegroundColor Yellow
}

Show-Step "Niveaux de stock et historique"
(Invoke-Core Get "/stock/levels?productId=$($product.id)") | Format-Table warehouseCode, quantity, unit
(Invoke-Core Get "/stock/movements?productId=$($product.id)").content | Format-Table type, warehouseCode, quantity, balanceAfter, performedBy
