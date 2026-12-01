# ERD

- 기준 커밋: `f8e2fb3` (main)
- 원본: `src/main/resources/db/migration/`의 Flyway 마이그레이션 V1~V16. 이 문서는 그 파일을 읽어 손으로 옮긴 것이다. 둘이 다르면 마이그레이션이 맞다.
- 테이블은 12개다. 토스 결제용 `payments`(결제 시도, V13)와 `payment_cancels`(결제 취소 요청, V14)가 들어 있고, V15가 `order_lines`에 `payment_cancel_id` 칸을, V16이 `payments`에 `requested_payment_key` 칸을 더했다. 이 표들에 값을 넣고 바꾸는 승인·취소 흐름은 아직 구현하지 않았다. 설계 이유는 [ADR 032](../adr/032-결제-시도마다-새-결제사-주문번호를-만들고-결제-표를-따로-둔다.md)와 [토스 결제 흐름과 장애 대응](토스-결제-흐름과-장애-대응.md)에 있다.

## 전체 그림

```mermaid
erDiagram
    accounts ||--o{ store_applications : "신청한다"
    admin_accounts |o--o{ store_applications : "심사한다"
    accounts ||--o| stores : "가진다 (계정당 1개)"
    stores ||--o{ products : "판다"
    products ||--o{ skus : "나뉜다"
    skus ||--o| stocks : "재고 1행"
    accounts ||--o{ orders : "주문한다"
    orders ||--o{ order_lines : "담는다"
    skus ||--o{ order_lines : "주문된다"
    products ||--o{ order_lines : "주문된다"
    stores ||--o{ order_lines : "주문받는다"
    accounts ||--o{ cart_items : "담는다"
    skus ||--o{ cart_items : "담긴다"
    orders ||--o{ payments : "결제 시도 (시도마다 한 줄)"
    payments ||--o{ payment_cancels : "취소 요청 (취소마다 한 줄)"
    payment_cancels |o--o{ order_lines : "이 취소로 취소되는 항목"

    accounts {
        bigint id PK
        varchar(254) email UK
        varchar(20) nickname UK
        varchar(255) password_hash
        int failed_login_count
        datetime(6) locked_until "NULL 가능"
        datetime(6) created_at
        datetime(6) updated_at
    }
    admin_accounts {
        bigint id PK
        varchar(254) email UK
        varchar(50) name
        varchar(255) password_hash
        int failed_login_count
        datetime(6) locked_until "NULL 가능"
        datetime(6) created_at
        datetime(6) updated_at
    }
    store_applications {
        bigint id PK
        bigint applicant_account_id FK
        varchar(50) store_name
        varchar(20) status
        bigint pending_applicant_id UK "심사 중일 때만 값"
        bigint reviewer_admin_id FK "NULL 가능"
        datetime(6) reviewed_at "NULL 가능"
        varchar(500) rejection_reason "NULL 가능"
        datetime(6) created_at
        datetime(6) updated_at
    }
    stores {
        bigint id PK
        bigint account_id FK,UK
        varchar(50) name
        datetime(6) created_at
        datetime(6) updated_at
    }
    products {
        bigint id PK
        bigint store_id FK
        varchar(100) name
        varchar(2000) description
        varchar(20) status
        datetime(6) created_at
        datetime(6) updated_at
    }
    skus {
        bigint id PK
        bigint product_id FK
        varchar(100) option_label
        bigint price
        datetime(6) created_at
        datetime(6) updated_at
    }
    stocks {
        bigint id PK
        bigint sku_id FK,UK
        int quantity "0 이상"
    }
    orders {
        bigint id PK
        bigint account_id FK
        varchar(20) status
        bigint total_amount
        bigint pay_amount
        bigint refunded_amount
        varchar(50) recipient_name
        varchar(20) recipient_phone
        varchar(10) zip_code
        varchar(200) address1
        varchar(200) address2 "NULL 가능"
        varchar(200) delivery_memo "NULL 가능"
        varchar(64) idempotency_key
        datetime(6) expires_at
        datetime(6) paid_at "NULL 가능"
        datetime(6) canceled_at "NULL 가능"
        datetime(6) created_at
        datetime(6) updated_at
    }
    order_lines {
        bigint id PK
        bigint order_id FK
        bigint sku_id FK
        bigint product_id FK
        bigint store_id FK
        varchar(100) product_name
        varchar(100) option_label
        bigint unit_price
        int quantity "1 이상"
        varchar(20) status
        datetime(6) canceled_at "NULL 가능"
        bigint payment_cancel_id FK "NULL 가능"
    }
    payments {
        bigint id PK
        bigint order_id FK
        varchar(20) provider
        varchar(64) provider_order_id "토스용 주문번호"
        varchar(200) payment_key "NULL 가능, 승인 확인 뒤에만 채움"
        bigint amount "1 이상"
        varchar(20) status
        boolean partial_cancelable "NULL 가능"
        datetime(6) authenticated_at "NULL 가능"
        datetime(6) last_confirm_requested_at "NULL 가능"
        datetime(6) approved_at "NULL 가능"
        varchar(100) failure_code "NULL 가능"
        varchar(200) review_reason "NULL 가능"
        datetime(6) created_at
        datetime(6) updated_at
        varchar(200) requested_payment_key "NULL 가능, 손님이 보낸 결제 번호"
    }
    payment_cancels {
        bigint id PK
        bigint payment_id FK
        bigint amount "1 이상"
        varchar(30) reason
        varchar(200) reason_detail "NULL 가능"
        varchar(64) idempotency_key UK
        varchar(20) status
        varchar(64) transaction_key "NULL 가능"
        varchar(100) failure_code "NULL 가능"
        datetime(6) completed_at "NULL 가능"
        datetime(6) created_at
        datetime(6) updated_at
    }
    cart_items {
        bigint id PK
        bigint account_id FK
        bigint sku_id FK
        int quantity "1 이상"
        datetime(6) created_at
        datetime(6) updated_at
    }
```

