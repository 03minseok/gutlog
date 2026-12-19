# 보호자-환자 연결 진행 노트

기능 목록은 [features.json](features.json)에 있다.

## 작성 규칙
- 세션을 시작할 때 이 노트의 마지막 기록과 `features.json`에서 `passes: false`인 첫 항목을 확인한다.
- 한 세션에는 한 항목만 진행한다.
- 완료 조건을 모두 직접 확인한 항목만 `passes: true`로 바꾼다.
- 개발자가 답한 미정 질문은 질문 번호와 함께 "결정한 것"에 적는다.
- 새 세션 기록은 "세션 기록"의 맨 아래에 추가한다.
- features.json에서는 `passes`만 바꾼다. 항목이나 완료 조건은 고치거나 지우지 않는다. 바꿔야 하면 개발자에게 제안한다.
- "브라우저 확인"은 실제 사용자처럼 화면을 열고 눌러서 확인한다. 확인한 절차(어떤 계정으로, 어디를 눌러서, 무엇을 봤는지)를 세션 기록의 "한 일"에 적은 뒤에만 `passes: true`로 바꾼다.

## 세션 기록 형식

```markdown
### YYYY-MM-DD · G00 항목 이름

**한 일**
-

**결정한 것**
-

**다음 할 일**
-
```

## 세션 기록

### 2026-11-21 · G01 ERD·API 명세 확정(개발자 확인)

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다.
- Q1~Q15의 답을 아래에 기록했다.
- 현재 엔티티 코드를 기준으로 [design.md](design.md)에 ERD, API 목록, 동작 규칙을 작성했다.
- CLAUDE.md 추가 규칙과 features.json 완료 조건 변경안을 design.md 6·7장에 적어 개발자에게 제안했다.
- 개발자가 design.md의 ERD·API 목록과 C1~C6을 확인했다.
- 개발자 승인에 따라 features.json의 G04·G14·G19에 완료 조건을 하나씩 추가했다.
- 완료 조건을 모두 확인해 G01을 `passes: true`로 바꿨다.

**결정한 것**
- Q1: 보호자 API는 별도 경로 `/api/guardian/patients/{patientId}/...`로 둔다.
- Q2: 현재 연결과 해제 이력은 두 테이블로 나눈다.
- Q3: 이력에는 연결·해제 시각과 해제한 사람만 남긴다. 공개 범위 변경은 남기지 않는다.
- Q4: 초대 코드는 6자리 영문 대문자+숫자다. 보호자가 3번 틀리면 1분 동안 막고 "1분 뒤 다시 시도"를 안내한다(429).
- Q5: 코드는 원문으로 저장한다.
- Q6: 없는·만료된·사용된 코드는 구분 없이 404, 개수 초과와 이미 연결된 경우는 409다.
- Q7: 보호자가 연결된 환자는 코드를 발급할 수 없고, 해제한 뒤에 가능하다(409).
- Q8: 공개 범위는 전부 비공개로 시작하고, 재연결하면 초기화한다.
- Q9: 비공개·권한 없는 요청은 모두 404로 통일한다. 비공개 종류의 기간 조회도 404다.
- Q10: 보호자가 자기 기록 API를 호출하면 404다. 기존 보호자 계정의 기록은 신경 쓰지 않는다.
- Q11: 복약 "수정 가능"은 복용 체크와 내 약 등록·수정·중단까지 모두 포함한다.
- Q12: "보기만"이면 입력 화면에 들어갈 수 없으니 자동완성도 안 보인다. 보호자가 입력한 음식은 환자의 음식 목록에 쌓인다.
- Q13: "보호자 작성" 표시는 마지막으로 저장한 사람 기준이다.
- Q14: 표시 문구는 "보호자 작성"만 쓰고, 해제 후에도 유지한다.
- Q15: 보호자에게는 환자 닉네임만 보인다.
- C1: 3번째 오답의 응답부터 429로 1분 막는다. 1분이 지나거나 연결에 성공하면 횟수는 0이 된다.
- C2: 서버가 코드의 앞뒤 공백을 지우고 대문자로 바꾼 뒤 검사한다. 6자리 형식이 아니면 400이고 실패 횟수에 넣지 않는다.
- C3: 약 등록·수정은 내 약 목록에 "보호자 작성"으로 표시한다. 중단한 약은 목록에서 사라지므로 표시하지 않는다.
- C4: 환자 쪽 API 경로는 `/api/my-guardian`이다.
- C5: 환자에게는 보호자 닉네임이 보인다.
- C6: 식사·배변·체중·수면은 나중에 저장한 값이 남는다. 내 약도 나중 저장이 남되, 일정이 갈라지지 않게 행 잠금으로 한 명씩 처리한다. 수정 화면을 연 뒤 다른 사람이 고쳤는지 검사하는 409(낙관적 잠금)는 넣지 않는다.

**다음 할 일**
- 개발자가 design.md 6장의 "보호자 연결" 규칙을 CLAUDE.md에 반영할지 정한다. (429는 반영됨)
- 다음 세션은 G02(연결·초대 코드·공개 범위·해제 이력의 엔티티와 리포지토리)를 진행한다.

### 2026-11-24 · G02 연결·초대 코드·공개 범위·해제 이력의 엔티티와 리포지토리

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다.
- `com.gutlog.domain.guardian`에 엔티티 `GuardianLink`, `GuardianLinkHistory`, `GuardianInviteCode`, `GuardianCodeAttempt`와 enum `GuardianAccess`, 리포지토리 4개를 만들었다.
- 리포지토리 테스트 17개와 코드 만료 판단 단위 테스트 1개를 작성했다. 저장·조회, 공개 범위 기본값 `PRIVATE`, 유니크 4개(연결 `patient_id`, 코드 `patient_id`·`code`, 시도 `guardian_id`), 보호자 1명–환자 2명 연결 허용, 재발급 후 이전 코드 무효, 해제 후 재연결과 이력 유지를 확인했다.
- `./gradlew test` 통과를 확인했다.
- 기동 확인: 실행 중이던 개발 서버를 개발자 승인 후 종료하고, `data/gutlog.mv.db`를 백업한 뒤 `./gradlew bootRun`으로 띄웠다. 기존 파일 DB에서 새 테이블 4개, 유니크 4개, 인덱스 3개, FK 7개가 생성되고 `Started GutlogApplication`이 찍혔다. `/v3/api-docs`는 200, 토큰 없는 `/api/record/meal`은 401이었다. 확인 후 띄운 서버는 종료했다.

**결정한 것**
- 계획 확인(개발자): 패키지 `com.gutlog.domain.guardian`, enum `GuardianAccess`, `guardian_link.guardian_id`·이력의 `patient_id`·`guardian_id` 인덱스, 이력의 `disconnected_by_id` NOT NULL.
- 실패 횟수 증가·차단·초기화 메서드는 G04에서 규칙과 함께 만든다. 비관적 잠금 쿼리도 G04에서 추가한다.
- 보호자의 연결 목록은 연결 시각 순, 같으면 id 순이다(`findAllByGuardianIdOrderByConnectedAtAscIdAsc`).

**다음 할 일**
- 다음 세션은 G03(환자의 초대 코드 발급·재발급)을 진행한다.
- 개발 서버는 꺼진 상태다. 필요하면 개발자가 다시 띄운다.

### 2026-11-24 · G03 환자의 초대 코드 발급·재발급

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (408개)
- 계획을 개발자에게 확인받고 뼈대를 만들었다.
  - `MyGuardianController`: `GET`·`POST /api/my-guardian/invite-code`
  - `InviteCodeResponse(code, expiresAt)`
  - `GuardianInviteCodeService`, `InviteCodeGenerator` (본문은 TODO)
  - `ErrorCode`: `GUARDIAN_LINK_NOT_FOUND`(404, G001), `GUARDIAN_ALREADY_LINKED`(409, G002)
- 테스트 28개를 작성했다.
  - `MyGuardianInviteCodeTest`: 발급 시 만료 10분 뒤, 재발급 시 이전 코드 무효, 만료 후 재발급, 만료 경계(9분 59초 보임·10분 null), GUARDIAN·OTHER 404, 토큰 없음 401, Q7(연결 시 409, 연결 삭제 후 발급), 동시 요청(첫 발급·재발급 각 5회 반복)
  - `MyGuardianInviteCodeCollisionTest`: 생성기를 가짜로 바꿔 다른 환자 코드·다른 환자의 만료된 코드·자기 이전 코드와 겹치면 다시 만드는지 확인
  - `InviteCodeGeneratorTest`: 형식(6자리 영문 대문자+숫자)과 매번 같은 값이 아닌지
- `./gradlew test` 결과: 기존 408개 통과. 새 테스트는 토큰 없음 401 1개만 통과하고 27개는 TODO 때문에 실패한다(예상대로).

**결정한 것**
- 역할 불일치 404는 `GUARDIAN_LINK_NOT_FOUND`를 쓴다. ErrorCode는 이번에 쓰는 2개만 추가하고 나머지는 해당 항목에서 추가한다.
- GET `/api/my-guardian/invite-code`도 G03에 포함한다. 유효한 코드가 없으면 `null`이다.
- 코드 겹침 확인은 다른 환자의 만료된 코드와 자기 이전 코드도 포함한다. 서비스는 `InviteCodeGenerator.generate()`로만 코드를 만든다.
- 같은 환자의 동시 발급: 진 요청은 409(`DataIntegrityViolationException` 공통 처리)여도 된다. 500은 안 되고 코드는 1개만 남아야 한다. 잠금은 넣지 않는다.

**개발자 구현 대기**
- `InviteCodeGenerator.generate()` — design.md 4.1
- `GuardianInviteCodeService.getInviteCode(userId)` — design.md 3.1
- `GuardianInviteCodeService.issueInviteCode(userId)` — design.md 3.1, 4.1, Q7

**다음 할 일**
- 개발자가 위 3개 메서드를 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G03 `passes: true`, 커밋)

### 2026-11-25 · G03 환자의 초대 코드 발급·재발급 (리뷰)

**한 일**
- 개발자가 `InviteCodeGenerator.generate()`, `GuardianInviteCodeService.getInviteCode()`·`issueInviteCode()`를 구현했다.
- 개발자 요청에 따라 서비스 메서드 위에 역할을 한 줄로 적었다. (backend/CLAUDE.md "서비스 로직 위에는 해당 메서드가 어떤 역할을 하는지 간단하게 적는다")
- 리뷰에서 힌트로 짚은 것과 개발자가 고친 것:
  - 코드가 없을 때 `orElseThrow`로 404 → `null`을 돌려주도록 (design 3.1)
  - `LocalDateTime.now()` → `Clock` 기준 (design 4.1)
  - `fromEntity(null)` NPE → `Optional.map`
  - 발급한 코드를 저장하지 않음 → 없으면 `create` 후 저장, 있으면 `reissue` (design 2장)
  - 코드 겹침 확인 누락, 이후 반복 조건이 거꾸로라 무한 루프 → `existsByCode`로 겹칠 때만 다시 만들기 (design 4.1)
- `./gradlew test --rerun` 통과: 기존 408개, G03 28개 모두 통과했다.
- 완료 조건(만료 10분, 재발급 시 이전 코드 무효, PATIENT 외 404, Q7, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G03을 `passes: true`로 바꿨다.

**결정한 것**
- 남은 다듬을 거리(`orElse` → `orElseGet`, `map` 안의 `reissue`, `expiredAt` 이름)는 개발자 판단으로 그대로 둔다. 동작에는 영향이 없다.

**다음 할 일**
- 다음 세션은 G04(보호자의 코드 입력으로 연결)를 진행한다. design.md 4.2 순서, 5.1(실패 횟수 롤백), 5.2(보호자 행 비관적 잠금)를 함께 본다.

### 2026-11-25 · G04 보호자의 코드 입력으로 연결

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (436개)
- 계획을 개발자에게 확인받고 뼈대를 만들었다.
  - `GuardianPatientController`: `POST /api/guardian/patients` (목록 조회·해제는 G05)
  - `ConnectPatientRequest(code)`: 생성자에서 앞뒤 공백 제거·대문자 변환 후 `@NotBlank`·`@Pattern("^[A-Z0-9]{6}$")` 검사 (C2)
  - `GuardianPatientResponse(patientId, nickname, connectedAt, access)`, `GuardianAccessResponse(meal, bowel, medication, weight, sleep)`
  - `ConnectResult`: 트랜잭션 결과(성공 응답 또는 ErrorCode)
  - `GuardianConnectService`(트랜잭션 없음, 커밋 뒤 예외) / `GuardianConnectProcessor`(`@Transactional`, 결과만 반환) (본문은 TODO)
  - `GuardianCodeAttempt`: `MAX_FAIL_COUNT = 3`, `BLOCK_MINUTES = 1`, `isBlocked`·`recordFailure`·`reset` (본문은 TODO)
  - 잠금 조회: `UserRepository.findByIdForUpdate`, `GuardianInviteCodeRepository.findByCodeForUpdate` (`@Lock(PESSIMISTIC_WRITE)` + `@Query`)
  - `ErrorCode`: `INVITE_CODE_NOT_FOUND`(404, G003), `INVITE_CODE_BLOCKED`(429, G004), `GUARDIAN_PATIENT_LIMIT`(409, G005), `PATIENT_ALREADY_LINKED`(409, G006)
- 테스트 42개를 작성했다.
  - `GuardianConnectTest`: 연결 성공(응답·공개 범위 전부 PRIVATE·코드 삭제), 같은 코드 재사용 404, 공백·소문자 정규화, 재발급 전 코드 404, 보호자당 2명, 형식 오류 400(실패 횟수 미포함), 만료 경계(9분 59초 성공·10분 404), PATIENT·OTHER 404, 토큰 없음 401, 환자 이미 연결 409, 3번째 환자 409(코드 미확인·횟수 미포함), 3번째 오답 429, 실패 횟수·차단 시각 DB 유지(5.1), 차단 중 맞는 코드도 429, 차단 경계(59초 429·1분 성공), 차단 후 0부터 다시 셈, 성공 시 초기화, 보호자별 횟수, 동시성(보호자 5명이 같은 코드 → 연결 1개, 한 보호자가 코드 3개 → 연결 2개, 각 3회 반복)
  - `GuardianCodeAttemptTest`: 초기 상태, 1·2번째 실패, 3번째 실패 시 1분 차단, 차단 경계, 초기화
  - `UserRepositoryTest`, `GuardianInviteCodeRepositoryTest`: 잠금 조회 메서드 각 1개
- `./gradlew test --rerun` 결과: 기존 436개 통과. 새 테스트는 형식 오류 400, 토큰 없음 401, 잠금 조회 리포지토리 테스트 11개만 통과하고 31개는 TODO 때문에 실패한다(예상대로).

**결정한 것**
- 5.1 처리 구조는 두 클래스로 나눈다. `GuardianConnectProcessor`(트랜잭션 안, 결과만 반환)와 `GuardianConnectService`(트랜잭션 밖, 커밋 뒤 예외).
- `GuardianCodeAttempt`의 실패 기록·차단 판단·초기화 메서드는 개발자가 직접 구현한다.
- 4.2의 6단계(환자가 이미 연결됨) 409는 실패 횟수에 넣지 않는다. 유효한 코드를 넣었기 때문이다.
- 역할 불일치 404는 G03과 같이 `GUARDIAN_LINK_NOT_FOUND`를 쓴다.
- 형식 오류 문구: 빈 값 "초대 코드를 입력해주세요.", 형식 "초대 코드는 영문 대문자와 숫자 6자리입니다."
- 개발자 요청에 따라 `process()`의 리뷰 지적 3개(4단계 ErrorCode `GUARDIAN_PATIENT_LIMIT`, 6단계 ErrorCode `PATIENT_ALREADY_LINKED`, 3번째 오답 429)는 Claude가 고치고 단계별 한 줄 주석을 달았다.

**개발자 구현 대기**
- `GuardianCodeAttempt.isBlocked(now)` — design.md 1장 C1, 4.2의 3단계
- `GuardianCodeAttempt.recordFailure(now)` — design.md 1장 C1, 4.2의 5단계
- `GuardianCodeAttempt.reset()` — design.md 1장 C1, 4.2의 7단계
- `GuardianConnectProcessor.process(guardianId, code)` — design.md 4.2, 5.1, 5.2, C1, Q6, Q8
- `GuardianConnectService.connect(userId, code)` — design.md 3.2, 5.1

**다음 할 일**
- 개발자가 위 5개 메서드를 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G04 `passes: true`, 커밋)

### 2026-11-26 · G04 보호자의 코드 입력으로 연결 (리뷰)

**한 일**
- 개발자가 `GuardianCodeAttempt.isBlocked()`·`recordFailure()`·`reset()`, `GuardianConnectProcessor.process()`, `GuardianConnectService.connect()`를 구현했다.
- 리뷰에서 짚은 것과 고친 것:
  - `isBlocked`: `blockedUntil`이 null일 때 NPE, 횟수(`failCount > 3`)로 차단을 판단함 → 시각만으로 판단 (C1)
  - "1분이 지나면 0부터"가 없음 → `isBlocked` 안에서 초기화했다가 1·2번째 실패도 지워지는 문제 → `recordFailure`에서 차단이 끝난 뒤에만 초기화. `isAfter`로 정확히 1분째가 빠지는 경계 → `isEqual || isAfter` (C1)
  - `process`: 만료 `filter` 조건이 거꾸로, `findByCode` → `findByCodeForUpdate` (4.2의 5단계, 5.2), 새 시도 행 미저장, 차단 확인이 코드 조회 뒤에 있음 → 4.2 순서대로, 4단계(개수)·6단계(환자 이미 연결)·코드 삭제·`return` 누락
  - 개발자 요청으로 Claude가 고친 것: 4단계 ErrorCode `GUARDIAN_PATIENT_LIMIT`, 6단계 ErrorCode `PATIENT_ALREADY_LINKED`, 3번째 오답 429, `process()` 단계별 한 줄 주석
- `./gradlew test --rerun` 통과: 478개 (기존 436개, G04 42개) 모두 통과했다.
- 완료 조건(유효 코드 연결·재사용 불가, 만료·역할 404, 환자당 1명·보호자당 2명, 동시성 2종, 3번 실패 429·1분 뒤 재입력, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G04를 `passes: true`로 바꿨다.

**결정한 것**
- 처음 조회·역할·개수(4단계)·환자 연결(6단계) 실패는 지킬 변경이 없어 트랜잭션 안에서 예외를 던져도 된다. 실패 횟수를 바꾸는 5단계만 `ConnectResult`로 돌려준다. (5.1)
- 남은 다듬을 거리(`MAX_GUARDIAN_COUNT` 이름·`static`, `findAll().size()` → `countByGuardianId`, `orElse` → `orElseGet`)는 그대로 둔다. 동작에는 영향이 없다.

**다음 할 일**
- 다음 세션은 G05(연결 조회와 해제, 해제 이력 저장)를 진행한다.

### 2026-11-28 · G05 연결 조회와 해제, 해제 이력 저장

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (478개)
- 계획을 개발자에게 확인받고 뼈대를 만들었다.
  - `MyGuardianController`: `GET`·`DELETE /api/my-guardian`
  - `GuardianPatientController`: `GET /api/guardian/patients`, `DELETE /api/guardian/patients/{patientId}`
  - `MyGuardianResponse(guardianNickname, connectedAt, access)` (보호자 쪽 목록은 기존 `GuardianPatientResponse`)
  - `GuardianLinkService` (메서드 4개, 본문은 TODO)
  - 잠금 조회: `GuardianLinkRepository.findByPatientIdForUpdate` (`@Lock(PESSIMISTIC_WRITE)` + `@Query`)
  - 새 ErrorCode는 없다. 역할 불일치·연결 없음은 `GUARDIAN_LINK_NOT_FOUND`(404)다.
- 테스트 35개를 작성했다.
  - `GuardianLinkTest`: 조회(환자 null·보호자 정보, 보호자 빈 배열·연결 순서, 남의 연결 안 보임), 역할 404(GET·DELETE 양쪽, 연결된 환자가 보호자 쪽 해제를 불러도 404), 토큰 없음 401, 환자 해제(data null, 연결 삭제, 이력의 연결·해제 시각·해제한 사람, 양쪽에서 사라짐, 다른 환자 유지, 연결 없음 404, 두 번째 404), 보호자 해제(같은 확인, 제3자·미연결·없는 id·환자 아닌 id 404), 재연결(해제 뒤 코드 발급 가능 Q7, 같은·다른 보호자와 재연결, 이력 2줄, 2명 제한 풀림), 동시 해제(환자+보호자 5회, 환자 2번+보호자 2번 3회 → 200 1개·나머지 404·이력 1줄)
  - `GuardianLinkRepositoryTest`: 잠금 조회 1개
- `./gradlew test --rerun` 결과: 513개 중 480개 통과. 기존 478개와 잠금 조회 리포지토리 테스트, 토큰 없음 401이 통과하고, 33개는 TODO 때문에 500이 나서 실패한다(예상대로).

**결정한 것**
- 동시 해제(개발자): 연결 행을 `PESSIMISTIC_WRITE`로 잠근다. 늦은 요청은 기다렸다가 연결이 없어 404다. 잠그지 않으면 늦은 쪽 DELETE가 0줄이 되어 Hibernate 충돌 예외로 500이 난다.
- 서비스는 `GuardianLinkService` 하나로 둔다(개발자). 메서드 역할 주석은 개발자가 단다.
- 해제 응답 `data`는 `null`이다. 해제 시각은 `Clock` 기준이다.

**개발자 구현 대기**
- `GuardianLinkService.getMyGuardian(userId)` — design.md 3.1, C5
- `GuardianLinkService.disconnectMyGuardian(userId)` — design.md 2장(guardian_link_history), 3.1, Q2, Q3
- `GuardianLinkService.getPatients(userId)` — design.md 3.2, Q15
- `GuardianLinkService.disconnectPatient(userId, patientId)` — design.md 2장(guardian_link_history), 3.2, Q2, Q3, Q9

**다음 할 일**
- 개발자가 위 4개 메서드를 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G05 `passes: true`, 커밋)

