# LOGIN GOOGLE NOTE

## Mục lục
0. Kiến trúc tổng thể
1. Mục tiêu chức năng
2. Tóm tắt nhanh
3. Token lifecycle
4. Sequence flow
5. Danh sách file đã tạo mới
6. Danh sách file đã chỉnh sửa
7. Dependency đã thêm
8. Cấu hình môi trường
9. Database / Entity thay đổi
10. API endpoints đã tạo
11. Quy tắc nghiệp vụ
12. Error handling strategy
13. Security notes
14. Naming convention
15. Cách test chức năng
16. Các lỗi thường gặp
17. Khả năng mở rộng
18. Việc chưa làm / cần làm tiếp
19. Nguyên tắc cập nhật note

---

## 0) Kiến trúc tổng thể
```text
User
→ FE (React)
→ Google OAuth
→ FE nhận id_token
→ BE (Spring Boot)
   → GoogleTokenVerifierService
   → UserService
   → JwtService
   → RefreshTokenService
   → DB
DB
→ users
→ refresh_tokens
```

## 1) Mục tiêu chức năng
Login with Google giúp người dùng vào hệ thống FitHire mà không cần username/password truyền thống.

Mục tiêu chính:
- Rút gọn nghiệp vụ auth cho MVP.
- Tăng tốc onboarding người dùng.
- Tách rõ mô hình token để dễ vận hành và debug.

## 2) Tóm tắt nhanh
- Loại đăng nhập: Google OAuth (`id_token` từ FE gửi lên BE).
- Endpoint auth chính:
1. `POST /api/auth/google`
2. `POST /api/auth/refresh`
3. `GET /api/auth/me`
4. `POST /api/auth/logout`
- Trạng thái user được đăng nhập: chỉ `ACTIVE`.
- User mới mặc định: `role=USER`, `status=ACTIVE`.
- Có admin nội bộ fallback khi app start.
- DB chạy trên PostgreSQL và có thể trỏ Supabase bằng biến môi trường.
- Swagger đã bật tại: `GET /swagger-ui.html`.

## 3) Token lifecycle
### Access Token
- Thời hạn: `15 phút`.
- Lưu tại FE: memory (không lưu lâu dài).
- Mục đích: gọi API protected qua header `Authorization: Bearer <token>`.

### Refresh Token
- Thời hạn: `30 ngày`.
- Lưu tại client: `HttpOnly cookie`.
- Lưu tại BE: hash trong bảng `refresh_tokens`.
- Mục đích: cấp access token mới qua `POST /api/auth/refresh`.
- Rotate khi refresh và revoke khi logout/login mới.

## 4) Sequence flow
```text
User
→ FE login Google
→ Google trả id_token cho FE
→ FE gọi POST /api/auth/google
→ BE verify id_token với Google
→ BE create/update user trong DB
→ BE check status user
→ BE tạo access token + refresh token
→ BE set refresh cookie
→ BE trả access token + user cho FE
```

## 5) Danh sách file đã tạo mới
### Nhóm cấu hình
- `AuthProperties.java`: gom cấu hình `app.auth.*` (JWT, Google, cookie, admin nội bộ).
- `AuthUserPrincipal.java`: principal chuẩn cho SecurityContext.
- `JwtAuthenticationFilter.java`: parse Bearer token và set authentication.
- `SecurityConfig.java`: cấu hình route public/protected.
- `OpenApiConfig.java`: OpenAPI metadata + Bearer scheme cho Swagger.

### Nhóm API/DTO
- `AuthController.java`: endpoint auth.
- `GoogleAuthRequest.java`: request `idToken`.
- `AuthResponse.java`: response login Google.
- `AccessTokenResponse.java`: response refresh token.
- `UserResponse.java`: user info cho FE.
- `GoogleUserInfo.java`: dữ liệu user sau verify token Google.
- `ApiErrorResponse.java`: chuẩn response lỗi.