그림에서 "NULL 가능"이라고 적지 않은 칸은 모두 `NOT NULL`이다. `pending_applicant_id`만 예외로, NULL이 될 수 있다(아래 표).

## 테이블마다

### accounts (고객 계정)

만든 곳: `V1__create_accounts.sql`, 잠금 칸은 `V9__add_login_lock_columns.sql:1-3`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_accounts_email` | 이메일은 하나뿐이다 | `V1__create_accounts.sql:9` |
| `uk_accounts_nickname` | 닉네임은 하나뿐이다 | `V1__create_accounts.sql:10` |

- `failed_login_count`는 기본값 0이다. `locked_until`은 잠겼을 때만 값이 있다.
- V9는 이미 저장된 이메일을 소문자로 바꾸고 앞뒤 공백을 지웠다(`V9__add_login_lock_columns.sql:10-11`). 이유는 [ADR 019](../adr/019-이메일은-소문자로-바꿔-저장한다.md).

### admin_accounts (관리자 계정)

만든 곳: `V2__create_admin_accounts.sql`, 잠금 칸은 `V9__add_login_lock_columns.sql:5-7`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_admin_accounts_email` | 이메일은 하나뿐이다 | `V2__create_admin_accounts.sql:8` |

- `name`의 DB 기본값은 `'관리자'`다(`V2__create_admin_accounts.sql:4`).
- 고객 계정과 테이블을 나눈 이유는 [ADR 001](../adr/001-고객-계정-하나로-구매와-판매를-하고-관리자는-분리한다.md).

### store_applications (입점 신청)

