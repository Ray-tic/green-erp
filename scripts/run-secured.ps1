param([Parameter(Mandatory)][scriptblock]$Command)

$ErrorActionPreference = "Stop"
if (-not $env:GREENERP_TEST_SECRET) { throw "Définissez `$env:GREENERP_TEST_SECRET (secret du client greenerp-tests)" }

$token = (Invoke-RestMethod -Method Post -Uri "https://localhost:3443/auth/realms/greenerp/protocol/openid-connect/token" -Body @{
    grant_type = "client_credentials"; client_id = "greenerp-tests"; client_secret = $env:GREENERP_TEST_SECRET
}).access_token

$previous = $global:PSDefaultParameterValues.Clone()
try {
    $global:PSDefaultParameterValues["Invoke-WebRequest:Headers"] = @{ Authorization = "Bearer $token" }
    $global:PSDefaultParameterValues["Invoke-RestMethod:Headers"] = @{ Authorization = "Bearer $token" }
    & $Command
} finally {
    $global:PSDefaultParameterValues = $previous
}
