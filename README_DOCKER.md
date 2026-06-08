# 🐳 FitHire Backend - Docker Deployment Guide

Hướng dẫn chạy Backend **FitHire** (Spring Boot 4.0.5 + Java 17) bằng Docker & Docker Compose.

---

## 📋 Phân tích Project

| Thông tin          | Giá trị                                                       |
| ------------------ | ------------------------------------------------------------- |
| **Framework**      | Spring Boot 4.0.5                                             |
| **Ngôn ngữ**       | Java 17                                                       |
| **Build tool**     | Maven (sử dụng `mvnw` wrapper)                                |
| **Database**       | PostgreSQL 16                                                 |
| **ORM**            | Spring Data JPA / Hibernate                                   |
| **Port mặc định**  | `8080`                                                        |
| **Entry point**    | `com.haunc0716.fithire.FitHireApplication`                    |
| **API docs**       | `/swagger-ui.html`                                            |
| **Cấu trúc**       | Layered architecture: `controller → service → repository → entity` |

### Các package chính
```
src/main/java/com/haunc0716/fithire/
├── configuration/    # Security, CORS, JWT config
├── controller/       # REST endpoints
├── dto/              # Request/Response DTOs
├── entity/           # JPA Entities
├── enums/            # Status, Role enums
├── exception/        # Custom exceptions + Global handler
├── repository/       # JPA Repositories
├── service/          # Service interfaces
│   └── impl/         # Service implementations
├── speech/           # STT/TTS logic
└── util/             # Utility classes
```

### Cách chạy (không dùng Docker)
```bash
# Yêu cầu: JDK 17, PostgreSQL đang chạy
./mvnw spring-boot:run
# hoặc
./mvnw clean package -DskipTests
java -jar target/FitHire-0.0.1-SNAPSHOT.jar
```

---

## 🚀 Chạy bằng Docker

### 1. Chuẩn bị
Đảm bảo đã cài:
- Docker Desktop / Docker Engine ≥ 20.10
- Docker Compose v2 (plugin `docker compose`)

Kiểm tra:
```bash
docker --version
docker compose version
```

### 2. Tạo file `.env`
```bash
cd FitHire-BE
cp .env.docker.example .env
# Sửa các giá trị: POSTGRES_PASSWORD, APP_AUTH_JWT_SECRET, API keys...
```

> ⚠️ **Lưu ý:** `APP_AUTH_JWT_SECRET` **phải ≥ 32 ký tự** (theo cấu hình trong code).

### 3. Build & chạy
```bash
# Build image backend
docker compose build

# Chạy nền (detached)
docker compose up -d

# Xem log
docker compose logs -f backend
docker compose logs -f postgres
```

### 4. Kiểm tra
```bash
# Trạng thái container
docker compose ps

# Healthcheck
curl http://localhost:8080/swagger-ui.html
curl http://localhost:8080/actuator/health   # nếu đã bật actuator

# Kết nối DB
docker compose exec postgres psql -U postgres -d fithire
```

### 5. Dừng / Xóa
```bash
# Dừng containers (giữ data volumes)
docker compose stop

# Dừng + xóa containers (GIỮ data volumes)
docker compose down

# Xóa CẢ data volumes ⚠️ MẤT DATA
docker compose down -v
```

---

## 🗂️ Cấu trúc Docker

```
FitHire-BE/
├── Dockerfile                # Multi-stage: Maven build → JRE runtime
├── .dockerignore             # Loại bỏ file không cần khi build
├── docker-compose.yml        # Orchestrate backend + postgres
├── .env.docker.example       # Template biến môi trường
└── ...
```

### Dockerfile (2 stages)
- **Stage 1 (`build`)**: Dùng `maven:3.9.9-eclipse-temurin-17`, build fat-jar Spring Boot.
- **Stage 2 (`runtime`)**: Dùng `eclipse-temurin:17-jre-jammy` (nhẹ), chạy non-root user, có healthcheck, JVM tối ưu cho container (`-XX:MaxRAMPercentage=75`).

### Volumes
| Volume            | Mount tới                            | Mục đích                          |
| ----------------- | ------------------------------------ | --------------------------------- |
| `fithire_pgdata`  | `/var/lib/postgresql/data`           | Lưu trữ dữ liệu PostgreSQL       |
| `fithire_uploads` | `/app/uploads`                       | Lưu file audio mock interview     |

### Networks
- `fithire-net` (bridge): cho phép `backend` gọi `postgres` qua hostname `postgres:5432`.

---

## 🐞 Các lỗi Docker thường gặp & Cách xử lý

### ❌ 1. `ERROR: failed to solve: maven:3.9.9-eclipse-temurin-17: not found`
**Nguyên nhân:** Hub registry bị chặn / mạng chậm.
**Cách xử lý:**
```bash
docker pull maven:3.9.9-eclipse-temurin-17
# Hoặc đổi base image trong Dockerfile sang:
# FROM maven:3.9-eclipse-temurin-17
```

---

### ❌ 2. `FATAL: password authentication failed for user "postgres"`
**Nguyên nhân:** `POSTGRES_PASSWORD` trong `docker-compose.yml` không khớp với `APP_DB_PASSWORD` ở service `backend`.
**Cách xử lý:**
- Đảm bảo cả 2 dùng chung biến `${POSTGRES_PASSWORD}`.
- Nếu volume Postgres hiện có đang giữ password cũ, **không cần xóa volume ngay**. Ưu tiên đồng bộ lại password thật đang dùng trong DB:
  ```bash
  cd /opt/fithire
  chmod +x deploy/fix-postgres-auth-permanent.sh
  ./deploy/fix-postgres-auth-permanent.sh
  ```
