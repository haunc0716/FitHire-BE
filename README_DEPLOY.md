# 🚀 Hướng dẫn Deploy FitHire Backend lên VPS

**VPS:** `103.161.171.36` (Ubuntu/Debian) | **User:** `root` | **Pass:** `kgCTYTYixfP9H9NT`

---

## � Snapshot hệ thống hiện tại để không mất ngữ cảnh

Mục này ghi lại **trạng thái deploy và luồng PayOS hiện tại** của project FitHire, để lần sau mở lại là biết ngay FE/BE đang chạy ra sao.

### Domain / môi trường đang dùng
- **Backend public domain:** `https://api.fithire.io.vn`
- **Webhook PayOS đang khai báo:** `https://api.fithire.io.vn/api/payments/payos/webhook`
- **Backend chạy nội bộ:** Spring Boot trên port `8080`
- **Reverse proxy:** Nginx
- **SSL:** Let's Encrypt
- **DB:** PostgreSQL qua Docker Compose

### Kiến trúc payment hiện tại
- FE gọi API checkout ở backend.
- Backend tạo payment nội bộ + tạo payment link PayOS.
- Backend trả về `checkoutUrl` cho FE.
- FE **redirect thẳng trình duyệt** sang trang thanh toán của PayOS.
- Sau khi user thanh toán/hủy:
  - trình duyệt user bị redirect về `APP_PAYOS_RETURN_URL` hoặc `APP_PAYOS_CANCEL_URL`
  - đồng thời **PayOS server** sẽ gọi webhook về backend tại `/api/payments/payos/webhook`
- Backend nhận webhook, verify chữ ký, rồi cập nhật `payments` + `user_subscriptions`.

### Tình trạng code PayOS hiện tại ở backend

#### 1. Webhook endpoint
File: `src/main/java/com/haunc0716/fithire/controller/PayOSController.java`

- Public path: `/api/payments/payos/webhook`
- Có `GET /webhook` để merchant dashboard kiểm tra reachability
- Có `POST/PUT/PATCH/OPTIONS /webhook` để tránh lỗi verify từ phía dashboard/provider
- Logic hiện tại:
  - nếu không phải `POST` → trả `200 OK`
  - nếu body rỗng / thiếu `data` / thiếu `signature` → trả `200 OK`
  - nếu đủ dữ liệu → verify bằng PayOS SDK rồi gọi `paymentService.handlePayosWebhook(data)`
  - nếu exception → vẫn trả `200 OK` để không fail cứng lúc PayOS test webhook

#### 2. Security đã mở webhook
Files:
- `src/main/java/com/haunc0716/fithire/configuration/SecurityConfig.java`
- `src/main/java/com/haunc0716/fithire/configuration/JwtAuthenticationFilter.java`

Hiện code đã có các điểm quan trọng:
- `POST /api/payments/payos/webhook` → `permitAll()`
- `GET /api/payments/payos/webhook` → `permitAll()`
- JWT filter cũng `shouldNotFilter()` cho path `/api/payments/payos/webhook`

=> Nếu PayOS dashboard còn báo `401`, khả năng cao là:
- server đang chạy **jar/container cũ chưa update code mới**
- Nginx đang trỏ sai upstream / sai host khác
- request từ PayOS đang đi vào route khác với path mong muốn
- hoặc còn lớp auth khác ở ngoài app (proxy/WAF/basic auth/custom rule)

#### 3. Tạo payment link PayOS
File: `src/main/java/com/haunc0716/fithire/service/SubscriptionService.java`

Khi checkout:
- tạo bản ghi `Payment` với trạng thái `PENDING`
- sinh `orderCode`
- gọi PayOS `paymentRequests().create(...)`
- set các field:
  - `checkoutUrl`
  - `paymentLinkId`
  - `qrCode`
  - `accountNumber`
  - `accountName`
  - `transferContent`

Request gửi lên PayOS đang dùng:
- `returnUrl = app.payos.return-url`
- `cancelUrl = app.payos.cancel-url`
- `webhookUrl = app.payos.webhook-url` nếu SDK hỗ trợ field này

> Lưu ý: code có dùng reflection để set `webhookUrl`. Nếu SDK hiện tại không hỗ trợ field này, PayOS sẽ dùng **webhook URL cấu hình trong dashboard merchant**.

#### 4. Xử lý webhook khi PayOS bắn về
File: `src/main/java/com/haunc0716/fithire/service/PaymentService.java`

Method chính: `handlePayosWebhook(WebhookData data)`

Luồng xử lý:
- tìm `Payment` theo `orderCode`
- nếu payment không còn `PENDING` thì bỏ qua
- nếu `data.code == "00"` → đánh dấu `SUCCESS`, active subscription, lưu `providerTransactionId`
- ngược lại → đánh dấu `FAILED`

#### 5. Đồng bộ fallback nếu webhook miss
Backend còn có cơ chế fallback:
- khi user xem chi tiết payment hoặc admin xem payment, backend có thể gọi lại PayOS để sync trạng thái
- scheduled job cũng sync / expire pending payments

=> Nghĩa là **không chỉ dựa hoàn toàn vào webhook**, nhưng webhook vẫn là luồng chuẩn và nhanh nhất.

### Tình trạng FE hiện tại liên quan PayOS

#### File service FE
File: `FitHire-FE/src/features/pricing/services/subscriptionApi.js`

