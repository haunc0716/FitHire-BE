#!/bin/bash
# =========================================================
# Setup Cloudflare Named Tunnel for fithire.io.vn
# Chạy tren VPS ubuntu
# Yêu cau: Cloudflare API Token (environment variable hoac file token)
# =========================================================
set -e

GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

log() { echo -e "${GREEN}[$(date +'%H:%M:%S')]${NC} $1"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $1"; }

# Thong tin tunnel - THAY DOI NEU CAN
DOMAIN="api.fithire.io.vn"
TUNNEL_NAME="fithire-api"
CF_API_TOKEN_FILE="/opt/fithire/.cf-api-token"

# Doc API token
if [ -f "$CF_API_TOKEN_FILE" ]; then
    CF_API_TOKEN=$(cat "$CF_API_TOKEN_FILE")
    log "Da tim thay Cloudflare API token"
else
    warn "Khong tim thay $CF_API_TOKEN_FILE"
    read -p "Nhap Cloudflare API Token: " CF_API_TOKEN
    echo "$CF_API_TOKEN" > "$CF_API_TOKEN_FILE"
    chmod 600 "$CF_API_TOKEN_FILE"
fi

# Kiem tra token
if [ -z "$CF_API_TOKEN" ]; then
    echo "Loi: Cloudflare API Token trong"
    exit 1
fi

# Cai cloudflared neu chua co
if ! command -v cloudflared &> /dev/null; then
    log "Dang cai cloudflared..."
    curl -fsSL https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64.deb -o /tmp/cloudflared.deb
    apt-get update -qq
    apt-get install -y /tmp/cloudflared.deb
    rm /tmp/cloudflared.deb
    log "Da cai cloudflared: $(cloudflared --version)"
fi

# Login voi Cloudflare
log "Dang login voi Cloudflare..."
export CF_API_TOKEN="$CF_API_TOKEN"
cloudflared tunnel login

# Tao tunnel neu chua co
if ! cloudflared tunnel list | grep -q "$TUNNEL_NAME"; then
    log "Dang tao tunnel moi: $TUNNEL_NAME"
    cloudflared tunnel create "$TUNNEL_NAME"
    
    # Tao route (DNS record)
    # Lay Zone ID cua domain
    ZONE_ID=$(curl -s -X GET "https://api.cloudflare.com/client/v4/zones" \
        -H "Authorization: Bearer $CF_API_TOKEN" \
        -H "Content-Type: application/json" | \
        grep -oP '"id":"[^"]+"' | head -1 | cut -d'"' -f4)
    
    if [ -z "$ZONE_ID" ]; then
        warn "Khong the lay Zone ID, hay tao DNS record thu cong tren Cloudflare"
    else
        log "Zone ID: $ZONE_ID"
        cloudflared tunnel route dns "$TUNNEL_NAME" "$DOMAIN"
    fi
fi

# Tao tunnel config
log "Tao tunnel config..."
mkdir -p /etc/cloudflared
cat > /etc/cloudflared/config.yml << EOF
tunnel: $TUNNEL_NAME
credentials-file: /root/.cloudflared/${TUNNEL_NAME}.json

ingress:
  - hostname: $DOMAIN
    service: http://localhost:8080
  - service: http_status:404
EOF

# Tao systemd service
log "Tao systemd service..."
cat > /etc/systemd/system/cloudflared-tunnel.service << EOF
[Unit]
Description=Cloudflare Tunnel - $TUNNEL_NAME
After=network.target

[Service]
Type=notify
ExecStart=/usr/bin/cloudflared tunnel --no-autoupdate run $TUNNEL_NAME
Restart=always
RestartSec=5s

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable cloudflared-tunnel.service
systemctl start cloudflared-tunnel.service

log "Tunnel da khoi dong: systemctl status cloudflared-tunnel.service"

# Kiem tra DNS
log "Kiem tra DNS record..."
sleep 5
if nslookup "$DOMAIN" | grep -q "cloudflare"; then
    log "DNS OK - $DOMAIN"
fi

echo ""
log "Hoan thanh! Backend co the truy cap qua: https://$DOMAIN"
log "Cap nhat .env.docker voi:"
echo "  APP_PAYOS_WEBHOOK_URL=https://$DOMAIN/api/payments/payos/webhook"
echo "  APP_CORS_ALLOWED_ORIGINS=...https://fithire.io.vn"

# Stop container cloudflared cu trong docker-compose
log "Dung container cloudflared trong docker-compose (dung named tunnel nay)..."
cd /opt/fithire
docker compose --env-file .env.docker stop cloudflared 2>/dev/null || true
docker compose --env-file .env.docker rm -f cloudflared 2>/dev/null || true