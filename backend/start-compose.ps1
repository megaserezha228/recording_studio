$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
docker compose --env-file "$root/.env" -f "$PSScriptRoot/docker-compose.yml" up --build -d --wait
exit $LASTEXITCODE
