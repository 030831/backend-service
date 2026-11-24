# ADR 010. 통합 테스트는 실제 HTTP와 MySQL로 한다

- 상태: 채택 (2026-09-23)
- 기준 커밋: `da75902` (main)

## 맥락

이 프로젝트에서 틀리기 쉬운 곳은 계산 로직이 아니라 "요청이 실제로 왔을 때 벌어지는 일"이다.

- 쿠키와 CSRF 토큰이 맞게 오가는가. 로그인하면 토큰이 바뀌는가.
- Security 필터가 막는 401, 403이 약속한 모양으로 나가는가.
- UNIQUE 제약 위반, CHECK 제약, 행 잠금 대기가 MySQL에서 실제로 그렇게 동작하는가.
- 동시에 온 두 요청 가운데 하나만 성공하는가.

가짜 요청 도구(MockMvc)는 서블릿 컨테이너를 띄우지 않아 오류 재요청과 쿠키 흐름이 실제와 다르다. 메모리 DB(H2)는 잠금, 제약 위반 메시지, 시각 처리 방식이 MySQL과 다르다. 이 차이가 바로 확인하려는 대상이다.

## 결정

통합 테스트는 실제 서버를 임의 포트로 띄우고, 실제 HTTP 요청을 보내고, MySQL 테스트 DB에 저장된 결과를 확인한다.

- 서버: `@SpringBootTest(webEnvironment = RANDOM_PORT)`.
- 요청: JDK의 HTTP 클라이언트에 쿠키 저장소를 붙인 테스트 도구(`TestBrowser`). 브라우저처럼 쿠키를 들고 다니고, CSRF 쿠키를 읽어 헤더에 넣는다.
- DB: 개발 DB와 분리한 `backend_service_test`. 스키마는 운영과 같은 Flyway 파일로 만든다.
- 테스트마다 시작 전과 끝난 뒤에 모든 행을 지운다. 지우기 전에 지금 연결된 DB 이름이 테스트 DB인지 먼저 확인한다.
- 동시성 테스트는 스레드 여러 개를 같은 지점에 세운 뒤 한꺼번에 풀어서, 겹치는 상황을 매번 만든다.

## 결과

- 필터, 컨트롤러, 서비스, DB를 한 번에 지나가는 흐름이 테스트된다.
- 테스트가 느리다. 테스트를 돌리려면 MySQL이 떠 있어야 한다.
- 같은 테스트 DB를 두 곳에서 동시에 쓰면 서로의 행을 지워 거짓 실패가 난다. 한 번에 한 곳에서만 돌려야 한다.
- 테스트가 DB를 비우므로 잘못된 DB에 연결되면 데이터가 사라진다. DB 이름 확인이 그 사고를 막는다.
- CI에서는 GitHub Actions가 MySQL 8.4 컨테이너를 띄워 같은 테스트를 돌린다.
- 정해진 주기로 도는 만료 작업은 테스트 프로필에서 꺼 둔다. 테스트는 서비스를 직접 부르고 현재 시각을 인자로 넘긴다.
- 이 맥에는 Docker가 없어 Testcontainers를 쓰지 않았다. 로컬에 설치한 MySQL의 테스트 DB를 쓴다.

## 근거

- 코드
  - 공통 준비(임의 포트, 테스트 프로필, DB 이름 확인, 행 지우기): `src/test/java/com/hyunjun/backend/support/IntegrationTestSupport.java:23-36`, `IntegrationTestSupport.java:58-73`
  - 테스트 도구(쿠키 저장소, CSRF 헤더): `src/test/java/com/hyunjun/backend/support/TestBrowser.java:23-34`, `TestBrowser.java:40-58`
  - 테스트 DB 설정: `src/test/resources/application-test.yaml:6-13`
  - 동시성 테스트 예: `AccountServiceTest.java:41-92`, `OrderConcurrencyTest.java:29-30`, `OrderStateConcurrencyTest.java:71-72`
  - 만료 작업은 테스트에서 끈다: `OrderExpiryJob.java:14`
  - CI의 MySQL 컨테이너: `.github/workflows/ci.yml:19-33`
- git 기록
  - `b415cc1` (2026-09-23) test(support): add HTTP test browser and integration test base
  - `c8c5573` (2026-11-12) test: share common test helpers and remove duplicated setup
- 결정 문서
  - `docs-backup/2026-10-20-before-learning/docs/design-decisions.md` 156~157줄: 실제 HTTP, CSRF 쿠키를 헤더로, DB 이름 확인 뒤 비우기
  - 같은 문서 160줄: 이 맥에 Docker가 없어 Testcontainers를 쓸 수 없다
  - 같은 문서 178~179줄: 테스트 기반 코드 두 개(`TestBrowser`, `IntegrationTestSupport`)는 AI와 함께 썼고, 시나리오 테스트는 사용자가 직접 쓴다
  - 같은 문서 273줄: 두 곳에서 동시에 돌리면 거짓 실패가 난다
  - 같은 문서 330줄: 시각 처리에서 H2와 MySQL이 달라 드러나지 않았던 결함의 기록