- Chỉ dùng cách xóa volume nếu chấp nhận mất dữ liệu local:
  ```bash
  docker compose down -v
  docker compose up -d
  ```

#### Khi nào nên dùng `fix-postgres-auth-permanent.sh`
- Backend báo các lỗi như:
  - `Could not open JPA EntityManager for transaction`
  - `Unable to open JDBC Connection for DDL execution`
  - `FATAL: password authentication failed for user "postgres"`
- Đã sửa `.env.docker` đúng password nhưng backend vẫn không vào được DB do Postgres volume đang giữ password cũ.

Script sẽ tự làm các bước sau:
- khôi phục `pg_hba.conf` về rule xác thực password chuẩn,
- reset lại password user `postgres` theo giá trị đang cấu hình,
- verify TCP login từ Docker network,
- restart backend và in log kiểm tra nhanh.

---

### ❌ 3. `FATAL: database "fithire" does not exist`
**Nguyên nhân:** Lần đầu chưa init, hoặc đã mount volume rỗng.
**Cách xử lý:** Container postgres tự tạo DB nếu `POSTGRES_DB` được set. Kiểm tra log:
```bash
docker compose logs postgres | head -50
```

---

### ❌ 4. Backend không connect được DB: `Connection refused: postgres:5432`
**Nguyên nhân:** Backend khởi động trước khi postgres sẵn sàng, hoặc sai hostname.
**Cách xử lý:**
- Đã có `depends_on: postgres: { condition: service_healthy }` → đợi healthcheck pass.
- Trong container, **hostname phải là `postgres`** (tên service), KHÔNG phải `localhost`.

---

### ❌ 5. `Unsupported class file major version 65` / `class file version 67`
**Nguyên nhân:** Maven build bằng JDK khác 17, hoặc runtime JRE không phải 17.
**Cách xử lý:**
- File `pom.xml` yêu cầu `java.version=17` → giữ nguyên base image là Java 17.
- Cài local JDK 17 để Maven build đúng.

---

### ❌ 6. `Port 8080 is already in use`
**Cách xử lý:**
```bash
# Tìm tiến trình chiếm port
netstat -ano | findstr :8080         # Windows
lsof -i :8080                        # macOS/Linux

# Hoặc đổi port host trong .env
APP_SERVER_PORT=8081
```

---

### ❌ 7. Build quá lâu / timeout
**Cách xử lý:**
```bash
# Tăng memory cho Docker Desktop (Settings > Resources)
# Hoặc thêm .dockerignore để giảm build context
# Cache Maven dependency: giữ nguyên stage `go-offline` trong Dockerfile
```

---

### ❌ 8. Container restart liên tục
**Cách xử lý:**
```bash
docker compose logs backend --tail=200
```
Thường do:
- `.env` thiếu biến bắt buộc (e.g. `APP_AUTH_JWT_SECRET`).
- DB chưa sẵn sàng (đợi thêm `start_period`).
- Migration SQL bị lỗi cú pháp (xem log `spring.sql.init`).

---

### ❌ 9. File upload (audio) bị mất sau khi restart
**Nguyên nhân:** Không mount volume.
**Cách xử lý:** Volume `fithire_uploads` đã được khai báo trong `docker-compose.yml`. **KHÔNG** dùng `docker compose down -v` nếu muốn giữ uploads.

---

### ❌ 10. `The bean ... could not be found` / Hibernate không tạo bảng
**Cách xử lý:**
- Đảm bảo `SPRING_JPA_DDL_AUTO=update` (đã set trong compose).
- Kiểm tra entity có annotation `@Entity` đầy đủ.
- Xem log Hibernate ở mức DEBUG: set `APP_JPA_SHOW_SQL=true` tạm thời.

---

## 🔐 Bảo mật (Production checklist)

- [ ] Đổi tất cả default passwords (`POSTGRES_PASSWORD`, `APP_AUTH_JWT_SECRET`).
- [ ] Không commit file `.env` lên Git (đã có trong `.gitignore`).
- [ ] Đặt `APP_AUTH_REFRESH_COOKIE_SECURE=true` nếu chạy HTTPS.
- [ ] Cập nhật `APP_CORS_ALLOWED_ORIGINS` đúng domain thật.
- [ ] Đặt `JAVA_OPTS` hợp lý theo RAM server (e.g. `-Xms512m -Xmx1024m`).
- [ ] Cân nhắc dùng reverse proxy (Nginx/Caddy) phía trước backend.
- [ ] Bật backup định kỳ cho volume `fithire_pgdata`.

---

## 🛠️ Lệnh hữu ích

```bash
# Build lại không dùng cache
docker compose build --no-cache

# Vào trong container backend
docker compose exec backend sh

# Xem log realtime
docker compose logs -f --tail=100

# Restart 1 service
docker compose restart backend

# Fix nhanh lỗi backend không auth được vào Postgres
chmod +x deploy/fix-postgres-auth-permanent.sh
./deploy/fix-postgres-auth-permanent.sh

# Xem dung lượng volume
docker volume ls
docker system df -v

# Xóa image cũ
docker image prune -a
```

---

## 📞 Liên hệ
- **Owner BE:** haunc0716
- **Project:** FitHire

Nếu gặp lỗi không có trong danh sách trên, hãy chạy:
```bash
docker compose logs backend > backend.log
docker compose logs postgres > postgres.log
```
Rồi gửi 2 file log này cho team để debug.
