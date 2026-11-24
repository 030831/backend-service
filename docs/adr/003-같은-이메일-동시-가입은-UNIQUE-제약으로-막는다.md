# ADR 003. 같은 이메일 동시 가입은 UNIQUE 제약으로 막는다

- 상태: 채택 (2026-09-21). 가입 기능을 만들 때 처음부터 넣은 설계다
- 기준 커밋: `da75902` (main)

## 맥락

이메일은 계정마다 하나여야 한다. 가입할 때 "이 이메일이 이미 있는지 조회하고, 없으면 저장"하는 코드만으로는 이 규칙을 지킬 수 없다.

같은 이메일로 가입 요청 두 개가 거의 동시에 오면 이렇게 된다.

```text
요청 A: 이메일 조회 → 없음
요청 B: 이메일 조회 → 없음        (A가 아직 저장하기 전이다)
요청 A: 저장 → 성공
요청 B: 저장 → 성공               (같은 이메일의 계정이 둘이 된다)
```

가입 버튼을 두 번 누르거나 네트워크 재전송이 겹치면 실제로 생길 수 있는 순서다. 조회와 저장 사이의 틈은 애플리케이션 코드로는 없앨 수 없다.

## 결정

DB의 UNIQUE 제약을 마지막 방어선으로 둔다.

1. `accounts.email`에 UNIQUE 제약(`uk_accounts_email`)을 건다. 닉네임(`uk_accounts_nickname`)도 같다.
2. 가입 서비스는 먼저 조회로 중복을 검사한다. 평소의 중복 가입은 여기서 걸러진다.
3. 조회를 통과한 뒤 저장할 때 DB가 제약 위반으로 거절하면, 그 예외를 잡아 "이미 사용 중인 이메일입니다."(409)로 바꾼다. 어느 제약에 걸렸는지는 제약 이름으로 가린다.
4. 저장은 `save`가 아니라 `saveAndFlush`로 한다. INSERT를 그 자리에서 실행해야 제약 위반 예외를 `try` 안에서 잡을 수 있다.

## 결과

- 동시에 온 두 요청 가운데 하나만 저장되고, 다른 하나는 평소의 중복 가입과 똑같은 409 응답을 받는다. 500이 나가지 않는다.
- 조회(2번)는 없어도 규칙은 지켜진다. 그래도 남겨 둔 것은 평소의 중복을 DB 예외 없이 걸러내기 위해서다.
- 제약 이름(`uk_accounts_email`)이 코드와 마이그레이션 양쪽에 문자열로 있다. 한쪽 이름을 바꾸면 다른 쪽도 바꿔야 한다. 이름이 어긋나면 409가 아니라 500이 된다.
- 이 방식(먼저 조회 → 저장 → 제약 위반을 업무 예외로 바꾸기)을 뒤의 기능에서도 그대로 쓴다: 입점 신청([ADR 008](008-심사-중인-입점-신청은-계정당-한-건으로-막는다.md)), 주문 멱등키([ADR 015](015-멱등키로-주문을-한-번만-만든다.md)).
- 테스트는 실제 MySQL에서 두 스레드를 같은 지점에 세운 뒤 동시에 저장하게 해서, 위 그림의 순서를 매번 재현한다. 한 건만 저장되고 다른 한 건은 UNIQUE 위반을 바꾼 중복 예외인지 확인한다.

## 근거

- 코드
  - UNIQUE 제약: `V1__create_accounts.sql:9-10`
  - 먼저 조회: `AccountService.java:30-36`
  - `saveAndFlush`와 예외 잡기: `AccountService.java:40-44`
  - 제약 이름으로 예외 바꾸기: `AccountService.java:70-80`, `ConstraintViolations.java:10-28`
  - 409로 응답: `DuplicateAccountException.java:5`(`ConflictException`을 잇는다), `GlobalExceptionHandler.java:20-23`
  - 테스트: `src/test/java/com/hyunjun/backend/account/service/AccountServiceTest.java:41-92`. 두 스레드를 세우는 지점은 44~53줄, 확인은 77~86줄
- git 기록
  - `9ef679f` (2026-09-21) feat(account): add signup API with duplicate email and nickname check
  - `3e5da37` (2026-09-21) test(account): verify concurrent signup with same email on MySQL test DB
- 결정 문서
  - `docs/tasks/D-0-문서화-결정.md` "정한 것" 표: 같은 이메일 동시 가입은 처음부터 넣은 설계이므로 ADR에 쓴다
  - `docs-backup/2026-10-20-before-learning/docs/design-decisions.md` 35줄: 동시 가입 테스트가 통과했다(2026-09-21)

제약 이름을 찾는 `ConstraintViolations`는 처음에는 가입 서비스 안에 있던 코드를 나중에(`90acd03`, 2026-11-11) 여러 서비스가 함께 쓰도록 꺼낸 것이다. 위 줄 번호는 기준 커밋의 것이다.
