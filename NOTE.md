# 🚀 FitHire Backend Guideline

## 1. Giới thiệu

Tài liệu này giúp team Backend:

* Hiểu cấu trúc project
* Code đúng chuẩn
* Tránh viết sai layer
* Dễ maintain và scale

---

# 2. Tech Stack

* Java
* Spring Boot
* Maven
* JPA (Hibernate)

---

# 3. Cấu trúc project hiện tại

```bash
src/main/java/com.haunc0716.fithire
├── configuration     # Config hệ thống (Security, CORS, JWT…)
├── controller        # API endpoint
├── dto               # Request / Response object
├── entity            # Mapping database
├── enums             # Enum (status, role…)
├── exception         # Exception + handler
├── mapper            # Convert entity <-> dto
├── repository        # JPA repository
├── service           # Interface service
│   └── impl          # Implementation service
```

---

# 4. Kiến trúc sử dụng

👉 **Layered Architecture + Service Interface Pattern**

Flow:

```text
Controller → Service (interface) → ServiceImpl → Repository → DB
```

---

# 5. Quy tắc từng layer

## 5.1 Controller

Chỉ làm:

* Nhận request
* Gọi service
* Trả response

❌ Không viết business logic

```java
@GetMapping("/users")
public List<UserResponse> getUsers() {
    return userService.getAllUsers();
}
```

---

## 5.2 Service (Interface)

Chỉ khai báo method:

```java
public interface UserService {
    List<UserResponse> getAllUsers();
}
```

---

## 5.3 ServiceImpl

👉 Nơi chứa toàn bộ business logic

```java
@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Override
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(userMapper::toResponse)
                .toList();
    }
}
```

---

## 5.4 Repository

Chỉ truy vấn DB

```java
public interface UserRepository extends JpaRepository<User, Long> {
}
```

---

## 5.5 Entity

* Mapping DB
* Không chứa logic

```java
@Entity
public class User {
    @Id
    @GeneratedValue
    private Long id;
}
```

---

## 5.6 DTO

### Request

```java
public class UserRequest {
    private String email;
}
```

### Response

```java
public class UserResponse {
    private String email;
}
```

---

## 5.7 Mapper

Convert dữ liệu:

```java
public class UserMapper {
    public UserResponse toResponse(User user) {
        return new UserResponse(user.getEmail());
    }
}
```

---

## 5.8 Exception

### Custom Exception

```java
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
```

### Global Handler

```java
@RestControllerAdvice
public class GlobalExceptionHandler {
}
```

---

# 6. Naming Convention

## Class

* PascalCase
  👉 `UserService`, `UserController`

## Method

* camelCase
  👉 `getAllUsers`, `createUser`

## API

```bash
/api/users
/api/mock-interview
/api/cv-analysis
```

---

# 7. Quy tắc quan trọng

## ❌ Không được làm

* Không viết logic trong Controller
* Không trả Entity ra ngoài API
* Không skip DTO
* Không gọi Repository trực tiếp từ Controller

---

## ✅ Bắt buộc làm

* Dùng DTO
* Dùng Mapper
* Tách Service Interface + Impl
* Code rõ ràng, dễ đọc

---

# 8. Flow xử lý request

```text
Client
 → Controller
 → Service (interface)
 → ServiceImpl
 → Repository
 → Database
 → Response (DTO)
```

---

# 9. Cách tạo 1 module mới (Chuẩn)

Ví dụ: User

## Bước 1: Entity

```java
User.java
```

## Bước 2: Repository

```java
UserRepository.java
```

## Bước 3: DTO

```java
UserRequest.java
UserResponse.java
```

## Bước 4: Mapper

```java
UserMapper.java
```

## Bước 5: Service

```java
UserService.java
```

## Bước 6: ServiceImpl

```java
UserServiceImpl.java
```

## Bước 7: Controller

```java
UserController.java
```

---

# 10. Response format chuẩn

```json
{
  "success": true,
  "data": {},
  "message": "Success"
}
```

---

# 11. Lộ trình phát triển BE

## Giai đoạn 1

* CRUD cơ bản
* Entity + Repository

## Giai đoạn 2

* Auth (login/register)
* JWT

## Giai đoạn 3

* CV Analysis API
* API Phỏng vấn mô phỏng

## Giai đoạn 4

* Payment
* Subscription

---

# 12. Kết luận

Backend FitHire sẽ theo:

* Clean architecture
* Tách layer rõ ràng
* Dễ mở rộng

👉 Mọi thành viên phải follow guideline này để:

* Code đồng nhất
* Dễ maintain
* Tránh bug logic

---

**Owner BE:** (Haunc0716)
**Project:** FitHire

---

# 13. API Test Checklist (Phase nền tảng)

## Auth core

* `POST /api/auth/register`
* `POST /api/auth/login`
* `POST /api/auth/google`
* `POST /api/auth/verify-email`
* `POST /api/auth/resend-verification-code`
* `POST /api/auth/refresh`
* `POST /api/auth/logout`
* `POST /api/auth/change-password`
* `POST /api/auth/forgot-password`
* `POST /api/auth/reset-password`

## User profile

* `GET /api/users/me`
* `PUT /api/users/me`

## Admin users

* `GET /api/admin/users`
* `GET /api/admin/users/{id}`
* `PUT /api/admin/users/{id}/status`

## Subscription + payment mock

* `GET /api/subscriptions/plans`
* `POST /api/subscriptions/checkout`
* `GET /api/subscriptions/me`
* `GET /api/subscriptions/me/entitlements`
* `POST /api/subscriptions/usage/consume`
* `POST /api/subscriptions/payments/{paymentId}/success`
* `POST /api/subscriptions/payments/{paymentId}/failed`

## Payment history

* `GET /api/payments/me`
* `GET /api/admin/payments`
* `GET /api/admin/payments/{id}`
* `POST /api/admin/payments/{paymentId}/success`
* `POST /api/admin/payments/{paymentId}/failed`