### Nhóm domain + persistence
- `User.java`: entity tài khoản.
- `RefreshToken.java`: entity refresh token (lưu hash).
- `Role.java`: enum `USER`, `ADMIN`.
- `UserStatus.java`: enum `ACTIVE`, `INACTIVE`, `BLOCKED`.
- `UserRepository.java`: truy vấn user.
- `RefreshTokenRepository.java`: truy vấn/revoke refresh token.

### Nhóm service
- `GoogleTokenVerifierService.java`: verify Google `id_token`.
- `JwtService.java`: tạo/parse access token.
- `RefreshTokenService.java`: issue/rotate/revoke refresh token.
- `AuthService.java`: orchestration login/refresh/me/logout.
- `UserServiceImpl.java`: nghiệp vụ user khi login Google.
- `InternalAdminBootstrapService.java`: seed admin fallback.

### Nhóm exception
- `UnauthorizedException.java`: lỗi 401.
- `ForbiddenAccountException.java`: lỗi account không được phép truy cập.
- `GlobalExceptionHandler.java`: map exception sang response chuẩn.

### Tài liệu
- `LOGIN_GOOGLE_NOTE.md`: tech note/changelog cho feature.
- `.env.example`: mẫu biến môi trường để cấu hình Supabase + auth secrets.

## 6) Danh sách file đã chỉnh sửa
- `pom.xml`
  - Thêm dependency Web/Security/Validation/JWT/Google/Swagger.
  - Đổi test starter sang `spring-boot-starter-test`.
- `FitHireApplication.java`
  - Bật `@EnableJpaAuditing` cho `createdAt`/`updatedAt`.
- `UserService.java`
  - Bổ sung contract cho login Google và lấy active user.
- `application.properties`
  - Chuyển sang đọc cấu hình bằng biến môi trường.
  - Thêm datasource PostgreSQL để kết nối Supabase.
  - Giữ fallback local cho môi trường dev.

## 7) Dependency đã thêm
| Dependency | Mục đích |
|---|---|
| `spring-boot-starter-web` | REST API |
| `spring-boot-starter-security` | Security/authz |
| `spring-boot-starter-validation` | Validate request |
| `google-api-client:2.8.1` | Verify Google ID token |
| `jjwt-api:0.12.6` | Tạo/parse JWT |
| `jjwt-impl:0.12.6` | Runtime JWT |
| `jjwt-jackson:0.12.6` | JSON claims cho JWT |
| `springdoc-openapi-starter-webmvc-ui:3.0.3` | Swagger UI + OpenAPI docs |
| `spring-boot-starter-test` | Test framework |

## 8) Cấu hình môi trường
Các key chính trong `application.properties`:

| Key | Ý nghĩa | Giá trị hiện tại |
|---|---|---|
| `spring.datasource.url` | JDBC URL PostgreSQL/Supabase | `${SUPABASE_DB_URL:jdbc:postgresql://localhost:5432/postgres?sslmode=disable}` |
| `spring.datasource.username` | Username DB | `${SUPABASE_DB_USERNAME:postgres}` |
| `spring.datasource.password` | Password DB | `${SUPABASE_DB_PASSWORD:postgres}` |
| `spring.datasource.driver-class-name` | JDBC driver | `org.postgresql.Driver` |
| `spring.jpa.hibernate.ddl-auto` | Chiến lược schema | `${SPRING_JPA_DDL_AUTO:update}` |
| `spring.jpa.properties.hibernate.dialect` | Hibernate dialect | `org.hibernate.dialect.PostgreSQLDialect` |
| `app.auth.jwt.secret` | Secret ký JWT | `change-me-please-change-me-please-32chars-min` |
| `app.auth.jwt.access-token-expiration-minutes` | Hạn access token | `${APP_AUTH_ACCESS_TOKEN_EXPIRATION_MINUTES:15}` |
| `app.auth.jwt.refresh-token-expiration-days` | Hạn refresh token | `${APP_AUTH_REFRESH_TOKEN_EXPIRATION_DAYS:30}` |
| `app.auth.refresh-cookie-name` | Tên cookie refresh | `${APP_AUTH_REFRESH_COOKIE_NAME:refreshToken}` |
| `app.auth.refresh-cookie-secure` | Chỉ gửi cookie qua HTTPS | `${APP_AUTH_REFRESH_COOKIE_SECURE:false}` |
| `app.auth.google.client-id` | Google OAuth Client ID | `${APP_AUTH_GOOGLE_CLIENT_ID:...}` |
| `app.auth.internal-admin.email` | Email admin fallback | `${APP_AUTH_INTERNAL_ADMIN_EMAIL:admin@fithire.local}` |
| `app.auth.internal-admin.full-name` | Tên admin fallback | `${APP_AUTH_INTERNAL_ADMIN_FULL_NAME:FitHire Internal Admin}` |
| `springdoc.swagger-ui.path` | URL Swagger UI | `/swagger-ui.html` |