### 2026-11-28 · G05 연결 조회와 해제, 해제 이력 저장 (리뷰)

**한 일**
- 개발자가 `GuardianLinkService.getMyGuardian()`·`disconnectMyGuardian()`·`getPatients()`·`disconnectPatient()`를 구현했다. 보호자 쪽 잠금 조회 `GuardianLinkRepository.findByPatientIdAndGuardianIdForUpdate`도 개발자가 추가했다.
- 리뷰에서 짚은 것과 개발자가 고친 것:
  - `disconnectMyGuardian`: 이력만 저장하고 연결을 지우지 않음 → `delete` 추가 (2장)
  - `disconnectPatient`: 환자 id로만 찾아 제3자도 해제됨 → 환자·보호자로 찾기. 잠금 없는 조회로 바뀌어 동시 해제가 500 → 보호자 쪽도 잠금 조회 (G05 결정). `@Param` 오타(`parientId`)로 500 → 수정
  - `getMyGuardian`: 연결이 없을 때 404 → `map(...).orElse(null)` (3.1). 개발자 요청으로 예시 코드를 보여줬다
  - 역할 확인 누락(`getMyGuardian`·`getPatients`·`disconnectPatient`) → 요청한 사람의 역할 확인, 불일치는 `GUARDIAN_LINK_NOT_FOUND` (3.1, 3.2)
  - 경로 `patientId`가 없는 사용자일 때 "사용자를 찾을 수 없습니다." → `GUARDIAN_LINK_NOT_FOUND`로 통일 (Q9)
- `./gradlew test --rerun` 통과: 513개 (기존 478개, G05 35개) 모두 통과했다.
- 완료 조건(환자·보호자 각자 조회, 양쪽 해제와 제3자 404, 해제 후 이력과 재연결, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G05를 `passes: true`로 바꿨다.

**결정한 것**
- 남은 다듬을 거리는 그대로 둔다. 동작에는 영향이 없다.
  - `disconnectPatient`의 `patient` 조회와 역할 확인: 잠금 조회가 이미 걸러 준다
  - `findByPatientIdAndGuardianIdForUpdate` 설명 주석

**다음 할 일**
- 다음 세션은 G06(환자의 기록 종류별 공개 범위 조회·변경)을 진행한다. Q8(연결·재연결 시 전부 비공개)과 3.1의 `PUT /api/my-guardian/access`를 함께 본다.

### 2026-12-01 · G06 환자의 기록 종류별 공개 범위 조회·변경

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (513개)
- 계획을 개발자에게 확인받고 뼈대를 만들었다.
  - 조회는 새 API 없이 기존 `GET /api/my-guardian`(환자)·`GET /api/guardian/patients`(보호자)의 `access`로 한다. (3.1에 별도 조회 API가 없다)
  - `MyGuardianController`: `PUT /api/my-guardian/access` (응답 `data`는 `GuardianAccessResponse`)
  - `UpdateGuardianAccessRequest(meal, bowel, medication, weight, sleep)`: 5개 모두 `@NotNull`. 목록에 없는 값은 기존 예외 처리로 400
  - `GuardianLinkService.updateAccess(userId, request)` (본문은 TODO)
  - 새 ErrorCode는 없다. 역할 불일치·연결 없음은 `GUARDIAN_LINK_NOT_FOUND`(404)다.
- 테스트 61개를 작성했다. (`GuardianAccessTest`)
  - 변경과 조회: 5종 × 3단계(나머지 4종은 다른 값으로 두고 확인), 섞인 값, 여러 번 바꾸면 마지막 값, 같은 값 다시 보내기, 다른 환자 그대로, 연결 시각·보호자 그대로. 응답·환자 조회·보호자 조회·DB를 모두 확인한다
  - 거부: 미연결 환자, 다른 환자만 연결된 경우, 환자·보호자 해제 후, 연결된 보호자·미연결 보호자·OTHER 404, 토큰 없음 401
  - 입력 오류 400: 종류별 누락(문구 확인), null, 잘못된 값(`ADMIN`·`view`·`Edit`·`HIDDEN`·빈 문자열), 빈 객체, 본문 없음·깨진 JSON, 문자열 아닌 값. 400 뒤에도 저장된 값은 그대로
  - Q8: 처음 연결 전부 PRIVATE, 환자·보호자 해제 후 같은 보호자와 재연결, 다른 보호자와 연결, 재연결 후 다시 변경
  - 동시 요청: 변경+보호자 해제(5회), 변경+환자 해제(3회) → 해제 200·변경 200 또는 404·연결 없음·이력 1줄. 변경 2개 동시(3회) → 둘 다 200, 둘 중 하나의 값이 5종 그대로
- `./gradlew test --rerun` 결과: 574개 중 515개 통과. 기존 513개와 토큰 없음 401, 처음 연결 전부 PRIVATE가 통과하고, 59개는 TODO 때문에 500이 나서 실패한다(예상대로). 입력 오류 테스트도 `@BeforeEach`에서 변경 API를 부르므로 지금은 함께 실패한다.

**결정한 것**
- 동시 변경·해제(개발자): 연결 행을 기존 `findByPatientIdForUpdate`로 잠근다. 늦은 변경은 기다렸다가 연결이 없어 404다. 잠그지 않으면 이미 지운 행을 고치게 되어 500이 난다.
- 서비스는 G05와 같이 `GuardianLinkService`에 둔다.

**개발자 구현 대기**
- `GuardianLinkService.updateAccess(userId, request)` — design.md 3.1, Q8, G06 결정(연결 행 잠금)

**다음 할 일**
- 개발자가 위 메서드를 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G06 `passes: true`, 커밋)

### 2026-12-01 · G06 환자의 기록 종류별 공개 범위 조회·변경 (리뷰)

**한 일**
- 개발자가 `GuardianLinkService.updateAccess()`를 구현했다. (역할 확인 → `findByPatientIdForUpdate`로 잠금 조회 → `link.updateAccess(...)` → `GuardianAccessResponse` 반환)
- 리뷰에서 짚은 것과 개발자가 고친 것:
  - 반환문이 빠져 컴파일 오류 → `GuardianAccessResponse.fromEntity(link)` 반환 추가 (3.1)
- `./gradlew test --rerun`에서 `{"meal": 1}`이 400이 아니라 200이었다. Jackson이 숫자를 enum 순번으로 읽어 1을 `VIEW`로 저장한다. 서비스 코드 문제가 아니고 기존 API의 enum 필드도 같다. 개발자 결정에 따라 테스트에서 숫자 경우를 뺐다(배열 400 확인은 남겼다).
- `./gradlew test --rerun` 통과: 574개 (기존 513개, G06 61개) 모두 통과했다.
- 완료 조건(5종 × 3단계 변경 후 재조회, 미연결 사용자의 변경 거부, Q8 기본값·재연결, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G06을 `passes: true`로 바꿨다.

**결정한 것**
- 공개 범위 값에 숫자가 오면 enum 순번으로 받는다(개발자). 기존 API와 같은 동작이다. 숫자를 막으려면 전체 설정(`fail-on-numbers-for-enums`)으로 따로 정한다.

**다음 할 일**
- 다음 세션은 G07(접근 판단 공통 로직)을 진행한다. 4.3과 Q9를 함께 본다.

### 2026-12-01 · G07 접근 판단 공통 로직

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (574개)
- 계획을 개발자에게 확인받고 뼈대를 만들었다. 새 API는 없다. G10~G14의 보호자 기록 API가 기존 서비스를 부르기 전에 이 판단을 부른다.
  - `GuardianRecordType`(`MEAL, BOWEL, MEDICATION, WEIGHT, SLEEP`): 내 약은 `MEDICATION`을 따른다 (3.3)
  - `AccessMode`(`READ, WRITE`): 음식 자동완성은 `WRITE`로 부른다 (3.3, Q12)
  - `GuardianAccess.allows(mode)`, `GuardianLink.accessOf(type)` (본문은 TODO)
  - `GuardianAccessChecker.check(guardianId, patientId, type, mode)`: 반환값 없음, 거부하면 예외. `@Transactional(readOnly = true)`, 잠금 없음 (본문은 TODO)
  - ErrorCode `GUARDIAN_ACCESS_NOT_FOUND`(404, G007, "기록을 찾을 수 없습니다.") (3.5)
  - 리포지토리는 기존 `findByPatientIdAndGuardianId`로 충분해 새로 만들지 않았다.
- 테스트 96개를 작성했다.
  - `GuardianAccessPermissionTest`(단위): 3단계 × 읽기/쓰기 6가지, 빠진 조합 없음, EDIT는 VIEW를 포함
  - `GuardianLinkAccessOfTest`(단위): 한 종류만 다른 값으로 두고 5종 × 3단계 × 나머지 값 2가지, 기본값 PRIVATE, getter와 같은 값
  - `GuardianAccessCheckerTest`(통합, 실제 서비스로 연결·해제·공개 범위 변경)
    - 판단: 5종 × 3단계 × 읽기/쓰기 30가지(나머지 4종은 반대 값), 처음 연결은 모두 거부, 섞인 값, 판단 후 연결·공개 범위 그대로
    - 거부(Q9): 연결 안 된 보호자, 연결 안 된 환자, 다른 보호자의 환자(모두 EDIT), 환자 2명 각자 판단, 없는 환자·보호자 id, 환자 본인·다른 환자·OTHER가 호출, 보호자 자기 id, 환자·보호자 자리 바꿈
    - 해제·재연결: 환자 해제·보호자 해제 직후 거부, 한 환자만 해제, 같은·다른 보호자와 재연결하면 PRIVATE부터 (Q8)
    - 공개 범위 변경: EDIT→VIEW(쓰기만 거부), VIEW→PRIVATE, EDIT→PRIVATE, 한 종류만 줄이기, 넓히기, 여러 번 바꾸면 마지막 값
    - 거부는 매번 ErrorCode `GUARDIAN_ACCESS_NOT_FOUND`·404·문구를 확인한다
- `./gradlew test --rerun` 결과: 670개 중 574개 통과. 기존 574개는 모두 통과하고, 새 96개는 TODO 때문에 실패한다(예상대로).

**결정한 것**
- 거부 ErrorCode(개발자): 연결 없음·해제 후·다른 환자·비공개·권한 부족을 모두 `GUARDIAN_ACCESS_NOT_FOUND`로 통일한다. 연결 없음만 `GUARDIAN_LINK_NOT_FOUND`로 나누면 문구로 연결 여부가 드러난다. (Q9)
- 구현 범위(개발자): `allows`, `accessOf`, `check` 3개 모두 개발자가 구현한다.
- 응답 확인 방법(개발자): 이 판단을 부르는 API가 아직 없어 예외의 ErrorCode(404·문구)로 확인한다. 실제 HTTP 404는 G10~G13 테스트에서 확인한다.
- 이름은 제안한 `GuardianRecordType`, `AccessMode`, `GuardianAccessChecker`로 했다. (개발자가 따로 답하지 않음)

**개발자 구현 대기**
- `GuardianAccess.allows(mode)` — design.md 3.3
- `GuardianLink.accessOf(type)` — design.md 2장(guardian_link), 3.3
- `GuardianAccessChecker.check(guardianId, patientId, type, mode)` — design.md 3.3, 4.3, Q9, G07 결정(거부 ErrorCode 통일)

**다음 할 일**
- 개발자가 위 3개 메서드를 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G07 `passes: true`, 커밋)

### 2026-12-01 · G07 접근 판단 공통 로직 (리뷰)

**한 일**
- 개발자가 `GuardianAccess.allows()`, `GuardianLink.accessOf()`, `GuardianAccessChecker.check()`를 구현했다. (연결 조회 → `accessOf` → `allows`, 안 되면 예외)
- 리뷰에서 짚은 것과 고친 것:
  - `check`: 연결이 없을 때 `GUARDIAN_LINK_NOT_FOUND`를 던져 14개 실패. 문구로 연결 여부가 드러남 → 개발자가 `GUARDIAN_ACCESS_NOT_FOUND`로 고쳤다 (Q9, G07 결정)
  - 개발자 요청으로 Claude가 고친 것: `allows`의 불리언 식을 `switch (this)`로 바꿔 3×2 표와 한 줄씩 맞췄다. `accessOf`의 `case null -> BusinessException(404)`과 쓰지 않는 import를 지웠다. null은 호출 코드의 버그라 404로 가리지 않고 NPE(500)로 드러나게 했다.
- `./gradlew test --rerun` 통과: 670개 (기존 574개, G07 96개) 모두 통과했다.
- 완료 조건(3단계 × 읽기/쓰기 단위 테스트, 미연결·해제 후·다른 환자 거부와 Q9 응답, 공개 범위 축소 즉시 적용, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G07을 `passes: true`로 바꿨다.

**결정한 것**
- 엔티티(`GuardianLink`)는 `BusinessException`을 알지 않는다. 거부 예외는 `GuardianAccessChecker`에서만 던진다.

**다음 할 일**
- 다음 세션은 G08(기록에 작성자 정보 추가)을 진행한다. 2장 기존 테이블 변경(`last_written_by_id` NULL 허용), 4.4, Q13을 함께 본다.

### 2026-12-01 · G08 기록에 작성자 정보 추가

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (670개)
- 계획을 개발자에게 확인받고 뼈대를 만들었다.
  - 엔티티 6개(`MealRecord`, `BowelRecord`, `WeightRecord`, `SleepRecord`, `MedicationLog`, `MedicationSchedule`)에 `lastWrittenBy`(`last_written_by_id`, LAZY, NULL 허용)를 추가했다.
  - 엔티티 메서드: `markWrittenBy(User writer)`는 값만 넣는 메서드로 만들었다. `isWrittenByGuardian()`은 공통 도우미 `WrittenBy.isGuardian(owner, writer)`를 부른다. 복용 기록·복용 일정의 주인은 `userMedicine.user`다.
  - 공통 도우미 `com.gutlog.domain.record.common.WrittenBy.isGuardian(owner, writer)` (본문은 TODO)
  - 응답 DTO(3.4): `MealResponse`, `BowelResponse`, `WeightResponse`, `SleepResponse`, `MedicationLogResponse`, `UserMedicineResponse`에 `writtenByGuardian`, `DailyMedicationResponse.Item`에 `guardianWrittenDoses`를 추가했다.
  - `MedicationLogService.getDailyMedication`이 `groupGuardianWrittenDoses(logs)` 결과를 `Item.of`에 넘기도록 호출부만 연결했다. (이 private 메서드의 본문은 TODO)
- 테스트 89개를 작성했다. (`com.gutlog.domain.record.common`)
  - `WrittenByTest`(단위 8): 작성자 NULL·주인 자신·같은 id의 다른 객체는 false, 보호자·역할과 상관없이 다른 사용자는 true, 큰 id 값 비교
  - `RecordWriterEntityTest`(단위 42): 6종 × (새 기록 NULL, 주인 저장, 보호자 저장, 보호자 → 주인, 주인 → 보호자, 같은 id의 다른 객체, 각자 주인 기준)
  - `RecordWriterTest`(통합 32): 응답과 DB의 `last_written_by_id`를 함께 확인한다. 보호자 작성·기존 행은 환자 API로 만든 뒤 DB 값을 직접 바꿔 만든다.
    - 환자 본인: 식사·배변 등록·수정, 체중·수면 새로 만들기·덮어쓰기, 내 약 등록·수정(같은 날 덮어쓰기·새 일정), 복용 체크·복원, 두 환자 각자 작성자
    - 기존 행(NULL): 단건·기간·일별·내 약 조회가 false, 환자가 다시 저장하면 작성자가 채워진다
    - Q13: 보호자 작성 표시, 기간 조회에서 섞인 값, 환자의 수정·덮어쓰기(같은 값 포함)·복원·내 약 수정 후 false, 보호자가 체크한 회차만 `guardianWrittenDoses`, 취소하면 빠짐, 오늘 끊은 약도 보임, 다른 환자 영향 없음
    - Q14: 환자 해제·보호자 해제 후에도 true
  - `RecordWriterQueryCountTest`(7): 기록 1개와 작성자가 섞인 기록 5개의 조회 SQL 수가 같다(식사·배변·체중·수면·복용 기록 기간 조회, 일별 조회, 내 약 목록)
- `./gradlew test --rerun` 결과: 759개 중 582개 통과, 177개 실패. 실패는 모두 TODO 때문이다(예상대로). 새 테스트 89개와, 기록을 응답하는 기존 테스트 88개(식사·배변·체중·수면·복약 컨트롤러·서비스 테스트, `MealRecordServiceQueryCountTest` 등)가 실패한다.
- 기동 확인: 실행 중인 서버가 없음을 확인했다. `data/gutlog.mv.db`를 `data/gutlog.mv.db.bak-g08`로 백업하고 `./gradlew bootRun`으로 띄웠다. 기존 파일 DB의 6개 테이블에 `last_written_by_id` 컬럼(NULL 허용)과 `users`를 가리키는 FK가 추가되고 `Started GutlogApplication`이 찍혔다. 기존 행 수(식사 1, 배변 0, 체중 0, 수면 6, 복용 기록 1, 복용 일정 1)는 그대로였고, 작성자는 모두 NULL이었다. `/v3/api-docs`는 200이었고 새 필드가 보였다. 토큰 없는 `/api/record/meal`은 401이었다. 확인 후 서버는 종료했다.

**결정한 것**
- 작성자 id 전달(개발자): G08에서는 서비스 시그니처를 바꾸지 않는다. 저장한 사람은 기록 주인(환자 본인)이다. 보호자가 저장하는 경로가 생기는 G10~G13에서 `writerId`를 추가한다.
- 기존 테스트 일시 실패(개발자): DTO가 TODO인 판단을 부르므로, 구현 전까지 기록을 응답하는 기존 테스트가 실패해도 된다.
- 판단 위치(개발자): 비교식은 공통 도우미 `WrittenBy` 하나에 두고, 엔티티 6개는 그것을 부른다.
- `markWrittenBy`는 판단 없이 값만 넣는 메서드라 뼈대로 만들었다. 어디서 부를지는 개발자가 구현한다.
- 체크 취소(소프트 딜리트)는 저장이 아니다. 작성자를 바꾸지 않아도 되고, 취소된 회차는 조회에 나오지 않는다. 테스트는 취소 후 작성자 값을 확인하지 않는다.

**개발자 구현 대기**
- `WrittenBy.isGuardian(owner, writer)` — design.md 2장(기존 테이블 변경), 4.4, Q13
- `MedicationLogService.groupGuardianWrittenDoses(logs)` — design.md 3.4, 4.4
- 기존 서비스에서 저장할 때마다 `markWrittenBy` 부르기 — design.md 4.4, Q13, C3
  - `MealRecordService`: 등록, 수정
  - `BowelService`: 등록, 수정
  - `WeightService`·`SleepService`: 새로 만들 때와 덮어쓸 때
  - `MedicationLogService.toggleMedicationLog`: 새로 체크할 때와 복원할 때
  - `UserMedicineService`: 등록할 때 첫 일정, 수정할 때 같은 날 덮어쓰기와 새 일정

**다음 할 일**
- 개발자가 위 부분을 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G08 `passes: true`, 커밋)
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 필요 없으면 개발자가 지운다.

### 2026-12-02 · G08 기록에 작성자 정보 추가 (리뷰)

**한 일**
- 개발자가 `WrittenBy.isGuardian()`, `MedicationLogService.groupGuardianWrittenDoses()`, `BowelService` 등록·수정의 `markWrittenBy` 호출을 구현했다.
- 리뷰에서 짚은 것과 고친 것:
  - `isGuardian`: 처음 `owner==writer`(반대 방향, 객체 비교) → id 값 비교로 고쳤다. 이어서 작성자 NULL에 `GUARDIAN_LINK_NOT_FOUND`를 던지게 했는데, NULL은 기존 행의 정상 값이라 false여야 함 → `writer == null`이면 false로 고쳤다 (2장, 4.4)
  - `groupGuardianWrittenDoses`: 값이 기록 id(`Long`)였고, 키가 약품 사전 id(`getMedicine().getId()`)였다 → 회차 번호와 내 약 id(`getUserMedicine().getId()`)로 고쳤다 (꺼내는 쪽과 같은 키)
- 개발자 요청으로 Claude가 한 것: 나머지 `markWrittenBy` 호출을 넣었다. `WrittenBy`의 쓰지 않는 import도 지웠다.
  - 식사 등록·수정, 체중·수면 새로 만들기·덮어쓰기, 복약 체크 새로 만들기·복원, 내 약 등록 첫 일정·같은 날 덮어쓰기·새 일정
  - 처음에는 수정·덮어쓰기에서 사용자를 `findById`로 먼저 읽었다. 그러자 기존 단위 테스트 8개가 실패했다(소유권 검사보다 사용자 조회가 먼저 일어나 `*_NOT_FOUND` 대신 `USER_NOT_FOUND`, Mockito 불필요 스텁). 배변 수정(개발자 구현)도 같은 방식이었다.
  - 그래서 수정·덮어쓰기·복원·내 약 수정은 소유권 검사를 거친 기록(또는 약)의 주인을 작성자로 넘기도록 바꿨다. 새로 만들 때는 이미 읽은 사용자를 넘긴다. 기존 흐름과 쿼리 수가 그대로다.
  - 복약 체크는 `ifPresentOrElse`를 풀어 새 기록과 복원한 기록 모두에 작성자를 넣는다.
