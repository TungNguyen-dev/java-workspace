# Plan: demo Spring Boot + Keycloak (`spring-keycloak`)

> Trạng thái: Active · Cập nhật: 2026-12-31 · Module: `modules/spring/spring-projects/spring-keycloak`

## Context

Cần một demo Keycloak chạy được: đăng nhập web bằng OIDC, REST API xác thực bearer token, phân quyền theo realm role, tạo user và gán role qua Keycloak Admin API. Web và API là hai app riêng; web gọi API bằng token của user.

## Hướng làm

- Aggregator `spring-keycloak` gồm `spring-keycloak-web` (cổng 8097) và `spring-keycloak-api` (cổng 8098), kèm `compose.yaml` và `realm/demo-realm.json`.
- Keycloak `quay.io/keycloak/keycloak:26.8.4`, `start-dev --import-realm`, `127.0.0.1:8180`, issuer `http://localhost:8180/realms/demo`.
- Realm `demo`: role `user`, `admin`; user `alice`, `bob`; client `demo-web` (authorization code + PKCE), `demo-api` (audience), `demo-admin` (service account, `view-users`, `manage-users`). Access token sống 120s. Mọi mật khẩu và secret là giá trị demo.
- API: resource server kiểm tra issuer và audience, map `realm_access.roles` thành `ROLE_*`; gọi Admin API bằng `client_credentials` qua `RestClient`; chỉ cho gán role `user`, `admin`.
- Web: Thymeleaf + `oauth2Login`, gọi API bằng token của user (tự refresh), CSRF bật, logout cả phiên Keycloak. API là nơi chặn quyền, menu chỉ ẩn/hiện.

## Các bước

1. Phase 1: toàn bộ module, test, tài liệu (một PR, branch `feat/spring-keycloak`, PR #72).

> **Comment (2026-12-31, from Phase 1):** Keycloak 26.8 đòi client scope `kc-admin-api` cho mọi client gọi Admin API, thiếu thì trả 401. Realm gán scope này cho `demo-admin`.

> **Comment (2026-12-31, from Phase 1):** Không cần `view-realm`: role được tra qua `/users/{id}/role-mappings/realm/available` thay cho `/roles/{name}`, gán lại role đã có là no-op.

## Verification

```bash
mvn -pl modules/spring/spring-projects/spring-keycloak/spring-keycloak-api,modules/spring/spring-projects/spring-keycloak/spring-keycloak-web -am verify
mvn -pl modules/workspace-rules -am test
docker compose -f modules/spring/spring-projects/spring-keycloak/compose.yaml up -d --wait
```

Chạy hai app, đăng nhập `alice` và `bob` tại `http://localhost:8097`, tạo user, gán role, logout; gọi API bằng token của `admin-cli` phải bị từ chối.

## Kết quả

Đã làm như trên. Test của hai module pass (27 test, gồm `KeycloakRealmTest` chạy Keycloak thật bằng Testcontainers). Đã chạy thật với compose và hai app, điều khiển form đăng nhập bằng script HTTP: đăng nhập `alice` và `bob`, 403 của `alice`, tạo user, lỗi trùng và lỗi validation, gán role, gọi API sau khi access token hết hạn, logout, từ chối token sai audience, khởi động lạnh qua Spring Boot Docker Compose. Chưa thử bằng trình duyệt thật.

Lệch và giới hạn:

- Hai comment ở Phase 1.
- Danh sách user chỉ lấy 100 user đầu, chưa phân trang.
- Trang web không hiển thị role hiện có của từng user.
- `demo-api` không trả lỗi validation theo từng field mà gộp vào `detail` của `ProblemDetail`.
