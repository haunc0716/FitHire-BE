# 🚀 Hướng dẫn Deploy FitHire Backend lên VPS

**VPS:** `103.161.171.36` (Ubuntu/Debian) | **User:** `root` | **Pass:** `kgCTYTYixfP9H9NT`

---

## 📦 Bước 0: Upload code lên VPS (chạy trên máy local PowerShell)

```powershell
cd d:\Mon_hoc\Ky_8\EXE\FitHire-BE

# Upload toàn bộ code (trừ target/, .git/, .env, .env.docker)
scp -r -P 22 `
  Dockerfile docker-compose.yml .env.docker.example .dockerignore `
  pom.xml mvnw mvnw.cmd .mvn `
  src deploy `
  root@103.161.171.36:/opt/fithire/

# Upload file .env.docker (chứa secrets)
scp -P 22 .env.docker root@103.161.171.36:/opt/fithire/.env.docker
```

> 💡 Nếu SCP không có sẵn, dùng [WinSCP](https://winscp.net/) để kéo thả file.

---

## 🐳 Bước 1: SSH vào VPS

```bash
ssh root@103.161.171.36
# Nhập password: kgCTYTYixfP9H9NT
```

---

## ⚙️ Bước 2: Cài Docker + Docker Compose (nếu chưa có)

### Cách 1: Script auto của dự án (khuyến nghị)
```bash
cd /opt/fithire
chmod +x deploy/deploy-vps.sh
bash deploy/deploy-vps.sh
```
Script tự động: cài Docker → tạo thư mục → build image → start containers → health check.

### Cách 2: Cài thủ công
```bash
curl -fsSL https://get.docker.com -o get-docker.sh
sh get-docker.sh

# Verify
docker --version
docker compose version
```

---

## 🔧 Bước 3: Sửa `.env.docker` (nếu cần)

```bash
nano /opt/fithire/.env.docker
```

**Các giá trị CẦN kiểm tra/thay đổi:**
- `POSTGRES_PASSWORD` — mật khẩu mạnh
- `APP_AUTH_JWT_SECRET` — secret ≥ 32 ký tự (khuyến nghị 64+)
- `APP_GEMINI_API_KEY` — lấy từ https://aistudio.google.com/app/apikey
- `APP_OPENAI_API_KEY` — lấy từ https://platform.openai.com/api-keys
- `APP_PAYOS_CLIENT_ID`, `APP_PAYOS_API_KEY`, `APP_PAYOS_CHECKSUM_KEY`
- `APP_CORS_ALLOWED_ORIGINS` — domain frontend thật (vd: `https://fithire.vn`)

Lưu: `Ctrl+O` → `Enter` → `Ctrl+X`

---

## 🚀 Bước 4: Build & chạy

```bash
cd /opt/fithire
docker compose --env-file .env.docker build
docker compose --env-file .env.docker up -d
```

---

## 🔥 Bước 5: Mở Firewall

```bash
# Mở port 8080 (backend) và 5432 (PostgreSQL)
ufw allow 8080/tcp
ufw allow 5432/tcp
ufw reload
ufw status
```

> Nếu dùng Cloud Panel (CloudPanel, CyberPanel, etc.), mở port trong Dashboard.

---

## 🌍 Bước 6: Kiểm tra

```bash
# Trạng thái
docker compose --env-file .env.docker ps

# Xem log
docker compose --env-file .env.docker logs -f backend

# Test từ trong VPS
curl -I http://localhost:8080/swagger-ui.html
```

**Truy cập:**
- Backend: `http://103.161.171.36:8080`
- Swagger UI: `http://103.161.171.36:8080/swagger-ui.html`

---

## 🛠️ Quản lý hàng ngày (script `fithire-ctl`)

```bash
# Cài shortcut toàn cục
cp /opt/fithire/deploy/fithire-ctl.sh /usr/local/bin/fithire-ctl
chmod +x /usr/local/bin/fithire-ctl
```

| Lệnh | Công dụng |
|------|-----------|
| `fithire-ctl start` | Khởi động services |
| `fithire-ctl stop` | Dừng services |
| `fithire-ctl restart` | Restart services |
| `fithire-ctl logs backend` | Xem log backend |
| `fithire-ctl logs postgres` | Xem log database |
| `fithire-ctl status` | Trạng thái + disk |
| `fithire-ctl backup` | Backup database → `/opt/fithire/backups/` |
| `fithire-ctl update` | Git pull + rebuild + restart |
| `fithire-ctl shell-backend` | SSH vào container backend |
| `fithire-ctl shell-db` | Mở psql trong container postgres |

---

## 🔐 Bảo mật Production (CẦN LÀM)

### 1. Đổi password root + tạo user riêng
```bash
passwd                                          # đổi pass root
adduser deploy                                  # tạo user
usermod -aG sudo,docker deploy                 # cho quyền sudo + docker
sed -i 's/^PermitRootLogin yes/PermitRootLogin no/' /etc/ssh/sshd_config
systemctl restart sshd
```

### 2. Cài Fail2ban
```bash
apt-get install -y fail2ban
systemctl enable fail2ban
systemctl start fail2ban
```

### 3. Cài SSL với Let's Encrypt (nếu có domain)
```bash
apt-get install -y certbot python3-certbot-nginx
certbot --nginx -d api.fithire.vn
```

### 4. Cài Nginx reverse proxy (khuyến nghị)
```bash
apt-get install -y nginx
```
Tạo file `/etc/nginx/sites-available/fithire`:
```nginx
server {
    listen 80;
    server_name api.fithire.vn;

    client_max_body_size 30M;

    location / {
        proxy_pass http://localhost:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```
```bash
ln -s /etc/nginx/sites-available/fithire /etc/nginx/sites-enabled/
nginx -t && systemctl reload nginx
```

### 5. Auto-restart khi reboot VPS
Docker đã được enable sẵn bởi script `deploy-vps.sh`. Containers có `restart: unless-stopped` nên tự khởi động lại.

---

## 🐞 Troubleshooting

| Lỗi | Cách xử lý |
|------|------------|
| Không SSH được | Kiểm tra IP, port 22, password. Ping trước: `ping 103.161.171.36` |
| `permission denied` trên docker | `usermod -aG docker $USER` rồi logout/login |
| Backend không connect được DB | `fithire-ctl logs postgres` xem DB đã sẵn sàng chưa. Đợi 30-60s. |
| Port 8080 không truy cập được từ ngoài | Mở firewall: `ufw allow 8080/tcp` hoặc vào Dashboard VPS |
| Hết dung lượng | `docker system prune -a` (xóa image cũ), `fithire-ctl backup` rồi xóa backup cũ |
| Quên password root | Vào Dashboard VPS chọn "Reset password" hoặc dùng VNC console |

---

## 📊 Cấu trúc thư mục trên VPS

```
/opt/fithire/
├── .env.docker              # File biến môi trường thực (KHÔNG commit)
├── docker-compose.yml       # Orchestration
├── Dockerfile               # Image build
├── pom.xml, mvnw, .mvn/     # Maven build files
├── src/                     # Source code Java
├── deploy/                  # Scripts
│   ├── deploy-vps.sh        # Auto install + deploy
│   ├── fithire-ctl.sh       # Quản lý hàng ngày
│   └── postgres/init/       # SQL init scripts (nếu có)
└── backups/                 # Auto-generated khi chạy `fithire-ctl backup`
    ├── fithire_db_20260101_020000.sql.gz
    ├── fithire_db_20260102_020000.sql.gz
    └── ...
```

---

## 🔄 Update code mới

```bash
# Từ máy local
cd d:\Mon_hoc\Ky_8\EXE\FitHire-BE
scp -r -P 22 src docker-compose.yml Dockerfile pom.xml root@103.161.171.36:/opt/fithire/

# Trên VPS
cd /opt/fithire
fithire-ctl update
```

---

## 📞 Lệnh khẩn cấp

```bash
# Khôi phục từ backup
gunzip -c /opt/fithire/backups/fithire_db_20260101_020000.sql.gz | \
  docker compose --env-file .env.docker exec -T postgres psql -U postgres -d fithire

# Xem toàn bộ log
fithire-ctl logs

# Hard reset (XÓA HẾT DATA)
fithire-ctl stop
docker compose --env-file .env.docker down -v
fithire-ctl start
```

---

**Owner BE:** haunc0716
**Project:** FitHire
