#!/bin/bash
# =========================================================
# FitHire Backend - Complete Deployment with Fixed Domain
# VPS: 103.161.171.36
# Domain: api.fithire.io.vn
# =========================================================
set -e

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m'

log() { echo -e "${GREEN}[$(date +'%H:%M:%S')]${NC} $1"; }
err() { echo -e "${RED}[ERROR]${NC} $1"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $1"; }

PROJECT_DIR="/opt/fithire"

log "=== BƯỚC 1: KIỂM TRA DOCKER ==="
docker --version >/dev/null 2>&1 || { err "Docker chưa cài. Chạy: bash /opt/fithire/deploy/deploy-vps.sh"; exit 1; }

log "=== BƯỚC 2: DUNG CONTAINER CLOUDFLARED NEU DANG CHAY ==="
docker stop fithire-cloudflared 2>/dev/null || true
docker rm fithire-cloudflared 2>/dev/null || true

log "=== BƯỚC 3: KIEM TRA .env.docker ==="
if [ ! -f "$PROJECT_DIR/.env.docker" ]; then
    err "Khong tim thay .env.docker"
    exit 1
fi

log "=== BƯỚC 4: BUILD VA RESTART BACKEND ==="
cd $PROJECT_DIR
docker compose --env-file .env.docker build --no-cache backend 2>&1 | tail -20

log "=== BƯỚC 5: START CONTAINERS ==="
docker compose --env-file .env.docker up -d

log "=== BƯỚC 6: DOI 45s CHO BACKEND KHOI DONG ==="
sleep 45

log "=== BƯỚC 7: KIEM TRA TRANG THAI ==="
docker compose --env-file .env.docker ps

log "=== BƯỚC 8: TEST BACKEND LOCAL ==="
curl -fsS http://localhost:8080/swagger-ui.html >/dev/null 2>&1 && log "Backend OK tai localhost:8080" || warn "Backend chua san sang, kiem tra log"

log "=== BƯỚC 9: HIEN THI LOG GAN DAY ==="
echo ""
docker logs fithire-backend --tail 30 2>&1 || true

log ""
log "=== HOAN THANH ==="
log "Backend dang chay tai: http://localhost:8080"
log ""
log "TIEP THEO (can thiet):"
log "1. Chay: bash $PROJECT_DIR/deploy/setup-named-tunnel.sh (can Cloudflare API token)"
log "2. Hoac cai dat Nginx + Let's Encrypt (xem README_DEPLOY.md phan 5)"
log "3. Cap nhat PayOS Dashboard webhook: https://api.fithire.io.vn/api/payments/payos/webhook"