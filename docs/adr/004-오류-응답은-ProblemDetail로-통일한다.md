# ADR 004. 오류 응답은 ProblemDetail로 통일한다

- 상태: 채택 (2026-09-21. 401·403까지 넓힌 것은 2026-10-03, 500까지 넓힌 것은 2026-11-11)
- 기준 커밋: `da75902` (main)

## 맥락

오류 응답의 모양이 오류 종류마다 다르면 클라이언트가 종류마다 다른 코드를 써야 한다. 이 프로젝트에서 오류가 만들어지는 곳은 세 군데다.

1. 컨트롤러와 서비스가 던지는 예외 (없는 주문, 재고 부족, 입력값 오류)
2. 컨트롤러에 닿기 전에 Spring Security 필터가 막는 경우 (로그인 안 함, 권한 없음, CSRF 토큰 틀림)
3. 아무도 처리하지 못한 예외 (서버 버그)

1번만 처리하면 2번과 3번은 스프링 부트의 기본 오류 JSON으로 나가서 모양이 달라진다.

## 결정

세 군데 모두 ProblemDetail(RFC 9457) 모양으로 응답한다. 모양은 [API 공통 규칙](../api/00-공통-규칙.md#오류-응답)에 있다.

- 업무 예외는 두 부모 클래스로 나눈다. `NotFoundException`을 이으면 404, `ConflictException`을 이으면 409다. 새 예외를 만들 때는 둘 중 하나를 잇기만 하면 된다.
- 입력값 검증 오류(400)는 어느 칸이 틀렸는지 `errors` 목록을 붙인다.
- Security 필터 단계의 401과 403은 전용 처리기 두 개가 같은 모양으로 직접 써 준다.
- 처리하지 못한 예외는 500 "서버 오류가 발생했습니다."로 응답하고, 원래 메시지와 스택은 서버 로그에만 남긴다.

## 결과

- 클라이언트는 어떤 오류든 `status`와 `detail` 두 칸만 읽으면 된다.
- 500 응답에 내부 메시지가 실려 나가지 않는다.
- 예외 클래스가 상태 코드를 정한다. "남의 주문은 403이 아니라 404"처럼 코드를 고를 때 예외의 부모를 고르는 것이 곧 결정이 된다.
- 도메인 객체가 던지는 `IllegalArgumentException`은 400이 아니라 500이 된다. 잘못된 입력은 요청 DTO의 검증에서 400으로 걸러야 하고, 거기를 통과해 도메인까지 온 것은 서버 버그로 본다.
- 주소의 `page`, `size` 검증 오류는 스프링의 기본 처리기가 400으로 응답한다. 이때는 `errors` 목록이 붙지 않는다.

## 근거

- 코드
  - 업무 예외와 500 처리: `GlobalExceptionHandler.java:20-47`
  - 400의 `errors` 목록: `GlobalExceptionHandler.java:49-63`, `FieldErrorResponse.java:3`
  - 부모 예외 둘: `NotFoundException.java:3`, `ConflictException.java:6`
  - 401 처리기: `ProblemDetailAuthenticationEntryPoint.java:23-26`. 403 처리기: `ProblemDetailAccessDeniedHandler.java:25-32`. 둘이 함께 쓰는 쓰기 도구: `ProblemDetailWriter.java:22-34`
  - 처리기 등록: `SecurityConfig.java:55-57`
  - 스프링 기본 오류도 같은 모양으로: `application.yaml:9-11`
  - 테스트: `ErrorResponseIntegrationTest.java:14-100`, `GlobalExceptionHandlerTest.java:12-25`
- git 기록
  - `63759c0` (2026-10-03) feat(security): unify error responses, lock repeated login failures and normalize emails
  - `903e688` (2026-11-11) fix: block swagger in prod, reject reused idempotency keys and invalid list input
- 결정 문서
  - `docs-backup/2026-10-20-before-learning/docs/design-decisions.md` 31줄: "오류 응답은 ProblemDetail 형식으로 통일한다"
  - 같은 문서 194줄: 401·403(CSRF 포함)을 ProblemDetail로 바꾸는 보완 작업
  - `docs/learning/tasks/8-0-문제점-취약점-수정.md` "고치는 것" 표 5번: 내부 버그의 `IllegalArgumentException`이 400으로 나가 서버 오류가 가려지던 것을 500으로 바꿨다
- 출처
  - RFC 9457, Problem Details for HTTP APIs: https://www.rfc-editor.org/rfc/rfc9457 (이 문서를 쓰며 다시 열어 보지 않았다)
