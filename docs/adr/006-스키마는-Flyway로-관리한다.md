# ADR 006. 스키마는 Flyway로 관리한다

- 상태: 채택 (2026-09-22)
- 기준 커밋: `da75902` (main)

## 맥락

처음에는 Hibernate가 엔티티를 보고 테이블을 만들었다(`ddl-auto`). 이 방식은 빠르지만 문제가 있다.

- 테이블이 언제 어떻게 바뀌었는지 기록이 남지 않는다.
- 개발 DB, 테스트 DB, 운영 DB가 서로 같은 모양이라는 보장이 없다.
- 운영 DB를 Hibernate가 알아서 바꾸게 둘 수 없다. 칸을 지우거나 데이터를 옮기는 일은 Hibernate가 해 주지 않는다.
- CHECK 제약이나 이름을 붙인 UNIQUE 제약처럼 엔티티만으로는 정하기 어려운 것이 있다.

## 결정

테이블은 SQL 파일로 만들고 Flyway가 순서대로 적용한다. Hibernate는 만들지 않고 검사만 한다.

- 변경마다 `src/main/resources/db/migration/`에 `V번호__설명.sql` 파일을 하나 더한다. 기준 커밋에는 V1부터 V12까지 있다.
- 앱이 시작될 때 Flyway가 아직 적용하지 않은 파일을 번호 순으로 실행한다.
- Hibernate는 `ddl-auto: validate`로 둔다. 엔티티와 테이블이 맞지 않으면 앱이 뜨지 않는다.
- FK, UNIQUE, CHECK 제약은 SQL에 이름을 붙여 직접 쓴다.

## 결과

- 스키마의 변경 이력이 git에 남는다. [ERD](../architecture/ERD.md)도 이 파일들에서 만든다.
- 개발, 테스트, CI, 운영 DB가 같은 파일로 만들어진다.
- 이미 적용한 파일은 고치면 안 된다. 고치면 체크섬이 달라져 앱이 뜨지 않는다. 바꿀 것이 있으면 새 번호의 파일을 더한다(예: V4와 V9는 `ALTER TABLE`이다).
- 엔티티를 바꿀 때 SQL 파일도 함께 써야 한다. 한쪽만 바꾸면 `validate`가 시작할 때 잡아 준다. 다만 `validate`는 엔티티에 있는 칸이 테이블에 있는지만 본다. 테이블에만 있는 칸은 검사하지 않는다.
- 엔티티끼리 객체로 잇지 않고 번호로만 가리키는 관계의 FK도 SQL이 건다.
- 운영 설정은 이미 적용한 파일이 바뀌었는지 검사하게 하고, 모든 테이블을 지우는 `flyway clean`을 막아 둔다.

## 근거

- 코드
  - 마이그레이션 파일(기준 커밋에서 12개): `src/main/resources/db/migration/V1__create_accounts.sql` ~ `V12__create_cart_items.sql`
  - Hibernate는 검사만: `application.yaml:12-14`
  - 의존성: `build.gradle:25-26`(커밋 `f8e2fb3` 기준)
  - 운영 설정(체크섬 검사, clean 금지): `application-prod.yaml:13-18`
  - 번호로만 가리키는 관계의 FK 예: `V5__create_stores.sql:8`과 `Store.java:21-22`
  - 이름 붙인 CHECK 제약 예: `V8__create_stocks.sql:9`, `V10__create_orders.sql:26-29`
- git 기록
  - `d69861a` (2026-09-22) chore(db): manage schema with Flyway starting from accounts table
- 결정 문서
  - `docs-backup/2026-10-20-before-learning/docs/design-decisions.md` 72~75줄: Flyway를 지금 도입하기로 함(2026-09-22 사용자 결정)
  - 같은 문서 321~322줄: 적용한 파일을 고쳐 체크섬이 어긋났던 일, `validate`가 테이블에만 있는 칸을 검사하지 않아 놓친 일의 기록
