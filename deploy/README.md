# FitHire Backend - Deploy & Operations

Thư mục này chứa các script dùng để deploy và vận hành Backend FitHire trên VPS.

---

## 📂 Danh sách scripts

| File | Mục đích | Khi nào dùng |
|---|---|---|
| **`deploy-vps.sh`** | Cài Docker + Docker Compose + clone code + build + start tất cả containers (postgres, backend, cloudflared) | Lần đầu setup VPS mới, hoặc muốn deploy lại từ đầu |
| **`fithire-ctl.sh`** | Quản lý containers: start, stop, restart, logs, backup, status | Dùng hàng ngày để quản lý containers |
| **`start-tunnel.ps1`** | Upload code mới + restart container từ Windows | Khi cập nhật code FE/BE từ máy local |
| **`reset_pg.sql`** | Reset password user `postgres` trong container Postgres | Khi BE lỗi `password authentication failed` |

---

## 🚀 Quick start (lần đầu setup VPS)

### Trên máy local (Windows PowerShell):
```powershell
# 1. Upload code lên VPS
cd D:\Mon_hoc\Ky_8\EXE\FitHire-BE
scp -r -P 22 Dockerfile docker-compose.yml .env.docker.example .dockerignore `
       pom.xml mvnw mvnw.cmd .mvn src deploy `
       root@103.161.171.36:/opt/fithire/

# 2. Chạy script tự động cài đặt
ssh root@103.161.171.36
cd /opt/fithire
chmod +x deploy/deploy-vps.sh
bash deploy/deploy-vps.sh
```

### Trên VPS, sau khi script chạy xong:
```bash
# Sửa .env.docker cho đúng (nếu cần)
nano /opt/fithire/.env.docker

# Restart containers
cd /opt/fithire
docker compose --env-file .env.docker restart
```

---

## 🛠️ Lệnh quản lý hàng ngày

Sau khi copy `fithire-ctl.sh` vào PATH:
```bash
# Cách 1: Dùng lệnh global
fithire-ctl start
fithire-ctl stop
fithire-ctl restart
fithire-ctl logs backend
fithire-ctl logs postgres
fithire-ctl status
fithire-ctl backup
fithire-ctl update
fithire-ctl shell-backend
fithire-ctl shell-db

# Cách 2: Chạy trực tiếp
bash /opt/fithire/deploy/fithire-ctl.sh start
```

---

## 🔄 Update code mới (Windows → VPS)

```powershell
# Trên Windows, sau khi sửa code
cd D:\Mon_hoc\Ky_8\EXE\FitHire-BE
powershell -ExecutionPolicy Bypass -File deploy\start-tunnel.ps1
```

Script sẽ tự động:
- Upload code mới
- Rebuild image
- Restart containers
- Lấy tunnel URL mới

---

## 🆘 Troubleshooting

### 1. BE lỗi `password authentication failed for user "postgres"`

**Nguyên nhân:** Container Postgres volume giữ password cũ, không khớp với `POSTGRES_PASSWORD` trong `.env.docker`.

**Cách fix:**
```bash
# Trên VPS
docker exec -i fithire-postgres psql -U postgres -d fithire < /opt/fithire/deploy/reset_pg.sql
cd /opt/fithire
docker compose --env-file .env.docker restart backend
```

**Fix triệt để:** Xóa volume cũ và tạo lại (sẽ mất data):
```bash
cd /opt/fithire
docker compose --env-file .env.docker down -v   # Xóa cả volume
docker compose --env-file .env.docker up -d    # Tạo lại từ đầu
```

### 2. Tunnel URL bị đổi sau khi restart

Cloudflare Quick Tunnel mặc định tạo URL ngẫu nhiên mỗi lần start. Khi restart container `fithire-cloudflared`, URL sẽ thay đổi.

**Để có URL cố định:** Cần đăng ký Cloudflare account và tạo named tunnel. Xem: https://developers.cloudflare.com/cloudflare-one/connections/connect-apps

### 3. Hết dung lượng disk
```bash
# Trên VPS
docker system df            # Xem dung lượng
docker system prune -a      # Xóa images/containers không dùng
fithire-ctl backup          # Backup DB trước khi xóa
```

### 4. Container BE restart liên tục (CrashLoopBackOff)
```bash
fithire-ctl logs backend
# Xem lỗi, thường do:
# - DB password mismatch (xem mục 1)
# - Port 8080 đã bị chiếm: lsof -i :8080
# - env sai syntax
```

### 5. FE không gọi được BE (Mixed Content / CORS)

Đảm bảo:
- `VITE_API_BASE_URL` trên Render là **HTTPS** (vd: `https://mission-...trycloudflare.com`)
- Trong `.env.docker` có HTTPS URL trong `APP_CORS_ALLOWED_ORIGINS`
- Trong Google Cloud Console đã whitelist origin

### 6. Google Login lỗi `origin_mismatch`
- Vào https://console.cloud.google.com/apis/credentials
- Click OAuth Client ID `67626916435-do5msd4b8hkjd77rf5tdlm69n74014mb.apps.googleusercontent.com`
- Thêm vào **Authorized JavaScript origins**:
  ```
  http://localhost:5173
  http://localhost:3000
  https://fithire-fe.onrender.com
  https://mission-gratuit-frequency-subscribers.trycloudflare.com
  ```

---

## 📋 Cấu trúc sau khi deploy

```
/opt/fithire/
├── docker-compose.yml       # Orchestration
├── Dockerfile               # Backend image
├── .env.docker              # Environment (KHÔNG commit lên Git)
├── pom.xml, mvnw, .mvn/     # Maven build
├── src/                     # Source code
├── deploy/                  # Scripts
│   ├── deploy-vps.sh
│   ├── fithire-ctl.sh
│   ├── start-tunnel.ps1     # Chỉ dùng từ Windows
│   └── reset_pg.sql
└── backups/                 # Auto-generated khi `fithire-ctl backup`
```

Trên Render (FE), các biến môi trường cần có:
- `VITE_API_BASE_URL=https://<tunnel-url>.trycloudflare.com`
- `VITE_GOOGLE_CLIENT_ID=67626916435-do5msd4b8hkjd77rf5tdlm69n74014mb.apps.googleusercontent.com`
