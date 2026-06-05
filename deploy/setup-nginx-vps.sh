#!/bin/bash
# Setup Nginx + SSL for fithire.io.vn
set -e

DOMAIN="api.fithire.io.vn"

echo "=== Installing nginx and certbot ==="
apt-get update -qq
apt-get install -y nginx certbot python3-certbot-nginx -qq

echo "=== Creating Nginx config ==="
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
rm -f /etc/nginx/sites-enabled/default
nginx -t && systemctl reload nginx

echo "=== Opening firewall ==="
ufw allow 80/tcp || true
ufw allow 443/tcp || true
ufw allow 8080/tcp || true

echo "=== Testing backend ==="
curl -fsS http://localhost:8080/swagger-ui.html >/dev/null && echo "Backend OK on :8080" || echo "Backend not ready"