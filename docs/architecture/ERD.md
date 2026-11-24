# ERD

- 기준 커밋: `da75902` (main)
- 원본: `src/main/resources/db/migration/`의 Flyway 마이그레이션 V1~V12. 이 문서는 그 파일을 읽어 손으로 옮긴 것이다. 둘이 다르면 마이그레이션이 맞다.
- 테이블은 10개다. 구현 전인 결제 테이블(`payments`, `payment_cancels`)은 넣지 않았다. 계획은 [ADR 032](../adr/032-결제-시도마다-새-결제사-주문번호를-만들고-결제-표를-따로-둔다.md)에 있다.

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

- `product_name`, `option_label`, `unit_price`는 주문할 때의 값을 복사한 것이다(`OrderLine.java:62-71`). 판매자가 나중에 이름이나 가격을 바꿔도 주문 내역은 그대로다.
- `created_at`, `updated_at`이 없다.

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
