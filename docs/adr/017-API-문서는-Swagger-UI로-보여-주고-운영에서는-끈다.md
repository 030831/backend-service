# ADR 017. API 문서는 Swagger UI로 보여 주고 운영에서는 끈다

- 상태: 채택 (2026-09-24 요청, 2026-09-26 도입, 2026-11-11 운영에서 끔)
- 기준 커밋: `da75902` (main)

## 맥락

API가 늘면서 "어떤 주소에 무엇을 보내면 되는지"를 한눈에 보고 바로 불러 볼 화면이 필요해졌다. 화면(프론트)이 아직 없어서 API를 손으로 불러 보는 도구도 필요했다.

처음에는 운영 서버에서도 이 화면이 열려 있었다. 그러면 로그인하지 않은 누구나 API 전체 목록과 요청 모양을 볼 수 있다.

## 결정

1. springdoc-openapi로 코드에서 API 문서를 만들고 Swagger UI 화면으로 보여 준다. 화면과 문서 주소는 로그인 없이 열리게 한다.
2. Swagger 화면이 `POST`를 보낼 때 CSRF 토큰 헤더를 자동으로 붙이게 설정한다.
3. 운영 프로필에서는 API 문서와 Swagger 화면을 둘 다 끈다.

## 결과

- 로컬에서 `http://localhost:8080/swagger-ui/index.html`을 열면 API 목록이 보이고, 그 화면에서 로그인한 뒤 다른 API를 불러 볼 수 있다.
- 문서가 코드에서 만들어지므로 주소와 요청 칸이 코드와 어긋나지 않는다. 손으로 쓴 [API 명세](../api/00-공통-규칙.md)는 상태 코드별 뜻과 오류 문구처럼 Swagger에 나오지 않는 것을 보탠다.
- 운영 서버에서는 두 주소가 404다. 운영 API를 보려면 로컬에서 띄워야 한다.
- Security 설정에는 두 주소를 로그인 없이 허용하는 줄이 그대로 있다. 운영에서는 기능 자체가 꺼져 있어 허용돼 있어도 응답할 것이 없다.
- 컨트롤러에 문서용 어노테이션(`@Tag`, `@Operation`)을 붙이지 않았다. Swagger 화면의 설명은 메서드 이름과 DTO 모양에서 자동으로 나온 것뿐이다.

## 근거

- 코드
  - 의존성: `build.gradle:24`
  - 문서 제목과 설명: `OpenApiConfig.java:11-17`
  - 두 주소를 로그인 없이 허용: `SecurityConfig.java:45`
  - Swagger 화면의 CSRF 설정: `application.yaml:19-22`
  - 운영에서 끔: `application-prod.yaml:56-60`
- git 기록
  - `a796e8f` (2026-09-26) feat(product): add public product list and detail with paging (Swagger를 함께 넣은 커밋이다. 아래 결정 문서 239줄)
  - `903e688` (2026-11-11) fix: block swagger in prod, reject reused idempotency keys and invalid list input
- 결정 문서
  - `docs-backup/2026-10-20-before-learning/docs/design-decisions.md` 315~320줄: 사용자가 2026-09-24에 요청했다. 쓰는 버전과 허용 주소, CSRF 설정, 로그인 뒤 `GET`을 한 번 보내야 `POST`가 되는 것을 확인한 기록
  - `docs/learning/tasks/8-0-문제점-취약점-수정.md` "고치는 것" 표 1번과 "실행 확인" 표: 운영에서 로그인 없이 API 전체 목록이 보이던 것을 404로 바꿨다. AI 검토로 찾았다(`docs/tasks/D-0-문서화-결정.md` "정한 것" 표)