Lưu ý production:
- Dùng connection string Supabase với `sslmode=require`.
- Bắt buộc đổi `APP_AUTH_JWT_SECRET`.
- Bật `APP_AUTH_REFRESH_COOKIE_SECURE=true` khi chạy HTTPS.

## 9) Database / Entity thay đổi
### Entity `User` (`users`)
Field:
- `id`, `googleId`, `email`, `fullName`, `avatarUrl`, `role`, `status`, `lastLoginAt`, `createdAt`, `updatedAt`.

Ràng buộc:
- Unique `email`.
- Unique `google_id`.

Mặc định khi tạo mới:
- `role=USER`.
- `status=ACTIVE`.

### Entity `RefreshToken` (`refresh_tokens`)
Field:
- `id`, `user`, `tokenHash`, `expiresAt`, `revokedAt`, `createdAt`.

Ràng buộc:
- Unique `token_hash`.

Quan hệ:
- Nhiều `RefreshToken` thuộc một `User` (Many-to-One).

### Enum
- `Role`: `USER`, `ADMIN`.
- `UserStatus`: `ACTIVE`, `INACTIVE`, `BLOCKED`.

## 10) API endpoints đã tạo
### Bảng tổng quan
| Method | URL | Cần access token | Chức năng |
|---|---|---|---|
| `POST` | `/api/auth/google` | Không | Login Google, register ngầm nếu user chưa tồn tại |
| `POST` | `/api/auth/refresh` | Không | Cấp access token mới từ refresh cookie |
| `GET` | `/api/auth/me` | Có | Lấy thông tin user hiện tại |
| `POST` | `/api/auth/logout` | Không bắt buộc | Revoke refresh token hiện tại + clear cookie |

### Request/response mẫu
`POST /api/auth/google`
```json
{
  "idToken": "google-id-token"
}
```

Response 200:
```json
{
  "accessToken": "jwt-access-token",
  "tokenType": "Bearer",
  "expiresInSeconds": 900,
  "user": {
    "id": 1,
    "email": "user@example.com",
    "fullName": "User Name",
    "avatarUrl": "https://...",
    "role": "USER",
    "status": "ACTIVE",
    "lastLoginAt": "2026-05-02T14:00:00Z"
  }
}
```

## 11) Quy tắc nghiệp vụ
- User mới qua Google:
1. `role=USER`.
2. `status=ACTIVE`.

- Rule cho phép đăng nhập:
1. `ACTIVE`: cho login.
2. `INACTIVE` hoặc `BLOCKED`: từ chối với message chung `Your account is not allowed to access the system.`.

- Rule account linking:
- Nếu account đã có `googleId` nhưng khác `sub` trong token mới thì từ chối login.

