#!/bin/bash
# =========================================================
# FitHire Backend - VPS Auto Deploy Script
# VPS: 103.161.171.36 (Ubuntu/Debian)
# Usage: bash deploy-vps.sh
# =========================================================
set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

log()   { echo -e "${GREEN}[$(date +'%H:%M:%S')]${NC} $1"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $1"; }
err()   { echo -e "${RED}[ERROR]${NC} $1"; }
info()  { echo -e "${BLUE}[INFO]${NC} $1"; }

sync_runtime_env() {
    if [ ! -f ".env.docker" ]; then
        err "Không tìm thấy .env.docker"
        exit 1
    fi

    DB_PASS="$(awk -F= '$1=="APP_DB_PASSWORD"{print substr($0,index($0,"=")+1)}' .env.docker | tail -n1)"
    if [ -z "$DB_PASS" ]; then
        DB_PASS="$(awk -F= '$1=="POSTGRES_PASSWORD"{print substr($0,index($0,"=")+1)}' .env.docker | tail -n1)"
    fi
    if [ -z "$DB_PASS" ] && docker ps -a --format '{{.Names}}' | grep -qx fithire-postgres; then
        DB_PASS="$(docker inspect fithire-postgres --format '{{range .Config.Env}}{{println .}}{{end}}' | sed -n 's/^POSTGRES_PASSWORD=//p' | head -n1)"
    fi
    if [ -z "$DB_PASS" ]; then
        err "Thiếu mật khẩu DB. Hãy set APP_DB_PASSWORD trong .env.docker"
        exit 1
    fi

    TMP_ENV="$(mktemp)"
    awk -F= '$1!="APP_DB_PASSWORD" && $1!="APP_AUTH_ACCESS_TOKEN_EXPIRATION_MINUTES"{print}' .env.docker > "$TMP_ENV"
    printf 'APP_DB_PASSWORD=%s\n' "$DB_PASS" >> "$TMP_ENV"
    printf 'APP_AUTH_ACCESS_TOKEN_EXPIRATION_MINUTES=120\n' >> "$TMP_ENV"
    mv "$TMP_ENV" .env.docker
    log "✅ Đã đồng bộ APP_DB_PASSWORD và token timeout 120 phút."
}

# ----------- STEP 1: Check & install Docker -----------
log "STEP 1: Kiểm tra Docker..."

if ! command -v docker &> /dev/null; then
    warn "Docker chưa được cài đặt. Bắt đầu cài đặt..."
    
    # Update apt
    apt-get update -y
    apt-get install -y ca-certificates curl gnupg lsb-release
    
    # Add Docker GPG key
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
    chmod a+r /etc/apt/keyrings/docker.asc
    
    # Add Docker repo
    echo \
      "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu \
      $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | \
      tee /etc/apt/sources.list.d/docker.list > /dev/null
    
    # Install Docker
    apt-get update -y
    apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
    
    log "✅ Docker đã được cài đặt."
else
    log "✅ Docker đã có sẵn: $(docker --version)"
fi

# ----------- STEP 2: Check Docker Compose -----------
log "STEP 2: Kiểm tra Docker Compose..."

if ! docker compose version &> /dev/null; then
    err "Docker Compose plugin không tìm thấy. Vui lòng cài thủ công."
    exit 1
fi
log "✅ Docker Compose: $(docker compose version)"

# ----------- STEP 3: Enable & start Docker -----------
log "STEP 3: Khởi động Docker service..."
systemctl enable docker
systemctl start docker
log "✅ Docker service đang chạy."

# ----------- STEP 4: Create project directory -----------
PROJECT_DIR="/opt/fithire"
log "STEP 4: Tạo thư mục project tại $PROJECT_DIR..."
mkdir -p $PROJECT_DIR
mkdir -p $PROJECT_DIR/deploy/postgres/init
cd $PROJECT_DIR

# ----------- STEP 5: Check .env.docker -----------
if [ ! -f ".env.docker" ]; then
    if [ -f ".env.docker.example" ]; then
        cp .env.docker.example .env.docker
        warn "Đã copy .env.docker.example -> .env.docker"
        warn "⚠️  BẠN CẦN CHỈNH SỬA .env.docker VỚI CÁC GIÁ TRỊ THỰC TRƯỚC KHI TIẾP TỤC!"
        echo ""
        read -p "Nhấn Enter sau khi đã chỉnh sửa xong, hoặc Ctrl+C để hủy..."
    else
        err "Không tìm thấy .env.docker hoặc .env.docker.example"
        exit 1
    fi
fi

# ----------- STEP 6: Build & start containers -----------
log "STEP 6: Build & khởi động containers..."
sync_runtime_env
docker compose --env-file .env.docker build --no-cache
docker compose --env-file .env.docker up -d

log "⏳ Chờ 30s cho services khởi động..."
sleep 30

# ----------- STEP 7: Health check -----------
log "STEP 7: Kiểm tra trạng thái services..."
docker compose --env-file .env.docker ps

# Test backend
echo ""
info "Test kết nối Backend:"
if curl -fsS -o /dev/null -w "HTTP Status: %{http_code}\n" http://localhost:8080/swagger-ui.html; then
    log "✅ Backend đang chạy tại http://103.161.171.36:8080"
    log "✅ Swagger UI: http://103.161.171.36:8080/swagger-ui.html"
else
    warn "⚠️ Backend chưa sẵn sàng. Xem log: docker compose --env-file .env.docker logs backend"
fi

echo ""
echo "=========================================="
log "🎉 DEPLOY HOÀN TẤT!"
echo "=========================================="
echo ""
echo "Các lệnh quản lý:"
echo "  - Xem logs:        cd $PROJECT_DIR && docker compose --env-file .env.docker logs -f"
echo "  - Restart:         cd $PROJECT_DIR && docker compose --env-file .env.docker restart"
echo "  - Stop:            cd $PROJECT_DIR && docker compose --env-file .env.docker stop"
echo "  - Update code:     cd $PROJECT_DIR && bash deploy-vps.sh"
echo ""
