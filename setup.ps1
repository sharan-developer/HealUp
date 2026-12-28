$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path .env) { throw 'An .env file already exists. Preserving it.' }
Get-Content .env.example | ForEach-Object {
 if ($_ -match '^(MYSQL_ROOT_PASSWORD|DB_PASSWORD|JWT_SECRET)=$') {
   $_ + [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
 } else { $_ }
} | Set-Content -Encoding ascii .env
Write-Output 'Development environment generated. Keep .env private.'
