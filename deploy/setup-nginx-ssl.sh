#!/bin/bash
# =========================================================
# Nginx + Let's Encrypt Setup for fithire.io.vn
# Chay tren VPS ubuntu
# =========================================================
set -e

GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

log() { echo -e "${GREEN}[$(date +'%H:%M:%S')]${NC} $1"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $1"; }

DOMAIN="api.fithire.io.vn"
EMAIL="admin@fithire.io.vn"

log "=== BƯỚC 1: CAI NGINX VA Certbot ==="
apt-get update -qq
apt-get install -y nginx certbot python3-certbot-nginx -qq

log "=== BƯỚC 2: TAO CONFIG NGINX ==="
cat > /etc/nginx/sites-available/fithire-api << 'EOF'
server {
    listen 80;
    server_name api.fithire.io.vn;

    client_max_body_size 30M;

    location / {
        proxy_pass http://localhost:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
    }
}
EOF

ln -sf /etc/nginx/sites-available/fithire-api /etc/nginx/sites-enabled/fithire-api
rm -f /etc/nginx/sites-enabled/default 2>/dev/null || true

nginx -t && systemctl reload nginx
log "Nginx config OK"

log "=== BƯỚC 3: MO FIREWALL PORT 80, 443 ==="
ufw allow 80/tcp || true
ufw allow 443/tcp || true
ufw allow 8080/tcp || true

log "=== BƯỚC 4: CHAY LET'S ENCRYPT ==="
log "Chu y: Ban phai co DNS record A tro ve IP $DOMAIN -> $(hostname -I | awk '{print $1}')"

read -p "Nhan Enter de tiep tuc, hoac Ctrl+C de huy..." </dev/tty

certbot --nginx -d $DOMAIN --non-interactive --agree-tos -m $EMAIL || {
    warn "Certbot that bai. Kiem tra DNS record va thu lai sau."
}

log "=== HOAN THANH ==="
log "Backend co the truy cap qua: https://$DOMAIN"
log "Webhook URL: https://$DOMAIN/api/payments/payos/webhook"