Các API FE đang dùng:
- `POST /api/subscriptions/checkout` → `checkoutSubscription(subscriptionCode, autoRenew)`
- `GET /api/subscriptions/me`
- `GET /api/payments/me`
- `GET /api/payments/{paymentId}`
- `POST /api/payments/{paymentId}/report`
- `POST /api/payments/{paymentId}/cancel`

FE lấy base URL từ:
- `VITE_API_BASE_URL`

#### Pricing page redirect sang PayOS
File: `FitHire-FE/src/features/pricing/components/PricingCards.jsx`

Luồng hiện tại:
- user bấm mua gói
- FE gọi `checkoutSubscription(...)`
- nếu response có `checkout.checkoutUrl`
  - FE chạy: `window.location.href = checkout.checkoutUrl`

=> FE **không tự xử lý cổng thanh toán**, chỉ redirect sang URL PayOS do backend trả về.

#### Payment history page
File: `FitHire-FE/src/features/payments/pages/PaymentHistoryPage.jsx`

Hiện FE có thêm các thao tác:
- resume payment bằng `payment.checkoutUrl`
- cancel payment qua API backend
- report payment để admin kiểm tra thủ công

### Biến môi trường PayOS cần nhớ
Tham chiếu thêm từ `.env.docker.example`:

- `APP_PAYOS_CLIENT_ID`
- `APP_PAYOS_API_KEY`
- `APP_PAYOS_CHECKSUM_KEY`
- `APP_PAYOS_RETURN_URL`
- `APP_PAYOS_CANCEL_URL`
- `APP_PAYOS_WEBHOOK_URL`

Ý nghĩa:
- `RETURN_URL`: PayOS redirect trình duyệt user về FE sau khi thanh toán xong
- `CANCEL_URL`: PayOS redirect trình duyệt user về FE khi user hủy thanh toán
- `WEBHOOK_URL`: PayOS server gọi backend để chốt trạng thái giao dịch

### Các URL PayOS cần đúng trong môi trường production

#### Backend
- Webhook phải là URL public thật:
  - `https://api.fithire.io.vn/api/payments/payos/webhook`

#### Frontend
- `APP_PAYOS_RETURN_URL` phải là trang FE thật, ví dụ:
  - `https://fithire.io.vn/payments/success`
  - hoặc URL FE production tương ứng
- `APP_PAYOS_CANCEL_URL` tương tự:
  - `https://fithire.io.vn/payments/cancel`

> Không để `localhost` trong các URL này khi đang chạy production.

### Lưu ý cực quan trọng về lỗi PayOS webhook 401

Nếu trên merchant.payos.vn hiện popup kiểu:
- `Webhook url của bạn hiện đang không hoạt động. mã lỗi: Request failed with status code 401`

thì **đừng vội kết luận do SSL/Nginx/domain**. Vì với code hiện tại, path webhook đã được mở public. Những khả năng thực tế cần check theo thứ tự:

1. **Container backend chưa rebuild/restart sau khi sửa security**
   - source đã đúng nhưng server vẫn đang chạy image cũ

2. **Nginx chưa reload config đúng host `api.fithire.io.vn`**
   - request vào domain nhưng không tới app Spring Boot đúng instance

3. **Path dashboard PayOS nhập khác path code**
   - đúng phải là:
     - `/api/payments/payos/webhook`

4. **Có middleware/proxy ngoài Spring chặn request**
   - basic auth
   - Cloudflare rule
   - security layer ở panel/VPS

5. **Dashboard PayOS đang test bằng method khác hoặc không có body**
   - code hiện tại đã chấp nhận `GET/POST/PUT/PATCH/OPTIONS`
   - nên nếu vẫn 401 thì gần như không còn do controller hiện tại

### Checklist debug nhanh khi PayOS báo webhook lỗi

Chạy trực tiếp trên VPS:

```bash
# 1) Test endpoint từ trong VPS
curl -i https://api.fithire.io.vn/api/payments/payos/webhook

# 2) Test POST rỗng
curl -i -X POST https://api.fithire.io.vn/api/payments/payos/webhook

# 3) Xem backend logs realtime
cd /opt/fithire
docker compose --env-file .env.docker logs -f backend

# 4) Kiểm tra container đang chạy image mới chưa
docker compose --env-file .env.docker ps
```

Kỳ vọng đúng:
- `GET /api/payments/payos/webhook` trả `200`
- `POST` rỗng cũng trả `200`
- không có response `401 Unauthorized`

Nếu `curl` từ ngoài vẫn ra `401` thì lỗi nằm ở:
- app đang chạy bản cũ
- hoặc proxy/auth bên ngoài app

### Ghi nhớ deploy sau mỗi lần sửa PayOS/security

Sau khi đổi code liên quan webhook/security, luôn chạy lại:

```bash
cd /opt/fithire
docker compose --env-file .env.docker build backend
docker compose --env-file .env.docker up -d backend
docker compose --env-file .env.docker logs -f backend
```

### Tóm tắt cực ngắn để lần sau mở file là nhớ ngay

- FE redirect sang PayOS bằng `checkoutUrl` từ backend.
- BE tạo link thanh toán trong `SubscriptionService`.
- BE nhận webhook ở `PayOSController` path `/api/payments/payos/webhook`.
- Security + JWT đã mở riêng path webhook để tránh 401.
- Nếu PayOS dashboard vẫn báo `401`, ưu tiên nghi vấn **deploy chưa ăn / proxy chặn / domain đang trỏ sai app**, không phải do code business checkout.

---

## �📦 Bước 0: Upload code lên VPS (chạy trên máy local PowerShell)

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
