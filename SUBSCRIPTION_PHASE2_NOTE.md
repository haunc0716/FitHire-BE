# Ghi chú Subscription Phase 2 (Backend)

## 1) Mục tiêu backend

- Hoàn thiện luồng subscription theo mô hình:
  - `Subscription`
  - `UserSubscription`
  - `Payment`
  - `Feature`
  - `SubscriptionFeature`
  - `UsageTracking`
- Hỗ trợ checkout + mô phỏng thanh toán nội bộ cho Phase 2.
- Seed dữ liệu plans/features khi ứng dụng khởi động.
- Bổ sung CRUD gói `Subscription` cho ADMIN.

## 2) Những gì đã triển khai

### 2.1 Enums

Đã thêm:

- `SubscriptionStatus`
- `UserSubscriptionStatus`
- `PaymentStatus`
- `BillingType`
- `ResetPeriod`
- `FeatureCode`
- `PaymentProvider`
- `FeatureStatus`

Vị trí: `src/main/java/com/haunc0716/fithire/enums/`

### 2.2 Entities

Đã thêm:

- `Subscription`
- `UserSubscription`
- `Payment`
- `Feature`
- `SubscriptionFeature`
- `UsageTracking`

Vị trí: `src/main/java/com/haunc0716/fithire/entity/`

### 2.3 Repositories

Đã thêm:

- `SubscriptionRepository`
- `UserSubscriptionRepository`
- `PaymentRepository`
- `FeatureRepository`
- `SubscriptionFeatureRepository`
- `UsageTrackingRepository`

Đã bổ sung cho CRUD Subscription:

- `findAllByOrderByDisplayOrderAscIdAsc()`
- `existsByCodeIgnoreCase(...)`
- `existsByCodeIgnoreCaseAndIdNot(...)`
- `existsBySubscription_Id(...)`
- `deleteAllBySubscription_Id(...)`

Vị trí: `src/main/java/com/haunc0716/fithire/repository/`

### 2.4 DTO

Request:

- `CheckoutRequest`
- `ConsumeUsageRequest`
- `SubscriptionUpsertRequest` (CRUD subscription)

Response:

- `SubscriptionPlanResponse`
- `SubscriptionFeatureResponse`
- `UserSubscriptionResponse`
- `PaymentResponse`
- `CheckoutResponse`
- `EntitlementFeatureResponse`
- `EntitlementResponse`
- `ConsumeUsageResponse`
- `MySubscriptionSnapshotResponse`
- `AdminSubscriptionResponse` (CRUD subscription)

Vị trí: `src/main/java/com/haunc0716/fithire/dto/subscription/`

### 2.5 Services

Đã thêm:

- `SubscriptionService`
- `PaymentService`
- `UsageTrackingService`
- `SubscriptionMapper`
- `SubscriptionBootstrapService`
- `UserSubscriptionProvisioningService`

Đã sửa:

- `AuthService` (tự cấp FREE khi user đăng nhập lần đầu nếu chưa có)
- `SubscriptionService` (bổ sung CRUD `Subscription` cho ADMIN)
- `SubscriptionMapper` (thêm mapping `AdminSubscriptionResponse`)

### 2.6 Controllers + API

Đã thêm:

- `SubscriptionController`
- `AdminPaymentController`
- `AdminSubscriptionController` (mới)

API user/public:

- `GET /api/subscriptions/plans` (public)
- `POST /api/subscriptions/checkout`
- `GET /api/subscriptions/me`
- `POST /api/subscriptions/payments/{paymentId}/success`
- `POST /api/subscriptions/payments/{paymentId}/failed`
- `GET /api/subscriptions/me/entitlements`
- `POST /api/subscriptions/usage/consume`

API admin payment:

- `POST /api/admin/payments/{paymentId}/success`
- `POST /api/admin/payments/{paymentId}/failed`

API admin subscription (CRUD):

- `GET /api/admin/subscriptions`
- `GET /api/admin/subscriptions/{id}`
- `POST /api/admin/subscriptions`
- `PUT /api/admin/subscriptions/{id}`
- `DELETE /api/admin/subscriptions/{id}`

### 2.7 Seed dữ liệu

Seed tự động khi app start:

- Plans:
  - `FREE`
  - `LUOT_LE`
  - `PLUS`
  - `PRO`
- Features:
  - `CV_SCORING`
  - `MOCK_INTERVIEW`
  - `CV_GENERATION`
  - `CULTURE_FIT`
- Mapping giới hạn giữa plan và feature trong `SubscriptionFeature`
- Provision FREE cho user chưa có gói FREE active

### 2.8 Bảo mật và xử lý lỗi

Đã sửa:

- `SecurityConfig`: mở public `GET /api/subscriptions/plans`, giữ `/api/admin/**` chỉ cho ADMIN.
- `GlobalExceptionHandler`: handle `ApiException` và `IllegalArgumentException`.
- `ApiException`: dùng cho lỗi nghiệp vụ có HTTP status cụ thể.

## 3) Rule nghiệp vụ đang áp dụng

- Cho phép nhiều gói chạy song song đến hết hạn.
- Không tự hủy gói active cũ khi mua gói mới.
- FREE có thể active ngay (payment `SUCCESS` nội bộ).
- Non-FREE tạo payment `PENDING`, cần mô phỏng success/failed ở phase hiện tại.
- Khi CRUD subscription:
  - `code` là duy nhất (không phân biệt hoa thường).
  - Không cho xóa gói nếu đã có dữ liệu đăng ký user.
  - Tự xóa mapping `subscription_features` trước khi xóa gói.

## 4) Lưu ý cấu hình DB Supabase

Với pooler transaction mode `:6543`, có thể gặp lỗi:

- `prepared statement "S_1/S_2" already exists`

Khuyến nghị:

- Ưu tiên dùng session/direct `5432` cho backend chạy lâu.
- Nếu vẫn dùng `6543`, thêm JDBC params để tránh prepared statement phía server, ví dụ:
  - `prepareThreshold=0`
  - `preferQueryMode=simple`