## 12) Error handling strategy
### Mục tiêu
- Trả lỗi nhất quán để FE xử lý dễ.
- Không lộ chi tiết nội bộ hệ thống.
- Log chi tiết ở backend để debug.

### Response format hiện tại
```json
{
  "timestamp": "...",
  "status": 401,
  "error": "Unauthorized",
  "message": "Invalid or expired access token.",
  "path": "/api/auth/me"
}
```

### Nguyên tắc xử lý
- Validation lỗi: trả `400`.
- Sai token/thiếu token: trả `401`.
- Account không được phép truy cập: trả `403` với message chung.
- Lỗi không xác định: trả `500` với message tổng quát.

## 13) Security notes
- BE phải verify Google `id_token` vì không trust dữ liệu FE tuyệt đối.
- Không dùng password trong scope hiện tại để giảm bề mặt tấn công và giảm nghiệp vụ phức tạp.
- Refresh token đặt `HttpOnly cookie` để giảm rủi ro XSS đọc token.
- Access token chỉ dùng ngắn hạn để gọi API protected.
- Không expose lý do chi tiết blocked/inactive trong API public.

## 14) Naming convention
- API prefix: `/api/auth/*`.
- Access token header: `Authorization: Bearer <token>`.
- Refresh cookie name: `refreshToken`.
- Enum viết hoa: `USER`, `ADMIN`, `ACTIVE`, `INACTIVE`, `BLOCKED`.
- Class hậu tố theo vai trò:
1. `*Controller` cho API.
2. `*Service` cho nghiệp vụ.
3. `*Repository` cho truy cập DB.
4. `*Response`/`*Request` cho DTO.

## 15) Cách test chức năng
### Test auth core
1. Login Google thành công.
2. Login với user mới.
3. Login với user cũ.
4. Refresh token.
5. Logout.
6. Gọi `/api/auth/me` với access token hợp lệ.
7. Chặn login khi `INACTIVE`/`BLOCKED`.

### Test Swagger
1. Mở `GET /swagger-ui.html`.
2. Gọi `POST /api/auth/google` lấy access token.
3. Bấm `Authorize`, nhập `Bearer <accessToken>`.
4. Test `GET /api/auth/me` và các API khác.

## 16) Các lỗi thường gặp
| Lỗi | Nguyên nhân thường gặp | Cách xử lý |
|---|---|---|
| `Invalid Google id token.` | Token sai/hết hạn/sai client-id | Kiểm tra `app.auth.google.client-id`, lấy token mới |
| `Google account email is not verified.` | Email Google chưa verify | Dùng tài khoản đã verify email |
| `Invalid or expired access token.` | Access token hết hạn/sai secret | Refresh token hoặc login lại |
| `Refresh token not found/invalid/expired` | Thiếu cookie/token bị revoke/hết hạn | Login lại để cấp token mới |
| `Unable to sign in with this Google account.` | Email trùng nhưng `googleId` khác | Rà soát dữ liệu account linking |

## 17) Khả năng mở rộng
- Có thể mở rộng thêm social login khác: Facebook/Apple/GitHub.
- Có thể thêm quản lý multi-device session.
- Có thể thêm revoke refresh token theo thiết bị.
- Có thể thêm audit trail và dashboard security events.
- Có thể tách auth service riêng nếu cần scale độc lập.

## 18) Việc chưa làm / cần làm tiếp
1. Chưa có migration versioned (Flyway/Liquibase).
2. Chưa giới hạn session refresh theo thiết bị.
3. Chưa có rate limit cho endpoint auth.
4. Chưa có audit log chi tiết đăng nhập.
5. Chưa tách config profile dev/staging/prod.
6. Chưa thêm integration/e2e test đầy đủ.
7. Chưa triển khai email notification theo sự kiện.

## 19) Nguyên tắc cập nhật note
Sau mỗi lần chỉnh sửa code liên quan Login with Google, phải cập nhật lại file note này để luôn khớp trạng thái source code hiện tại.