만든 곳: `V3__create_store_applications.sql`, 심사 칸은 `V4__add_review_columns_to_store_applications.sql`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_store_applications_pending` | `pending_applicant_id`는 하나뿐이다. 심사 중인 신청을 계정당 1건으로 막는다 | `V3__create_store_applications.sql:9` |
| `fk_store_applications_applicant` | `applicant_account_id` → `accounts.id` | `V3__create_store_applications.sql:10` |
| `fk_store_applications_reviewer` | `reviewer_admin_id` → `admin_accounts.id` | `V4__add_review_columns_to_store_applications.sql:5-6` |

- `pending_applicant_id`에는 FK가 없다. 심사 중일 때 신청자 계정 번호가 들어가고, 심사가 끝나면 NULL이 된다. 이유는 [ADR 008](../adr/008-심사-중인-입점-신청은-계정당-한-건으로-막는다.md).
- `status` 값은 [상태 전이도](상태-전이도.md#입점-신청)에 있다.

### stores (스토어)

만든 곳: `V5__create_stores.sql`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_stores_account` | 계정 하나에 스토어 하나 | `V5__create_stores.sql:7` |
| `fk_stores_account` | `account_id` → `accounts.id` | `V5__create_stores.sql:8` |

- 스토어 이름에는 UNIQUE가 없다. 같은 이름의 스토어가 생길 수 있다.

### products (상품)

만든 곳: `V6__create_products.sql`.

| 제약·인덱스 | 내용 | 위치 |
|---|---|---|
| `fk_products_store` | `store_id` → `stores.id` | `V6__create_products.sql:11` |
| `idx_products_status_id` | `(status, id)` 인덱스. 판매 중인 상품을 번호 순으로 읽을 때 쓴다 | `V6__create_products.sql:12` |

### skus (판매 단위)

만든 곳: `V7__create_skus.sql`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_skus_product_option` | 한 상품 안에서 옵션 라벨은 하나뿐이다 | `V7__create_skus.sql:10` |
| `fk_skus_product` | `product_id` → `products.id` | `V7__create_skus.sql:11` |

- `option_label`의 DB 기본값은 빈 문자열이다(`V7__create_skus.sql:5`). 옵션이 없는 상품은 라벨이 빈 판매 단위 하나를 가진다.
- `price`는 원 단위 정수(`BIGINT`)다.

### stocks (재고)

만든 곳: `V8__create_stocks.sql`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_stocks_sku` | 판매 단위 하나에 재고 행 하나 | `V8__create_stocks.sql:7` |
| `fk_stocks_sku` | `sku_id` → `skus.id` | `V8__create_stocks.sql:8` |
| `chk_stocks_quantity` | `quantity >= 0` | `V8__create_stocks.sql:9` |

- `created_at`, `updated_at`이 없다.
- 재고 행은 상품을 등록할 때 판매 단위마다 하나씩 만든다(`SellerProductService.java:33-36`).

### orders (주문)

만든 곳: `V10__create_orders.sql`.

| 제약·인덱스 | 내용 | 위치 |
|---|---|---|
| `uk_orders_idempotency` | `(account_id, idempotency_key)`는 하나뿐이다 | `V10__create_orders.sql:24` |
| `fk_orders_account` | `account_id` → `accounts.id` | `V10__create_orders.sql:25` |
| `chk_orders_amounts` | `0 <= pay_amount <= total_amount`, `0 <= refunded_amount <= pay_amount`, `total_amount >= 0` | `V10__create_orders.sql:26-29` |
| `idx_orders_status_expires` | `(status, expires_at)` 인덱스. 만료 작업이 기한 지난 주문을 찾을 때 쓴다 | `V10__create_orders.sql:30` |

- 배송지 칸 6개(`recipient_name` ~ `delivery_memo`)는 주문 행 안에 있다. 코드에서는 `DeliveryInfo`로 묶는다(`Order.java:47-48`).
- 금액 칸 3개의 뜻은 [ADR 013](../adr/013-주문-금액은-세-칸으로-나누고-첫-버전은-무료-배송이다.md).

### order_lines (주문 항목)

