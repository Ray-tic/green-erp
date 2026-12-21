param(
    [string]$CoreUrl = "http://localhost:8080/api/core"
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

function Get-Placement($warehouseId) {
    Invoke-Api Get "$CoreUrl/stock/placements?productId=$($product.id)&warehouseId=$warehouseId" |
        Where-Object { $null -ne $_ } | Select-Object -First 1
}

function Get-LocationQuantity($placement, $code) {
    $item = $placement.locations | Where-Object { $_.locationCode -eq $code }
    if ($null -eq $item) { 0 } else { [decimal]$item.quantity }
}

function Assert-Placement($placement, $total, $unassigned, $a, $b, $label) {
    $ok = [decimal]$placement.total -eq $total -and [decimal]$placement.unassigned -eq $unassigned `
        -and (Get-LocationQuantity $placement "A-01") -eq $a -and (Get-LocationQuantity $placement "B-02") -eq $b
    Assert-That $ok "$label : total $total, non affecté $unassigned, A-01 $a, B-02 $b"
}

function Move-Stock($from, $to, $quantity) {
    $body = @{ productId = $product.id; warehouseId = $warehouse.id; quantity = $quantity; reason = "Test emplacements" }
    if ($null -ne $from) { $body.fromLocationId = $from }
    if ($null -ne $to) { $body.toLocationId = $to }
    Invoke-Api Post "$CoreUrl/stock/placements/moves" $body
}

try {
    Show-Step "Préparation : deux entrepôts, un produit, 20 unités en stock (non affecté)"
    $category = Invoke-Api Post "$CoreUrl/categories" @{ name = "Emplacements $suffix" }
    $warehouse = Invoke-Api Post "$CoreUrl/warehouses" @{ code = "WH-E1-$suffix"; name = "Entrepôt principal" }
    $second = Invoke-Api Post "$CoreUrl/warehouses" @{ code = "WH-E2-$suffix"; name = "Entrepôt secondaire" }
    $product = Invoke-Api Post "$CoreUrl/products" @{ reference = "EMP-$suffix"; name = "Bac de rangement"; categoryId = $category.id; unit = "pcs"; minimumThreshold = 0 }
    Invoke-Api Post "$CoreUrl/stock/entries" @{ productId = $product.id; warehouseId = $warehouse.id; quantity = 20; reason = "Stock initial" } | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 20 20 0 0 "avant rangement"

    Show-Step "Emplacements : création, doublon, autre entrepôt"
    $locA = Invoke-Api Post "$CoreUrl/warehouses/$($warehouse.id)/locations" @{ code = "A-01"; name = "Allée A, niveau 1" }
    $locB = Invoke-Api Post "$CoreUrl/warehouses/$($warehouse.id)/locations" @{ code = "B-02"; name = "Allée B, niveau 2"; description = "Zone lourde" }
    $foreign = Invoke-Api Post "$CoreUrl/warehouses/$($second.id)/locations" @{ code = "A-01"; name = "Même code, autre entrepôt" }
    Assert-That ($locA.active -and $locB.description -eq "Zone lourde") "emplacements A-01 et B-02 créés"
    Assert-That ($foreign.warehouseId -eq $second.id) "le même code est permis dans un autre entrepôt"
    Assert-Rejected "code d'emplacement en double" {
        Invoke-Api Post "$CoreUrl/warehouses/$($warehouse.id)/locations" @{ code = "a-01"; name = "Doublon" }
    } -ExpectedStatus 409

    Show-Step "Rangement : le total de l'entrepôt ne change jamais"
    Move-Stock $null $locA.id 8 | Out-Null
    Move-Stock $null $locB.id 5 | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 20 7 8 5 "après deux rangements"
    Assert-Rejected "rangement de plus que le stock non affecté" { Move-Stock $null $locA.id 10 }
    Move-Stock $locA.id $locB.id 3 | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 20 7 5 8 "après déplacement A-01 vers B-02"
    Assert-Rejected "déplacement de plus que l'emplacement ne contient" { Move-Stock $locA.id $locB.id 100 }
    Assert-Rejected "source et destination identiques" { Move-Stock $locA.id $locA.id 1 }
    Assert-Rejected "emplacement d'un autre entrepôt" { Move-Stock $null $foreign.id 1 }

    Show-Step "Entrées et sorties ciblant un emplacement"
    Invoke-Api Post "$CoreUrl/stock/entries" @{ productId = $product.id; warehouseId = $warehouse.id; locationId = $locA.id; quantity = 4; reason = "Réception directe" } | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 24 7 9 8 "entrée de 4 directement en A-01"
    Assert-Rejected "entrée dans l'emplacement d'un autre entrepôt" {
        Invoke-Api Post "$CoreUrl/stock/entries" @{ productId = $product.id; warehouseId = $warehouse.id; locationId = $foreign.id; quantity = 1 }
    }
    Invoke-Api Post "$CoreUrl/stock/exits" @{ productId = $product.id; warehouseId = $warehouse.id; locationId = $locA.id; quantity = 2; reason = "Prélèvement A-01" } | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 22 7 7 8 "sortie de 2 prise en A-01"
    Assert-Rejected "sortie de plus que l'emplacement ne contient" {
        Invoke-Api Post "$CoreUrl/stock/exits" @{ productId = $product.id; warehouseId = $warehouse.id; locationId = $locA.id; quantity = 50 }
    }
    Assert-Placement (Get-Placement $warehouse.id) 22 7 7 8 "stock inchangé après le refus"

    Show-Step "Sortie sans emplacement : le non affecté d'abord, puis les emplacements par code"
    Invoke-Api Post "$CoreUrl/stock/exits" @{ productId = $product.id; warehouseId = $warehouse.id; quantity = 10; reason = "Sortie automatique" } | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 12 0 4 8 "7 non affectés puis 3 pris en A-01"

    Show-Step "Livraison d'une commande client : le flux des ventes ignore les emplacements"
    $customer = Invoke-Api Post "$CoreUrl/customers" @{ code = "CLE-$suffix"; name = "Client emplacements $suffix" }
    $order = Invoke-Api Post "$CoreUrl/customer-orders" @{
        customerId = $customer.id; warehouseId = $warehouse.id; currency = "EUR"
        lines = @(@{ productId = $product.id; quantity = 5; unitPrice = 10 })
    }
    Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/confirm" | Out-Null
    Invoke-Api Patch "$CoreUrl/customer-orders/$($order.id)/deliver" | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 7 0 0 7 "livraison de 5 : A-01 vidé puis 1 pris en B-02"

    Show-Step "Transfert entre entrepôts : la source suit la même règle, la destination reste non affectée"
    Invoke-Api Post "$CoreUrl/stock/transfers" @{ productId = $product.id; sourceWarehouseId = $warehouse.id; destinationWarehouseId = $second.id; quantity = 2; reason = "Transfert" } | Out-Null
    Assert-Placement (Get-Placement $warehouse.id) 5 0 0 5 "source après transfert de 2"
    $destination = Get-Placement $second.id
    Assert-That ([decimal]$destination.total -eq 2 -and [decimal]$destination.unassigned -eq 2) "destination : 2 unités non affectées"

    Show-Step "Désactivation des emplacements"
    Assert-Rejected "désactivation d'un emplacement qui contient du stock" { Invoke-Api Patch "$CoreUrl/locations/$($locB.id)/deactivate" }
    $inactive = Invoke-Api Patch "$CoreUrl/locations/$($locA.id)/deactivate"
    Assert-That (-not $inactive.active) "emplacement vide désactivé"
    Assert-Rejected "rangement dans un emplacement désactivé" { Move-Stock $locB.id $locA.id 1 }

    Show-Step "Historique des mouvements par emplacement"
    $history = Invoke-Api Get "$CoreUrl/stock/placements/movements?productId=$($product.id)&size=100"
    $kinds = @($history.content | ForEach-Object { $_.kind })
    foreach ($kind in "ENTRY", "EXIT", "MOVE_IN", "MOVE_OUT") {
        Assert-That ($kinds -contains $kind) "mouvements de type $kind journalisés"
    }
    $linked = @($history.content | Where-Object { $_.kind -eq "EXIT" -and $null -ne $_.stockMovementId })
    Assert-That ($linked.Count -ge 3) "les sorties par emplacement sont liées au mouvement de stock ($($linked.Count))"
} catch {
    Write-Host "ÉCHEC : $($_.Exception.Message)" -ForegroundColor Red
    if ($_.Exception.Response) {
        Write-Host (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd()
    }
    exit 1
}
Write-Host ""
Write-Host "Scénario d'emplacements de stockage validé." -ForegroundColor Green