- `./gradlew test --rerun` 통과: 759개 (G07까지 670개, G08 89개) 모두 통과했다.
- 완료 조건(환자 본인 기록의 저장·응답, 기존 NULL 행의 환자 작성 응답, 체중·수면 덮어쓰기와 복약 복원의 Q13 동작, `./gradlew test`)을 모두 확인했다. 개발자가 "테스트 후 문제없으면 커밋"을 요청해 G08을 `passes: true`로 바꿨다.

**결정한 것**
- G08의 작성자는 요청한 사람 = 기록 주인이다. 수정 경로는 소유권 검사를 통과한 엔티티의 주인을 넘긴다. G10~G13에서 서비스가 작성자를 인자로 받게 되면 이 자리들을 그 인자로 바꾼다.
- 작성자 판단은 표시용 true/false만 정한다. 접근 거부는 `GuardianAccessChecker`만 한다.

**다음 할 일**
- 다음 세션은 G09(보호자의 자기 기록 API 차단)를 진행한다. 이 API로 기록을 만드는 기존 테스트 5개의 가입 역할을 먼저 PATIENT로 바꾼다. 4.3, Q10을 함께 본다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-02 · G09 보호자의 자기 기록 API 차단

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (759개)
- 기존 테스트 5개(`BowelControllerTest`, `MealControllerTest`, `SleepControllerTest`, `WeightControllerTest`, `AdminMedicineControllerTest`)의 가입 역할을 `GUARDIAN`에서 `PATIENT`(+`ibdType: CROHNS_DISEASE`)로 바꾸고, 이 5개 클래스(89개)가 그대로 통과하는 것을 확인했다.
- 계획을 개발자에게 확인받고 뼈대를 만들었다.
  - `GuardianOwnRecordInterceptor`(`domain/guardian/access/interceptor`): `SecurityContext`의 userId로 `GuardianAccessChecker.checkOwnRecordAccess`를 부른다. 여기서 던진 `BusinessException`은 `GlobalExceptionHandler`가 공통 응답으로 바꾼다.
  - `WebConfig`(`global/config`): 인터셉터를 `/api/record/**`, `/api/my-medicines`, `/api/my-medicines/**`에 등록했다. 약 검색 `/api/medicines`, `/api/users/**`, `/api/guardian/**`, `/api/admin/**`는 대상이 아니다.
  - `GuardianAccessChecker.checkOwnRecordAccess(Long userId)` (본문은 TODO), 판단에 쓸 `UserRepository`를 주입했다.
- 테스트 91개를 작성했다.
  - `GuardianOwnRecordAccessCheckTest`(9): 보호자는 G007(404·문구), 환자·기타는 통과, ADMIN 권한 보호자는 막힘, ADMIN 권한 환자·기타는 통과, 없는 사용자는 통과, 부를 때마다 DB 역할을 읽음, 사용자 행을 바꾸지 않음
  - `GuardianOwnRecordBlockTest`(82): 환자로 가입해 기록(식사·배변·체중·수면·내 약·복용 체크)을 만든 뒤 DB에서 역할만 바꾼다. 토큰은 다시 받지 않는다.
    - 보호자: 자기 기록 API 24개(식사 6, 배변 5, 체중 3, 수면 3, 복약 3, 내 약 4) 모두 404·G007 문구·`data` null이고 DB 스냅숏(기록 테이블 9개 + users의 모든 행)이 그대로다. 형식 오류(빈 본문·깨진 JSON·잘못된 기간·파라미터 누락·id 형식·30분 단위 위반)도 400이 아니라 404다. 없는 기록 id도 종류별 문구가 아니라 G007 문구다.
    - Q10: 24개를 모두 부른 뒤에도 기존 기록(식사 1, 음식 2, 배변 1, 체중 1, 수면 1, 내 약 1, 일정 1, 복용 기록 1)이 그대로 남는다.
    - 보호자도 `/api/users/me`, `/api/medicines`, `/api/guardian/patients`는 200이다. ADMIN 권한 보호자는 기록 API 404, `/api/admin/medicines` 200이다. 토큰 없이 부르면 401이다.
    - 환자·기타: 24개 모두 200이고, 저장·삭제 요청만 DB가 바뀐다. 없는 기록 id는 기존 종류별 404 문구, 형식 오류는 400이다.
- 테스트 검증: 저장소 밖 임시 복사본에 임시 구현을 넣어 `./gradlew test --rerun` 850개가 모두 통과하는 것을 확인하고 복사본을 지웠다. (실제 `src/main`의 TODO는 그대로다) 보호자 토큰으로 기록 API를 부르는 다른 기존 테스트는 없다.
- 실제 저장소 `./gradlew test --rerun` 결과: 850개 중 630개 통과, 220개 실패. 실패는 모두 TODO 때문이다(예상대로). 인터셉터가 모든 자기 기록 API 요청에서 TODO를 부르므로, 새 테스트 91개와 기록 API를 부르는 기존 테스트 129개(식사·배변·체중·수면·복약 컨트롤러 테스트, `MedicationScheduleHistoryTest`, `RecordWriterTest` 등)가 실패한다.

**결정한 것**
- 차단 위치(개발자): 서비스마다 검사하지 않고 인터셉터 하나로 막는다. 인터셉터 본문도 개발자가 작성한다. 판단은 `GuardianAccessChecker.checkOwnRecordAccess`에 둔다. 역할은 토큰에 없으므로 요청마다 `users`를 읽는다.
- ErrorCode(개발자): 새 코드를 만들지 않고 `GUARDIAN_ACCESS_NOT_FOUND`(G007, 404, "기록을 찾을 수 없습니다.")를 다시 쓴다.
- 없는 사용자(개발자): 토큰은 유효한데 `users` 행이 지워진 경우는 통과시킨다. 이 판단은 "보호자인가"만 보고, 사용자가 있는지는 기존처럼 각 서비스가 확인한다. (처음에는 Claude 제안 기본값이었고, 리뷰 중 개발자가 확인했다)
- 역할(`role`)과 권한(`authority`)은 별개다. ADMIN 권한이어도 역할이 GUARDIAN이면 막는다.
- 인터셉터는 요청 검증보다 먼저 돌므로, 보호자는 형식이 틀린 요청에도 400이 아니라 404를 받는다.
- Q10: 보호자 계정에 남은 기존 기록은 지우거나 옮기지 않는다. API로 보이지 않을 뿐 DB에는 남는다.

**개발자 구현 대기**
- `GuardianOwnRecordInterceptor.preHandle(...)` — design.md 4.3, Q10
  - 처음에는 Claude가 본문(`SecurityContext`에서 userId를 꺼내 판단 메서드를 부름)을 채웠으나, 개발자가 직접 작성하기로 해 TODO로 되돌렸다.
- `GuardianAccessChecker.checkOwnRecordAccess(Long userId)` — design.md 4.3, Q9, Q10
  - GUARDIAN이면 `GUARDIAN_ACCESS_NOT_FOUND`, PATIENT·OTHER와 없는 사용자는 통과

**다음 할 일**
- 개발자가 위 메서드를 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G09 `passes: true`, 커밋)
- design.md 5.3대로 G09 이후 개발 환경의 보호자 계정 화면에는 G19~G20까지 오류가 보인다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-03 · G09 보호자의 자기 기록 API 차단 (리뷰)

**한 일**
- 개발자가 `GuardianAccessChecker.checkOwnRecordAccess()`와 `GuardianOwnRecordInterceptor.preHandle()`을 구현했다.
- 리뷰에서 짚은 것과 고친 것:
  - `checkOwnRecordAccess`: 처음에는 `findById(...).orElseThrow(USER_NOT_FOUND)`라서 없는 사용자도 404를 받았다. "없는 사용자는 통과"(결정한 것)와 달라 `missingUserPasses`가 실패했다 → `ifPresent`로 바꿔 사용자가 있을 때만 역할을 본다. 역할 비교를 `equals`에서 `==`로, `if`에 중괄호를 붙였다.
  - `preHandle`: 처음에는 `return` 문이 없어 컴파일 오류가 났다. 이어서 인증 정보가 없으면 `return false`로 갔는데, `false`를 반환하고 응답을 쓰지 않으면 빈 200이 나간다. 지금은 시큐리티가 미인증 요청을 401로 먼저 끊어 실행되지 않지만, 이 경로가 `permitAll`이 되면 principal이 `"anonymousUser"`(문자열)라 조용히 빈 200이 된다 → 끝에 `return true` 하나로 정리했다. 보호자는 예외로 막힌다.