만든 곳: `V11__create_order_lines.sql`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_order_lines_order_sku` | 한 주문 안에서 같은 판매 단위는 한 줄뿐이다 | `V11__create_order_lines.sql:15` |
| `fk_order_lines_order` | `order_id` → `orders.id` | `V11__create_order_lines.sql:16` |
| `fk_order_lines_sku` | `sku_id` → `skus.id` | `V11__create_order_lines.sql:17` |
| `fk_order_lines_product` | `product_id` → `products.id` | `V11__create_order_lines.sql:18` |
| `fk_order_lines_store` | `store_id` → `stores.id` | `V11__create_order_lines.sql:19` |
| `chk_order_lines_values` | `unit_price >= 0`, `quantity >= 1` | `V11__create_order_lines.sql:20` |

- `product_name`, `option_label`, `unit_price`는 주문할 때의 값을 복사한 것이다(`OrderLine.java:64-73`). 판매자가 나중에 이름이나 가격을 바꿔도 주문 내역은 그대로다.
- `created_at`, `updated_at`이 없다.
- `payment_cancel_id`는 V15가 더한 칸이다(`V15__add_payment_cancel_to_order_lines.sql:2-3`). 결제 후 취소를 토스에 요청할 때 그 항목이 어느 취소 요청에 묶였는지 가리킨다. NULL이 될 수 있고, 이 칸을 채우는 코드는 아직 없다. `status`에는 `ORDERED`, `CANCELED` 말고 `CANCEL_IN_PROGRESS`(취소 중) 값도 있다(`OrderLineStatus.java`). 이 값으로 바꾸는 코드도 아직 없다.

### payments (결제 시도)

만든 곳: `V13__create_payments.sql`, 요청받은 결제 번호 칸은 `V16__add_requested_payment_key_to_payments.sql:1-2`. 한 줄이 결제 시도 한 번이다. 시도마다 토스에 보낼 주문번호를 새로 만든다([ADR 032](../adr/032-결제-시도마다-새-결제사-주문번호를-만들고-결제-표를-따로-둔다.md)).

| 제약·인덱스 | 내용 | 위치 |
|---|---|---|
| `uk_payments_provider_order` | `(provider, provider_order_id)`는 하나뿐이다 | `V13__create_payments.sql:18` |
| `uk_payments_provider_key` | `(provider, payment_key)`는 하나뿐이다. `payment_key`가 NULL인 행끼리는 걸리지 않는다(MySQL 규칙) | `V13__create_payments.sql:19` |
| `fk_payments_order` | `order_id` → `orders.id` | `V13__create_payments.sql:20` |
| `chk_payments_amount` | `amount > 0` | `V13__create_payments.sql:21` |
| `idx_payments_status_requested` | `(status, last_confirm_requested_at)` 인덱스. 상태와 마지막 승인 요청 시각으로 시도를 찾을 때 쓴다 | `V13__create_payments.sql:22` |

- `status`는 `READY`, `IN_PROGRESS`, `DONE`, `FAILED`, `CANCELED` 중 하나다(`PaymentStatus.java`). 지금 코드가 만드는 값은 `READY`뿐이다(`Payment.java`의 생성자). 전이는 [상태 전이도](상태-전이도.md)에 계획으로 적었다.
- `payment_key`(토스가 인증 뒤에 주는 결제 번호)는 승인이 확인된 뒤에만 채우기로 했다. `partial_cancelable`, `authenticated_at`, `last_confirm_requested_at`, `approved_at`도 승인 흐름이 채울 칸이다. 지금은 모두 NULL이다.
- `requested_payment_key`는 V16이 더한 칸이다(`V16__add_requested_payment_key_to_payments.sql:1-2`, `Payment.java`의 `requestedPaymentKey`). 손님이 보낸 결제 번호를 따로 받아 두는 칸이고 유일 제약이 없다. 남의 결제 번호를 자기 주문에 쓰는 것을 막기 위해서이고, 승인이 확인되기 전까지는 이 칸에만 두고 `payment_key`에 넣지 않기로 했다. 이 칸을 채우는 코드는 아직 없어서 지금은 NULL이다([ADR 032 갱신](../adr/032-결제-시도마다-새-결제사-주문번호를-만들고-결제-표를-따로-둔다.md#갱신2026-11-27)).
- `payment_key`와 `requested_payment_key` 칸은 `ascii_bin` 문자 집합이라 대소문자를 구분한다. `provider_order_id`는 영문·숫자·`-`·`_`·`=` 6~64자인지 `Payment` 생성자가 검사한다(`Payment.java`).

### payment_cancels (결제 취소 요청)

만든 곳: `V14__create_payment_cancels.sql`. 한 줄이 토스에 보내는 취소 한 번이다.

| 제약·인덱스 | 내용 | 위치 |
|---|---|---|
| `uk_payment_cancels_idempotency` | `idempotency_key`는 하나뿐이다. 같은 취소를 다시 보낼 때만 같은 키를 쓰고, 새 취소는 새 키를 쓴다 | `V14__create_payment_cancels.sql:15` |
| `fk_payment_cancels_payment` | `payment_id` → `payments.id` | `V14__create_payment_cancels.sql:16` |
| `chk_payment_cancels_amount` | `amount > 0` | `V14__create_payment_cancels.sql:17` |
| `idx_payment_cancels_status_created` | `(status, created_at)` 인덱스 | `V14__create_payment_cancels.sql:18` |

- `status`는 `REQUESTED`, `DONE`, `FAILED` 중 하나다(`PaymentCancelStatus.java`). 지금 코드가 만드는 값은 `REQUESTED`뿐이다(`PaymentCancel.java`의 생성자).
- 취소 사유(`reason`)는 정해 둔 목록의 값이고, "기타"일 때만 `reason_detail`이 필수다(`PaymentCancel.java`, `CancelReason.java`).
- 취소 요청마다 멱등키를 따로 만드는 이유: 토스는 같은 키로 다른 금액의 취소를 보내도 오류 없이 첫 취소의 응답을 돌려줘서 새 취소가 된 것처럼 보이기 때문이다(실험 5의 D-5~D-7, [토스 실제 동작 실험 기록](../toss/토스-실제-동작-실험-기록.md)).

### cart_items (장바구니 항목)

만든 곳: `V12__create_cart_items.sql`.

| 제약 | 내용 | 위치 |
|---|---|---|
| `uk_cart_items_account_sku` | 한 계정의 장바구니에서 같은 판매 단위는 한 행뿐이다 | `V12__create_cart_items.sql:9` |
| `fk_cart_items_account` | `account_id` → `accounts.id` | `V12__create_cart_items.sql:10` |
| `fk_cart_items_sku` | `sku_id` → `skus.id` | `V12__create_cart_items.sql:11` |
| `chk_cart_items_quantity` | `quantity >= 1` | `V12__create_cart_items.sql:12` |

- 수량 상한 100은 DB가 아니라 코드가 막는다(`CartItem.java:15`, `CartService.java:49-53`).

## 알아 둘 것

- 시각 칸은 모두 `DATETIME(6)`이고 코드에서는 `Instant`다(`BaseTimeEntity.java:15-21`).
- 상태 칸(`status`)은 모두 `VARCHAR(20)`에 enum 이름을 그대로 저장한다(예: `Order.java:34-36`).
- 엔티티끼리 객체로 잇는 곳은 `Product`-`Sku`(`Product.java:41-42`)와 `Order`-`OrderLine`(`Order.java:60-61`) 둘뿐이다. 나머지는 번호(`Long`)로만 가리키고 FK는 마이그레이션 SQL이 건다(예: `Store.java:21-22`, `Stock.java:19-20`).
- Hibernate는 테이블을 만들지 않고 엔티티와 테이블이 맞는지만 검사한다(`application.yaml:14`). 이유는 [ADR 006](../adr/006-스키마는-Flyway로-관리한다.md).
