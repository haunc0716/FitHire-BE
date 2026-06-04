# Upload new docker-compose.yml with cloudflared, start it, get URL
$ErrorActionPreference = "Stop"
$VPS_HOST  = "103.161.171.36"
$VPS_USER  = "root"
$VPS_PASS  = "kgCTYTYixfP9H9NT"
$SSH_GIT   = "C:\Program Files\Git\usr\bin\ssh.exe"
$SCP_GIT   = "C:\Program Files\Git\usr\bin\scp.exe"
$CHMOD     = "C:\Program Files\Git\usr\bin\chmod.exe"
$LOCAL     = "D:\Mon_hoc\Ky_8\EXE\FitHire-BE"

$askpass = Join-Path $env:TEMP "askpass_$(Get-Random).sh"
Set-Content -Path $askpass -Value "#!/bin/sh`necho '$VPS_PASS'" -Encoding ASCII -NoNewline
& $CHMOD +x $askpass 2>$null
$env:SSH_ASKPASS = $askpass
$env:SSH_ASKPASS_REQUIRE = "force"
$env:DISPLAY = ":0"
$env:PATH = "C:\Program Files\Git\usr\bin;$env:PATH"

# Upload new docker-compose.yml
Write-Host "Uploading docker-compose.yml..." -ForegroundColor Yellow
& $SCP_GIT -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=30 `
    "$LOCAL\docker-compose.yml" "${VPS_USER}@${VPS_HOST}:/opt/fithire/docker-compose.yml" 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) { Write-Host "  Failed" -ForegroundColor Red; exit 1 }
Write-Host "  OK" -ForegroundColor Green

# Stop old cloudflared service if any
Write-Host ""
Write-Host "Stopping old cloudflared service (if exists)..." -ForegroundColor Yellow
& $SSH_GIT -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 $VPS_USER@$VPS_HOST "systemctl stop cloudflared-tunnel.service 2>/dev/null; systemctl disable cloudflared-tunnel.service 2>/dev/null; rm /etc/systemd/system/cloudflared-tunnel.service 2>/dev/null; echo done" 2>&1

# Pull cloudflared image
Write-Host ""
Write-Host "Pulling cloudflared image..." -ForegroundColor Yellow
& $SSH_GIT -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=180 $VPS_USER@$VPS_HOST "cd /opt/fithire && docker compose --env-file .env.docker pull cloudflared 2>&1 | tail -5" 2>&1

# Start cloudflared
Write-Host ""
Write-Host "Starting cloudflared container..." -ForegroundColor Yellow
& $SSH_GIT -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=60 $VPS_USER@$VPS_HOST "cd /opt/fithire && docker compose --env-file .env.docker up -d cloudflared 2>&1" 2>&1

# Wait for tunnel to start
Write-Host ""
Write-Host "Waiting 15s for tunnel to start..." -ForegroundColor Cyan
Start-Sleep -Seconds 15

# Get URL
Write-Host ""
Write-Host "=== Cloudflared logs ===" -ForegroundColor Cyan
& $SSH_GIT -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 $VPS_USER@$VPS_HOST "docker logs fithire-cloudflared 2>&1 | head -30" 2>&1

# Get URL
Write-Host ""
Write-Host "=== Public HTTPS URL ===" -ForegroundColor Cyan
$url = & $SSH_GIT -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=20 $VPS_USER@$VPS_HOST "docker logs fithire-cloudflared 2>&1 | grep -oE 'https://[a-zA-Z0-9-]+\.trycloudflare\.com' | head -1" 2>&1
Write-Host "TUNNEL URL: $url" -ForegroundColor Green

# Test
if ($url -match 'trycloudflare\.com') {
    Write-Host ""
    Write-Host "=== Testing tunnel ===" -ForegroundColor Cyan
    & $SSH_GIT -o StrictHostKeyChecking=no -o NumberOfPasswordPrompts=1 -o ConnectTimeout=30 $VPS_USER@$VPS_HOST "curl -sS -o /dev/null -w 'HTTP: %{http_code}\n' '$url/swagger-ui.html' 2>&1" 2>&1
}

Remove-Item $askpass -ErrorAction SilentlyContinue
