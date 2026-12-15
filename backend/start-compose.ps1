$root = Split-Path -Parent $PSScriptRoot
docker compose --env-file "$root/.env" -f "$PSScriptRoot/docker-compose.yml" up -d --build --wait
exit $LASTEXITCODE