- 리뷰 중 `preHandle` 본문을 Claude가 채워 둔 것을 개발자가 지적해 TODO로 되돌린 뒤 개발자가 작성했다.
- `./gradlew test --rerun` 통과: 850개 (G08까지 759개, G09 91개) 모두 통과했다.
- 완료 조건(GUARDIAN의 `/api/record/**`·`/api/my-medicines` 404, PATIENT·OTHER 기존 동작, Q10 기존 보호자 기록 유지, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G09를 `passes: true`로 바꿨다.

**결정한 것**
- 없는 사용자(개발자, 리뷰 중 재확인): 통과시킨다. 이 판단은 "보호자인가"만 보고, 사용자가 있는지는 기존처럼 각 서비스가 확인한다.
- `preHandle`은 통과하면 항상 `true`다. 거부는 예외로만 한다.
- `docs/STATUS.md`는 G01~G08과 같이 갱신하지 않았다. 보호자 연결 진행은 이 노트에서 관리한다.

**다음 할 일**
- 다음 세션은 G10(보호자의 환자 식사 기록 조회·등록·수정·삭제와 음식 자동완성)을 진행한다. 3.3, 4.3, 4.4, Q12, Q13을 함께 본다. G08 결정대로 식사 서비스가 작성자(`writerId`)를 인자로 받게 바꾼다.
- `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-03 · G10 보호자의 환자 식사 기록 조회·등록·수정·삭제와 음식 자동완성

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (850개)
- 계획을 개발자에게 확인받고 뼈대를 만들었다.
  - `GuardianMealController`(`domain/guardian/meal/controller`): `/api/guardian/patients/{patientId}/record/meal`에 기간 조회·단건 조회·등록·수정·삭제·`/foods` 6개. 요청·응답 DTO는 기존 `MealCreateRequest`, `MealResponse`, `FoodResponse`를 그대로 쓴다.
  - `GuardianMealService`(`domain/guardian/meal/service`): 메서드 6개 본문은 TODO. `GuardianAccessChecker`, `MealRecordService`, `FoodService`를 주입했다. 클래스는 `@Transactional(readOnly = true)`, 등록·수정·삭제는 `@Transactional`이다. (읽기 전용 트랜잭션 안에서 기존 서비스의 쓰기를 부르면 그 트랜잭션에 합류해 저장이 반영되지 않으므로 쓰기 메서드는 읽기 전용이 아니어야 한다)
- `GuardianMealTest`(76)를 작성했다.
  - 공개 범위별: 비공개는 6개 모두 404·G007·`data` null이고 DB(meal_record, food, meal_food) 그대로. 보기만은 조회 2개만 200, 쓰기 3개와 음식 목록은 404. 수정 가능은 6개 모두 200. 다른 종류만 열면 식사는 여전히 막힌다.
  - 조회: 기간 조회 응답이 환자 본인 API 응답과 같다, 기간 밖 제외, 단건의 음식·작성자 표시, `from > to`는 400, 없는 id·환자2의 식사 id는 기존 식사 404 문구, 환자2 경로에서는 환자2 식사만.
  - 쓰기: 보호자 등록은 환자의 식사로 저장되고 `last_written_by_id`가 보호자, `writtenByGuardian` true(환자 API로 봐도 true). 보호자에게 식사가 생기지 않는다. 수정은 전체 교체와 작성자 변경. 환자가 다시 고치면 false, 보호자가 또 고치면 true(Q13). 해제 후에도 true(4.4, Q14). 삭제는 식사·음식 연결만 지우고 음식 목록은 남는다. 없는 id·환자2의 식사 id 수정·삭제는 기존 식사 404이고 DB 그대로. 환자2 경로로 등록하면 환자2의 식사.
  - 음식(Q12): 보호자가 받는 목록 = 환자 본인 목록(많이 먹은 순). 다른 환자 음식은 섞이지 않는다. 보호자가 등록·수정으로 넣은 음식은 환자의 음식으로 쌓이고 보호자의 음식 행은 0개. 있는 음식은 재사용. 보기만이면 404.
  - 거부: 연결 안 된 보호자, 환자 쪽·보호자 쪽 해제 다음 요청, 수정 가능→보기만·비공개로 줄인 다음 요청, 환자가 자기 id로 호출, 기타 계정, 없는 환자 id 모두 404·G007. 비공개면 없는 식사 id와 `from > to`도 G007(권한 검사가 먼저). 토큰 없으면 401.
  - 형식 오류(A안): 공개 범위(비공개·보기만·수정 가능)와 상관없이 빈 `foods`, `eatenAt` 누락, 깨진 JSON, `to` 누락, 날짜 형식 오류, 식사 id·환자 id 형식 오류는 400이고 DB 그대로.
- 테스트 검증: 저장소 밖 임시 복사본에 임시 구현(작성자 인자를 받는 `MealRecordService` 등록·수정 포함)을 넣어 `./gradlew test --rerun` 926개가 모두 통과하는 것을 확인하고 복사본을 지웠다. (실제 `src/main`의 TODO는 그대로다)
- 실제 저장소 `./gradlew test --rerun` 결과: 926개 중 854개 통과, 72개 실패. 실패는 모두 새 테스트이고 TODO(500) 때문이다. 기존 850개와 서비스까지 가지 않는 새 테스트 4개(401, 400)는 통과한다.

**결정한 것**
- 검증 순서(개발자, A안): 권한 검사는 서비스에서 한다. 요청 형식 오류(`@Valid`, 파라미터 누락·변환 실패)는 권한 검사보다 먼저 400이 난다. 400은 요청만 보고 정하므로 환자 기록의 존재를 드러내지 않는다. `from > to`는 서비스 안의 판단이라 권한 검사가 먼저 돌아 비공개면 404다.
- 위치(개발자): 보호자의 환자 기록 API의 컨트롤러·서비스는 `domain/guardian` 아래에 둔다. G11~G14도 같은 방식이다.
- 작성자 인자(개발자): `MealRecordService` 등록·수정이 작성자를 받도록 바꾸는 일은 개발자가 한다. 시그니처가 바뀌면 기존 단위 테스트(`MealRecordServiceTest`, `MealRecordServiceQueryCountTest`, `RecordWriterQueryCountTest`)의 호출부는 리뷰 단계에서 Claude가 맞춘다.

**개발자 구현 대기**
- `MealRecordService.uploadMealRecord`, `editMealRecord` — 작성자(`writerId`)를 받아 `markWrittenBy`에 넘기도록 변경. 환자 컨트롤러는 자기 id를 작성자로 넘긴다 (4.4, Q13, G08 결정)
- `GuardianMealService` — design.md 3.3, 4.3, 4.4, Q12, Q13
  - `createMeal(guardianId, patientId, request)` — EDIT
  - `getMeal(guardianId, patientId, mealRecordId)` — VIEW
  - `getMealsByPeriod(guardianId, patientId, from, to)` — VIEW
  - `deleteMeal(guardianId, patientId, mealRecordId)` — EDIT
  - `editMeal(guardianId, patientId, mealRecordId, request)` — EDIT
  - `getFoods(guardianId, patientId)` — EDIT (Q12)

**다음 할 일**
- 개발자가 위 메서드를 구현하면 리뷰 단계를 진행한다. (기존 단위 테스트 호출부 맞추기 → 테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G10 `passes: true`, 커밋)
- `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-03 · G10 보호자의 환자 식사 기록 조회·등록·수정·삭제와 음식 자동완성 (리뷰)

**한 일**
- 개발자가 `MealRecordService.uploadMealRecord`·`editMealRecord`에 작성자(`writerId`)를 추가하고, `MealController`가 자기 id를 작성자로 넘기게 바꿨다. `GuardianMealService` 6개 메서드를 구현했다.
- 리뷰에서 짚은 것과 고친 것:
  - `createMeal`: 처음에는 권한 검사 없이 저장했고(비공개·미연결 보호자·환자·기타 모두 등록 가능), 옛 2인자 시그니처로 불러 작성자가 환자로 저장되며, 반환값을 `MealRecord`로 받고 `return`이 없었다 → 검사 후 `uploadMealRecord(patientId, guardianId, request)`의 결과를 반환
  - `MealController`: 옛 시그니처 호출 2곳 컴파일 오류 → `userId`를 주인·작성자로 두 번 넘김
  - `editMealRecord`의 "기록의 주인이 요청한 사람이다" 주석: 보호자 수정에서는 맞지 않음 → 개발자가 정리
  - `getFoods`: `READ`로 검사해 "보기만" 보호자도 음식 목록을 받았다(테스트 2개 실패) → Q12대로 `WRITE`
- Claude가 한 것: `MealRecordServiceTest`의 등록·수정 호출 4곳을 새 시그니처에 맞추고, 수정 성공 테스트에 작성자 조회 스텁을 추가했다.
- `./gradlew test --rerun` 통과: 926개 (G09까지 850개, G10 76개) 모두 통과했다.
- 완료 조건(공개 범위별 거부·조회만·등록·수정·삭제, 보호자 작성자 저장, 음식 목록 Q12, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G10을 `passes: true`로 바꿨다.

**결정한 것**
- 음식 목록(Q12 재확인, 개발자): 입력 화면 전용이므로 `WRITE`로 검사한다. "보기만" 보호자는 음식 목록을 받지 않는다. 식사를 지워도 음식은 남으므로(연결 0개 음식도 목록에 포함), READ로 열면 환자가 지운 식사의 음식이 "보기만" 보호자에게 보이게 된다. "수정 가능" 보호자는 환자 본인과 같은 목록을 받는다.
- 환자 본인 수정도 `findById(writerId)`로 작성자를 읽는다. 식사에 붙은 사용자 프록시가 초기화되어 `users` SELECT가 1번 늘지만, 수정 경로의 쿼리 수 테스트는 없고 개발자가 그대로 두었다.

**다음 할 일**
- 다음 세션은 G11(보호자의 환자 배변 기록 조회·등록·수정·삭제)을 진행한다. G10과 같은 구조(`domain/guardian`, 서비스에서 권한 검사, 형식 오류 400 먼저)로 한다. 3.3, 4.3, 4.4, Q13을 함께 본다.
- `GuardianMealService`의 쓰지 않는 import(`MealRecord`, `User`)와 `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-03 · G11 보호자의 환자 배변 기록 조회·등록·수정·삭제

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (926개)
- 계획을 개발자에게 확인받고 G10과 같은 구조로 뼈대를 만들었다.
  - `GuardianBowelController`(`domain/guardian/bowel/controller`): `/api/guardian/patients/{patientId}/record/bowel`에 기간 조회·단건 조회·등록·수정·삭제 5개. 요청·응답 DTO는 기존 `BowelCreateRequest`, `BowelResponse`를 그대로 쓴다.
  - `GuardianBowelService`(`domain/guardian/bowel/service`): 메서드 5개 본문은 TODO. `GuardianAccessChecker`, `BowelService`를 주입했다. 클래스는 `@Transactional(readOnly = true)`, 등록·수정·삭제는 `@Transactional`이다.
- `GuardianBowelTest`(63)를 작성했다.
  - 공개 범위별: 비공개는 5개 모두 404·G007·`data` null이고 `bowel_record` 그대로. 보기만은 조회 2개만 200, 쓰기 3개는 404이고 DB 그대로. 수정 가능은 5개 모두 200. 다른 종류만 열면 배변은 여전히 막힌다.
  - 조회: 기간 조회·단건 조회 응답이 환자 본인 API 응답과 같다, 시각 순·`from`/`to` 포함·기간 밖 제외, `from > to`는 400, 없는 id·환자2의 기록 id는 기존 배변 404 문구, 환자2 경로에서는 환자2 기록만.
  - 쓰기: 보호자 등록은 환자의 기록으로 저장되고 `last_written_by_id`가 보호자, `writtenByGuardian` true(환자 API로 봐도 true). 보호자에게 기록이 생기지 않는다. 수정은 전체 교체(빠진 메모는 NULL)와 작성자 변경. 환자가 다시 고치면 false, 보호자가 또 고치면 true(Q13). 해제 후에도 true(4.4, Q14). 삭제. 없는 id·환자2의 기록 id 수정·삭제는 기존 배변 404이고 DB 그대로. 환자2 경로로 등록하면 환자2의 기록.
  - 거부: 연결 안 된 보호자, 환자 쪽·보호자 쪽 해제 다음 요청, 수정 가능→보기만·비공개로 줄인 다음 요청, 환자가 자기 id로 호출, 기타 계정, 없는 환자 id 모두 404·G007. 비공개면 없는 기록 id(조회·수정·삭제)와 `from > to`도 G007(권한 검사가 먼저). 토큰 없으면 401.
  - 형식 오류(A안): 공개 범위와 상관없이 필수값 누락, 통증 범위 밖(11, -1), 메모 501자, 없는 `bowelCondition`, 깨진 JSON, `to` 누락, 날짜 형식 오류, 기록 id·환자 id 형식 오류는 400이고 DB 그대로.
- 테스트 검증: 저장소 밖 임시 복사본에 임시 구현(작성자 인자를 받는 `BowelService` 등록·수정 포함)을 넣어 `./gradlew test --rerun` 989개가 모두 통과하는 것을 확인하고 복사본을 지웠다. (실제 `src/main`의 TODO는 그대로다)
- 실제 저장소 `./gradlew test --rerun` 결과: 989개 중 930개 통과, 59개 실패. 실패는 모두 새 테스트이고 TODO(500) 때문이다. 기존 926개와 서비스까지 가지 않는 새 테스트 4개(400 세 경우, 401)는 통과한다.

**결정한 것**
- G10 결정(검증 순서 A안, `domain/guardian` 아래 위치, 작성자 인자는 개발자가 바꾸고 기존 단위 테스트 호출부는 리뷰 단계에서 Claude가 맞춘다)을 그대로 따른다.

**개발자 구현 대기**
- `BowelService.createBowelRecord`, `editBowelRecord` — 작성자(`writerId`)를 받아 `markWrittenBy`에 넘기도록 변경. `BowelController`는 자기 id를 작성자로 넘긴다 (4.4, Q13, G08 결정)
- `GuardianBowelService` — design.md 3.3, 4.3, 4.4, Q13
  - `createBowel(guardianId, patientId, request)` — EDIT
  - `getBowel(guardianId, patientId, bowelRecordId)` — VIEW
  - `getBowelsByPeriod(guardianId, patientId, from, to)` — VIEW
  - `editBowel(guardianId, patientId, bowelRecordId, request)` — EDIT
  - `deleteBowel(guardianId, patientId, bowelRecordId)` — EDIT

**다음 할 일**
- 개발자가 위 메서드를 구현하면 리뷰 단계를 진행한다. (`BowelServiceTest`의 등록·수정 호출 4곳 맞추기 → 테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G11 `passes: true`, 커밋)
- `GuardianMealService`의 쓰지 않는 import(`MealRecord`, `User`)와 `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-03 · G11 보호자의 환자 배변 기록 조회·등록·수정·삭제 (리뷰)

**한 일**
- 개발자가 `BowelService.createBowelRecord`·`editBowelRecord`에 작성자(`writerId`)를 추가하고, `BowelController`가 자기 id를 작성자로 넘기게 바꿨다. `GuardianBowelService` 5개 메서드를 구현했다.
- Claude가 한 것: `BowelServiceTest`의 등록·수정 호출 4곳을 새 시그니처에 맞추고, 수정 성공 테스트에 작성자 조회 스텁을 추가했다.
- 리뷰에서 짚은 것과 고친 것:
  - `editBowelRecord`: 처음에는 작성자 조회가 소유권 검사(`findMyBowel`)보다 먼저라 `BowelServiceTest$Edit`의 "남의 기록은 수정하지 않는다"가 `USER_NOT_FOUND`로 실패했다(988/989) → 소유권 검사 뒤로 옮겼다. 실제 요청에서는 작성자가 항상 있어 응답은 같고, 404로 끝날 요청의 `users` 조회를 줄이고 식사(`editMealRecord`)와 순서를 맞추기 위한 것이다.
- `./gradlew test --rerun` 통과: 989개 (G10까지 926개, G11 63개) 모두 통과했다.
- 완료 조건(공개 범위별 거부·조회만·등록·수정·삭제, 보호자 작성자 저장, `./gradlew test`)을 모두 확인하고 개발자가 리뷰를 마쳐 G11을 `passes: true`로 바꿨다.

**결정한 것**
- 수정 메서드의 순서는 소유권 검사 → 작성자 조회로 한다(식사와 같음).

**다음 할 일**
- 다음 세션은 G12를 진행한다. G10·G11과 같은 구조로 한다.
- `BowelService.editBowelRecord`의 "소유권 확인을 거친 기록이므로 기록의 주인이 요청한 사람이다." 주석은 보호자 수정에서 맞지 않는다. 개발자가 정리한다.
- `GuardianMealService`의 쓰지 않는 import(`MealRecord`, `User`)와 `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-04 · G12 보호자의 환자 체중·수면 기록 조회·등록/수정·삭제

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (989개)
- 계획을 개발자에게 확인받고 G10·G11과 같은 구조로 뼈대를 만들었다.
  - `GuardianWeightController`, `GuardianSleepController`(`domain/guardian/weight/controller`, `domain/guardian/sleep/controller`): `/api/guardian/patients/{patientId}/record/weight`, `/record/sleep`에 기간 조회(`GET ?from&to`)·등록·수정(`PUT /{date}`)·삭제(`DELETE /{date}`) 3개씩. 요청·응답 DTO는 기존 `WeightRequest`·`WeightResponse`, `SleepRequest`·`SleepResponse`를 그대로 쓴다.
  - `GuardianWeightService`, `GuardianSleepService`(`domain/guardian/weight/service`, `domain/guardian/sleep/service`): 메서드 3개씩 본문은 TODO. `GuardianAccessChecker`와 기존 `WeightService`·`SleepService`를 주입했다. 클래스는 `@Transactional(readOnly = true)`, 저장·삭제는 `@Transactional`이다.
- `GuardianWeightTest`(52), `GuardianSleepTest`(52)를 작성했다. 두 파일은 같은 구조이고 값과 검증 문구만 다르다.
  - 공개 범위별: 비공개는 3개 모두 404·G007·`data` null이고 DB 그대로. 보기만은 기간 조회만 200, 저장·삭제는 404이고 DB 그대로. 수정 가능은 3개 모두 200. 다른 종류만 수정 가능으로 열면 여전히 막힌다.
  - 조회: 환자 본인 API 응답과 같다, 날짜순·`from`/`to` 포함·기간 밖 제외, `from > to`는 400, 환자2 경로에서는 환자2 기록만.
  - 쓰기: 없던 날짜 저장은 환자의 기록이 되고 작성자 보호자·`writtenByGuardian` true(환자 API로 봐도 true). 환자가 쓴 날짜 덮어쓰기는 한 줄(같은 id) 유지·값 변경·작성자 보호자. 환자가 다시 덮어쓰면 false, 보호자가 또 덮어쓰면 true(Q13). 해제 후에도 true(4.4, Q14). 보호자에게 기록이 생기지 않는다. 삭제는 그 날짜만 지우고 같은 날짜의 환자2 기록은 남는다. 기록 없는 날짜 삭제와 환자2에게만 기록이 있는 날짜 삭제는 기존 W001·SL001 404이고 DB 그대로. 환자2 경로 저장은 환자2 기록만 바꾼다.
  - 기존 검증(완료 조건 2): 수정 가능이어도 미래 날짜(내일, 1년 뒤)는 400·D002이고 DB 그대로. 체중 범위(0.99, 300.01)·소수점 셋째 자리·누락, 수면 범위(15, 0, 1470)·30분 단위(455)·누락은 공개 범위와 상관없이 기존 문구로 400이고 DB 그대로.
  - 거부: 연결 안 된 보호자, 환자 쪽·보호자 쪽 해제 다음 요청, 수정 가능→보기만·비공개로 줄인 다음 요청, 환자가 자기 id로 호출, 기타 계정, 없는 환자 id 모두 404·G007. 비공개·보기만이면 미래 날짜 저장도 G007, 비공개면 기록 없는 날짜 삭제와 `from > to`도 G007(권한 검사가 먼저). 토큰 없으면 401.
  - 형식 오류(A안): 공개 범위와 상관없이 깨진 JSON, 숫자가 아닌 값, 경로 날짜 형식 오류(`2026-13-01`, `20261001`)의 저장·삭제, `to` 누락, `from` 형식 오류, 환자 id 형식 오류는 400이고 DB 그대로.
- 테스트 검증: 저장소 밖 임시 복사본에 임시 구현(작성자 인자를 받는 `WeightService`·`SleepService` 저장 포함)을 넣어 `./gradlew test --rerun`을 돌렸다. 1093개 중 새 테스트 104개는 모두 통과했고, 실패 2개는 `WeightServiceTest`·`SleepServiceTest`의 "그 날짜 기록이 있으면 새로 만들지 않고 값을 바꾼다"였다(덮어쓰기에서 작성자를 조회하는데 스텁이 없음 — 리뷰 단계에서 Claude가 맞출 부분). 복사본은 지웠다. (실제 `src/main`의 TODO는 그대로다)
- 실제 저장소 `./gradlew test --rerun` 결과: 1093개 중 1003개 통과, 90개 실패. 실패는 모두 새 테스트이고 TODO(500) 때문이다. 기존 989개와 서비스까지 가지 않는 새 테스트 14개(파일마다 형식 오류 3, 값 검증 400 3, 401 1)는 통과한다.

**결정한 것**
- G10 결정(검증 순서 A안, `domain/guardian` 아래 위치, 작성자 인자는 개발자가 바꾸고 기존 단위 테스트 호출부는 리뷰 단계에서 Claude가 맞춘다)을 그대로 따른다.
- 미래 날짜 검사는 서비스 안의 판단이라 권한 검사가 먼저 돈다. 비공개·보기만이면 미래 날짜 저장도 400이 아니라 404·G007이다. (개발자 확인)

**구현 (개발자 요청으로 Claude가 함)**
- 개발자가 "배변·식사와 같으니 직접 하라"고 해서, 이번 항목은 TODO 본문까지 Claude가 채웠다.
- `WeightService.saveWeightRecord`, `SleepService.saveSleepRecord`: 작성자(`writerId`)를 받도록 바꿨다. 새로 만들 때와 덮어쓸 때 모두 `findById(writerId)`로 작성자를 읽어 `markWrittenBy`에 넘긴다. 덮어쓰기에서는 기존 행 조회 뒤에 작성자를 읽는다(식사·배변의 "소유권 검사 → 작성자 조회" 순서와 같다). "요청한 사람의 기록이므로 기록의 주인이 작성자다" 주석은 맞지 않게 되어 지웠다.
- `WeightController`, `SleepController`: 자기 id를 주인·작성자로 두 번 넘긴다.
- `GuardianWeightService`, `GuardianSleepService`: G11과 같이 `accessChecker.check(...)`(조회 READ, 저장·삭제 WRITE) 뒤에 기존 서비스를 `patientId`로 부른다. 저장은 `guardianId`를 작성자로 넘긴다.
- `WeightServiceTest`, `SleepServiceTest`: 저장 호출 6곳씩을 새 시그니처에 맞췄다. 덮어쓰기 테스트의 `verifyNoInteractions(userRepository)`는 작성자 조회가 생겨 맞지 않으므로, 작성자 조회 스텁을 넣고 "작성자가 주인, `writtenByGuardian` false" 확인으로 바꿨다. 보호자가 새로 만들 때(주인 환자·작성자 보호자)와 덮어쓸 때(작성자가 보호자로 바뀜) 단위 테스트를 2개씩 추가했다.
- `./gradlew test --rerun` 통과: 1097개 (G11까지 989개, G12 통합 104개, 단위 4개) 모두 통과했다.
- 환자 본인 덮어쓰기에도 `users` SELECT가 1번 늘어난다. 식사·배변 수정과 같은 방식이고(G10 결정 참고), 덮어쓰기 경로의 쿼리 수 테스트는 없다.
- 완료 조건(두 종류 각각 공개 범위별 거부·조회만·등록·수정·삭제, 미래 날짜 등 기존 검증, `./gradlew test`)을 모두 확인하고 개발자가 변경을 확인해 G12를 `passes: true`로 바꿨다.

**다음 할 일**
- 다음 항목은 G13(보호자의 환자 복약 조회와 복용 체크)이다.
- `BowelService.editBowelRecord`의 "소유권 확인을 거친 기록이므로 기록의 주인이 요청한 사람이다." 주석은 보호자 수정에서 맞지 않는다. 개발자가 정리한다.
- `GuardianMealService`의 쓰지 않는 import(`MealRecord`, `User`)와 `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-04 · G13 보호자의 환자 복약 조회와 복용 체크

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (1097개)
- 계획을 개발자에게 확인받고 G10~G12와 같은 구조로 뼈대를 만들었다.
  - `GuardianMedicationController`(`domain/guardian/medication/controller`): `/api/guardian/patients/{patientId}/record/medication`에 날짜별 조회(`GET /daily?date`)·기간 조회(`GET ?from&to`)·체크 토글(`POST /{userMedicineId}/{takenDate}/{doseNumber}/toggle`) 3개. 응답 DTO는 기존 `DailyMedicationResponse`, `MedicationLogResponse`, `MedicationToggleResponse`를 그대로 쓴다.
  - `GuardianMedicationService`(`domain/guardian/medication/service`): 메서드 3개 본문은 TODO. `GuardianAccessChecker`, `MedicationLogService`를 주입했다. 클래스는 `@Transactional(readOnly = true)`, 토글은 `@Transactional`이다.
- `GuardianMedicationTest`(59)를 작성했다. 환자1은 펜타사 하루 2회, 환자2는 펜타사 하루 1회이고, 일정 시작일을 7일 전으로 당겨 지난 날짜도 체크할 수 있게 했다. 오늘 1회차는 두 환자 모두 본인이 체크해 둔다.
  - 공개 범위별: 비공개는 3개 모두 404·G007이고 `medication_log` 그대로. 보기만은 조회 2개만 200, 토글(체크·취소 모두)은 404이고 DB 그대로. 수정 가능은 3개 모두 200. 다른 종류만 열면 복약은 여전히 막힌다.
  - 조회: 날짜별·기간 응답이 환자 본인 API 응답과 같다, 기간은 날짜순·`from`/`to` 포함·기간 밖과 취소한 기록 제외, 지난 날짜의 날짜별 조회, `from > to`는 400, 환자2 경로에서는 환자2의 약·기록만.
  - 체크·취소: 보호자 체크는 환자의 기록이 되고 `last_written_by_id`가 보호자, 날짜별 `guardianWrittenDoses`와 기간 `writtenByGuardian`에 보호자 회차만 나온다(환자 API로 봐도 같다). 지난 날짜 체크. 보호자에게 복용 약·기록이 생기지 않는다. 환자가 체크한 회차를 보호자가 취소하면 삭제 표시. 환자가 취소한 회차를 보호자가 다시 체크하면 같은 행이 되살아나고 작성자가 보호자(4.4). 환자가 취소 후 다시 체크하면 false, 보호자가 다시 하면 true(Q13). 해제 후에도 true(Q14). 환자2 경로 체크는 환자2 기록만 바꾼다.
  - 기존 검증(완료 조건 2, 수정 가능): 회차 순서 체크 ML002·취소 ML003, 회차 0·음수·상한 초과 ML001, 미래 날짜 D002, 일정 시작 전 날짜 S002, 중단한 약의 체크·취소 ML004(중단한 약의 기록은 조회에 그대로 나온다), 환자1 경로에 환자2의 약 id·없는 약 id는 UM001 404. 모두 DB 그대로.
  - 거부: 연결 안 된 보호자, 환자 쪽·보호자 쪽 해제 다음 요청, 수정 가능→보기만·비공개로 줄인 다음 요청, 환자가 자기 id로 호출, 기타 계정, 없는 환자 id 모두 404·G007. 비공개·보기만이면 회차·순서·미래 날짜·일정 전·남의 약·없는 약·중단한 약 오류도 G007, 비공개면 `from > to`도 G007(권한 검사가 먼저). 토큰 없으면 401.
  - 형식 오류(A안): 공개 범위와 상관없이 `date`·`to` 누락, 날짜 형식 오류, 토글 경로의 날짜(`2026-13-01`, `20261001`)·회차·약 id 형식 오류, 환자 id 형식 오류는 400이고 DB 그대로.
- 테스트 검증: 저장소 밖 임시 복사본에 임시 구현(작성자 인자를 받는 `MedicationLogService.toggleMedicationLog` 포함)을 넣어 `./gradlew test --rerun`을 돌렸다. 1156개 중 새 테스트 59개는 모두 통과했고, 실패 5개는 `MedicationLogServiceTest`의 체크 성공 경로(작성자를 조회하는데 스텁이 없음 — 리뷰 단계에서 Claude가 맞출 부분)였다. 복사본은 지웠다. (실제 `src/main`의 TODO는 그대로다)
- 실제 저장소 `./gradlew test --rerun` 결과: 1156개 중 1101개 통과, 55개 실패. 실패는 모두 새 테스트이고 TODO(500) 때문이다. 기존 1097개와 서비스까지 가지 않는 새 테스트 4개(형식 오류 3, 401 1)는 통과한다.

**결정한 것**
- G10 결정(검증 순서 A안, `domain/guardian` 아래 위치, 작성자 인자는 개발자가 바꾸고 기존 단위 테스트 호출부는 리뷰 단계에서 Claude가 맞춘다)을 그대로 따른다.
- 이번 항목은 개발자가 TODO를 직접 구현한다.

**개발자 구현 대기**
- `MedicationLogService.toggleMedicationLog` — 작성자(`writerId`)를 받아 `markWrittenBy`에 넘기도록 변경. 지금은 `userMedicine.getUser()`를 넘겨 보호자가 체크해도 작성자가 환자가 된다. `MedicationLogController`는 자기 id를 주인·작성자로 넘긴다 (4.4, Q13, G08 결정)
- `GuardianMedicationService` — design.md 3.3, 3.4, 4.3, 4.4, Q11, Q13
  - `getDailyMedication(guardianId, patientId, date)` — VIEW
  - `getMedicationLogsByPeriod(guardianId, patientId, from, to)` — VIEW
  - `toggleMedicationLog(guardianId, patientId, userMedicineId, takenDate, doseNumber)` — EDIT

**다음 할 일**
- 개발자가 위 메서드를 구현하면 리뷰 단계를 진행한다. (`MedicationLogServiceTest`의 토글 호출 17곳과 생성자·작성자 조회 스텁 맞추기 → 테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G13 `passes: true`, 커밋)
- `BowelService.editBowelRecord`의 "소유권 확인을 거친 기록이므로 기록의 주인이 요청한 사람이다." 주석은 보호자 수정에서 맞지 않는다. 개발자가 정리한다. `MedicationLogService.toggleMedicationLog`의 "소유권 확인을 거친 약이므로 약의 주인이 요청한 사람이다." 주석도 같다.
- `GuardianMealService`의 쓰지 않는 import(`MealRecord`, `User`)와 `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-04 · G13 보호자의 환자 복약 조회와 복용 체크 (리뷰)

**한 일**
- 개발자가 `MedicationLogService.toggleMedicationLog`에 작성자(`writerId`)를 추가하고(작성자 조회는 모든 검사를 통과한 뒤, `USER_NOT_FOUND`), `MedicationLogController`가 자기 id를 주인·작성자로 넘기게 바꿨다. `GuardianMedicationService` 3개 메서드를 구현했다.
- Claude가 한 것: `MedicationLogServiceTest`의 생성자에 `UserRepository`를 넣고 토글 호출 16곳을 새 시그니처에 맞췄다. 체크 성공 테스트 5개에 작성자 조회 스텁을 넣었다. 보호자 체크(작성자 보호자), 보호자 복원(작성자가 보호자로 바뀜), 보호자 취소(작성자 그대로, `users` 조회 없음) 단위 테스트 3개를 추가했다.
- 리뷰에서 짚은 것과 고친 것:
  - `toggleMedicationLog`: 처음에는 `AccessMode.READ`로 검사해 "보기만" 보호자도 체크·취소가 되고, 보기만이면 회차·중단한 약 오류가 G007 대신 400으로 나갔다(5개 실패, 1159개 중 1154개 통과) → `WRITE`
- 수정 뒤에는 개발자 요청으로 실패했던 테스트가 있는 `GuardianMedicationTest$ByAccess`, `$Denied`, `$ExistingValidation`(41개)만 `--rerun`으로 돌려 모두 통과했다. 바뀐 곳은 `GuardianMedicationService`의 접근 모드 한 줄뿐이고, 나머지는 수정 전 전체 실행(1159개)에서 통과했다.
- 완료 조건(공개 범위별 거부·조회만·체크·취소, 회차 순서·중단한 약 등 기존 검증, `./gradlew test`)을 확인하고 G13을 `passes: true`로 바꿨다.

**결정한 것**
- 보호자 토글은 체크·취소 모두 `WRITE`로 검사한다. (design.md 3.3)

**다음 할 일**
- 다음 항목은 G14(보호자의 환자 복용 약 관리: 등록·수정·중단)이다. design.md 5.4(행 잠금)와 C3, C6을 함께 본다.
- `MedicationLogService.toggleMedicationLog`의 "소유권 확인을 거친 약이므로 약의 주인이 요청한 사람이다." 주석은 보호자 체크에서 맞지 않고, "이전 회차 안먹혔는데 체크된거면 예외" 주석은 "이전 회차가 체크되지 않았으면 체크할 수 없다"가 정확하다. 개발자가 정리한다.
- `BowelService.editBowelRecord`의 "소유권 확인을 거친 기록이므로 기록의 주인이 요청한 사람이다." 주석도 개발자가 정리한다.
- `GuardianMealService`의 쓰지 않는 import(`MealRecord`, `User`)와 `GuardianAccessChecker`의 쓰지 않는 import(`User`, `java.util.Optional`)는 개발자가 필요하면 지운다.
- 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`(git 무시 대상)은 필요 없으면 개발자가 지운다.

### 2026-12-06 · G14 보호자의 환자 복용 약 관리(등록·수정·중단)

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (1159개)
- 계획을 개발자에게 확인받고 G10~G13과 같은 구조로 뼈대를 만들었다.
  - `GuardianUserMedicineController`(`domain/guardian/medication/controller`): `/api/guardian/patients/{patientId}/medicines`에 목록(`GET`)·등록(`POST`)·수정(`PUT /{userMedicineId}`)·중단(`DELETE /{userMedicineId}`) 4개. 요청·응답 DTO는 기존 `UserMedicineCreateRequest`, `UserMedicineUpdateRequest`, `UserMedicineResponse`를 그대로 쓴다.
  - `GuardianUserMedicineService`(`domain/guardian/medication/service`): 메서드 4개 본문은 TODO. `GuardianAccessChecker`, `UserMedicineService`를 주입했다. 클래스는 `@Transactional(readOnly = true)`, 등록·수정·중단은 `@Transactional`이다.
  - 잠금 조회: `UserMedicineRepository.findByIdForUpdate` (`@Lock(PESSIMISTIC_WRITE)` + `@Query`, 끊은 약도 찾는다). 등록에 쓸 `UserRepository.findByIdForUpdate`는 G04에서 만든 것을 쓴다.
- `GuardianUserMedicineTest`(73)를 작성했다. 환자1은 펜타사 하루 2회, 환자2는 펜타사 하루 1회이고, 일정 시작일을 7일 전으로 당겨 수정하면 "닫고 새로 만들기" 경로를 탄다.
  - 공개 범위별: 비공개는 4개 모두 404·G007이고 `user_medicine`·`medication_schedule` 그대로. 보기만은 목록만 200, 등록·수정·중단은 404이고 DB 그대로. 수정 가능은 4개 모두 200. 다른 종류만 열면 여전히 막힌다.
  - 목록: 환자 본인 API 응답과 같다, 중단한 약은 빠진다, 환자2 경로에서는 환자2의 약만.
  - 등록: 환자의 약이 되고(`user_id` 환자), 오늘 시작하는 일정의 작성자는 보호자, 응답·목록의 `writtenByGuardian` true(C3, 환자 API로 봐도 같다). 보호자에게 약이 생기지 않는다. 환자가 먹는 약을 보호자가, 보호자가 등록한 약을 환자가 등록하면 409 UM002. 중단한 약은 보호자가 새로 등록할 수 있다. 환자2 경로 등록은 환자2의 약.
  - 수정·일정 이력: 지난날 시작한 일정은 오늘로 닫히고(작성자 환자 그대로) 오늘부터 보호자 작성 일정이 생긴다. 지난 날짜 화면은 그때 일정(2회), 오늘은 새 일정(3회). 오늘 시작한 일정은 같은 행을 덮어쓰고 작성자가 보호자. 같은 날 환자가 다시 고치면 행이 늘지 않고 false, 보호자가 또 고치면 true(Q13). 해제 후에도 true(Q14). 환자2 경로 수정은 환자2 일정만.
  - 중단: 삭제 표시·`deleted_at`, 현재 일정이 오늘로 닫히고 작성자는 그대로, 목록에서 빠진다. 복용 기록은 그대로이고 그날 화면에 `stopped`로 남는다. 다시 중단·수정은 UM001이고 DB 그대로. 환자2 경로 중단은 환자2의 약만.
  - 기존 검증(수정 가능): 비활성 약·없는 약 MD001, 제형에 맞지 않는 복용량 UM003(등록·수정), 환자1 경로에 환자2의 약 id·없는 약 id는 수정·중단 모두 UM001. 모두 DB 그대로.
  - 거부: 연결 안 된 보호자, 환자 쪽·보호자 쪽 해제 다음 요청, 수정 가능→보기만·비공개로 줄인 다음 요청, 환자가 자기 id로 호출, 기타 계정, 없는 환자 id 모두 404·G007. 비공개·보기만이면 중복·비활성 약·복용량·남의 약·없는 약·중단한 약 오류도 G007(권한 검사가 먼저). 토큰 없으면 401.
  - 형식 오류(A안): 공개 범위와 상관없이 깨진 JSON, 없는 복용 방식 값, DTO 검증(약 누락, 하루 횟수 범위, 복용 방식 누락, 복용 방식과 맞지 않는 값, 간격 누락, 메모 21자), 약 id·환자 id 형식 오류는 400이고 DB 그대로.
  - 동시성(각 3회 반복): 지난날 시작한 일정을 환자 3번·보호자 3번 동시에 고쳐도 모두 200, 현재 일정 1개(전체 2개)이고 그 뒤 수정·목록·체크가 된다. 같은 약을 환자 3번·보호자 3번 동시에 등록하면 200은 1개·나머지 409, 활성 약 1개. 중단 2번(환자·보호자)과 수정 4번이 동시에 와도 중단은 한 번만 되고(200·404) 열린 일정이 남지 않는다.
- `MedicationRepositoryTest`에 `findByIdForUpdate` 테스트 1개(끊은 약도 찾고, 없는 id는 빈 값)를 추가했다.
- 테스트 검증: 저장소 밖 임시 복사본에 임시 구현(작성자 인자와 잠금을 넣은 `UserMedicineService` 포함)을 넣어 `./gradlew test --rerun`을 돌렸다. 1233개 중 새 테스트 74개는 모두 통과했고, 실패 10개는 `UserMedicineServiceTest`(목이 `findById`만 스텁해서 잠금 조회가 빈 값 — 리뷰 단계에서 Claude가 맞출 부분)였다. 같은 복사본에서 잠금만 `findById`로 되돌리면 동시성 테스트 9개가 모두 실패했다(현재 일정 6개, 중단 2번 모두 200·500 발생, 활성 약 4~6개). 복사본은 지웠다. (실제 `src/main`의 TODO는 그대로다)
- 실제 저장소 `./gradlew test --rerun` 결과: 1233개 중 1164개 통과, 69개 실패. 실패는 모두 새 테스트이고 TODO(500) 때문이다. 기존 1159개, 리포지토리 테스트 1개, 서비스까지 가지 않는 새 테스트 4개(형식 오류 3, 401 1)는 통과한다.

**결정한 것**
- G10 결정(검증 순서 A안, `domain/guardian` 아래 위치, 작성자 인자는 개발자가 바꾸고 기존 단위 테스트 호출부는 리뷰 단계에서 Claude가 맞춘다)을 그대로 따른다.
- 닫히기만 하는 일정(지난날 시작한 일정을 수정할 때의 이전 일정, 중단할 때의 현재 일정)은 `last_written_by_id`를 바꾸지 않는다. 닫힌 일정의 작성자는 어디에도 표시되지 않는다(C3). (개발자 확인)
- 잠금은 `UserMedicineService` 안에서 건다. 환자 API와 보호자 API가 모두 이 서비스를 지나므로 환자·보호자 동시 요청을 함께 막는다. 수정·중단은 `user_medicine` 행을, 등록은 환자의 `users` 행을 잠근다. 일정 행은 수정할 때마다 닫히고 새로 생겨서 잠금 기준으로 쓰지 않는다. (5.4, C6, 개발자 확인)
- 같은 날 여러 번 수정하면 그날 일정 한 줄을 덮어쓴다(기존 규칙). 같은 날의 중간값과 중간 작성자는 남지 않는다. 모든 변경 내역을 남기는 이력 테이블은 G14 범위 밖이며 필요하면 따로 항목으로 잡는다. (개발자 확인)

**개발자 구현 대기**
- `UserMedicineService.createUserMedicine` — 작성자(`writerId`)를 받아 일정의 `markWrittenBy`에 넘기도록 변경. 지금은 기록 주인(`user`)을 넘겨 보호자가 등록해도 환자 작성이 된다. 환자의 `users` 행을 `findByIdForUpdate`로 잠근 뒤 중복 검사를 한다 (4.4, 5.4, C3, C6)
- `UserMedicineService.editUserMedicine` — 작성자(`writerId`)를 받아 새로 만들거나 덮어쓰는 일정의 `markWrittenBy`에 넘기도록 변경. 지금은 `userMedicine.getUser()`를 넘긴다. 닫는 이전 일정의 작성자는 바꾸지 않는다 (4.4, Q13, C3, G14 결정)
- `UserMedicineService.findMyActiveMedicine` — `findById` 대신 `findByIdForUpdate`로 약 행을 잠근다. 수정·중단이 이 메서드를 거치므로 둘 다 잠긴다. 잠금이 현재 일정 조회(`findCurrent`)보다 먼저여야 한다 (5.4, C6)
- `UserMedicineController` — 자기 id를 주인·작성자로 넘긴다
- `GuardianUserMedicineService` — design.md 3.3, 3.4, 4.3, 4.4, 5.4, Q11, Q13, C3, C6
  - `getMedicines(guardianId, patientId)` — VIEW
  - `createUserMedicine(guardianId, patientId, request)` — EDIT
  - `editUserMedicine(guardianId, patientId, userMedicineId, request)` — EDIT
  - `deleteUserMedicine(guardianId, patientId, userMedicineId)` — EDIT

**다음 할 일**
- 개발자가 위 메서드를 구현하면 리뷰 단계를 진행한다. (`UserMedicineServiceTest`의 등록·수정 호출부와 잠금 조회·작성자 조회 스텁 맞추기 → 테스트 실행 → design.md·CLAUDE.md 기준 리뷰 → 통과하면 G14 `passes: true`, 커밋)
- `UserMedicineService.editUserMedicine`의 "닫는 UPDATE를 새 일정 INSERT보다 먼저 보낸다 (현재 일정 유니크)" 주석은 실제로는 유니크 제약이 없어 맞지 않는다(5.4). "소유권 확인을 거친 약이므로 약의 주인이 요청한 사람이다." 주석도 보호자 수정에서 맞지 않는다. 개발자가 정리한다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 같은 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-08 · G14 보호자의 환자 복용 약 관리(등록·수정·중단) (리뷰)

**한 일**
- 개발자가 `UserMedicineService.createUserMedicine`·`editUserMedicine`에 작성자(`writerId`)를 추가하고, `findMyActiveMedicine`을 `findByIdForUpdate`로 바꾸고, `UserMedicineController`가 자기 id를 주인·작성자로 넘기게 했다. `GuardianUserMedicineService` 4개 메서드를 구현했다.
- Claude가 한 것: `UserMedicineServiceTest`의 등록·수정 호출부를 새 시그니처에 맞추고, 스텁을 설계대로 바꿨다(등록은 주인 `users` 행을 `findByIdForUpdate`, 작성자는 `findById`. 수정·중단은 `user_medicine` 행을 `findByIdForUpdate`). 다음 단위 테스트를 추가하거나 보강했다: 보호자 등록(주인 환자·작성자 보호자), 보호자 수정(닫고 새로 만들기·같은 날 덮어쓰기), 닫히는 일정의 작성자 유지, 잠금 순서(등록은 잠금 → 중복 검사, 수정은 잠금 → 현재 일정 조회), 중단은 `users` 조회 없음.
- 리뷰에서 짚은 것과 고친 것:
  - `createUserMedicine`: 처음에는 주인을 `findById`로 읽어 잠그지 않아서, 동시 등록 3회 반복에서 같은 약이 3~5개 등록됐다(8개 실패, 1236개 중 1228개 통과). 개발자가 `findByIdForUpdate`로 바꿨다 (5.4, C6)
  - 맞지 않는 주석 3개는 개발자 요청으로 Claude가 고쳤다. 클래스 위 "복용 일정 이력테이블" → 서비스 역할·두 테이블 분리 이유·`userId`/`writerId` 뜻·잠금 설명. 수정의 "약의 주인이 요청한 사람이다" → 저장한 사람을 작성자로 남기고 닫히는 일정은 바꾸지 않는다. "(현재 일정 유니크)" → 현재 일정 1개는 DB 제약이 아니라 행 잠금으로 지킨다. 등록과 `findMyActiveMedicine`의 잠금에도 이유를 한 줄씩 달았다.
- 잠금 수정 뒤 `./gradlew test --rerun` 1236개 모두 통과했다. 주석을 고친 뒤 `./gradlew test`를 다시 돌려 통과를 확인했다.
- 완료 조건('수정 가능'일 때만 등록·수정·중단과 일정 이력, 동시 수정·동시 등록 동시성, `./gradlew test`)을 확인하고 개발자가 리뷰를 마쳐 G14를 `passes: true`로 바꿨다.

**결정한 것**
- 없음 (G14 뼈대 세션의 결정을 그대로 따랐다)

**다음 할 일**
- 다음 항목은 G15(보호자 API 전체 권한 통합 테스트)이다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-09 · G15 보호자 API 전체 권한 통합 테스트

**한 일**
- 시작 전 `./gradlew test --rerun` 통과를 확인했다. (1236개)
- G15는 `src/main`에 바꿀 곳이 없어 TODO 뼈대 없이 테스트만 만들기로 개발자에게 확인받았다. 모두 통과하면 개발자 리뷰를 받고, 실패하면 원인만 보고한다.
- `GuardianPermissionMatrixTest`(221)를 작성했다. 환자1·환자2는 보호자1과, 환자3은 보호자2와 연결했다. 세 환자는 각자 식사·배변 1개, 오늘 체중·수면, 펜타사(하루 2회, 오늘 1회차 체크)를 가진다. 보호자의 환자 기록 API 24개(식사 6, 배변 5, 체중 3, 수면 3, 복약 3, 내 약 4)를 종류·필요 범위와 함께 enum 하나에 모았다.
  - ① 5종 × 3단계 × 동작별(72): API마다 그 종류를 PRIVATE·VIEW·EDIT로 바꿔 부른다. 대상 종류가 PRIVATE·VIEW면 나머지 4종은 EDIT(다른 종류가 열려 있어도 새지 않는다), EDIT면 나머지는 PRIVATE(다른 종류에 기대지 않는다). 허용이면 200이고 환자2·환자3의 기록은 그대로이며 보호자 소유 기록이 생기지 않는다. 거부면 404·G007·`data null`이고 기록 테이블 9개 스냅숏이 그대로다.
  - ② 남의 기록 id(29): 공개 범위를 모두 EDIT로 열고, 기록 id를 받는 API 9개(식사·배변 단건·수정·삭제, 복용 체크, 내 약 수정·중단)에 "환자1 경로·환자2 기록", "환자2 경로·환자1 기록", "환자1 경로·환자3(연결 안 됨) 기록"을 넣으면 각 종류의 기존 404 문구이고 DB 그대로다. 체중·수면은 환자1에게만 기록이 없는 날짜를 환자1 경로로 조회(빈 목록)·삭제(기존 404)·등록(환자1 기록만 생김)해도 환자2·환자3의 같은 날짜 기록은 그대로다.
  - ③ 해제·축소 직후(120): 24개 API 각각 EDIT에서 한 번 200을 본 뒤, 같은 토큰으로 환자 쪽 해제·보호자 쪽 해제(다음 요청 404·G007, DB 그대로, 환자2 경로는 그대로 200), 그 종류만 VIEW로 축소(쓰기 404·G007, 조회 200), PRIVATE로 축소(404·G007), 해제 후 재연결(전부 비공개로 초기화되어 404·G007, Q8)을 확인했다.
- 테스트 검증(저장소 밖 임시 복사본, 새 테스트만 실행, 복사본은 지웠다):
  - 복사본 1: 내 약 등록이 식사 칸을 검사, 수면 삭제를 READ로 검사, 배변 소유권 검사 제거 → 221개 중 16개 실패(내 약 등록 5, 수면 삭제 2, 배변 남의 id 9). 바꾼 세 곳에서 나와야 할 개수와 같다.
  - 복사본 2: 접근 판단이 공개 범위 단계를 무시(연결만 확인) → 102개 실패. 거부여야 하는 경우 수(① 39, ③ 보기만 축소 15·비공개 축소 24·재연결 24)와 같다.
- 실제 저장소 `./gradlew test --rerun`: 1457개 모두 통과했다. (기존 1236 + 새 221)
- 완료 조건(5종 × 3단계 × 동작별, 남의 기록 id 404, 해제·축소 직후 거부, `./gradlew test --rerun`)을 모두 확인해 G15를 `passes: true`로 바꿨다.

**결정한 것**
- G15는 테스트만 만드는 항목이라 TODO 뼈대 없이 진행했다. 백엔드 테스트는 개발자가 리뷰하지 않고 Claude가 작성·검증·완료 처리·커밋까지 맡는다. (개발자 확인)
- 종류별 테스트(G10~G14)와 겹치는 부분이 있지만 고치지 않는다. 이 테스트는 모든 API를 한 표로 놓고 권한만 본다.

**다음 할 일**
- 다음 항목은 G16(프론트: 보호자 API 모듈·타입과 '현재 보고 있는 환자' 상태)이다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-09 · G16 프론트: 보호자 API 모듈·타입과 '현재 보고 있는 환자' 상태

**한 일**
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다.
- 프론트는 Claude 담당이라 TODO 뼈대 없이 계획을 개발자에게 확인받고 바로 구현했다.
- `api/guardian.ts`: 공개 범위·보호자·초대 코드·연결된 환자 타입, 환자 쪽 `myGuardianApi`(3.1), 보호자 쪽 `guardianApi`(3.2)를 만들었다.
- 기존 응답 타입에 `writtenByGuardian`(식사·배변·체중·수면·내 약), `guardianWrittenDoses`(날짜별 복약)를 추가했다(3.4). 화면 표시는 G24에서 한다.
- `api/recordPaths.ts`, `api/record.ts`: 기록 API를 경로 앞부분(`RecordPaths`)을 받는 팩토리(`createMealApi` 등)로 바꿨다. 내 기록은 `/record`·`/my-medicines`, 환자 기록은 `/guardian/patients/{id}/record`·`/guardian/patients/{id}/medicines`다. 기존 `mealApi` 등은 내 기록용 인스턴스로 남겼고, 약 검색은 `medicationApi.searchMedicines` 그대로다.
- `features/guardian/RecordOwnerProvider`: 보호자면 연결된 환자 목록을 받아 고른 환자(localStorage `gutlog.currentPatientId`, 목록에 없으면 첫 번째)의 API를, 아니면 내 기록 API를 `useRecordApi()`로 준다. 대상이 바뀌면 아래 화면을 key로 새로 그려 이전 사람의 데이터가 섞이지 않게 했다. 로그아웃하면 저장한 환자 id를 지운다.
- 홈 요약, 기록 탭, 식사·배변·복약·수면 목록·상세·입력, 내 약, 체중의 기록 API 호출을 모두 `useRecordApi()`로 바꿨다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (새로 만든 환자 계정 `g16patient`, 각 단계에서 보낸 요청 경로도 확인):
  - 로그인 → 홈: 식사 0회·배변 0회·약 없음·수면 기록 없음. 요청은 `/api/record/**`만 있고 `/api/guardian/**`은 없다.
  - 기록 탭 식사 추가: 날짜·시각 기본값, 음식 "죽, 두부" 칩 입력, 저장 → 목록에 "죽 · 두부"(`POST /api/record/meal`). 음식 목록은 한 번만 요청했다.
  - 식사를 눌러 수정 화면 → "바나나" 추가 저장 → "죽 · 두부 · 바나나"(`PUT /api/record/meal/2`). 다시 들어가 삭제 → 확인창 → 목록에서 사라짐(`DELETE`).
  - 배변 추가: 4형·혈변 없음·통증 2 저장 → 목록 표시. 통증 3으로 수정 → "통증 3 · 보통". 삭제 확인창 → "이 날의 배변 기록이 없어요".
  - "먹는 약 등록하기" → 펜타사 정제·매일·하루 2회 저장 → 기록 탭 복약에 0 / 2와 회차 버튼. 1회차를 누르면 체크되고 1 / 2(`POST /api/record/medication/2/2026-12-09/1/toggle`).
  - 기록 탭 수면 7시간 30분 저장(`PUT /api/record/sleep/2026-12-09`) → 홈에 복약 1 / 2, 수면 7시간 30분.
  - 식사·배변·복약·수면 상세와 내 약 관리 화면을 열어 오류 문구 없이 표시되는 것을 봤다. 내 약을 눌러 하루 3회로 수정 → "하루 3회". 다시 들어가 삭제 → "복용을 중단할까요?" 확인창 → 0개.
  - 마이페이지: 프로필, 오늘 체중 58.4 저장 → "오늘 58.4kg 기록이 있어요"와 그래프. 체중 기록 관리에서 삭제 확인창 → "이 기간 체중 기록이 없어요". 수면 상세에서 수면 삭제 확인창 → 삭제됨.
  - 로그아웃 → 로그인 화면, localStorage의 토큰과 `gutlog.currentPatientId`가 모두 지워졌다.
- 완료 조건 밖 확인: 보호자 계정 `g16guardian`을 `g16patient`와 연결하고(식사·배변·복약·수면 VIEW, 체중 PRIVATE) 로그인하면, 환자 목록을 받은 뒤 홈이 `/api/guardian/patients/3/record/**`로 다시 불러와 환자의 식사 1회를 보여줬다. 목록을 받기 전에는 내 기록 경로를 한 번 불러 404가 나고, 마이페이지 체중은 비공개라 "기록을 찾을 수 없습니다."가 보인다. 이 둘은 G19·G20에서 처리한다.
- 완료 조건을 모두 확인해 G16을 `passes: true`로 바꿨다.

**결정한 것**
- 보던 환자는 localStorage에 두고 로그아웃하면 지운다. 저장한 환자가 목록에 없으면 첫 번째 환자를 본다. (개발자 확인)
- 보호자가 환자를 고르기 전(목록을 받는 중, 연결 없음)에는 내 기록 API를 그대로 둔다. 이 화면을 막는 것은 G19가 맡는다.

**다음 할 일**
- 다음 항목은 G17(환자 마이페이지 '보호자' 탭)이다. Q16(페이지 안 탭인지 별도 화면인지)을 먼저 개발자에게 묻는다.
- 개발 DB에 확인용 계정 `g16patient`(환자, 비밀번호 `Test1234!`)와 `g16guardian`(보호자, 같은 비밀번호)이 연결된 채 남아 있다. 남은 기록은 식사 1개(흰죽), 중단한 펜타사 정제와 그 복용 체크 1회다. G17 이후 확인에 다시 쓸 수 있다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-09 · G17 프론트: 환자 마이페이지 보호자 연결 화면

**한 일**
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다. (G16 커밋 직후)
- Q16을 개발자에게 물어 정하고, 계획을 확인받은 뒤 구현했다.
- `features/guardian/MyGuardianPage.tsx` (`/mypage/guardian`, 환자만): 들어오면 연결 상태와 초대 코드를 같이 받는다. 환자가 아니면 마이페이지로 보낸다.
  - `InviteCodeSection`: 보호자가 없을 때. 코드 받기, 코드와 남은 시간(1초마다), 코드 복사, 새 코드 받기. 만료되면 코드를 흐리게 하고 취소선과 "만료됐어요"를 보여준다. 409(이미 연결됨)면 상태를 다시 받는다. 복사가 실패하면 카드 안에 오류로 보여준다(토스트는 완료 표시라 쓰지 않는다).
  - `ConnectedGuardianSection`: 보호자가 있을 때. 닉네임과 연결한 날, 확인창을 거친 연결 해제. 404(보호자가 먼저 해제)면 상태를 다시 받는다.
  - 코드가 살아 있는 동안 5초마다 `GET /my-guardian`으로 연결됐는지 확인한다. 화면이 가려져 있으면 건너뛰고, 만료되면 멈춘다.
  - `inviteCode.ts`: 서버 시각 읽기(소수 초 자릿수에 상관없이), 남은 시간 계산 훅, 화면 주소.
- 마이페이지에 "보호자 연결" 메뉴를 추가했다(환자만).
- 디자인 README에 "보호자 연결" 화면 규칙과 새 아이콘(`supervisor_account`, `link_off`, `content_copy`)을 추가했다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (개발자가 켠 서버, `g16patient`. 시작 전 API로 보호자 연결을 해제했다):
  - 마이페이지에 "보호자 연결" 메뉴가 보인다 → 누르면 `/mypage/guardian`, "초대 코드 받기"만 있다.
  - 발급: "초대 코드 받기" → 코드 QHHKGP, "9:58 남음"이 1초마다 줄어든다. "코드 복사"가 주 버튼, "새 코드 받기"는 테두리 버튼이다.
  - 복사: 창에 포커스가 없을 때는 카드 안에 "복사하지 못했어요…" 오류가 나왔다. 포커스를 준 뒤 마우스로 누르면 "코드를 복사했어요" 토스트가 나왔다.
  - 재발급: "새 코드 받기" → 8H885O. `g16guardian`이 API로 이전 코드 QHHKGP를 넣으면 404 "초대 코드가 올바르지 않거나 만료되었습니다.", 새 코드(소문자 8h885o)는 연결됐다.
  - 연결 상태: 보호자가 코드를 넣은 뒤 다시 들어가지 않아도 화면이 "연결된 보호자 · 보호십육 · 12월 9일 수요일에 연결"로 바뀌었다.
  - 해제: "연결 해제" → 확인창(기본 포커스 "취소"). 취소하면 그대로다. 다시 열어 "연결 해제" → "보호자 연결을 해제했어요" 토스트 → 초대 코드 화면으로 돌아왔다.
  - 만료: 코드 QVS7JW를 받은 뒤 페이지의 `Date.now`를 10분 앞당기자 1초 안에 취소선과 "만료됐어요. 새 코드를 받아 주세요."가 보이고, "새 코드 받기"가 주 버튼이 됐다. 만료 뒤 6초 동안 확인 요청이 없었고, 유효한 코드가 있을 때는 6초 동안 `GET /api/my-guardian` 1번을 보냈다.
  - 새로고침해도 같은 코드(8NPIF0)와 남은 시간이 나온다.
  - `g16guardian`으로 로그인하면 마이페이지에 메뉴가 없고, `/mypage/guardian`으로 직접 가면 `/mypage`로 돌아간다.
- 완료 조건을 모두 확인해 G17을 `passes: true`로 바꿨다.

**결정한 것**
- Q16: 마이페이지 안에 탭을 두지 않고, 마이페이지 메뉴를 눌러 들어가는 별도 화면(`/mypage/guardian`)으로 한다. (개발자 결정)
- 코드를 보여주는 동안 5초마다 연결됐는지 확인해 화면을 바로 바꾼다. 화면이 가려져 있거나 코드가 만료되면 확인하지 않는다. (개발자 확인)
- 남은 시간은 서버의 `expiresAt`과 기기 시계로 계산하고, 1초 미만이 남으면 만료로 보여준다. 실제 만료 판단은 서버가 한다.

**다음 할 일**
- 다음 항목은 G18(환자의 기록 종류별 공개 범위 설정)이다. `ConnectedGuardianSection` 아래에 붙인다.
- `g16patient`는 지금 보호자와 연결되지 않은 상태다. 발급해 둔 코드 8NPIF0은 10분 뒤 만료된다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-09 · G18 프론트: 환자의 기록 종류별 공개 범위 설정

**한 일**
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다. (G17 커밋 직후)
- 계획을 확인받고 구현했다. 저장 방식은 개발자가 "저장 버튼"으로 정했다.
- `features/guardian/GuardianAccessSection.tsx`: 보호자 연결 화면에서 "연결된 보호자" 아래에 둔다. 단계 뜻(비공개·보기만·수정 가능), 5종(식사·배변·복약·체중·수면)의 세그먼트, 바꾼 줄의 "바뀜" 표시, 복약 "수정 가능" 안내(Q11)가 있다. "저장"으로 5종 전체를 보낸다. 바뀐 게 없으면 "바꾼 내용이 없어요"(비활성), 저장 중에는 "저장 중…"이고 세그먼트도 막는다. 실패하면 카드 안에 오류를 보여주고 고른 값은 둔다. 404(연결 해제됨)면 안내한 뒤 상태를 다시 받는다.
- `features/guardian/access.ts`: 단계·종류 목록과 비교 함수.
- `SegmentedControl`에 `disabled`를 추가했다. (막히면 흐리게, hover 없음)
- 디자인 README의 "보호자 연결" 화면 규칙에 공개 범위 카드를 추가했다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (개발자가 켠 서버, `g16patient`. 시작 전 API로 `g16guardian`과 다시 연결했다):
  - 처음에는 5종 모두 비공개이고, 버튼은 "바꾼 내용이 없어요"(비활성)이다.
  - 식사 보기만·배변 수정 가능·복약 수정 가능·체중 보기만·수면 수정 가능으로 바꾸면 5줄에 "바뀜"이 붙고, 복약 아래에 "복용 체크와 약 등록·수정·중단까지 할 수 있어요"가 보이고, 버튼이 "저장"이 된다.
  - 저장 중: 페이지의 저장 요청을 3초 늦추고 "저장"을 누르자 버튼이 "저장 중…"(비활성)이 되고 세그먼트 15개가 모두 비활성이었다. 끝나자 "바꾼 내용이 없어요"로 돌아왔다.
  - 새로고침해도 위 값이 그대로였다. `g16guardian`의 환자 목록 `access`도 같은 값이었고, 보기만인 식사·체중은 조회 200, 등록·수정 404였다.
  - 한 종류씩: 식사→배변→복약→체중→수면 순서로 하나만 비공개로 바꿔 저장하고 새로고침할 때마다 그 종류만 바뀌어 유지됐다.
  - 실패: 저장 요청이 닿지 않게 하자 "서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요." 오류가 보이고, 고른 값(식사 보기만)과 "저장" 버튼이 남았다. 새로고침하면 서버 값은 비공개 그대로였다.
  - 연결 해제 뒤 저장: 수면을 보기만으로 고른 상태에서 보호자 쪽 API로 해제하고 "저장"을 누르자 "보호자 연결이 해제돼 있어요" 토스트 뒤 초대 코드 화면으로 바뀌었다.
- 완료 조건을 모두 확인해 G18을 `passes: true`로 바꿨다.

**결정한 것**
- 공개 범위는 고르는 즉시 저장하지 않고 "저장" 버튼으로 5종을 한 번에 저장한다. 건강정보를 여는 설정이라 실수로 누른 것이 바로 공개되지 않게 한다. (개발자 결정)

**다음 할 일**
- 다음 항목은 G19(보호자 온보딩: 초대 코드 입력 화면, 연결 전 홈 접근 막기)이다.
- `g16patient`는 지금 보호자와 연결되지 않은 상태다.
- 저장 중에도 "연결 해제" 버튼은 막지 않는다. 필요하면 G25 전체 확인 때 다시 본다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-09 · G19 프론트: 보호자 온보딩 (초대 코드 입력, 연결 전 접근 막기)

**한 일**
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다. (G18 커밋 직후)
- 계획을 확인받고 구현했다.
- `features/guardian/GuardianConnectPage.tsx` (`/guardian/connect`, 보호자만, 하단 탭 없음): 초대 코드 입력(영문 대문자·숫자 6자리로 자동 정리), "연결하기"(6자리 전에는 "코드 6자리를 입력하세요"로 비활성), 서버 오류 문구 그대로 표시, 로그아웃. 연결하면 그 환자를 보고 있는 환자로 정하고 홈으로 간다. 환자·기타는 홈으로 보낸다. 이미 환자가 있는 보호자가 오면 "홈으로 돌아가기"를 보여준다.
- `features/guardian/RequireGuardianLink.tsx`: 로그인한 화면(코드 입력 화면 제외) 앞의 가드. 내 정보를 받기 전에는 "불러오는 중", 보호자는 환자 목록을 받는 동안 "불러오는 중", 0명이면 코드 입력 화면으로 보낸다. 화면을 이동할 때와 앱으로 돌아올 때(`visibilitychange`) 목록을 다시 받는다. 환자·기타는 그대로 보여준다.
- `RecordOwnerProvider`에 `addConnectedPatient`를 추가했다. 연결 직후 목록을 다시 받기 전에 홈으로 가도 가드에 막히지 않게 한다.
- `AuthProvider`에 `/me` 실패 상태(`userLoadFailed`)와 `retryUser`를 추가했다. 가드가 내 정보를 기다리는데 네트워크 오류로 영영 로딩에 머무는 것을 막는다.
- `components/FullScreenStatus.tsx`(전체 화면 "불러오는 중…"·오류+다시 시도), `features/guardian/paths.ts`(화면 주소 모음)를 만들었다.
- 디자인 README에 "보호자 초대 코드 입력" 화면 규칙을 추가했다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (개발자가 켠 서버, 미연결 `g16guardian`):
  - 로그인 → `/guardian/connect`. 로그인 뒤 요청은 `/api/guardian/patients`뿐이고 `/api/record/**`는 없었다(G16 노트의 "목록 받기 전 404" 해결).
  - `/`, `/record`, `/stats`, `/mypage`, `/mypage/weight`, `/mypage/guardian`, `/record/meal`, `/record/medication/medicines`, `/record/bowel/new`, `/admin/medicines`, 없는 주소를 직접 열면 11개 모두 `/guardian/connect`로 갔다. `/record`에서 새로고침해도 요청은 `/me`와 환자 목록뿐이었다.
  - "zz zz-99"를 입력하면 칸에 "ZZZZ99"로 들어가고, 연결하기 → "초대 코드가 올바르지 않거나 만료되었습니다.". ZZZZ98 → 같은 문구. ZZZZ97(3번째) → "1분 뒤 다시 시도해 주세요.".
  - 막힌 동안 `g16patient`가 발급한 진짜 코드 81Z7Z2를 넣어도 "1분 뒤 다시 시도해 주세요.". 1분이 지난 뒤 소문자 "81z7z2"로 넣자 "지십육님과 연결됐어요" 토스트와 함께 홈이 열렸고, 요청은 모두 `/api/guardian/patients/3/record/**`였다. (공개 범위가 전부 비공개라 요약 칸은 "불러오지 못함"이다. 공개된 종류만 보여주는 것은 G20이다)
  - 환자 쪽 API로 해제한 뒤 하단 탭 "기록"을 누르자 `/guardian/connect`로 갔다.
  - 다시 연결(VHRBTX)해 홈이 열린 뒤 환자 쪽에서 해제하고 `visibilitychange`를 보내자(다른 탭에서 돌아온 경우) `/guardian/connect`로 갔다.
  - 코드 입력 화면의 "로그아웃" → 로그인 화면, localStorage가 비었다.
  - `g16patient`로 로그인하면 홈·기록·마이페이지·보호자 연결 화면이 오류 없이 열리고 `/api/guardian/**` 요청은 없었다. `/guardian/connect`로 직접 가면 홈으로 돌아갔다.
  - `/me` 요청을 막고 새로고침하자 "내 정보를 불러오지 못했어요…"와 "다시 시도"가 보였고, 막기를 풀고 다시 시도하자 기록 탭이 열렸다.
  - 가입 직후 흐름은 브라우저로 따로 확인하지 않았다. 회원가입은 기존대로 로그인 API 호출 뒤 `/`로 가므로, 위 로그인 → `/guardian/connect` 확인과 같은 경로다.
- 완료 조건을 모두 확인해 G19를 `passes: true`로 바꿨다.

**결정한 것**
- 연결이 해제됐는지는 화면을 이동할 때와 앱으로 돌아올 때 환자 목록을 다시 받아 알아챈다. 보던 중 요청이 404가 났을 때의 안내는 G21에서 한다. (개발자 확인)
- 새로고침 직후 내 정보(`/me`)를 받기 전에는 모든 계정에 "불러오는 중"을 잠깐 보여준다. 관리자 화면과 같은 방식이다. (개발자 확인)

**다음 할 일**
- 다음 항목은 G20(보호자 홈과 환자 전환)이다. Q17(보호자의 하단 탭 구성, 통계 탭, 체중 위치)을 먼저 개발자에게 묻는다.
- 2번째 환자 추가 진입점은 G20에서 만든다. 지금은 `/guardian/connect`로 직접 가야 한다.
- `g16patient`와 `g16guardian`은 지금 연결되지 않은 상태다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-09 · G20 보호자 홈과 환자 전환

**한 일**
- `features/home/HomePage.tsx`: 왼쪽 위 프로필 네모(모든 사용자), 보호자는 인사말 아래 "{환자}님의 기록을 보고 있어요", 공개된 종류만 그리기, 5종 모두 비공개면 빈 상태 카드. 시트가 열린 것은 주소 `?sheet=profile`에 둔다.
- `features/home/ProfileSheet.tsx`: 보호자 "환자 선택" 시트(열 때 목록 다시 받기, 보고 있는 환자 표시, 2명 미만이면 "환자 추가"), 환자·기타 "내 정보" 시트(환자만 보호자 줄).
- `components/BottomSheet.tsx`: 약 관리 시트에서 시트 껍데기를 떼어 공통 컴포넌트로 만들었다. `MyMedicinesSheet`는 이것을 쓴다.
- `features/guardian/access.ts`·`RecordOwnerContext.ts`: `permissionOf`, `useRecordPermission()` — 내 기록이면 모두 가능, 보고 있는 환자면 공개 범위대로 `{canView, canEdit}`.
- `TodaySummaryCard`: 보이는 종류만 요청하고 그 칸만 그린다(1~3열). ＋는 수정 가능일 때만. 수면 줄도 공개된 경우만.
- 체중: 카드를 마이페이지에서 홈으로 옮겼다(모든 사용자). 기록 관리 화면 주소를 `/mypage/weight` → `/weight`로 바꾸고 뒤로 가면 홈이다. `WeightCard`에 `canEdit`(보기만이면 입력칸 없이 추이 + "전체 보기").
- 디자인 README "홈"에 프로필 네모·시트·보호자 홈·체중 카드 규칙을 추가했다. STATUS.md의 체중 카드 위치를 고쳤다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (개발자가 켠 서버). 시작 전 API로 환자 `g20patient`(이십, 크론병)를 새로 만들고 `g16patient`(지십육)와 함께 `g16guardian`에 연결했다. 공개 범위는 지십육 식사 보기만·배변 수정 가능·복약 비공개·체중 보기만·수면 보기만, 이십 식사 수정 가능·나머지 비공개. 이십에 식사 3개(바나나 / 닭가슴살·밥 / 두부)와 체중을 넣었다.
  - `g16guardian` 로그인 → 홈. 프로필 네모 "지", "지십육님의 기록을 보고 있어요". 오늘의 기록은 식사 3회(＋ 없음)·배변 1회(＋ 있음)·혈변 1회 줄·수면 6시간 30분, 복약 칸 없음. 체중 카드는 입력칸 없이 추이와 "전체 보기". 요청은 `/api/guardian/patients/3/record/{meal,bowel,sleep,weight}`뿐이고 복약 요청은 없었다.
  - 프로필 네모 → "환자 선택" 시트: 지십육(보고 있는 환자 ✓)·이십. 2명이라 "환자 추가" 없음. 이십을 누르자 시트가 닫히고 "이십님의 기록을 보고 있어요", 식사 한 칸만(＋ 있음), 배변·복약·수면·체중 없음. 요청은 `/api/guardian/patients/35/record/meal`뿐이었다.
  - 이십을 보는 중 식사 칸 → 식사 상세에 두부·닭가슴살이 있고 흰죽은 없었다. 지십육으로 바꾸고 다시 들어가자 흰죽만 있고 두부는 없었다. (두 환자 모두 오늘 식사 3회라 API로 서로 다른 기록임을 확인했다)
  - 이십이 API로 5종을 모두 비공개로 바꾼 뒤 시트에서 이십을 고르자 `lock` + "이십님이 공개한 기록이 없어요" 카드만 보였고 기록 요청은 없었다.
  - 다시 연결해 이십(식사·체중 수정 가능)을 보는 중이면 체중 카드에 입력칸과 "기록 관리"가 보였다. 이 상태에서 이십이 API로 연결을 해제하고 프로필 네모를 누르자, 시트가 열린 채 목록에서 이십이 빠지고 "환자 추가"가 생겼으며 뒤 화면은 "지십육님의 기록을 보고 있어요"로 바뀌었다. (처음에는 다시 그려지면서 시트가 닫혀 버려 시트 상태를 주소로 옮겼다)
  - Esc로 닫으면 주소가 `/`로 돌아오고 화면 스크롤 막기도 풀렸다. "환자 추가" → `/guardian/connect`, 뒤로 → 홈.
  - `g16patient` 로그인 → 홈: 식사·배변·복약 3칸 모두 ＋, 수면 줄, 체중 카드(입력칸 + "기록 관리"). 요청은 모두 `/api/record/**`. 프로필 네모 → "내 정보": 지십육 / g16patient · 환자 · 크론병, 보호자 "보호십육", 마이페이지. 보호자 줄 → `/mypage/guardian`(시트 닫힘). 마이페이지에 체중 카드 없음. `/weight`의 뒤로 → 홈.
  - `g20patient`(연결 해제됨)의 "내 정보" 보호자 줄은 "없음". 새로 만든 기타 계정 `g20other`의 "내 정보"는 보호자 줄 없이 "g20other · 기타" + 마이페이지이고 `/api/my-guardian` 요청이 없었다.
- 완료 조건을 모두 확인해 G20을 `passes: true`로 바꿨다.

**결정한 것**
- Q17: 보호자도 하단 탭은 홈/기록/통계/마이페이지 그대로 둔다. 체중 카드는 모든 사용자에게 홈 탭(오늘의 기록 아래)에 둔다. 홈 왼쪽 위에 프로필 네모를 모든 사용자에게 두고, 보호자는 눌러서 환자를 바꾸고, 환자·기타는 내 정보 요약 시트를 연다. (개발자 확인)
- 보던 환자가 해제되면 홈은 남은 첫 환자로 바뀐다. 따로 안내하지는 않는다(보던 중 404 안내는 G21).

**다음 할 일**
- 다음 항목은 G21이다.
- 확인용 계정 상태: `g16patient`는 `g16guardian`과 연결돼 있다(식사 보기만·배변 수정 가능·복약 비공개·체중 보기만·수면 보기만). `g20patient`(이십)는 연결 해제 상태이고 식사 3개·체중 1개가 있다. 기타 계정 `g20other`가 있다. 비밀번호는 모두 `Test1234!`.
- 보호자의 마이페이지에 아직 "내 약 관리"가 보이고, 보호자 쪽 연결 해제 화면이 없다. 기록 탭·상세의 보기만 처리와 함께 G21~G23에서 다룬다.

### 2026-12-09 · G21 보호자의 환자 기록 보기

**한 일**
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다. (G20 커밋 직후)
- 계획을 확인받고 구현했다. 보기만 카드와 약 목록은 개발자가 정했다(아래 "결정한 것").
- 권한별 화면: `useRecordPermission()`으로 종류마다 `canView`·`canEdit`를 받아 그린다. 내 기록은 지금과 같다.
  - 기록 탭(`RecordPage`): 비공개 종류는 섹션을 그리지 않고, 4종 모두 비공개면 `NothingSharedCard`만(홈에서 떼어 같이 쓴다).
  - 보기만: 식사·배변 "＋ 추가"·빈 상태 링크 없음, 카드는 누를 수 없는 `div`(배변 메모는 전부 보임). 복약은 "내 약 관리" 없음, 회차는 `DoseStatus` 표시만. 수면은 기록 탭에서 값 한 줄(`SleepValue`), 수면 상세·체중 화면에서 입력 카드와 수정·삭제 버튼 없음.
  - 상세 전환 버튼(`DetailTop`)은 공개된 종류만(2개면 2열, 1개면 없음).
  - 보호자 마이페이지의 "내 약 관리"를 숨겼다.
- 주소 가드 `RequireRecordPermission`: 상세·수면·체중은 보기 이상, 입력 화면·약 관리 화면은 수정 가능일 때만. 못 보면 홈, 못 쓰면 그 종류 상세로 보낸다.
- 보는 중 권한 변화: `api/client.ts`에 환자 기록 API(`/guardian/patients/{id}/record|medicines`) 404 핸들러를 두고, `RecordOwnerProvider`가 등록해 환자 목록을 다시 받는다. `useAccessChangeNotice`가 이전·새 목록을 비교해 보던 환자의 해제("{환자}님과의 연결이 해제됐어요" 후 홈으로, 이미 홈이면 이동 안 함)와 범위 축소("{환자}님이 배변 기록을 보기만으로 바꿨어요", 여러 종류면 "기록 공개 범위를 바꿨어요")를 토스트로 알린다. 화면에서 내보내는 건 가드가 한다.
- 디자인 README에 "보호자가 보는 환자 기록" 절을 추가했다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (개발자가 켠 서버, `g16guardian`. 시작 전 `g16patient`에 배변 15:30(두 줄 메모), 메자반트(하루 2회, 1회차 체크), 로프민(필요할 때)을 넣고 5종 모두 보기만으로 바꿨다):
  - 기록 탭: 식사 3·배변 2·복약·수면 섹션이 보이고, 섹션 안의 누를 것은 "○○ 자세히 보기"와 복약 "더보기"뿐이다. 배변 메모가 두 줄 전부 보이고, 회차는 체크 색 표시, 수면은 "오늘 일어나기까지 6시간 30분".
  - 배변·식사·복약 상세: "＋ 추가"·"내 약 관리"가 없고 카드에 ›가 없다. 식사 이전 주는 "이 기간 식사 기록이 없어요"만 있고 링크가 없다. 로프민은 "이 날 먹은 기록 없음".
  - 수면 상세·체중 기록: "날짜를 지정해 기록" 카드와 목록의 수정·삭제 버튼이 없고 추이·목록만 있다.
  - 주소로 바로: `/record/meal/new`, `/record/meal/3/edit` → `/record/meal`, 배변 새·수정 → `/record/bowel`, `/record/medication/medicines`(+`/new`, `/34/edit`) → `/record/medication`. `/record/medication?sheet=medicines`는 시트가 열리지 않았다. 마이페이지에 "내 약 관리"가 없다.
  - 식사 비공개·배변/복약 수정 가능: 기록 탭에 식사 섹션이 없고 배변 "＋ 추가"·카드 링크, 복약 "내 약 관리"·회차 버튼이 있다. `/record/meal` → 홈. 배변 상세 전환 버튼은 배변·복약 2열.
  - 보는 중 축소 ①: 배변 15:30 수정 화면을 연 채 환자가 배변을 보기만으로 바꾸고 통증 2로 저장 → PUT 404 → "지십육님이 배변 기록을 보기만으로 바꿨어요" → `/record/bowel`(추가 없음).
  - 보는 중 축소 ②: 배변 상세에서 환자가 배변을 비공개로 바꾸고 이전 주 → 404 → "지십육님이 배변 기록을 비공개로 바꿨어요" → 홈.
  - 보는 중 축소 ③: 기록 탭에서 환자가 수면을 비공개로 바꾸고 8일을 누름 → 수면 404 → "지십육님이 수면 기록을 비공개로 바꿨어요", 수면 섹션이 사라지고 복약만 남았다.
  - 해제 ①(환자 1명): 복약 상세에서 환자가 해제하고 이전 주 → 404 7개 → "지십육님과의 연결이 해제됐어요" → `/guardian/connect`.
  - 해제 ②(환자 2명): API로 지십육·이십을 다시 연결하고 이십(체중 수정 가능)을 골라 `/weight`에서 이십이 해제 → "7일"을 누르자 404 → "이십님과의 연결이 해제됐어요" → 홈 "지십육님의 기록을 보고 있어요".
  - `g16patient`로 로그인: 기록 탭의 추가·수정 링크·내 약 관리·회차 버튼·수면 입력과 기록 삭제, `/record/meal/new`, 내 약 관리 화면, 수면·체중의 입력 카드와 수정·삭제, 마이페이지 "내 약 관리"가 모두 그대로였고 `/api/guardian/**` 요청이 없었다.
- 완료 조건을 모두 확인해 G21을 `passes: true`로 바꿨다.

**결정한 것**
- 보기만인 식사·배변 카드는 누를 수 없는 카드로 둔다. 읽기 전용 상세 화면은 만들지 않고, 배변 메모는 카드에서 전부 보여준다. (개발자 결정)
- 복약이 보기만이면 "내 약 관리"(약 목록)를 숨긴다. 그날 약은 복약 카드에 다 나온다. (개발자 결정)
- 보는 중 권한 변화는 환자 기록 API의 404와 기존의 화면 이동·앱 복귀 때 알아챈다. 가만히 보고만 있을 때 주기적으로 확인하지는 않는다.
- 범위가 넓어진 경우와 보호자가 직접 환자를 바꾼 경우는 안내하지 않는다.

**다음 할 일**
- 다음 항목은 G22(보호자의 식사·배변 대신 기록)이다.
- 확인용 계정 상태: `g16patient`(지십육)는 `g16guardian`과 연결돼 있다(식사 보기만·배변 수정 가능·복약 보기만·체중 보기만·수면 보기만). 메자반트(하루 2회)·로프민(필요할 때)이 복용 중이다. `g20patient`(이십)는 해제 상태다. 비밀번호는 모두 `Test1234!`.
- 안내 토스트에 완료 표시(`check_circle`) 아이콘이 붙는다. 토스트 종류를 나눌지는 G25 전체 확인 때 다시 본다.
- 보호자 쪽 연결 해제 화면이 아직 없다. features.json에 맡은 항목이 없어 개발자에게 넣을지 묻는다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-09 · G21 후속: 권한 변화를 안내창으로 알리고 새로고침

**한 일**
- G21 커밋 뒤 개발자 요청으로 바꿨다. 보호자가 요청을 보냈을 때 공개 범위가 바뀌어 있으면 안내하고 새로고침한다.
- `RecordOwnerProvider`: 환자 목록을 다시 받았을 때 보던 환자가 해제됐거나 범위가 줄었으면, 새 목록을 반영하지 않고 안내창을 띄운다. 확인을 누르면 해제는 `/`로, 범위 축소는 새로고침한다. 새로고침 뒤 볼 수 없게 된 화면은 `RequireRecordPermission`이 홈·상세로 보낸다. G21의 토스트(`useAccessChangeNotice`)는 지웠다.
- `access.ts`: `narrowedAccessMessage`를 `accessChangeNotice`(종류·제목·설명)로 바꿨다.
- `ConfirmDialog`: `cancelLabel={null}`이면 확인 버튼 하나만 있는 안내창이 된다(primary, 기본 포커스 확인, Esc·바탕으로 닫히지 않음). `confirmIcon={null}`, `confirmVariant`를 추가했다.
- 디자인 README의 ConfirmDialog 줄과 "보호자가 보는 환자 기록" 절을 고쳤다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (`g16guardian`):
  - 배변 수정 화면(수정 가능)을 연 채 환자가 배변을 보기만으로 바꾸고 통증 3으로 저장 → PUT 404 → 안내창 "지십육님이 공개 범위를 바꿨어요 / 배변 기록을 보기만으로 바꿨어요. 확인을 누르면 바뀐 범위로 새로고침해요." 버튼은 "확인" 하나이고 포커스가 있다. Esc와 바탕을 눌러도 닫히지 않았다. 확인 → 새로고침 → `/record/bowel`(추가 버튼 없음).
  - 배변 상세에서 환자가 배변을 비공개로 바꾸고 이전 주 → 안내창 "배변 기록을 비공개로 바꿨어요…" → 확인 → 홈.
  - 홈에서 환자가 연결을 해제하고 하단 탭 "기록"을 누름 → 화면 이동으로 목록을 다시 받아 안내창 "지십육님과의 연결이 해제됐어요 / 확인을 누르면 홈으로 돌아가요." → 확인 → 남은 환자가 없어 `/guardian/connect`.

**결정한 것**
- 권한 변화는 보호자가 요청을 보낼 때(기록 API 404, 화면 이동, 앱 복귀) 알아챈다. 주기적으로 확인하지 않는다. (개발자 결정)
- 알아채면 토스트 대신 반드시 확인해야 하는 안내창을 띄우고, 확인하면 새로고침한다. 넓어진 경우는 알리지 않는다. (개발자 결정)

**다음 할 일**
- 없음. 아래 G27을 이어서 했다.

### 2026-12-09 · G27 보호자의 연결된 환자 화면과 연결 해제

**한 일**
- 개발자 요청으로 features.json에 G27을 추가했다(위치: 맨 끝, 이번 세션에서 바로 진행). 해제 위치는 개발자가 "마이페이지 '연결된 환자' 화면"으로 정했다.
- `features/guardian/GuardianPatientsPage.tsx` (`/mypage/patients`, 보호자만): 들어오면 목록을 다시 받는다. 환자마다 첫 글자 네모·닉네임·"보고 있는 환자"·연결한 날·공개한 기록 요약, 확인창을 거친 "연결 해제"(`DELETE /api/guardian/patients/{id}`). 404(환자가 먼저 해제)면 "이미 연결이 해제됐어요". 2명 미만이면 "환자 추가". 보호자가 아니면 마이페이지로 보낸다.
- `RecordOwnerProvider`에 `removePatient`를 추가했다. 해제한 환자를 목록에서 바로 빼서 위 안내창이 뜨지 않게 한다.
- 마이페이지에 보호자만 "연결된 환자" 메뉴를 추가했다. 환자 수 제한 `MAX_PATIENTS`를 `paths.ts`로 옮겨 환자 선택 시트와 같이 쓴다.
- 디자인 README에 "연결된 환자" 절을 추가했다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (`g16guardian`, API로 지십육·이십을 연결. 지십육은 식사 보기만·배변 수정 가능·복약/체중/수면 보기만, 이십은 모두 비공개):
  - 마이페이지에 "연결된 환자" 메뉴만 있고(내 약 관리 없음) 누르면 `/mypage/patients`. 지십육 카드에 "보고 있는 환자", "12월 9일 수요일에 연결", "공개한 기록 식사 보기만 · 배변 수정 가능 · 복약 보기만 · 체중 보기만 · 수면 보기만". 이십은 "아직 없어요". 2명이라 "환자 추가" 없음.
  - 이십 "연결 해제" → 확인창 "이십님과 연결을 해제할까요?"(기본 포커스 취소) → 취소하면 그대로 2명. 다시 눌러 "연결 해제" → `DELETE /api/guardian/patients/35` 200, 토스트 "이십님과 연결을 해제했어요", 카드가 빠지고 "환자 추가"가 생겼다. 안내창은 뜨지 않았다. 홈 환자 선택 시트에는 지십육만 남았고, 이십의 `GET /api/my-guardian`은 `null`이었다.
  - 마지막 환자 지십육 해제 → 토스트 뒤 `/guardian/connect`, 안내창 없음.
  - 다시 둘 다 연결하고 보고 있는 환자 지십육을 해제 → 화면에 남아 이십 카드만 보였고 안내창 없음. 홈은 "이십님의 기록을 보고 있어요".
- 완료 조건을 모두 확인해 G27을 `passes: true`로 바꿨다.

**결정한 것**
- 보호자 쪽 연결 해제는 마이페이지 "연결된 환자" 화면에 둔다. 홈 환자 선택 시트에는 두지 않는다. (개발자 결정)
- G27은 features.json 맨 끝에 추가하고 이번 세션에서 바로 진행했다. (개발자 결정, 한 세션 한 항목 규칙의 예외)

**다음 할 일**
- 다음 항목은 G22(보호자의 식사·배변 대신 기록)이다.
- 확인용 계정 상태: `g16guardian`에 이십(`g20patient`, 모두 비공개)과 지십육(`g16patient`, 식사 보기만·배변 수정 가능·복약/체중/수면 보기만)이 연결돼 있다. 브라우저에 저장된 보던 환자는 이십이다. 비밀번호는 모두 `Test1234!`.
- 안내 토스트에 완료 표시(`check_circle`) 아이콘이 붙는다. 토스트 종류를 나눌지는 G25 전체 확인 때 다시 본다.
- `MedicationLogService.toggleMedicationLog`, `BowelService.editBowelRecord`의 "주인이 요청한 사람" 주석, `GuardianMealService`·`GuardianAccessChecker`의 쓰지 않는 import, 개발 DB 백업 `backend/data/gutlog.mv.db.bak-g08`은 G13 노트대로 개발자가 정리한다.

### 2026-12-10 · G22 보호자의 식사·배변 대신 기록

**한 일**
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다. (G27 커밋 직후)
- 식사·배변 입력 화면은 G16~G21에서 이미 `useRecordApi()`로 환자 경로를 쓰고, '수정 가능'일 때만 열리게 돼 있었다. 이번에는 누구의 기록인지 보여주는 것만 더했다.
- `RecordFormScreen`에 `ownerName`을 추가했다. 주면 헤더 아래에 sky-100 띠 "{환자}님의 기록으로 저장돼요"(`person` 아이콘)를 둔다. 불러오는 중·찾을 수 없음 화면에도 보인다.
- `MealFormPage`, `BowelFormPage`: 보고 있는 환자의 닉네임을 넘기고, 저장·삭제 토스트를 "{환자}님의 식사를 저장했어요"처럼 바꿨다. 내 기록이면 띠가 없고 문구도 그대로다.
- 디자인 README "보호자가 보는 환자 기록" 절의 '수정 가능'에 띠와 토스트 규칙을 적었다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (개발자가 켠 서버, 390px 화면. 시작 전 `g16patient`의 공개 범위를 API로 식사·배변 수정 가능, 복약·체중·수면 보기만으로 바꿨다):
  - `g16guardian` 로그인 → 홈 환자 선택에서 지십육 → 홈 식사 칸의 "식사 기록하기" → `/record/meal/new`. 헤더 아래 "지십육님의 기록으로 저장돼요" 띠, 자주 먹은 음식에 환자의 음식(흰죽·바나나·두부·죽)이 보였다.
  - 등록: 아침 + 흰죽 + 직접 입력 "단호박죽"(엔터) → 저장 → `POST /api/guardian/patients/3/record/meal` 200, 토스트 "지십육님의 식사를 저장했어요", 홈으로 돌아옴. 홈 "배변 기록하기" → 6형·혈변 없음·통증 2·메모 "보호자가 입력" → `POST .../record/bowel` 200, 토스트 "지십육님의 배변 기록을 저장했어요".
  - 환자 API로 확인: 오늘 식사 07:00 흰죽·단호박죽, 배변 6형·통증 2 모두 `writtenByGuardian: true`. 환자의 음식 목록에 단호박죽이 생겼다(Q12).
  - 수정: 환자 API로 환자가 쓴 식사(01:00 바나나)·배변(01:30 4형, 메모 "환자가 입력")을 만들고, 보호자 기록 탭에서 각 카드를 눌러 들어갔다(띠 보임). 식사는 바나나 빼고 자주 먹은 음식 "두부" 추가, 점심 → `PUT .../meal/40` 200. 배변은 5형·혈변 있음·메모 비움 → `PUT .../bowel/36` 200. 둘 다 토스트 뒤 `/record?date=2026-12-10`.
  - 삭제: 보호자가 쓴 식사 39·배변 35의 수정 화면에서 "삭제" → 확인창 "이 ○○ 기록을 삭제할까요?" → 삭제 → `DELETE` 200, 토스트 "지십육님의 식사를 삭제했어요"/"지십육님의 배변 기록을 삭제했어요", 기록 탭에서 사라졌다.
  - 환자 API로 확인: 식사는 12:00 두부 1건, 배변은 5형·혈변 있음·메모 `null` 1건만 남았고 둘 다 `writtenByGuardian: true`(환자가 쓴 기록도 보호자가 고치면 바뀜, Q13). 식사를 지워도 단호박죽은 음식 목록에 남았다.
  - `g16patient` 로그인: 식사 40 수정 화면·배변 새 기록 화면에 띠가 없고, 저장 토스트는 "식사를 저장했어요", 요청은 `PUT /api/record/meal/40`이었다.
- 완료 조건을 모두 확인해 G22를 `passes: true`로 바꿨다.

**결정한 것**
- 보호자의 입력 화면에는 헤더 아래 띠로 누구의 기록인지 보여주고, 저장·삭제 토스트에도 환자 닉네임을 넣는다. (개발자 결정)

**다음 할 일**
- 다음 항목은 G23(보호자의 복약·체중·수면 대신 기록)이다. 내 약 등록·수정 화면(`UserMedicineFormPage`)도 `RecordFormScreen`을 쓰므로 같은 띠를 넘길지 그때 정한다.
- 확인용 계정 상태: `g16guardian`에 이십(`g20patient`, 모두 비공개)과 지십육(`g16patient`, 식사·배변 수정 가능, 복약·체중·수면 보기만)이 연결돼 있다. 지십육의 12월 10일 기록은 식사 12:00 두부(마지막에 환자가 다시 저장해 환자 작성)와 배변 01:30 5형 혈변 있음(보호자 작성)이다. 비밀번호는 모두 `Test1234!`.
- 안내 토스트의 완료 표시 아이콘, `MedicationLogService`·`BowelService` 주석, 쓰지 않는 import, 개발 DB 백업은 이전 노트 그대로 남아 있다.

### 2026-12-10 · G23 보호자의 복약·체중·수면 대신 기록

**한 일**
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다. (G22 커밋 직후)
- 복용 체크·내 약 관리·체중·수면 입력은 G16~G21에서 이미 `useRecordApi()`로 환자 경로를 쓰고 '수정 가능'일 때만 열리게 돼 있었다. 약 검색(`GET /api/medicines`)은 보호자 인터셉터 대상이 아니라 보호자도 쓸 수 있다. 이번에는 G22처럼 누구의 기록인지 보여주는 것만 더했다.
- `RecordOwnerContext`에 `useRecordOwnerName()`(환자 닉네임과 토스트 앞말 "{환자}님의 ")을 두고 식사·배변 화면도 이것을 쓰게 바꿨다.
- 내 약 등록·수정(`UserMedicineFormPage`): 헤더 아래 띠, 토스트 "{환자}님의 약을 저장했어요"/"{환자}님의 약 복용을 중단했어요", 중단 확인창 설명 "오늘부터 {환자}님의 약 목록과 …".
- 체중(`WeightEntryForm`, `WeightPage`)·수면(`SleepEntryForm`, `SleepDetailPage`)의 저장·삭제 토스트에 환자 닉네임을 넣었다. 복용 체크는 원래 토스트가 없어 그대로다.
- 보호자에게 "내 약 관리"(기록 탭 버튼, 복약 상세 도구 칸, 약 관리 시트·화면 제목)를 "약 관리"로 보이게 했다(`useMedicinesManageLabel`). 환자의 약인데 "내 약"이라 맞지 않아서다. 개발자 결정 범위(띠·토스트) 밖이라 따로 알린다.
- 디자인 README "보호자가 보는 환자 기록"의 '수정 가능'에 약 화면 띠, 토스트 문구, "약 관리" 표기를 적었다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (개발자가 켠 서버, 390px 화면. 시작 전 `g16patient`의 공개 범위를 API로 식사·배변 보기만, 복약·체중·수면 수정 가능으로 바꿨다):
  - `g16guardian` 로그인 → 환자 선택에서 지십육 → 기록 탭. 복약 섹션 버튼이 "약 관리"다. 메자반트 "1회차"와 로프민 "먹었어요"를 누름 → `POST .../medication/34/2026-12-10/1/toggle`, `.../35/2026-12-10/1/toggle` 200, 둘 다 체크 상태.
  - 기록 탭 수면 칸에서 7시간 30분 → 저장 → `PUT .../record/sleep/2026-12-10` 200, 토스트 "지십육님의 수면 시간을 저장했어요".
  - `/record/sleep`: "날짜를 지정해 기록"에서 12월 8일 8시간 저장 → `PUT .../sleep/2026-12-08` 200. 목록의 12월 8일 삭제 → 확인창 "12월 8일 (화) 8시간 기록을 삭제해요…" → 삭제 → `DELETE .../sleep/2026-12-08` 200, 토스트 "지십육님의 수면 기록을 삭제했어요", 목록에서 사라짐.
  - `/weight`: 오늘 58.2 → 저장 → `PUT .../weight/2026-12-10` 200, 토스트 "지십육님의 체중을 저장했어요". 목록의 12월 10일 삭제 → 확인창 → `DELETE .../weight/2026-12-10` 200, 토스트 "지십육님의 체중 기록을 삭제했어요". 환자 쪽 확인용으로 58.2를 다시 저장했다.
  - 복약 상세 "약 관리" → 시트 제목 "약 관리", 메자반트·로프민 → "약 등록" → 띠 "지십육님의 기록으로 저장돼요", 약 목록에 환자의 약이 "복용 중"으로 표시. 이뮤란 정제·매일·하루 1회·메모 "아침 식후" → 저장 → `POST .../medicines` 200, 토스트 "지십육님의 약을 저장했어요", 시트가 열린 채 돌아와 3개.
  - 시트의 이뮤란 → 약 수정(띠 보임) → 하루 2회 → `PUT .../medicines/36` 200, 토스트, 시트에 "하루 2회 · 아침 식후".
  - 환자 API로 확인: 내 약에 이뮤란 하루 2회 `writtenByGuardian: true`, 그날 복약에서 메자반트·로프민 `takenDoses [1]`, `guardianWrittenDoses [1]`. 체중 12월 10일 58.2, 수면 12월 10일 450분 둘 다 `writtenByGuardian: true`. 12월 8일 수면은 없다.
  - 이뮤란 수정 화면 "삭제" → 확인창 "이 약 복용을 중단할까요? / 오늘부터 지십육님의 약 목록과 …" → "복용 중단" → `DELETE .../medicines/36` 200, 토스트 "지십육님의 약 복용을 중단했어요", 시트에 2개.
  - 기록 탭에서 로프민 "이 날 먹었어요"를 다시 눌러 해제 → toggle 200.
  - 환자 API로 확인: 내 약은 메자반트·로프민만, 그날 복약 1/2이고 로프민은 `takenDoses []`.
  - `g16patient` 로그인: 기록 탭 버튼과 시트·화면 제목이 "내 약 관리", 약 수정 화면에 띠가 없고 중단 확인창은 "오늘부터 내 약 목록과 …"였다(취소함).
- Q11이 '내 약 관리 포함'이라 약 등록·수정·중단까지 확인했다. 완료 조건을 모두 확인해 G23을 `passes: true`로 바꿨다.

**결정한 것**
- 내 약 등록·수정 화면에도 G22와 같은 띠를 두고, 약·체중·수면의 저장·삭제·중단 토스트에 환자 닉네임을 넣는다. 복용 체크는 토스트 없이 그대로 둔다. (개발자 결정)

**다음 할 일**
- 다음 항목은 G24('보호자 작성' 표시)다. 위의 "약 관리" 표기를 개발자가 받아들일지 확인한다.
- 확인용 계정 상태: `g16guardian`에 이십(`g20patient`, 모두 비공개)과 지십육(`g16patient`, 식사·배변 보기만, 복약·체중·수면 수정 가능)이 연결돼 있다. 지십육의 12월 10일 기록 중 보호자 작성은 배변 01:30, 체중 58.2, 수면 7시간 30분, 메자반트 1회차 체크다. 식사 12:00 두부와 나머지는 환자 작성이다. 비밀번호는 모두 `Test1234!`.
- 안내 토스트의 완료 표시 아이콘, `MedicationLogService`·`BowelService` 주석, 쓰지 않는 import, 개발 DB 백업은 이전 노트 그대로 남아 있다.

### 2026-12-10 · G24 '보호자 작성' 표시

**한 일**
- 개발자가 G24~G26을 한 번에 진행하라고 했다. 순서는 G24 → G26 → G25로 정했다(개발자 결정, 아래). 이 기록은 G24만 다룬다.
- 시작 전 `npm run lint`, `npm run build` 통과를 확인했다. (G23 커밋 직후)
- `features/guardian/GuardianWrittenBadge.tsx`: "보호자 작성" 배지(`supervisor_account` + 문구, sky-50 면 / 혈변 카드 안에서는 흰 면 + 테두리).
- 붙인 곳: 식사 카드(`MealList`의 `MealCard`, 기록 탭·식사 상세 공용), 배변 카드(`BowelCard`, 공용), 복약 날짜 카드(`MedicationDayCard`, 기록 탭·복약 상세 공용 — `guardianWrittenDoses` 중 지금 체크된 회차만, 하루 여러 번이면 "보호자 작성 · 1회차"), 약 관리의 약 카드(`MyMedicinesPage`, C3), 체중·수면 날짜별 목록(`WeightPage`, `SleepDetailPage`), 체중·수면 입력 카드의 기존 기록 안내(`WeightEntryForm`, `SleepEntryForm` — 기록 탭 수면 칸 포함), 보기만인 수면 한 줄(`SleepSection`). 식사·배변·약 카드의 화면 낭독용 이름에도 ", 보호자 작성"을 붙였다.
- 디자인 README 컴포넌트 표에 GuardianWrittenBadge를 추가했다.
- `npm run lint`, `npm run build` 통과했다.
- 브라우저 확인 (390px). 준비: API로 지십육 공개 범위를 모두 수정 가능으로 바꾸고, 보호자로 식사 08:00 미음·이뮤란(하루 1회)을 등록, 환자로 메자반트 2회차를 체크했다. 이미 보호자 작성이던 것은 배변 01:30(혈변), 체중 12월 10일, 수면 12월 10일, 메자반트 1회차다.
  - `g16patient` 기록 탭(12월 10일): 식사 08:00 미음에만 배지(12:00 두부는 없음), 혈변 배변 카드에 흰 면 배지, 메자반트 "보호자 작성 · 1회차", 수면 칸에 배지. 상세 화면: 식사·배변·복약 같은 배지, 수면 상세는 입력 카드와 12월 10일 줄, 체중은 입력 카드와 12월 10일 줄, 약 관리 화면은 이뮤란 카드에만 배지.
  - Q13: 환자가 배변 01:30을 통증 1로 저장하고 체중 12월 10일을 58.3으로 저장 → 두 배지가 사라졌다(API로도 `writtenByGuardian: false`).
  - `g16guardian`(지십육): 기록 탭·식사·배변·복약·수면·체중·약 관리 화면에서 환자 화면과 같은 기록에만 배지가 보였다(배변·체중은 없음).
  - 공개 범위를 모두 보기만으로 바꾸고 보호자 기록 탭: 누를 수 없는 식사 카드, 복약 표시(`DoseStatus`) 아래, 수면 한 줄("오늘 일어나기까지 [보호자 작성] 7시간 30분")에 배지가 보였다.
  - Q14: 환자 API로 연결을 해제하고 `g16patient`로 기록 탭·수면 상세·약 관리를 보니 배지가 그대로였다.
  - 다음 작업을 위해 API로 초대 코드를 발급·입력해 다시 연결했다(공개 범위는 모두 비공개).
- 완료 조건을 모두 확인해 G24를 `passes: true`로 바꿨다.

**결정한 것**
- G24~G26을 한 번에 진행한다. 순서는 G24 → G26 → G25이고, G26이 백엔드 구현 대기로 멈추면 G25도 그 뒤로 미룬다. (개발자 결정, 한 세션 한 항목 규칙의 예외)
- Q18-1: 환자 동의는 연결 후 처음 공개할 때(한 종류라도 비공개에서 보기만·수정 가능으로 저장할 때) 한 번 받는다. 해제 후 재연결하면 다시 받는다.
- Q18-2: 보호자에게는 동의를 받지 않는다.
- Q18-3: 동의 내역(항목·시각·문서 버전) 저장 API를 G26에 포함하고, 서버가 동의 없이 공개 범위를 넓히는 것을 막는다.

**다음 할 일**
- G26: 동의 문서 초안, 백엔드 뼈대·테스트(개발자 구현 대기), 프론트 동의창.
- 확인용 계정 상태: `g16guardian`에 이십(모두 비공개)과 지십육(방금 재연결, 모두 비공개)이 연결돼 있다. 비밀번호는 모두 `Test1234!`.

### 2026-12-10 · G26 건강정보 공개 동의 (뼈대)

**한 일**
- G24 커밋 직후 이어서 진행했다. 시작 전 `./gradlew test --rerun` 통과를 확인했다.
- Q18 답(G24 기록의 "결정한 것")과 계획을 개발자에게 확인받고 뼈대를 만들었다. 설계는 [design.md](design.md) 8장에 적었다.
  - 엔티티 `GuardianShareConsent`(`guardian_share_consent`: 환자·보호자·문서 버전·동의 시각, 지우지 않음), 현재 문서 버전 상수 `CURRENT_DOCUMENT_VERSION = "2026-12-10"`
  - `GuardianLink.consent`(`consent_id`, LAZY, NULL 허용)와 값만 넣는 `recordConsent(consent)`
  - `GuardianShareConsentRepository`, `GuardianConsentRequest`(`@NotBlank documentVersion`), `GuardianConsentResponse`(null이면 null)
  - `MyGuardianResponse`에 `consent` 추가
  - ErrorCode `GUARDIAN_CONSENT_REQUIRED`(409, G008), `CONSENT_DOCUMENT_OUTDATED`(400, G009)
  - `MyGuardianController`에 `POST /api/my-guardian/consent`
  - `GuardianConsentService.agree(userId, request)` (본문은 TODO)
  - `GuardianLinkService.updateAccess`가 연결 행을 잠근 뒤 `checkConsent(link, request)`를 부르도록 호출부만 연결했다. (이 private 메서드의 본문은 TODO)
- 동의 문서 초안 [consent.md](consent.md)를 썼다. 화면 문구(제목·표·체크 항목·버튼)와 개발자에게 확인받을 점 3가지가 있다.
- 테스트
  - `GuardianConsentTest`(52, 시계 바꿔 끼움): 동의 기록(연결 직후 null, 내역 한 줄·연결이 가리킴·시각, GET에 보임, 같은 버전 두 번이면 처음 동의 그대로, 다른 버전 400·G009, 버전 누락·빈 값 400, 깨진 JSON 400, 연결 없음·해제 후·보호자·기타 404·G001, 연결 없으면 버전이 틀려도 404, 토큰 없음 401, 두 환자 동의 독립), 공개 범위 검사(5종 × 보기만·수정 가능을 동의 없이 열면 409·G008이고 그대로 비공개, 동의 없이 전부 비공개는 200, 409 뒤 보호자에게도 비공개·기록 API 404, 동의 후 열기, 전부 닫았다 다시 열어도 동의 유지, 다른 환자의 동의로는 못 엶, 동의 없이 열려 있던 기존 연결은 비공개가 아닌 값으로 못 바꾸고 전부 비공개로는 됨, 형식 오류 400, 연결 없음 404), 해제·재연결(내역 유지, 환자·보호자 해제 후 재연결하면 동의 없음·다시 동의하면 두 줄, 다른 보호자와 재연결하면 새 보호자로 기록), 동시 요청(동의 5번 동시 → 모두 200·한 줄, 동의와 열기 동시 → 열기는 200 또는 409이고 409면 비공개 그대로)
  - 공개 범위를 여는 기존 테스트 9개 파일(`GuardianAccessTest`, `GuardianBowelTest`, `GuardianMealTest`, `GuardianMedicationTest`, `GuardianPermissionMatrixTest`, `GuardianSleepTest`, `GuardianUserMedicineTest`, `GuardianWeightTest`, `GuardianAccessCheckerTest`)의 연결 도우미 `link()` 끝에 환자 동의를 넣고, 정리(`@AfterEach`)에서 연결 다음에 동의 내역을 지운다(동의 행이 `users`를 가리키므로).
- 테스트 검증: 저장소 밖 임시 복사본에 임시 구현을 넣어 `./gradlew test --rerun` 1509개가 모두 통과하는 것을 확인하고 복사본을 지웠다. (실제 `src/main`의 TODO는 그대로다) 처음에는 서비스를 직접 부르는 `GuardianAccessCheckerTest` 55개가 동의 없이 열다가 막혀, 이 파일의 도우미에도 동의를 넣었다.
- 실제 저장소 `./gradlew test --rerun` 결과: 1509개 중 755개 통과, 754개 실패. 실패는 모두 TODO 때문이다(예상대로). 동의 API가 TODO라 위 9개 파일의 `link()`가 준비 단계에서 실패하고, `updateAccess`가 TODO인 `checkConsent`를 부르기 때문이다. (`GuardianConsentTest` 43, `GuardianPermissionMatrixTest` 221, `GuardianMealTest` 76, `GuardianUserMedicineTest` 73, `GuardianBowelTest` 63, `GuardianAccessTest` 59, `GuardianMedicationTest` 59, `GuardianAccessCheckerTest` 56, `GuardianSleepTest` 52, `GuardianWeightTest` 52)
- 커밋하지 않았다(뼈대 단계).

**결정한 것**
- 동의 없이 공개 범위를 열면 409(G008)다. (개발자 결정)
- 동의 기록 순서: 역할 → 연결 행 잠금 → 버전 확인 → 같은 버전 동의가 있으면 그대로 → 없으면 새로 만들어 연결에 건다. (design.md 8.3)
- 동의는 해제할 때까지 유지한다. 전부 비공개로 되돌려도 다시 받지 않는다. 동의한 문서 버전이 바뀌어도 이번 연결의 동의로 인정한다. (design.md 8.4)
- 프론트(동의창)와 브라우저 확인은 백엔드 구현 뒤 리뷰 단계에서 한다.

**개발자 구현 대기**
- `GuardianConsentService.agree(userId, request)` — design.md 8.2, 8.3, Q18-1, Q18-3
- `GuardianLinkService.checkConsent(link, request)` — design.md 8.4, Q18-1
- [consent.md](consent.md) 문구 확인 (G26 완료 조건)

**다음 할 일**
- 개발자가 위 메서드를 구현하면 리뷰 단계를 진행한다. (테스트 실행 → design.md 8장 기준 리뷰 → 프론트 동의창 구현 → 브라우저 확인 → G26 `passes: true`, 커밋)
- 그 뒤 G25(전체 시나리오 확인과 docs/STATUS.md 갱신)를 진행한다. 시나리오에 동의 단계를 넣는다.
- 개발 DB: 서버를 다시 띄우면 `guardian_link.consent_id` 컬럼과 `guardian_share_consent` 테이블이 생긴다. 기존 연결은 동의가 없으므로 공개 범위를 다시 열려면 동의해야 한다.

### 2026-12-11 · G26 건강정보 공개 동의 (리뷰·프론트·완료)

**한 일**
- 개발자가 `GuardianConsentService.agree`와 `GuardianLinkService.checkConsent`를 구현했다. 리뷰한 것:
  - `agree` 첫 구현: 동의를 연결에 걸지 않음(`recordConsent` 없음), 버전 비교 없음, 연결 행 잠금 없음, 버리는 객체 반환. → 개발자가 잠금·버전 확인·`recordConsent`를 고쳤다. 같은 버전 재동의에서 새 객체를 만들어 돌려주는 점과 거꾸로 읽히는 주석은 동작에 문제가 없어 피드백만 했다.
  - `checkConsent` 첫 구현: 동의가 없을 때 `link.getConsent().getDocumentVersion()`에서 NPE → 409 대신 500(공개 범위 검사·재연결 22개 중 16개 실패). 현재 버전과 비교해 design.md 8.4와도 달랐다. → 개발자가 "하나라도 열고 동의가 없으면 409"로 고쳤다.
- 잠금 이유를 design.md 8.3에 두 가지로 고쳐 적었다(동시 동의 시 내역 한 줄, 해제와 겹쳐도 500 없음).
- 테스트 추가: `GuardianConsentTest`의 동시 요청에 "동의와 환자 쪽 해제", "동의와 보호자 쪽 해제"(각 5회). 해제는 200, 동의는 200 또는 404, 연결 행 없음, 동의가 먼저면 내역 한 줄. `GuardianConsentTest` 62개 통과.
- 개발자가 [consent.md](consent.md) 문구와 확인받을 점 3가지를 지금대로 확정했다.
- 프론트
  - `api/guardian.ts`: `MyGuardian.consent`, `GuardianConsent`, `CONSENT_DOCUMENT_VERSION = '2026-12-10'`, `myGuardianApi.agreeConsent()`
  - `GuardianConsentSheet`(새 파일): consent.md 문구 그대로의 BottomSheet. [필수] 체크해야 "동의하고 저장"
  - `GuardianAccessSection`: 하나라도 열고 동의가 없으면 저장 대신 시트 → 동의 기록 → 공개 범위 저장. 동의 실패는 시트 안에, 저장만 실패하면 시트를 닫고 카드 아래에 오류. 화면엔 동의가 있는데 409면 동의를 null로 바꾸고 시트를 다시 띄운다. 404는 기존처럼 연결 해제 안내 후 다시 불러온다.
  - `MyGuardianPage`: 보호자 닉네임·동의를 넘기고, 동의를 기록하면 화면 상태에 반영
  - design README에 동의 시트 규칙을 추가했다.
- 브라우저 확인 (g16patient / Test1234!, 보호자 보호십육과 연결, 전부 비공개·동의 없음에서 시작)
  1. 마이페이지 > 보호자 연결 화면에서 식사를 '보기만'으로 바꾸고 "저장" → 시트 "건강정보를 보호십육님에게 보여줄까요?"가 뜨고 X에 포커스. 체크 전 "동의하고 저장"은 비활성이다.
  2. "취소" → 시트가 닫히고 서버는 전부 PRIVATE, `consent: null` 그대로다.
  3. 다시 "저장" → 체크 → "동의하고 저장" → 시트가 닫히고 버튼이 "바꾼 내용이 없어요". 서버에 식사 VIEW, 동의(문서 2026-12-10, 시각)가 저장됐다.
  4. 배변을 '수정 가능'으로 바꾸고 "저장" → 시트 없이 바로 저장되고 "공개 범위를 저장했어요" 토스트. 동의 시각은 그대로다.
  5. 화면을 연 채로 API로 연결 해제 → 새 초대 코드 → g16guardian이 다시 연결(서버: 전부 PRIVATE, 동의 없음). 화면에서 수면을 '보기만'으로 바꾸고 "저장" → 409를 받아 시트가 다시 뜨고 서버는 그대로 비공개다. 체크 → "동의하고 저장" → 식사 VIEW·배변 EDIT·수면 VIEW와 새 동의가 저장됐다.
- `npm run lint`, `npm run build` 통과. `./gradlew test --rerun` 1519개 통과.
- G26을 `passes: true`로 바꿨다.

**결정한 것**
- consent.md 문구를 확정했다. 동의 내역은 지우지 않고(보관 기간은 출시 전 회원 탈퇴 처리와 함께 정한다), 문서가 바뀌어도 이미 동의한 연결에는 다시 받지 않는다. (개발자 결정, 2026-12-11)
- 동의창은 가운데 확인창이 아니라 BottomSheet로 띄운다. 항목 표와 목록이 길어 안에서 스크롤해야 하기 때문이다.

**다음 할 일**
- G25(전체 시나리오 확인과 docs/STATUS.md 갱신). 시나리오에 동의 단계를 넣는다.
- 테스트 계정 상태: g16patient(지십육)는 g16guardian과 2026-12-11에 다시 연결됐고, 식사 VIEW·배변 EDIT·수면 VIEW, 동의 있음. g16guardian의 다른 환자 이십은 그대로다.

### 2026-12-11 · G25 전체 시나리오 확인

**한 일**
- 새 계정으로 처음부터 끝까지 브라우저에서 진행했다. 환자 g25pa(가환자)·g25pb(나환자)는 API로 가입했고, 보호자 g25gd(다보호)는 회원가입 화면에서 가입했다. 비밀번호는 모두 `Test1234!`.
  1. 보호자 가입: 회원가입 화면에서 보호자를 고르고 약관 전체 동의 → 가입하면 초대 코드 입력 화면(`/guardian/connect`)으로 간다. `/record`로 가도 이 화면으로 돌아온다. "로그아웃"으로 나간다.
  2. 코드 발급: 가환자로 로그인 → 보호자 연결 화면에서 "초대 코드 받기" → 6자리 코드와 "9:58 남음"이 보인다.
  3. 연결: 다보호로 로그인 → 코드를 소문자로 입력하면 대문자로 바뀌어 보인다 → "연결하기" → 홈에 "가환자님의 기록을 보고 있어요"와 "가환자님이 공개한 기록이 없어요" 카드.
  4. 두 번째 환자: 나환자로 로그인 → 마이페이지 > 보호자 연결 > "초대 코드 받기". 다보호로 로그인 → 프로필 네모 → 환자 선택 시트의 "＋ 환자 추가" → 코드 입력 → 홈이 나환자로 바뀐다.
  5. 공개 범위 변경과 동의: 가환자로 로그인 → 마이페이지 > 보호자 연결에서 식사 수정 가능·배변 보기만·복약 수정 가능·수면 보기만 → "저장" → 동의 시트 "건강정보를 다보호님에게 보여줄까요?" → 체크 → "동의하고 저장". 서버에 공개 범위와 동의(문서 2026-12-10)가 저장됐다. (가환자의 배변 기록 하나는 API로 미리 넣었다)
  6. 대신 기록: 다보호로 로그인(가환자를 보고 있음) → 기록 탭. 배변은 '보기만'이라 "＋ 추가"가 없고 카드에 ›가 없다. 식사 "＋ 식사 기록하기" → 헤더 아래 "가환자님의 기록으로 저장돼요" 띠 → "흰죽" 칩 → "저장" → 기록 탭에 흰죽과 '보호자 작성' 배지.
  7. 환자 전환: 홈 → 프로필 네모 → "나환자" → 홈과 기록 탭 모두 "나환자님이 공개한 기록이 없어요" 카드만 보인다.
  8. 작성자 표시: 가환자로 로그인 → 기록 탭의 흰죽 카드에 '보호자 작성' 배지가 보인다. 환자 본인 화면이라 배변 "＋ 추가"와 "내 약 관리"가 있다.
  9. 해제와 접근 차단(환자 쪽): 다보호로 로그인해 가환자 기록 탭을 보는 중에, 가환자가 다른 기기에서 해제한 것처럼 API로 `DELETE /api/my-guardian`(200)을 보냈다. 다보호가 홈 탭을 누르면 안내창 "가환자님과의 연결이 해제됐어요 / 확인을 누르면 홈으로 돌아가요." → "확인" → 나환자 홈. 다보호 토큰으로 가환자 식사 조회(`/api/guardian/patients/37/record/meal`, 앱이 쓰는 경로)는 404, 주소 `/guardian/patients/37/record`로 가면 홈으로 돌아온다.
  10. 해제(화면): 나환자로 로그인 → 마이페이지 > 보호자 연결 > "연결 해제" → 확인창 "보호자 연결을 해제할까요? … 다시 연결하면 공개 범위는 모두 비공개로 돌아가요." → "연결 해제" → 초대 코드 받기 화면으로 바뀐다.
  11. 연결이 모두 끊긴 보호자: 다보호로 로그인 → 초대 코드 입력 화면. `/record`, `/mypage`, `/guardian/patients/38/record`로 가도 모두 이 화면으로 돌아온다.
  12. 해제 뒤 표시 유지(Q14): 가환자로 로그인 → 기록 탭의 흰죽 카드에 '보호자 작성' 배지가 그대로다.
- `./gradlew test --rerun` 1519개, `npm run lint`, `npm run build` 통과.
- [docs/STATUS.md](../STATUS.md)에 보호자 연결 완료와 출시 전에 할 일을 적었다.
- G25를 `passes: true`로 바꿨다. features.json의 모든 항목이 끝났다.

**결정한 것**
- 없음

**다음 할 일**
- 보호자 연결 기능 목록은 모두 끝났다. 출시 전에 할 일은 [consent.md](consent.md)의 "개발자와 정한 것" 2·3번과 STATUS.md에 적었다.
- 테스트 계정: g25pa·g25pb·g25gd는 모두 연결이 끊긴 상태다. 가환자에게 보호자 작성 식사(흰죽)와 배변 기록이 하나씩 있다.
