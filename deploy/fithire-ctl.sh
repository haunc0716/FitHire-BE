#!/bin/bash
# =========================================================
# FitHire Backend - VPS Management Script
# Usage: bash fithire-ctl.sh {start|stop|restart|logs|status|backup|update}
# =========================================================
set -e

PROJECT_DIR="/opt/fithire"
ENV_FILE=".env.docker"

cd $PROJECT_DIR

GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

log()   { echo -e "${GREEN}[$(date +'%H:%M:%S')]${NC} $1"; }
warn()  { echo -e "${YELLOW}[WARN]${NC} $1"; }

case "$1" in
  start)
    log "Khởi động services..."
    docker compose --env-file $ENV_FILE up -d
    log "✅ Đã start."
    ;;
  stop)
    log "Dừng services..."
    docker compose --env-file $ENV_FILE stop
    log "✅ Đã stop."
    ;;
  restart)
    log "Restart services..."
    docker compose --env-file $ENV_FILE restart
    log "✅ Đã restart."
    ;;
  logs)
    SERVICE="${2:-}"
    if [ -z "$SERVICE" ]; then
      docker compose --env-file $ENV_FILE logs -f --tail=100
    else
      docker compose --env-file $ENV_FILE logs -f --tail=100 $SERVICE
    fi
    ;;
  status)
    log "Trạng thái services:"
    docker compose --env-file $ENV_FILE ps
    echo ""
    log "Disk usage:"
    docker system df
    echo ""
    log "Volume info:"
    docker volume ls | grep fithire
    ;;
  backup)
    log "Backup database..."
    BACKUP_DIR="/opt/fithire/backups"
    mkdir -p $BACKUP_DIR
    TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
    BACKUP_FILE="$BACKUP_DIR/fithire_db_$TIMESTAMP.sql.gz"
    
    docker compose --env-file $ENV_FILE exec -T postgres pg_dump -U postgres fithire | gzip > $BACKUP_FILE
    log "✅ Backup thành công: $BACKUP_FILE"
    
    # Giữ lại 7 backup gần nhất
    ls -t $BACKUP_DIR/fithire_db_*.sql.gz | tail -n +8 | xargs -r rm
    log "Đã xóa các backup cũ (giữ 7 bản gần nhất)."
    ;;
  update)
    log "Update code & restart..."
    git pull 2>/dev/null || warn "Không tìm thấy git repo, bỏ qua git pull"
    docker compose --env-file $ENV_FILE build --no-cache
    docker compose --env-file $ENV_FILE up -d
    log "✅ Update xong."
    ;;
  shell-backend)
    docker compose --env-file $ENV_FILE exec backend sh
    ;;
  shell-db)
    docker compose --env-file $ENV_FILE exec postgres psql -U postgres -d fithire
    ;;
  *)
    echo "Usage: $0 {start|stop|restart|logs [service]|status|backup|update|shell-backend|shell-db}"
    exit 1
    ;;
esac
