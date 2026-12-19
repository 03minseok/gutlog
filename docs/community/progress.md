# 커뮤니티 진행 노트

기능 목록은 [features.json](features.json), 설계는 [design.md](design.md)에 있다. 작업은 `/resume-community`로 이어서 한다.

## 작성 규칙
- 세션을 시작할 때 이 노트의 마지막 기록과 `features.json`에서 `passes: false`인 첫 항목을 확인한다.
- 한 세션에는 한 항목만 진행한다.
- 완료 조건을 모두 직접 확인한 항목만 `passes: true`로 바꾼다.
- 개발자가 답한 미정 질문은 질문 번호와 함께 "결정한 것"에 적는다.
- 새 세션 기록은 "세션 기록"의 맨 아래에 추가한다.
- features.json에서는 `passes`만 바꾼다. 항목이나 완료 조건은 고치거나 지우지 않는다. 바꿔야 하면 개발자에게 제안한다.
- "브라우저 확인"은 실제 사용자처럼 화면을 열고 눌러서 확인한다. 확인한 절차(어떤 계정으로, 어디를 눌러서, 무엇을 봤는지)를 세션 기록의 "한 일"에 적은 뒤에만 `passes: true`로 바꾼다.
- 커뮤니티는 백엔드 `src/main`도 Claude가 구현한다 (`backend/CLAUDE.md`). 구현 전에 계획을 보여주고 확인을 받는 것은 그대로다.
- 테스트는 작업 중에는 이 기능과 관련된 것만 돌린다 (backend/에서 `./gradlew test --tests 'com.gutlog.domain.community.*'`). 전체 `./gradlew test`는 완료를 확인할 때 한 번 돌린다.
- 백엔드 항목은 **셀프 리뷰 → 리뷰어 → 분류** 순서로 검사한다. 세 칸을 모두 채운 뒤에만 `passes: true`로 바꾼다.
  - **셀프 리뷰**: 테스트가 통과하고 `git add -A`로 스테이징한 뒤, 바꾼 코드를 design.md 기준으로 직접 리뷰한다. 찾은 것은 노트에 적지 않고 먼저 대화에 써서 개발자에게 보여준다. 이 단계에서는 고치지 않는다.
  - **리뷰어**: 셀프 리뷰를 보여준 다음 code-reviewer 서브에이전트에게 "설계 문서: docs/community/design.md"와 "범위: git diff --cached" 두 줄만 넘긴다. 무엇을 구현했는지, 어디가 걱정되는지는 말하지 않는다. 리뷰어가 끝나면 셀프 리뷰와 리뷰어 결과를 함께 노트에 적는다. 리뷰어 결과는 요약하지 않고 그대로 적는다.
  - **분류**: 두 리뷰의 지적을 하나씩 "진짜 문제 / 오탐 / 취향"으로 나누고 이유를 한 줄 적는다. 애매한 것은 개발자에게 묻고 답을 적는다. 진짜 문제는 고친 뒤 테스트를 다시 돌린다.
  - 같은 지적이 두 리뷰에 모두 있으면 분류에서 한 줄로 합치고, 누가 찾았는지(셀프·리뷰어·둘 다)를 적는다.
- 프론트 항목과 C01처럼 코드가 없는 항목은 세 칸에 "해당 없음"이라고 적는다.

## 세션 기록 형식

```markdown
### YYYY-MM-DD · C00 항목 이름

**한 일**
-

**셀프 리뷰**
-

**리뷰어**
-

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
|  | 셀프 / 리뷰어 / 둘 다 | 진짜 문제 / 오탐 / 취향 |  |

**결정한 것**
-

**다음 할 일**
-
```

## 세션 기록

### 2026-12-14 · C01 설계 확정(개발자 확인)

**한 일**
- 사용자 역할(`Role`: PATIENT·GUARDIAN·OTHER), 권한(`Authority`: USER·ADMIN), `SecurityConfig`, `JwtProvider`, `docs/guardian` 문서 구조를 읽었다.
- 코드가 요청과 다른 점을 개발자에게 알렸다: ADMIN은 역할이 아니라 권한이다. 토큰에는 역할이 없어 게시판별 검사는 DB로 한다. 403은 관리자 API에만 쓴다. 역할 `OTHER`가 있다.
- Q1~Q23을 묻고 답을 아래에 기록했다.
- [design.md](design.md)에 ERD, API, 게시판×역할 권한 표, 보이는 규칙, 구현 함정, CLAUDE.md 추가 제안을 적었다. Q23에 따라 Claude가 정한 세부 사항은 D1~D12로 1장에 모았다.
- features.json에 C01~C16을 만들었다.
- 아직 개발자가 design.md를 확인하지 않아 C01은 `passes: false`로 둔다.

**셀프 리뷰**
- 해당 없음 (설계 항목)

**리뷰어**
- 해당 없음 (설계 항목)

**분류**
- 해당 없음 (설계 항목)

**결정한 것**
- Q1: `OTHER`는 자유·정보·질문 게시판을 읽고 쓸 수 있고, 환자·보호자 게시판은 쓸 수 없다.
- Q2: 환자 게시판과 보호자 게시판은 다른 역할에게 읽기도 막는다.
- Q3: 정보 게시판의 글은 관리자만 쓰고, 댓글은 모두 쓸 수 있다.
- Q4: 권한이 없는 게시판의 글을 읽거나 쓰려 하면 404로 통일한다. CLAUDE.md의 403 규칙은 바꾸지 않는다.
- Q5: 전체 게시판은 따로 있는 게시판이며 이름은 "자유게시판"(`FREE`)이다.
- Q6: 환자와 연결되지 않은 보호자도 커뮤니티를 쓸 수 있다.
- Q7: 관리자는 모든 게시판을 읽을 수 있고, 관리자가 쓴 글에는 "관리자"를 표시한다. 공지 고정은 범위 밖이다.
- Q8: 작성자는 닉네임과 역할 배지(환자·보호자)로 표시한다. 질환 종류는 보여주지 않는다.
- Q9: 제목은 1~100자, 본문은 1~5000자다. 답변 채택은 범위 밖이다.
- Q10: 글을 수정할 수 있고 "수정됨"을 표시한다. 게시판은 옮길 수 없다.
- Q11: 삭제는 삭제 표시만 남긴다. 삭제된 글은 목록과 상세에서 404이고, 신고 기록이 가리키는 글은 남는다.
- Q12: 목록은 최신순, 커서 방식의 무한 스크롤, 한 번에 20개다. 댓글 수를 표시한다. 검색과 조회수는 범위 밖이다.
- Q13: 대댓글은 최상위 댓글 A에 대한 답글로 개수 제한 없이 달 수 있다. 답글의 답글(2단계)은 없다.
- Q14: 댓글을 수정할 수 있다. 답글이 달린 댓글을 지우면 "삭제된 댓글입니다" 자리만 남긴다.
- Q15: 글을 읽을 수 있는 사람은 모두 댓글을 쓸 수 있다.
- Q16: 글과 댓글 모두 신고할 수 있다. 사유는 욕설·비방, 광고·도배, 잘못된 의료정보, 개인정보 노출, 기타이며 "기타"일 때만 직접 입력한다.
- Q17: 같은 사람이 같은 대상을 다시 신고하면 409로 막는다. 자기 글·댓글의 신고도 막는다.
- Q18: 신고가 3건 쌓이면 자동으로 숨긴다. 작성자에게는 "숨겨진 글"로 보인다.
- Q19: 관리자는 신고를 대상별로 묶어 보고 숨김·되살리기·기각으로 처리한다. 처리한 관리자와 시각을 저장한다.
- Q20: 글쓰기 화면에 건강정보 공개 주의 안내만 보여준다. 동의 저장은 "출시 전 필수"의 약관 작업으로 미룬다.
- Q21: 도배 방지(작성 빈도 제한)와 회원 탈퇴 시 글 처리는 범위 밖이다.
- Q22: 프론트도 범위에 넣는다. 하단 탭에 "커뮤니티"를 추가하고, 신고 관리는 기존 관리자 화면에 넣는다.
- Q23: 질문에 없던 세부 설계는 Claude가 정해 design.md에 적고 개발자 확인을 받는다 (D1~D12).

**다음 할 일**
- 개발자가 design.md의 ERD, API 목록, 권한 표, D1~D12를 확인한다. 확인이 끝나면 C01을 `passes: true`로 바꾼다.
- 개발자가 design.md 7장의 "커뮤니티" 규칙을 CLAUDE.md에 반영할지 정한다.
- 그다음 세션은 C02(게시물·댓글·신고 엔티티와 리포지토리)를 진행한다.

### 2026-12-14 · C01 설계 확정(개발자 확인)

**한 일**
- 개발자가 design.md의 ERD, API 목록, 권한 표, D1~D12를 확인하고 그대로 확정했다.
- design.md 맨 위의 상태를 "확정 (2026-12-14 개발자 확인)"으로 바꿨다.
- 완료 조건 3개(Q1~Q23 기록, 개발자 확인, CLAUDE.md 규칙 제안)를 모두 확인해 C01을 `passes: true`로 바꿨다.

**셀프 리뷰**
- 해당 없음 (설계 항목)

**리뷰어**
- 해당 없음 (설계 항목)

**분류**
- 해당 없음 (설계 항목)

**결정한 것**
- D1~D12는 design.md 1장에 적은 대로 확정한다.
- Q13: 지금 설계가 개발자가 원한 동작이다. 답글 버튼은 최상위 댓글에만 있고, 답글에 답글을 달면 400(`COMMUNITY_REPLY_DEPTH`)이다.
- design.md 7장의 "커뮤니티" 규칙은 개발자가 직접 CLAUDE.md에 반영한다.

**다음 할 일**
- 다음 세션은 C02(게시물·댓글·신고 엔티티와 리포지토리)를 진행한다. design.md 2장(ERD·제약과 인덱스·enum)과 6.7(소프트 삭제 누락)을 함께 본다.

### 2026-12-14 · C02 게시물·댓글·신고 엔티티와 리포지토리

**한 일**
- `com.gutlog.domain.community`에 enum 4개(`BoardType`, `ReportTargetType`, `ReportReason`, `ReportStatus`), 엔티티 3개(`CommunityPost`, `CommunityComment`, `CommunityReport`), 리포지토리 3개를 만들었다.
- 리포지토리는 `JpaRepository`만 상속한다. 조회·잠금·집계 메서드와 ErrorCode는 쓰는 항목(C03~C08)에서 추가한다.
- 리포지토리 테스트 17개(글 5, 댓글 5, 신고 7)를 만들었다. `./gradlew test` 전체 통과 (19분 22초).
- 서버 기동: 원본 `backend/data/gutlog.mv.db`는 8080에 떠 있는 다른 서버가 잠그고 있어 쓰지 못했다. 12/1 백업 `gutlog.mv.db.bak-g08`의 복사본으로 18080에서 띄웠고, 정상 기동과 테이블 3개·인덱스 3개·UNIQUE 생성을 확인했다.
- 12/15에 개발자가 8080 서버를 끈 뒤 원본 DB로 다시 확인했다. `gutlog.mv.db.bak-c02`로 백업하고 `./gradlew bootRun`을 기본 설정으로 띄웠다. 오류 없이 기동했고(9초), 테이블 3개·인덱스 3개·UNIQUE가 생겼고, `/v3/api-docs`가 200을 돌려줬다.
- 다른 에이전트가 프론트를 고치는 중이라 `git add -A` 대신 커뮤니티 파일만 스테이징했다.

**셀프 리뷰**
- S1: H2에서 enum 컬럼이 varchar가 아니라 `enum ('FREE', ...)` 타입으로 만들어진다 (기동 로그로 확인). `ddl-auto: update`는 이미 있는 컬럼의 타입을 바꾸지 않으므로, 나중에 enum 값을 추가하면 기존 파일 DB에서 그 값의 저장이 실패할 수 있다.
- S2: 상속받은 `findById`는 삭제·숨김 상태의 행도 돌려준다 (6.7). C04부터 서비스가 그대로 쓰면 삭제된 글이 보인다.
- S3: `CommunityComment.reply(post, author, parent, content)`는 parent가 다른 글의 댓글이거나 답글이어도 만들어진다 (D4, 6.3). 검사는 C06 서비스에서 해야 한다.
- S4: `CommunityReport.create`는 사유가 `OTHER`가 아니어도 detail을 저장한다 (D11). 버리는 처리는 C07 서비스에서 해야 한다.
- S5: UNIQUE가 처리 상태와 상관없이 걸려서, 기각된 뒤에도 같은 사람은 같은 대상을 다시 신고할 수 없다. 다시 숨겨지려면(D10) 전에 신고하지 않은 사람 3명이 필요하다. 설계(Q17)대로의 동작이다.

**리뷰어**

> # 리뷰 결과: git diff --cached (docs/community/design.md 기준)
>
> 범위는 커뮤니티 엔티티 3개, enum 4개, 빈 리포지토리 3개, 리포지토리 테스트 3개다. 컨트롤러, 서비스, 권한 검사, ErrorCode는 이번 diff에 없다.
>
> ## 확정된 문제
> 없음.
>
> ## 의심
>
> **1. 글·댓글 수정이 동시에 일어난 숨김·삭제를 되돌릴 수 있다**
> - 위치: `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\entity\CommunityPost.java` (클래스 선언, `edit()`), 같은 폴더의 `CommunityComment.java` (클래스 선언, `edit()`)
> - 문제: 두 엔티티에 `@Version`도 `@DynamicUpdate`도 없다. 이때 Hibernate는 기본적으로 UPDATE에 모든 컬럼을 쓴다.
>   1. 작성자의 수정 트랜잭션이 `hidden_at = null`인 글을 읽는다.
>   2. 그 사이 세 번째 신고가 `hidden_at`을 채우고 커밋한다.
>   3. 수정 트랜잭션이 `hidden_at = null`까지 다시 써서 숨김이 풀린다.
>   - `deleted_at`도 같은 방식으로 지워져, 삭제한 글이 되살아날 수 있다.
> - 설계: 4.1·D8(숨김 글은 수정 불가), 6.1과 관련된다. 6.1은 신고와 관리자 처리만 대상 행을 잠그라고 하고, 작성자의 수정·삭제는 말하지 않는다. 그래서 설계의 빈틈이기도 하다.
> - 재현할 요청: 아직 API가 없어 지금은 재현할 수 없다. 구현 뒤에는 대기 신고 2건인 글에 `PUT /api/community/posts/{id}`와 세 번째 `POST /api/community/reports`를 동시에 보낸다.
> - "의심"인 이유: 코드와 Hibernate 기본 동작으로 추론했고 실행해 보지 않았다. 수정·삭제 서비스가 같은 행을 `PESSIMISTIC_WRITE`로 읽으면 생기지 않는다. `@DynamicUpdate`만 붙이면 값 덮어쓰기는 막지만, 숨겨진 직후의 글이 수정되는 것은 막지 못한다.
>
> **2. 나중에 enum 값을 추가하면 기존 DB에서 저장이 실패할 수 있다**
> - 위치: `CommunityPost.java`의 `board`, `CommunityReport.java`의 `targetType`, `reason`, `status`
> - 문제: Hibernate가 `@Enumerated(STRING)` 컬럼에 허용값 CHECK 제약을 만들면, `ddl-auto: update`는 이 제약을 고치지 않는다. 지금 값만 쓰는 동안은 문제가 없다.
> - 설계: 어긋나는 절 없음. `User.role` 등 기존 엔티티도 같은 방식이다.
> - 재현할 요청: 지금은 없음. 실제로 생성된 DDL은 확인하지 않았다.
>
> ## 확인한 것 (코드를 읽어 비교)
> - 2장 ERD: 컬럼, 길이, null 허용, FK가 일치한다. `target_id`에 FK가 없는 것도 D9와 같다.
> - 2장 제약·인덱스: 인덱스 3개와 UNIQUE `(reporter_id, target_type, target_id)`의 컬럼과 순서가 일치한다.
> - 2장 enum: 값이 일치하고, `BoardType` 선언 순서는 5.1의 목록 순서와 같다.
> - 6.2: `GlobalExceptionHandler`가 `DataIntegrityViolationException`을 이미 409로 바꾼다.
> - 6.6: `replies` 컬렉션이 없고 연관관계는 모두 LAZY다.
> - 테스트는 답글의 parent 연결과 중복 신고의 UNIQUE 실패를 검사한다.
>
> ## 이번 diff로 판단할 수 없는 것
> 역할·게시판별 권한, 작성자 본인 확인, 404·403 거부 규칙, 트랜잭션 경계, 6.1의 잠금은 해당 코드가 아직 없다. 리포지토리에는 상속받은 `findById`만 있고 이 메서드는 삭제된 행도 돌려주므로, 다음 항목에서 6.7(소프트 삭제 누락)을 봐야 한다.
>
> ## 테스트
> - **내가 돌린 `./gradlew test --rerun`은 끝나지 않았다.** 21:35에 시작했고 결과 없이 23:08에 종료(killed)됐다. 원인은 모르며, 통과 여부를 직접 확인하지 못했다.
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\build\test-results\test`에는 내 실행 전에 만들어진 결과(21:13~21:32)가 남아 있다. 모든 스위트가 실패 0, 오류 0이고 커뮤니티는 댓글 5, 글 5, 신고 7개다. 커뮤니티 소스의 마지막 수정(21:13:34)보다 뒤의 결과지만, 내가 실행한 것은 아니다.
> - 기존 H2 파일 DB로 서버가 기동하는지(`features.json` C02 완료 조건)는 확인하지 않았다.
>
> 파일 수정이나 커밋은 하지 않았다.

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| 글·댓글 수정이 동시에 일어난 숨김·삭제를 되돌린다 | 리뷰어 | 진짜 문제 | 임시 테스트로 재현했다. 수정 트랜잭션이 커밋되자 그 사이 채워진 `hidden_at`·`deleted_at`이 모두 null로 돌아갔다. 설계 6.1의 빈틈이다. 개발자 결정으로 수정·삭제도 행을 잠근다. design.md 6.1에 적었고, 수정·삭제 서비스를 만드는 C04·C06에서 동시성 테스트와 함께 구현한다. 이번 엔티티 코드는 바꾸지 않았다 |
| S1: enum 값을 추가하면 기존 DB에서 저장이 실패할 수 있다 | 둘 다 | 취향 | 지금 값만 쓰는 동안은 문제가 없고 기존 엔티티도 같은 방식이다. 값을 추가할 때 컬럼을 직접 바꾼다 |
| S2: `findById`가 삭제·숨김 행도 돌려준다 | 둘 다 | 오탐 | 이번 항목에는 쓰는 서비스가 없다. C04·C06에서 조회 메서드를 만들 때 6.7을 확인한다 |
| S3: 잘못된 parent로도 답글이 만들어진다 | 셀프 | 오탐 | D4·6.3의 검사는 서비스 몫이다. C06 완료 조건에 테스트가 있다 |
| S4: `OTHER`가 아니어도 detail이 저장된다 | 셀프 | 오탐 | D11 처리는 서비스 몫이다. C07에서 테스트와 함께 만든다 |
| S5: 기각 뒤에도 같은 사람은 다시 신고할 수 없다 | 셀프 | 오탐 | Q17과 2장의 UNIQUE 그대로다 |

**결정한 것**
- 작성자의 글·댓글 수정·삭제도 대상 행을 `PESSIMISTIC_WRITE`로 잠그고 읽는다 (design.md 6.1). `@DynamicUpdate`는 숨겨진 직후의 글이 수정되는 것을 막지 못해 쓰지 않는다.
- 기존 파일 DB 기동은 백업본이 아니라 원본으로 확인한다.

**다음 할 일**
- 다음 세션은 C03(게시판×역할 권한 판단과 게시판 목록 API)을 진행한다.
- C04와 C06에서 수정·삭제를 만들 때 6.1의 행 잠금과 동시성 테스트(수정하는 사이에 숨김·삭제가 커밋돼도 풀리지 않는다)를 꼭 넣는다.
- 위 동시성 테스트는 개발자 승인을 받아 features.json의 C04·C06 완료 조건에 추가했다.

### 2026-12-15 · C03 게시판×역할 권한 판단과 게시판 목록 API

**한 일**
- 계획을 보여주고 개발자 확인을 받았다.
- `CommunityAccessChecker`(`canRead`, `canWrite`), `CommunityBoardService`, `CommunityBoardController`(`GET /api/community/boards`), `BoardResponse`를 만들었다.
- 처음에는 Checker에 `getUser(userId)`를 두었으나, 개발자 지적으로 기존 서비스처럼 서비스가 `userRepository.findById`로 직접 읽도록 바꿨다. Checker는 받은 `User`로 판단만 한다.
- 테스트: `CommunityAccessCheckerTest` 71개(3.1 표 40칸, 역할 3가지 관리자 × 게시판 5 × 읽기·쓰기 30, 표 칸 수 확인 1), `CommunityBoardControllerTest` 11개(환자, 연결 안 된 보호자, 연결된 보호자, 기타, 역할 3가지 관리자, 로그인 뒤 DB 권한 올림·내림, 토큰 없음 401, 사용자 행 없음 404).
- 기존 테스트 확인: 첫 실행은 중간에 멈췄고(killed), 두 번째 실행은 도중에 `build/test-results/test`가 지워져 Gradle 오류(`in-progress-results-generic.bin` 없음)로 끝났다. 지운 쪽은 확인하지 못했다. 새 코드를 넣고 다시 돌린 `./gradlew test`는 전체 1618개 통과(실패 0, 오류 0, 13분 29초).
- 작업 트리에 이번 작업과 무관한 파일(`.idea/`, zip 2개, `design-cleanup-prompt.md`, 수정된 `CLAUDE.md`·`SKILL.md`)이 있어, 개발자 확인을 받고 `git add -A` 대신 C03 파일 6개만 스테이징했다.

**셀프 리뷰**
- S1: 관리자 판단 기준이 API마다 다르다. 커뮤니티는 DB의 `authority`(D2), `/api/admin/**`은 토큰의 권한(`SecurityConfig`)으로 본다. 관리자에서 내려간 사용자는 토큰이 만료될 때까지 관리자 API를 계속 쓸 수 있고, 반대로 새로 관리자가 된 사용자는 다시 로그인해야 관리자 API를 쓴다. C08(관리자 신고 처리)에서 드러난다.
- S2: Checker를 부르지 않는 서비스를 막는 장치가 없다. C04~C07의 각 서비스가 부르는지는 C09 통합 테스트로만 잡힌다 (6.3).
- S3: `canRead`·`canWrite`는 `user`가 null이면 NPE(500)다. 지금은 부르는 곳이 `orElseThrow`로 읽은 값만 넘겨서 null이 오지 않는다.
- S4: `CommunityBoardControllerTest.expectBoards`는 응답 첫 줄의 필드 수(2개)만 확인한다. 나머지 줄에 다른 필드가 섞여도 통과한다. 다만 모든 줄이 같은 `BoardResponse`라 실제로 달라질 일은 없다.
- S5: design.md 5.6의 ErrorCode(`CM001`~)를 이번에 추가하지 않았다. C03에는 쓰는 곳이 없어 C04부터 넣는다 (계획대로).
- 확인한 것: `GuardianOwnRecordInterceptor`는 `/api/record/**`, `/api/my-medicines/**`에만 걸려 `/api/community/**`에는 걸리지 않는다 (Q6). `switch`가 모든 `BoardType`을 다루므로 게시판이 추가되면 컴파일 오류로 드러난다.

**리뷰어**

> 문제는 없습니다. 커밋을 막을 문제는 찾지 못했습니다. 커뮤니티 테스트(`./gradlew test --tests 'com.gutlog.domain.community.*'`)는 통과했습니다. 전체 테스트는 다시 돌리지 않았습니다.
>
> **설계 대조 결과 (스테이징된 6개 파일)**
> - **권한 표 (3.1):** `CommunityAccessChecker.canRead`와 `canWrite`가 표 40칸과 모두 같습니다.
>   - OTHER는 자유·정보·질문 게시판만 읽습니다.
>   - 환자 게시판과 보호자 게시판은 서로 읽지 못합니다.
>   - 정보 게시판 글쓰기는 관리자만 됩니다.
>   - 관리자는 역할과 상관없이 모든 게시판을 읽고 씁니다.
>   - `switch`가 `default` 없이 모든 게시판을 다뤄서, 게시판이 추가되면 컴파일 오류로 드러납니다.
> - **관리자 판단 근거 (D2):** `CommunityBoardService.getBoards`가 요청마다 `userRepository.findById`로 사용자 행을 읽어 역할과 관리자 여부를 함께 판단합니다. 토큰의 권한은 쓰지 않습니다. 로그인 뒤 DB에서 권한을 올리거나 내리는 테스트가 이를 확인합니다.
> - **목록 응답 (5.1):** 순서는 `BoardType`에 적힌 순서인 FREE, PATIENT, GUARDIAN, INFO, QUESTION입니다. 읽을 수 없는 게시판은 빠지고, 정보 게시판은 `canWrite: false`로 나옵니다. 응답에는 `board`, `canWrite` 두 필드만 있습니다.
> - **미연결 보호자 (Q6):** `WebConfig`의 인터셉터는 `/api/record/**`, `/api/my-medicines/**`에만 걸려 `/api/community/**`에는 닿지 않습니다. 연결된 보호자와 연결 안 된 보호자의 결과가 같다는 테스트도 있습니다.
> - **거부 응답:** 이 API에는 거부할 경우가 없습니다. 토큰이 없으면 401입니다. 토큰의 사용자가 DB에 없으면 404 `USER_NOT_FOUND`이고, 기존 서비스들과 같은 방식입니다. `/api/admin/**`에 해당하지 않아 403은 나오지 않습니다.
> - **트랜잭션·동시성:** 읽기만 하는 API이고 클래스에 `@Transactional(readOnly = true)`가 걸려 있어 문제없습니다. 작성자 본인 확인(3.2)은 이번 범위에 없습니다.
>
> **의심 (확실하지 않거나 다음 단계에서 터질 수 있는 것)**
> 1. **관리자 판단이 두 갈래입니다** (`CommunityAccessChecker.java:41`, `SecurityConfig.java:38`). 이번 코드는 설계대로 맞습니다. 다만 커뮤니티는 DB를 보고 `/api/admin/**`은 토큰을 봅니다. 그래서 관리자에서 내려간 사용자는 토큰이 만료될 때까지 관리자 API를 계속 씁니다.
>    - 재현:
>      1. 관리자로 로그인합니다.
>      2. `update users set authority='USER'`
>      3. 같은 토큰으로 `PATCH /api/admin/community/reports/POST/1/hide`를 보내면 Security를 통과합니다.
>    - 설계 5.5("Security가 ADMIN만 통과")와 D2가 서로 다른 기준을 씁니다. C08 전에 개발자 결정이 필요합니다. 셀프 리뷰 S1과 같은 내용입니다.
> 2. **checker가 예외가 아니라 `false`를 돌려줍니다** (`CommunityAccessChecker.java:20`, `:33`). C04~C07의 각 서비스가 `false`를 404로 바꾸는 일을 빠뜨려도 컴파일이나 단위 테스트에서 잡히지 않습니다(6.3). 이번 diff에는 이 함수를 부르는 곳이 `getBoards` 하나뿐이라 지금 문제는 아닙니다. 셀프 리뷰 S2와 같은 내용입니다.
>
> **참고**
> - `docs/community/progress.md`는 수정만 되어 있고 스테이징되지 않았습니다. 리뷰어 칸이 아직 진행 중이라 일부러 뺀 것으로 보입니다. 그대로 커밋하면 C03 기록이 빠지니 함께 커밋할지 확인해 주세요.
>
> 리뷰한 파일:
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityAccessChecker.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityBoardService.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\controller\CommunityBoardController.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\response\BoardResponse.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\controller\CommunityBoardControllerTest.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\service\CommunityAccessCheckerTest.java`

- 참고(Claude): 리뷰어에게는 두 줄만 넘겼지만, 리뷰어가 작업 트리의 이 노트(셀프 리뷰가 적힌 상태)를 직접 읽었다. 리뷰어의 의심 1·2가 셀프 리뷰 S1·S2와 겹치는 것은 독립적으로 찾은 결과라고 보기 어렵다. 다음 항목부터는 셀프 리뷰를 적은 노트도 리뷰어가 볼 수 있다는 점을 감안해야 한다.

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| 관리자 판단이 커뮤니티(DB)와 `/api/admin/**`(토큰)로 갈린다 | 둘 다 (S1·리뷰어 1) | 취향 (이번 범위 밖) | C03 코드는 D2대로다. 어긋나는 것은 설계 5.5와 D2 사이이고, 실제로 드러나는 곳은 C08이다. 개발자에게 물어 C08을 시작하기 전에 기준을 정하기로 했다. 이번에는 고치지 않는다 |
| Checker가 `false`를 돌려줘 서비스가 404 변환을 빠뜨려도 잡히지 않는다 | 둘 다 (S2·리뷰어 2) | 오탐 | 이번 diff에서 부르는 곳은 `getBoards` 하나이고 거부할 경우가 없다. 문구가 부르는 곳마다 달라 `boolean`으로 둔 것은 설계(Q4)에 따른 선택이다. 빠뜨림은 C04~C07 완료 조건의 404 테스트와 C09 통합 테스트가 잡는다 |
| `user`가 null이면 NPE | 셀프 (S3) | 오탐 | 부르는 곳이 `orElseThrow`로 읽은 값만 넘겨 null이 올 수 없다 |
| `expectBoards`가 첫 줄의 필드 수만 본다 | 셀프 (S4) | 취향 | 모든 줄이 같은 `BoardResponse`라 줄마다 필드가 달라질 수 없다. 고치지 않는다 |
| design.md 5.6의 ErrorCode를 추가하지 않았다 | 셀프 (S5) | 오탐 | 계획대로 쓰는 항목(C04)부터 넣는다 |
| `progress.md`가 스테이징되지 않았다 | 리뷰어 (참고) | 오탐 | 리뷰 범위를 코드로 한정하려고 일부러 뺐다. 커밋할 때 함께 넣는다 |

**결정한 것**
- 사용자 행은 Checker가 아니라 각 서비스가 `userRepository.findById` + `USER_NOT_FOUND`로 읽는다. Checker는 `User`를 받아 판단만 한다 (2026-12-15 개발자 결정).
- C03의 스테이징·커밋은 C03 파일만 한다 (2026-12-15 개발자 확인).
- 관리자 판단 기준이 커뮤니티(DB)와 `/api/admin/**`(토큰)로 갈리는 문제는 C08을 시작하기 전에 개발자와 정한다. C03에서는 `SecurityConfig`를 건드리지 않는다 (2026-12-15 개발자 결정).
- 분류 결과 진짜 문제가 없어 코드는 고치지 않았다. 테스트는 위의 `./gradlew test` 통과 결과(1618개)를 그대로 쓴다.
- 완료 조건 5개(표 40가지, 관리자의 역할 무관, 역할별 게시판 목록과 canWrite, 미연결 보호자, `./gradlew test`)를 모두 확인해 C03을 `passes: true`로 바꿨다.
- 테스트는 작업 중에는 관련 테스트만 돌리고, 전체 `./gradlew test`는 완료를 확인할 때 한 번 돌린다. 시작 전 전체 실행은 하지 않는다 (2026-12-15 개발자 결정). 작성 규칙과 SKILL.md 2·3·7번에 반영했다.
- 리뷰어가 노트의 셀프 리뷰를 읽지 않도록, 셀프 리뷰는 먼저 대화에 써서 개발자에게 보여주고, 리뷰어가 끝난 뒤 두 리뷰를 함께 노트에 적는다 (2026-12-15 개발자 결정). 작성 규칙과 SKILL.md 4·5번에 반영했다.

**다음 할 일**
- 다음 세션은 C04(글 작성·상세·수정·삭제)를 진행한다. 사용자는 서비스가 `userRepository`로 읽고 `CommunityAccessChecker`로 판단하며, 거부는 문구에 맞는 ErrorCode(5.6)의 404로 바꾼다. 6.1의 행 잠금과 동시성 테스트를 넣는다.
- C08을 시작하기 전에 관리자 판단 기준(DB / 토큰)을 개발자와 정한다.

### 2026-12-16 · C04 글 작성·상세·수정·삭제

**한 일**
- 계획을 보여주고 개발자 확인을 받았다.
- `CommunityPostController`(`POST /api/community/posts`, `GET·PUT·DELETE /api/community/posts/{postId}`), `CommunityPostService`, `PostCreateRequest`·`PostUpdateRequest`(생성자에서 `strip()` 뒤 `@NotBlank`·`@Size` 검사), `AuthorResponse`, `PostDetailResponse`(시각은 `@JsonFormat`으로 `yyyy-MM-ddTHH:mm:ss`)를 만들었다.
- `CommunityPostRepository`에 `findByIdAndDeletedAtIsNull`(`@EntityGraph`로 작성자 함께)과 `findByIdForUpdate`(`PESSIMISTIC_WRITE`, 조건은 id만, fetch join 없음)를 추가했다. `ErrorCode`에 CM001·CM002·CM005를 추가했다.
- 수정·삭제는 행을 잠근 뒤 삭제 → 게시판(`canRead`) → 작성자 순으로 404를 판단하고, 수정만 숨김이면 400이다. 시각은 `Clock`으로 얻는다.
- 테스트: `CommunityPostControllerTest` 60개(글쓰기 권한 20, 읽을 수 없는 게시판 7, 작성자 아님 2, 수정 3, 삭제 2, 숨김 6, 검증 9, 작성자 표시 3, 인증 1, 동시성 7). 커뮤니티 테스트 159개 통과.
- 동시성 테스트 확인: 다른 트랜잭션이 글 행을 잠그고 `hidden_at`·`deleted_at`을 채운 채 두고, H2 `information_schema.sessions.blocker_id`로 PUT이 잠금을 기다리는 것을 확인한 뒤 커밋한다. 잠금(`@Lock`)을 임시로 빼고 돌리면 동시성 테스트 3개(숨김 중 수정, 삭제 중 수정, 수정·삭제 경쟁 5회 중 1회)가 실패하는 것을 확인했고, 잠금을 되돌렸다.
- C03 결정과 같이 `git add -A` 대신 C04 파일 9개만 스테이징했다 (`.idea/`, zip 2개, `design-cleanup-prompt.md` 제외).
- 분류 뒤 보이지 않는 문자 처리(`CommunityText`)를 고치고 테스트 8개를 더했다. 완료 확인용 `./gradlew test`는 전체 1686개 통과(실패 0, 오류 0, 12분 16초).
- 완료 조건 10개(쓰기 권한 404, 읽을 수 없는 게시판 404, 작성자 아님 404, 수정의 edited·게시판 유지, 삭제 표시와 모두에게 404, 숨긴 글의 작성자·다른 사람 결과, 길이·공백 검증, author 필드, 동시성, `./gradlew test`)를 모두 확인해 C04를 `passes: true`로 바꿨다.

**셀프 리뷰**
- S1: `createdAt`은 auditing이 시스템 시간대의 `LocalDateTime.now()`로, `editedAt`·`deletedAt`은 `Clock`(Asia/Seoul)으로 채운다. 서버가 UTC로 돌면 `editedAt`이 `createdAt`보다 9시간 앞서 보인다. 원인은 기존 `BaseTimeEntity`지만 작성 시각이 사용자에게 보이는 첫 기능이 커뮤니티다.
- S2: 잠금 대기 시간이 넘으면 H2는 예외를 던지고 `GlobalExceptionHandler`의 일반 `Exception` 처리로 500이 된다. 지금은 잠금을 짧게 잡는 경로만 있다. C07·C08에서 잠금을 오래 잡으면 드러날 수 있다.
- S3: 수정·삭제도 `canRead`를 확인하므로, 역할이 PATIENT인 관리자가 보호자 게시판에 쓴 뒤 일반 사용자로 바뀌면 자기 글을 고치거나 지울 수 없다(404). 반대로 정보 게시판에 쓴 글은 `canWrite`가 없어져도 고칠 수 있다. 설계 3.2(작성자 본인만)와 6.3(글의 게시판으로 판단)만으로는 이 경우가 정해지지 않는다.
- S4: 같은 트랜잭션에서 글을 먼저 읽은 뒤 `findByIdForUpdate`를 부르면 Hibernate는 이미 관리 중인 엔티티를 새로 고치지 않아 예전 `hidden_at`으로 판단한다. 지금 서비스는 잠금 전에 글을 읽지 않는다. C06·C07에서 순서를 지켜야 한다.
- S5: `@Size`는 UTF-16 단위로 세므로 이모지는 2자다. 이모지 100개 제목은 400이다. 더 엄격한 쪽이라 DB 오류는 없다.
- S6: `strip()`은 U+200B(폭 없는 공백) 같은 문자를 지우지 않아, 그런 문자로만 된 제목·본문이 `@NotBlank`를 통과한다.
- S7: 동시성 테스트 1·2는 H2의 `information_schema.sessions.blocker_id`에 기대므로 테스트 DB를 PostgreSQL로 바꾸면 고쳐야 한다. 기다리는 세션이 PUT의 세션인지는 확인하지 않는다(테스트 안에 다른 세션이 없다).
- S8: `@JsonFormat`은 커뮤니티 응답에만 붙였다. 다른 API와 방식이 다르지만 그쪽 시각은 사용자가 입력한 값이라 소수점 이하 초가 없다.
- 확인한 것: 잠금 쿼리는 id 조건만 걸고 fetch join이 없다. 판단 순서(삭제 → 게시판 → 작성자 → 숨김) 때문에 남의 숨긴 글은 400이 아니라 404다. 잠금을 빼면 동시성 테스트가 실패한다.

**리뷰어**

> ## 결론
> `git diff --cached`(C04: 글 작성, 상세, 수정, 삭제)에서 설계와 어긋나는 문제는 찾지 못했다. 아래 "의심" 2건은 확실하지 않은 것이라 따로 적는다.
>
> `./gradlew test --rerun` 결과: BUILD SUCCESSFUL, 전체 1678개 중 실패 0, 에러 0. `CommunityPostControllerTest`는 60개가 모두 통과했다(동시성 7개 포함).
>
> ## 중점 항목 확인 결과 (모두 문제 없음)
>
> **1. 역할·게시판별 권한 (3.1)**
> - 게시판 판단은 서비스가 직접 하지 않고 모두 `CommunityAccessChecker`만 부른다. DB의 `User`를 넘기므로 D2와 맞다.
> - 글쓰기는 `canWrite`로 판단하고, 안 되면 `COMMUNITY_BOARD_NOT_FOUND`(404)다. 일반 사용자가 INFO에 쓰는 경우도 같다.
> - 상세, 수정, 삭제는 글을 찾은 뒤 그 글의 게시판으로 `canRead`를 판단한다(6.3). 거부는 `COMMUNITY_POST_NOT_FOUND`(404)다.
>
> **2. 작성자 본인 확인 (3.2)**
> - 수정과 삭제는 `getOwnPostForUpdate`에서 작성자 본인만 통과한다. 관리자도 남의 글이면 404다.
> - 남의 숨긴 글도 같은 작성자 확인에서 404가 된다(4.1).
>
> **3. 거부 응답 (Q4, D8)**
> - 남의 숨긴 글 상세는 404다. 관리자도 마찬가지다.
> - 내 숨긴 글은 상세에 `hidden: true`로 보이고, 수정은 400(`COMMUNITY_HIDDEN_CONTENT`), 삭제는 허용된다.
> - 삭제된 글은 누구에게나 404다.
> - ErrorCode CM001, CM002, CM005의 상태와 문구가 5.6 표와 같다.
>
> **4. 동시성 (6.1)**
> - 수정과 삭제는 `findByIdForUpdate`로 행을 잠근 뒤 숨김·삭제 여부를 판단한다.
> - 잠금 조건이 id뿐이라, 기다리는 사이 커밋된 `deleted_at`도 서비스가 잠근 뒤의 값으로 판단한다.
> - 수정 중 숨김이 들어오면 400, 삭제가 들어오면 404이고, 숨김·삭제는 덮어써지지 않는다. 테스트로 확인했다.
>
> **5. 트랜잭션**
> - 클래스는 `readOnly`이고, 쓰는 메서드에만 `@Transactional`이 붙어 있다.
> - 수정·삭제는 잠금, 판단, 변경이 한 트랜잭션 안에서 일어난다.
> - 잠근 글의 작성자(LAZY)는 앞서 `getUser`로 읽은 같은 사용자라서 응답을 만들 때 추가 쿼리가 나가지 않는다.
>
> **6. 응답 필드 (4.3, 5.2)**
> - `PostDetail` 필드가 설계와 일치한다.
> - `author`에는 `nickname`, `role`, `admin` 세 개만 있고, `ibdType`과 사용자 id는 없다.
>
> **7. 검증 (Q9)**
> - record의 compact constructor에서 `strip()`한 뒤 `@NotBlank`, `@Size`를 검사하므로 "앞뒤 공백을 지운 뒤 길이 검사"와 맞다.
>
> ## 의심 (확실하지 않음)
>
> **의심 1. 줄바꿈 없는 공백(NBSP)만 있는 제목이 통과한다**
> - 위치: `backend/src/main/java/com/gutlog/domain/community/dto/request/PostCreateRequest.java:81-88`, `PostUpdateRequest.java:114-121`
> - 무엇이 깨지나: `String.strip()`은 `Character.isWhitespace` 기준이라 U+00A0(NBSP)를 지우지 않는다. `@NotBlank`도 이 문자를 공백으로 보지 않는다. 그래서 NBSP만 있는 제목이나 본문이 저장되고, 화면에는 빈 제목처럼 보인다.
> - 관련 설계: 5.2 "앞뒤 공백을 지운 뒤 길이를 검사한다", Q9 "제목 1~100자"
> - 재현: `POST /api/community/posts {"board":"FREE","title":"\u00a0","content":"본문"}` 를 보내면 200이 온다.
> - 실제 입력 경로에서 문제가 될지는 개발자가 판단할 일이다.
>
> **의심 2. 이모지가 섞이면 100자 전에 400이 날 수 있다**
> - 위치: `PostCreateRequest.java:74, 78`, `PostUpdateRequest.java:107, 111`
> - 무엇이 깨지나: `@Size`는 UTF-16 단위로 센다. 그래서 이모지 1개가 2자로 계산된다. 예를 들어 이모지 60개(코드포인트 60)인 제목도 120으로 세어져 400이다. 반대로 DB(PostgreSQL varchar)는 문자 수로 세므로 넘치는 일은 없다. 설계의 "자"를 무엇으로 셀지 정해지지 않은 부분이다.
> - 관련 설계: Q9 "제목 1~100자, 본문 1~5000자"
> - 재현: `POST /api/community/posts {"board":"FREE","title":"😀"를 60번 반복,"content":"본문"}` 를 보내면 400 "제목은 100자 이하로 입력해주세요."가 온다.
>
> ## 참고 (문제 아님)
> - `findByIdForUpdate`는 작성자를 fetch join하지 않는다. 주석에 적힌 이유(PostgreSQL에서 `FOR UPDATE`가 조인된 `users` 행까지 잠그는 것을 피함)가 타당하다.
> - C07에서 관리자 숨김 처리를 만들 때도 같은 행을 잠가야 한다(6.1). 그래야 지금의 수정·삭제 잠금과 짝이 맞는다.
>
> ## 관련 파일
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityPostService.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\repository\CommunityPostRepository.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\request\PostCreateRequest.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\request\PostUpdateRequest.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\response\PostDetailResponse.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\response\AuthorResponse.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\global\exception\ErrorCode.java`
> - `c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\controller\CommunityPostControllerTest.java`
> - 테스트 로그: `C:\Users\myhome\AppData\Local\Temp\claude\s\231588862176\scratchpad\test.log`

- 참고(Claude): 리뷰어가 적은 줄 번호(`PostCreateRequest.java:81-88` 등)는 실제 파일(31줄)과 맞지 않는다. diff 출력의 줄 번호로 보인다. 리뷰어의 전체 테스트(1678개)는 리뷰어가 돌린 것이라, 완료 확인용 `./gradlew test`는 따로 돌린다.

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| S1: `createdAt`(시스템 시간대)과 `editedAt`(`Clock`)의 시계가 다르다 | 셀프 | 취향 (이번 범위 밖) | 원인은 기존 `BaseTimeEntity`이고 바꾸면 모든 엔티티에 영향이 간다. 배포 서버 시간대를 정할 때 함께 본다 |
| S2: 잠금 대기 시간 초과가 500이 된다 | 셀프 | 오탐 | 이번 항목에는 잠금을 오래 잡는 경로가 없다. C07·C08에서 잠금 경로를 만들 때 다시 본다 |
| S3: 관리자에서 내려간 사람이 다른 역할 게시판에 쓴 자기 글을 고치거나 지울 수 없다 | 셀프 | 취향 | 개발자 결정으로 지금대로 404를 둔다. 권한 판단을 "글의 게시판으로"(6.3) 한 규칙으로 유지하고, 관리자 강등은 드물다 |
| S4: 글을 먼저 읽고 잠그면 예전 값으로 판단한다 | 셀프 | 오탐 | 지금 서비스는 잠금 전에 글을 읽지 않는다. C06·C07에서 순서를 지킨다 |
| 이모지가 2자로 세어져 100자 전에 400이 난다 | 둘 다 (S5·리뷰어 의심 2) | 취향 | 규칙보다 엄격한 쪽이라 DB 오류는 없다. 브라우저의 `maxLength`·`length`도 UTF-16 단위로 세므로, C12에서 이것으로 길이를 안내하면 서버 판단과 맞는다 |
| 보이지 않는 문자(NBSP·U+200B)만 있는 제목·본문이 통과한다 | 둘 다 (S6·리뷰어 의심 1) | 진짜 문제 | 개발자 결정으로 막는다. `CommunityText.strip`이 `strip()`의 공백에 더해 유니코드 공백(Z)·서식 문자(Cf)·한글 채움 문자·점자 빈칸을 앞뒤에서 지운다. 두 요청 DTO가 이것을 쓴다. 테스트 8개(보이지 않는 문자 7가지가 글쓰기·수정 모두 400, 앞뒤만 지우고 가운데는 남김)를 추가했고 커뮤니티 테스트 167개 통과 |
| S7: 동시성 테스트가 H2 전용이다 | 셀프 | 취향 | 테스트 DB는 H2(`src/test/resources/application.yaml`)다. PostgreSQL로 바꿀 때 고친다 |
| S8: `@JsonFormat`이 커뮤니티 응답에만 있다 | 셀프 | 취향 | 다른 API의 시각은 사용자가 입력한 값이라 소수점 이하 초가 없다. 형식은 공통 규칙과 같다 |
| C07의 숨김 처리도 같은 행을 잠가야 한다 | 리뷰어 (참고) | 오탐 | design.md 6.1에 이미 적혀 있다. C07에서 구현한다 |

**결정한 것**
- S3: 관리자에서 내려간 사람이 자기 역할로 읽을 수 없는 게시판에 쓴 글은 수정·삭제도 404로 둔다 (2026-12-16 개발자 결정).
- 제목·본문(C06의 댓글 포함)은 앞뒤의 보이지 않는 문자(유니코드 공백, 서식 문자, 한글 채움 문자, 점자 빈칸)도 공백처럼 지운 뒤 검사한다. 그런 문자로만 된 값은 400이다 (2026-12-16 개발자 결정).
- C04의 스테이징은 C03과 같이 C04 파일만 한다.

**다음 할 일**
- 다음 세션은 C05(글 목록, 커서·댓글 수·작성자에게만 보이는 숨긴 글)를 진행한다. `AuthorResponse`를 다시 쓰고, 목록 쿼리에 `deleted_at IS NULL`과 `(hidden_at IS NULL OR author_id = 나)`를 넣는다 (6.4, 6.7).
- C06의 댓글 요청 DTO도 `CommunityText.strip`을 쓴다. 수정·삭제는 글처럼 잠금 전에 댓글을 읽지 않는다 (S4).
- C07·C08에서 잠금을 오래 잡는 경로가 생기면 잠금 대기 초과가 500이 되는지 다시 본다 (S2).
- C08을 시작하기 전에 관리자 판단 기준(DB / 토큰)을 개발자와 정한다.

### 2026-12-16 · C05 글 목록

**한 일**
- `GET /api/community/posts?board=&cursor=&size=`를 만들었다. `CommunityPostController.getPosts`, `CommunityPostService.getPosts`, `CommunityPostRepository.findPage`, `CommunityCommentRepository.countVisibleByPostIds`, `PostSummaryResponse`, `PostListResponse`, `PostCommentCount`.
- 목록 조건은 6.4 그대로다(`board = ? AND deleted_at IS NULL AND (hidden_at IS NULL OR author_id = 나) AND id < cursor ORDER BY id DESC`). 작성자를 fetch join하고 `size + 1`개를 읽어 다음 페이지를 판단한다. 첫 페이지는 cursor에 `Long.MAX_VALUE`를 넣는다(`:cursor is null`은 PostgreSQL에서 파라미터 타입 추론 문제가 날 수 있어 쓰지 않음).
- 댓글 수는 이번 페이지 글 id로 `GROUP BY post_id` 한 번에 센다. 글이 없으면 보내지 않는다.
- `size`는 `@Min(1) @Max(50)`이다. Spring 7에서 이 제약 위반은 `HandlerMethodValidationException`이라 기존 처리기로는 500이 되므로, `GlobalExceptionHandler`에 400 처리기를 추가했다(개발자 확인). 문구는 "한 번에 1~50개까지 조회할 수 있습니다."
- 테스트: `CommunityPostListControllerTest` 51개(페이지·삭제/숨김·댓글 수·권한·요청 값·응답 필드·인증), `CommunityPostServiceQueryCountTest` 5개(글 1·5·20개와 다음 페이지 모두 쿼리 3번, 빈 게시판 2번). 커뮤니티 테스트 223개 통과.
- 스테이징은 C05 파일만 했다.
- 분류 뒤 S8을 고치고 `./gradlew test`(전체 1742개, 실패 0)를 통과했다. 완료 조건(최신순·nextCursor·이어 읽기, 삭제·숨김, commentCount, 쿼리 수, 404·400, 전체 테스트)을 모두 확인해 C05를 `passes: true`로 바꿨다.

**셀프 리뷰**
- S1: 숨긴 댓글의 작성자는 C06 댓글 목록에서 그 댓글을 보지만(4.2), 목록의 `commentCount`는 세지 않는다. 작성자에게는 숫자가 1 차이 날 수 있다. D6 문구 그대로다.
- S2: 부모가 지워지거나 숨겨져도 답글 자신이 보이면 센다. 4.2에서 이때 부모 자리가 남고 답글이 보이기 때문이다. 테스트로 확인했다.
- S3: id 커서의 한계. PostgreSQL에서 동시에 저장된 두 글은 큰 id가 먼저 커밋될 수 있어, 이미 첫 페이지를 받은 사람이 이어 읽을 때 늦게 커밋된 작은 id 글을 놓칠 수 있다. 새로고침하면 보인다. H2 테스트로는 재현하지 않았다.
- S4: `HandlerMethodValidationException` 처리기는 전역이다. 나중에 같은 메서드에 `@Valid @RequestBody`와 파라미터 제약이 함께 붙으면 본문 검증 오류도 이 처리기를 지나고, 첫 오류 문구가 나간다.
- S5: `cursor`는 검증하지 않는다. 0·음수·다른 게시판 글 id를 보내도 `id < cursor`만 걸리므로 빈 목록이나 그 게시판 글만 나온다. 새는 정보는 없다.
- S6: size 범위 문구는 설계에 없어 Claude가 정했다.
- S7: 새 테스트 파일이 C04 테스트의 도우미(signup·login·token)를 복사했다.
- S8: 쿼리 수 테스트에 `java.time.LocalDateTime`을 전체 이름으로 적었다.
- 확인한 것: 두 쿼리 모두 `deleted_at` 조건이 있다(6.7). 권한은 `canRead` 한 번, 거부는 CM001이다. 작성자 fetch join은 다대일이라 개수 제한이 SQL에서 걸린다.

**리뷰어**

> C05 글 목록 리뷰 결과입니다. 범위는 `git diff --cached`이고 기준은 docs/community/design.md입니다.
>
> ## 결론: 확정된 문제는 없습니다
>
> ### 확인한 항목
> **권한 (3.1, Q4)**
> - `CommunityPostService.getPosts`(60~64줄)는 DB에서 사용자 행을 읽은 뒤 `accessChecker.canRead(user, board)` 하나로 판단합니다. 거부는 404 `COMMUNITY_BOARD_NOT_FOUND`입니다. D2와 3.1의 "판단은 한 곳에서"에 맞습니다.
> - 사용자 행을 읽고, 권한을 판단하고, 그다음 조회하는 순서입니다. 그래서 읽을 수 없는 게시판의 글 내용은 응답에 나가지 않습니다.
> - 정보 게시판은 일반 사용자도 읽을 수 있습니다. 글쓰기가 아니라 읽기 권한으로 판단하기 때문입니다.
>
> **숨김·삭제 글 (4.1, 6.4, 6.7)**
> - `CommunityPostRepository.findPage`의 조건은 6.4 문구와 같습니다: `deletedAt is null and (hiddenAt is null or author.id = :viewerId) and id < :cursor order by id desc`.
> - 관리자도 남의 숨긴 글은 목록에 안 나옵니다. 4.1에 맞습니다.
> - `mine` 값과 작성자 기준 숨김 판단 모두 토큰에서 받은 `userId`를 씁니다. 요청 값으로 바꿀 수 없습니다.
>
> **커서 (5.2, 6.4)**
> - `size + 1`개를 읽어 다음 페이지가 있는지 판단합니다. `nextCursor`는 이번 페이지 마지막 글의 id이고, 다음 페이지가 없으면 null입니다.
> - 커서는 `created_at`이 아니라 `id`입니다.
> - `author`는 다대일 관계라 fetch join과 개수 제한을 같이 써도 DB에서 잘립니다. 메모리에서 페이지를 자르는 문제는 없습니다.
>
> **댓글 수 (D6, 6.5)**
> - `countVisibleByPostIds`는 `GROUP BY post_id` 한 번으로 셉니다. 조건은 `deletedAt is null and hiddenAt is null`입니다.
> - 이번 페이지에 글이 없으면 이 쿼리를 보내지 않습니다.
> - 부모 댓글이 지워졌거나 숨겨져도 답글 자신이 보이면 셉니다. 4.2(답글이 보이면 부모 자리가 남음)와 맞습니다.
>
> **트랜잭션·동시성**
> - 클래스에 `@Transactional(readOnly = true)`가 걸려 있고, 목록은 읽기만 하므로 잠금이 필요 없습니다.
> - 글 조회와 댓글 수 조회 사이에 댓글이 지워지면 숫자가 1 정도 어긋날 수 있습니다. 읽기 전용 화면에 표시되는 값이라 문제로 보지 않습니다.
>
> **입력 검증·거부 응답**
> - `board`가 없거나 잘못된 값이면 400 (`MissingServletRequestParameter`, `MethodArgumentTypeMismatch`).
> - `size`나 `cursor`가 숫자가 아니면 400.
> - `size`가 1~50 밖이면 `HandlerMethodValidationException`이 나고 400과 안내 문구가 갑니다. Spring Boot 4.1이고 컨트롤러에 `@Validated`가 없어서, 내장 메서드 검증이 이 예외를 던지는 게 맞습니다. 500으로 새지 않습니다.
> - `createPost`·`updatePost`는 파라미터에 `@Min`/`@Max` 같은 제약이 없습니다. 그래서 `@Valid @RequestBody` 오류는 지금처럼 `MethodArgumentNotValidException`으로 처리됩니다.
>
> **응답 필드 (4.3, 5.2)**
> - `PostSummaryResponse`에는 `id, board, title, author, mine, hidden, edited, commentCount, createdAt`만 있습니다. 5.2와 같습니다.
> - 본문, `ibdType`, 사용자 id는 들어가지 않습니다.
>
> ## 의심 (확실하지 않은 것)
>
> 1. backend/src/main/java/com/gutlog/global/exception/GlobalExceptionHandler.java:50~55
>    - `e.getAllErrors().getFirst()`는 오류 목록이 비어 있으면 `NoSuchElementException`을 던지고, 그러면 `Exception` 핸들러가 500을 돌려줍니다.
>    - 지금은 쓰는 곳이 size 검증 하나라 목록이 빌 일은 없습니다. 다만 이 핸들러는 전역이라, 나중에 반환값 검증 등 다른 경로에서 이 예외가 나면 영향을 받습니다.
>    - 재현 요청: 지금 코드로는 재현되지 않습니다.
>
> 2. 작성자 화면에서 댓글 수가 다르게 보일 수 있습니다 (D6, 4.2)
>    - 목록의 `commentCount`는 숨긴 댓글을 세지 않습니다. 4.2에 따르면 숨긴 댓글의 작성자는 상세 화면에서 그 댓글을 `hidden: true`와 함께 봅니다.
>    - 그래서 작성자는 목록의 숫자보다 상세의 댓글이 하나 더 많게 보일 수 있습니다. D6 문구 그대로라 결함은 아니고, 의도한 것인지 개발자 확인이 필요합니다.
>    - 재현 요청: 내 댓글 1개가 숨겨진 글에서 `GET /api/community/posts?board=FREE` 응답의 `commentCount`가 0인 것을 확인합니다. 상세 화면 비교는 C06 댓글 목록 API가 생긴 뒤에 할 수 있습니다.
>
> 3. `cursor`가 0 이하인 경우 (`cursor=0`, `cursor=-1`)
>    - 400이 아니라 빈 목록과 `nextCursor: null`이 옵니다. 설계 문서에 정해진 내용이 없어서 결함으로 보지 않았습니다.
>
> ## 코드 밖 사항
> - 이번 스테이징에는 다음이 빠져 있습니다: `docs/community/features.json`의 C05 `passes` 값, `docs/community/progress.md`, 루트 CLAUDE.md가 요구하는 `docs/STATUS.md` 갱신. 커밋 전에 넣을 예정이 아니라면 추가해야 합니다.
> - 지시받은 대로 테스트는 실행하지 않았습니다. 확인할 파일:
>   - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\controller\CommunityPostListControllerTest.java
>   - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\service\CommunityPostServiceQueryCountTest.java
> - 두 테스트 파일의 시나리오 이름은 features.json C05의 완료 조건을 모두 다룹니다(내용을 줄 단위로 검증하지는 않았습니다).
>
> ## 본 파일
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityPostService.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\repository\CommunityPostRepository.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\repository\CommunityCommentRepository.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\controller\CommunityPostController.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\response\PostSummaryResponse.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\global\exception\GlobalExceptionHandler.java

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| 숨긴 댓글의 작성자에게 목록 댓글 수와 상세 댓글 개수가 1 차이 난다 | 둘 다 (S1·리뷰어 의심 2) | 취향 | 개발자 결정으로 D6 그대로 둔다. 숨김·삭제 댓글은 보는 사람과 관계없이 세지 않는다 |
| S2: 부모가 지워지거나 숨겨져도 보이는 답글은 센다 | 셀프 | 오탐 | 4.2와 맞는 동작을 확인한 것이다. 테스트가 있다 |
| S3: 동시에 저장된 글이 id 순서와 다르게 커밋되면 이어 읽을 때 놓칠 수 있다 | 셀프 | 취향 | 6.4에서 id 커서를 고른 결정의 범위다. 새로고침하면 보인다 |
| S4: 전역 처리기라 나중에 본문 검증과 파라미터 제약이 함께 붙으면 이 처리기를 지난다 | 셀프 | 취향 | 그때도 400과 첫 오류 문구가 나가므로 동작은 맞다. 지금 해당하는 메서드가 없다 |
| `getAllErrors().getFirst()`가 빈 목록이면 500이 된다 | 리뷰어 (의심 1) | 오탐 | Spring은 검증 결과에 오류가 있을 때만 이 예외를 만든다. 기존 `MethodArgumentNotValidException` 처리기도 같은 방식이다 |
| cursor 0·음수가 400이 아니라 빈 목록이다 | 둘 다 (S5·리뷰어 의심 3) | 취향 | 설계에 정해진 것이 없고 새는 정보가 없다. 다음 페이지가 없다는 결과와 같은 뜻이다 |
| S6: size 범위 문구를 Claude가 정했다 | 셀프 | 취향 | 공통 응답 규칙대로 사용자에게 보여 줄 수 있는 한국어 문구다 |
| S7: 테스트 도우미를 복사했다 | 셀프 | 취향 | 테스트 파일끼리 독립을 유지한다. C09 통합 테스트 때 공통으로 뽑을지 본다 |
| S8: `java.time.LocalDateTime` 전체 이름 | 셀프 | 취향 | 간단해서 import로 고쳤다 |
| features.json·progress.md·STATUS.md가 스테이징에 없다 | 리뷰어 (코드 밖) | 오탐 | 리뷰 뒤 완료 단계에서 넣는 순서다. STATUS.md는 C16 완료 조건이고 C03·C04도 항목마다 갱신하지 않았다 |

**결정한 것**
- 목록의 `commentCount`는 보는 사람과 관계없이 숨김·삭제 댓글을 세지 않는다. 숨긴 댓글의 작성자에게 상세의 댓글 개수와 1 차이 나도 그대로 둔다 (2026-12-16 개발자 결정, D6 유지).
- `size` 범위 위반(`HandlerMethodValidationException`)은 `GlobalExceptionHandler`에서 400과 제약 문구로 처리한다 (2026-12-16 개발자 확인).
- C05의 스테이징도 C05 파일만 한다.

**다음 할 일**
- 다음 세션은 C06(댓글·답글)을 진행한다. 요청 DTO는 `CommunityText.strip`을 쓰고, 수정·삭제는 잠금 전에 댓글을 읽지 않는다 (C04 S4). 댓글 목록은 한 번에 읽어 `parent_id`로 묶고 작성자를 fetch join한다 (6.6).
- C13 프론트에서 댓글 수는 숨긴 내 댓글을 세지 않는다는 점을 감안한다.
- C07·C08에서 잠금을 오래 잡는 경로가 생기면 잠금 대기 초과가 500이 되는지 다시 본다 (C04 S2).
- C08을 시작하기 전에 관리자 판단 기준(DB / 토큰)을 개발자와 정한다.

### 2026-12-16 · C05 글 목록을 페이지 번호 방식으로 변경

**한 일**
- 개발자 요청으로 글 목록을 커서 방식에서 페이지 번호 방식(디시인사이트 같은 페이지 번호 줄)으로 바꿨다. 앞 세션의 커서 방식 C05는 커밋 `0c5fcbd`에 있다.
- features.json: 개발자 확인을 받은 수정안대로 C05의 내용·완료 조건(1·2·5번)과 C11의 내용·첫 조건(무한 스크롤 → 페이지 번호)을 고쳤다. C05는 `passes: false`로 돌렸다.
- design.md: 5.2(요청 `page`, 응답 `{ posts, page, size, totalCount, totalPages }`), 6.4(페이지와 숨긴 글), 2장 인덱스 설명, 7장 CLAUDE.md 제안 문구를 고쳤다.
- 코드: `page`(기본 1, `@Min(1)`, 문구 "페이지는 1 이상이어야 합니다.")를 받고 `cursor`를 뺐다. `CommunityPostRepository.findPage`를 offset 방식으로 바꾸고 같은 조건의 `countVisible`을 추가했다. 서비스는 사용자 → `canRead` → 개수 → (범위 안일 때만) 글 → 댓글 수 순서로 쿼리 4번이다. 범위 밖 page는 글 쿼리 없이 빈 목록이라 offset이 int를 넘는 page도 500이 아니다.
- 테스트: `CommunityPostListControllerTest`의 페이지·숨김·요청 값 테스트를 페이지 방식으로 다시 썼다(45개 → 20·20·5, 40개 → 2페이지와 빈 3페이지, 범위 밖 page 2·4·1000·`Integer.MAX_VALUE`, 15개를 7개씩, 사람마다 다른 totalCount, page 0·음수 400, page 문자·소수·int 초과 400). `CommunityPostServiceQueryCountTest`는 4번(1·5·20개, 2페이지), 빈 게시판·범위 밖 page 2번이다. 커뮤니티 테스트 233개 통과.
- 분류 뒤 고칠 것이 없어 `./gradlew test`(전체 1752개, 실패 0)를 통과했다. 바뀐 완료 조건(페이지 순서·totalCount·totalPages·범위 밖 page, 삭제·숨김과 totalCount, commentCount, 쿼리 수, 404·400, 전체 테스트)을 모두 확인해 C05를 다시 `passes: true`로 바꿨다.

**셀프 리뷰**
- P1: 개수 쿼리와 글 쿼리가 따로라, READ COMMITTED에서 둘 사이에 글이 생기거나 지워지면 한 응답 안에서 `totalCount`와 `posts`가 하나 어긋날 수 있다.
- P2: offset 방식이라 뒤쪽 페이지일수록 DB가 앞 행을 건너뛰며 읽고, 요청마다 게시판 전체 count가 나간다. 지금 규모에서는 문제없지만 글이 아주 많아지면 커서 방식보다 느리다.
- P3: 페이지를 넘기는 사이에 새 글이 생기면 앞 페이지 마지막 글이 다시 보이고, 지워지면 하나를 건너뛴다. 6.4에 받아들인다고 적었다.
- P4: 목록 조건이 `findPage`와 `countVisible` 두 JPQL에 똑같이 들어 있다. 한쪽만 고치면 페이지와 개수가 어긋난다. 주석과 6.4에 적었고, 숨김·삭제 테스트가 사람마다 totalCount를 확인한다.
- P5: `page`·`size`는 `int`, `totalCount`·`totalPages`는 `long`이다. JSON에서는 차이가 없다.
- P6: `page=2147483647`은 200 빈 목록, `99999999999`(int 초과)는 400이다. 테스트로 확인했다.
- P7: page 문구는 설계에 없어 Claude가 정했다.
- P8: features.json 문구는 확인받은 수정안 그대로 고쳤고, C05는 `passes: false`로 돌렸다.
- 확인한 것: 권한 판단(`canRead` → CM001)과 댓글 수 집계는 바뀌지 않았다. 정렬은 `id desc` 하나라 페이지 경계에서 흔들리지 않는다. 마지막 페이지가 꽉 차지 않아도 빠지는 글이 없다.

**리뷰어**

> ## 리뷰 결과: C05 글 목록을 커서 방식에서 페이지 번호 방식으로 바꾼 변경 (git diff --cached)
>
> **결론: 고쳐야 할 문제는 없습니다.**
>
> ### 확인한 것
> - **권한 검사**: `CommunityPostService.getPosts`(61~65행)는 사용자를 DB에서 읽은 뒤 `accessChecker.canRead`를 먼저 부릅니다. 개수나 글을 읽기 전에 막으므로 읽을 수 없는 게시판이면 쿼리 없이 404 `COMMUNITY_BOARD_NOT_FOUND`입니다. 설계 3.1, D2와 맞습니다. 관리자도 남의 숨긴 글이 목록과 `totalCount`에서 빠집니다(4.1).
> - **두 쿼리의 조건**: `CommunityPostRepository.findPage`와 `countVisible`의 조건이 글자 하나까지 같습니다. `board`, `deletedAt is null`, `(hiddenAt is null or author.id = :viewerId)`입니다. 6.4, 6.7과 맞습니다.
> - **정렬**: `order by p.id desc`라서 페이지 경계에서 순서가 흔들리지 않습니다(6.4).
> - **큰 page 값**: offset을 `(long)(page - 1) * size`로 계산해 넘침이 없습니다. `offset >= totalCount`이면 글 쿼리를 보내지 않습니다. 그 밖의 경우 offset은 실제 글 수보다 작아서 int 범위 안입니다. 그래서 `Integer.MAX_VALUE` 페이지를 요청해도 500이 아닙니다(6.4).
> - **입력 검증**: `page`는 `@Min(1)`, 기본값 1입니다. 정수가 아니거나 int 범위를 넘으면 타입 변환이 실패해 400입니다(5.2).
> - **트랜잭션**: 클래스에 `@Transactional(readOnly = true)`가 붙어 있고 쓰기가 없습니다. 잠금은 필요 없습니다.
> - **N+1**: 쿼리는 사용자·개수·글·댓글 수 네 번입니다. 빈 페이지이면 댓글 수 쿼리를 보내지 않습니다(6.5).
> - **응답**: `PostListResponse.of`의 `totalPages`는 올림 계산이고, 글이 0개면 0입니다. 5.2와 맞습니다.
> - **남은 cursor 참조**: 프론트엔드 코드에는 `nextCursor`나 `cursor`를 쓰는 곳이 없습니다.
>
> ### 의심 (결함은 아님, 참고용)
> 1. **개수와 글 목록이 어긋날 수 있음**
>    - 위치: `backend/src/main/java/com/gutlog/domain/community/service/CommunityPostService.java:66~71`
>    - 내용: 개수(`countVisible`)와 글 목록(`findPage`)을 두 번에 나눠 읽습니다. 기본 격리 수준(READ COMMITTED, PostgreSQL 포함)에서는 그 사이에 커밋된 글 작성·삭제·숨김이 글 목록 쪽에만 보일 수 있습니다.
>    - 결과: 응답 안에서 `totalCount`와 `posts`가 한 글 정도 어긋납니다. 예를 들어 `totalPages: 2`인데 2페이지가 비어 있을 수 있습니다.
>    - 판단: 6.4는 페이지를 넘기는 사이에 생기는 어긋남을 받아들인다고 했습니다. 요청 하나 안의 어긋남도 같은 성격이라 결함으로 보지 않았습니다.
>    - 재현: 글 21개인 FREE 게시판에서 A가 `GET /api/community/posts?board=FREE&page=2&size=20`을 보내고, 개수 쿼리와 글 쿼리 사이에 B가 글 1개를 `DELETE /api/community/posts/{id}`로 지웁니다.
> 2. **서비스를 직접 부를 때 0으로 나누기**
>    - 위치: `backend/src/main/java/com/gutlog/domain/community/dto/response/PostListResponse.java:52~54`
>    - 내용: `size`가 0이면 0으로 나눠 예외가 납니다.
>    - 판단: 컨트롤러의 `@Min(1)`이 막으므로 HTTP 요청으로는 재현되지 않습니다. 서비스를 다른 곳에서 직접 부를 때만 해당합니다.
>
> ### 참고
> - `docs/community/features.json`에서 C05가 `passes: false`로 돌아가 있습니다. 테스트를 통과한 뒤 다시 true로 바꿔야 합니다.
> - `docs/community/progress.md`에는 커서 방식 기록(409~507행)만 있고, 이번 방식 변경을 적은 항목은 없습니다.
>
> 지시대로 테스트는 돌리지 않았습니다.

- 참고(Claude): 리뷰어가 적은 `PostListResponse.java:52~54`는 실제 파일(23줄)과 맞지 않는다. diff 출력의 줄 번호로 보인다.

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| 개수와 글 쿼리 사이에 커밋된 변경으로 한 응답 안에서 `totalCount`와 `posts`가 어긋날 수 있다 | 둘 다 (P1·리뷰어 의심 1) | 취향 | 6.4에서 받아들인 페이지 간 어긋남과 같은 성격이다. 읽기 전용 화면이고 다음 요청에서 맞춰진다. 한 스냅샷으로 맞추려면 격리 수준을 올려야 해서 득보다 비용이 크다 |
| P2: offset·count 성능 | 셀프 | 취향 | 페이지 번호 방식을 고른 결정의 대가다. 지금 규모에서는 문제없다 |
| P3: 페이지를 넘기는 사이의 중복·건너뜀 | 셀프 | 오탐 | 6.4에 받아들인다고 적은 결정이다 |
| P4: 두 JPQL에 같은 조건이 중복된다 | 셀프 | 취향 | 주석·6.4에 적었고 테스트가 어긋남을 잡는다 |
| P5: `int`와 `long` 필드가 섞여 있다 | 셀프 | 취향 | JSON에서는 차이가 없다 |
| P6: 아주 큰 page와 int 초과 page | 셀프 | 오탐 | 맞는 동작을 확인한 것이다. 테스트가 있다 |
| P7: page 문구를 Claude가 정했다 | 셀프 | 취향 | 사용자에게 보여 줄 수 있는 한국어 문구다 |
| P8: features.json 수정과 `passes: false` | 셀프 | 오탐 | 개발자가 확인한 수정안 그대로다 |
| `size`가 0이면 0으로 나눈다 | 리뷰어 (의심 2) | 오탐 | `getPosts`는 컨트롤러에서만 부르고, 컨트롤러가 `@Min(1)`로 막는다 |
| `passes`와 progress.md 기록이 아직 없다 | 리뷰어 (참고) | 오탐 | 리뷰 뒤 완료 단계에서 넣는 순서다 |

**결정한 것**
- Q12 변경: 글 목록은 커서 방식 무한 스크롤에서 페이지 번호 방식으로 바꾼다 (2026-12-16 개발자 결정). 응답에 `totalCount`·`totalPages`를 넣고, `page`는 1부터, 마지막 페이지보다 큰 page는 200 빈 목록이다.
- features.json의 C05·C11 문구는 Claude가 제안하고 개발자가 확인한 뒤 Claude가 고쳤다 (2026-12-16).

**다음 할 일**
- 다음 세션은 C06(댓글·답글)을 진행한다. 요청 DTO는 `CommunityText.strip`을 쓰고, 수정·삭제는 잠금 전에 댓글을 읽지 않는다 (C04 S4). 댓글 목록은 한 번에 읽어 `parent_id`로 묶고 작성자를 fetch join한다 (6.6).
- C11 프론트는 `totalPages`로 페이지 번호 줄을 그린다. 보던 페이지가 글 삭제로 비면(`posts: []`이고 `page > totalPages`) 마지막 페이지로 옮긴다.
- C07·C08에서 잠금을 오래 잡는 경로가 생기면 잠금 대기 초과가 500이 되는지 다시 본다 (C04 S2).
- C08을 시작하기 전에 관리자 판단 기준(DB / 토큰)을 개발자와 정한다.

### 2026-12-16 · C06 댓글·답글 작성·목록·수정·삭제

**한 일**
- 계획을 보여주고 개발자 확인을 받았다.
- `CommunityCommentController`(`GET·POST /api/community/posts/{postId}/comments`, `PUT·DELETE /api/community/comments/{commentId}`), `CommunityCommentService`, `CommentCreateRequest`·`CommentUpdateRequest`(`CommunityText.strip` 뒤 `@NotBlank`·`@Size(max=1000)`), `CommentResponse`(`of`·`placeholder`)를 만들었다. `ErrorCode`에 CM003·CM004를 추가했다.
- `CommunityCommentRepository`에 `findAllForTree`(작성자 fetch join, id 오름차순, 조건 `deleted_at IS NULL OR parent IS NULL`), `findByIdForUpdate`(`PESSIMISTIC_WRITE`, 조건은 id만, fetch join 없음), `findRepliesForTree`(수정 응답의 답글, `deleted_at IS NULL`)를 추가했다.
- 목록·작성: 사용자 → 글(삭제 아님) → `canRead` → 남의 숨긴 글이면 404 CM002. 작성은 내 숨긴 글이면 400 CM005다. parentId는 없음·다른 글·지움·남의 숨김이면 404 CM003, 답글이면 400 CM004, 내 숨긴 댓글이면 400 CM005 순서로 판단한다.
- 수정·삭제: 사용자 → 댓글 행 잠금 → 지움·작성자 아님·글이 보이지 않음이면 404 CM003 → (수정만) 댓글이나 글이 숨겨졌으면 400 CM005. 잠그기 전에 댓글을 읽지 않는다 (C04 S4).
- 목록 조립은 보는 사람 기준이다. 보이는 답글이 있는 지운 댓글·남이 숨긴 댓글은 `content`·`author`가 null인 자리로 남기고, 없으면 뺀다.
- 테스트: `CommunityCommentControllerTest` 97개(답글 구조 4, parentId 404 8, 순서 3, 삭제와 자리 6, 숨긴 댓글 8, 숨긴·삭제한 글 13, 게시판 권한 25, 작성자 아님 4, 수정 3, 검증 12, 작성자 표시 2, 인증 1, 동시성 8)와 `CommunityCommentServiceQueryCountTest` 4개(최상위 댓글 1·5·30개와 댓글 없음 모두 쿼리 3번). 커뮤니티 테스트 334개 통과(PC가 잠자기에 들어가 54분 걸렸다).
- 동시성 테스트 확인: C04와 같이 다른 트랜잭션이 댓글 행을 잠그고 `hidden_at`·`deleted_at`을 채운 채 두고, H2 `information_schema.sessions.blocker_id`로 요청이 잠금을 기다리는 것을 확인한 뒤 커밋한다. `findByIdForUpdate`의 `@Lock`을 임시로 빼고 돌리면 동시성 테스트 8개 중 7개(숨김 중 수정, 삭제 중 수정, 숨김 중 삭제, 수정·삭제 경쟁 5회 중 4회)가 실패하는 것을 확인했고, 잠금을 되돌렸다.
- 작업 트리가 깨끗한 상태에서 시작해 `git add -A`로 스테이징했다 (C06 파일 9개).
- 분류 뒤 S9를 고쳤다. 완료 확인용 `./gradlew test`는 전체 1853개 통과(실패 0, 오류 0, 22분 37초).
- 완료 조건 10개(답글 여러 개·답글의 답글 400, parentId 404, 오래된 순, 자리와 자리 사라짐, 숨긴 댓글, 숨긴·삭제한 글에 댓글, 정보 게시판·읽을 수 없는 게시판, 작성자 아님 404, 동시성, `./gradlew test`)를 모두 확인해 C06을 `passes: true`로 바꿨다.

**셀프 리뷰**
- S1: 답글을 달 때 부모 댓글을 잠그지 않는다. 확인과 INSERT 사이에 부모가 지워지거나 숨겨지면 그 밑에 답글이 생긴다. 화면에는 4.2대로 자리와 답글로 보이지만, 그 틈에서는 "자리만 남은 댓글에는 답글을 달 수 없다(404)"가 지켜지지 않는다.
- S2: 댓글을 달 때 글을 잠그지 않는다(확인받은 판단 4). 그 사이 글이 숨겨지면 숨긴 글에 댓글이 생기고, 지워지면 아무도 못 보는 댓글이 된다.
- S3: `findAllForTree`는 답글이 없는 지운 최상위 댓글도 읽는다. 자리 판단에 필요해 6.7의 예외로 주석에 적었다. 내용은 메모리에만 있고 응답에 나가지 않는다.
- S4: 남의 글이 숨겨지면 그 글에 단 내 댓글을 지울 수도 없다(404, 확인받은 판단 1). 숨김이 풀릴 때까지 지울 방법이 없다.
- S5: 글이 보이지 않을 때 `GET·POST /posts/{id}/comments`는 CM002(게시글), `PUT·DELETE /comments/{id}`는 CM003(댓글)으로 문구가 다르다.
- S6: 자리 댓글에는 `createdAt`과 `hidden: true`(관리자 숨김)가 드러난다. 4.2의 "숨겨진 댓글입니다" 표시에 필요한 정보다.
- S7: `getVisiblePost`가 글 상세용 `findByIdAndDeletedAtIsNull`(작성자 `@EntityGraph`)을 다시 써서 필요 없는 users join이 들어간다. 쿼리 수는 그대로 3번이다.
- S8: 테스트 도우미(signup·login·동시성)를 세 번째로 복사했다. `cleanUp`의 `parent_id = null`은 이 클래스에만 있어, 다른 테스트가 답글을 만들면 그쪽 정리가 깨질 수 있다.
- S9: 테스트에 `org.hamcrest.Matchers.contains`를 전체 이름으로 적었다.
- S10: 동시성 테스트가 H2의 `information_schema.sessions.blocker_id`에 기댄다 (C04 S7과 같음).
- 확인한 것: 잠금 쿼리는 id 조건만 걸고 fetch join이 없다. 잠금을 빼면 동시성 테스트가 실패한다. 목록 쿼리는 댓글 수와 관계없이 3번이다. 권한은 `canRead`로만 판단한다.

**리뷰어**

> C06 댓글·답글 변경분(`git diff --cached`)을 리뷰했습니다. 확정 문제는 없습니다. 설계와 다르게 동작하는 곳이나 권한 검사가 빠진 곳을 찾지 못했습니다. 설계 판단이 필요한 의심 1건과 참고 사항 2건을 아래에 적었습니다.
>
> ## 확정 문제
> 없습니다.
>
> ## 설계와 대조해 확인한 것
> - **게시판 권한 (3.1, 6.3)**
>   - 목록·작성은 `getVisiblePost`가 `findByIdAndDeletedAtIsNull` 뒤에 `accessChecker.canRead`를 부릅니다.
>   - 수정·삭제는 `getOwnCommentForUpdate`가 댓글에서 글로 따라가 `canRead`를 확인합니다.
>   - 게시판이 요청에 드러나지 않는 6.3의 경로 세 가지(`GET /posts/{id}/comments`, `PUT·DELETE /comments/{id}`)가 모두 판단을 거칩니다. 판단은 `CommunityAccessChecker` 한 곳에서만 합니다. 역할·관리자 여부는 요청마다 `userRepository.findById`로 DB에서 읽습니다 (D2).
> - **작성자 본인 확인 (3.2)**
>   - 수정·삭제는 `isAuthor`가 아니면 404 CM003입니다. 관리자라고 예외를 두지 않습니다.
>   - 숨긴 남의 댓글은 `isShown`이 작성자에게만 참입니다. 관리자도 일반 API로는 숨긴 남의 댓글을 볼 수 없습니다 (4.1).
> - **거부 응답 (Q4, 4.1, 4.2, 5.3, D4, D8)**
>   - 404인 경우: 남의 숨긴 글, 삭제된 글, 읽을 수 없는 게시판(모두 CM002). 다른 글의 댓글, 자리만 남은 댓글, 지운 댓글을 `parentId`로 넣은 경우(모두 CM003).
>   - 400인 경우: 답글에 답글(CM004). 내 숨긴 글에 댓글, 내 숨긴 댓글에 답글, 숨긴 내 댓글 수정, 숨긴 내 글에 단 내 댓글 수정(모두 CM005).
>   - 숨긴 내 댓글은 지울 수 있습니다 (D8).
>   - 403은 쓰지 않습니다.
> - **ErrorCode (5.6)**: CM003(404)과 CM004(400)의 이름·상태·코드·문구가 표와 같습니다.
> - **동시성 (6.1, C04 S4)**
>   - 수정·삭제는 `findByIdForUpdate`(PESSIMISTIC_WRITE, id 조건만)로 잠근 뒤 숨김·삭제를 판단합니다. 잠그기 전에 같은 댓글을 읽는 코드가 없어서 S4(먼저 읽은 예전 값으로 판단하는 문제)가 생기지 않습니다. fetch join이 없어 users 행도 잠기지 않습니다.
>   - 글 행은 잠그지 않지만, 글에 쓰는 것이 없어 숨김·삭제를 덮어쓸 수 없습니다.
>   - 잠그는 행은 댓글 한 줄뿐이라 교착 상태가 생길 순서 문제가 없습니다.
>   - 작성 경로는 잠그지 않습니다. 확인과 INSERT 사이에 글·부모가 숨겨지거나 지워져도, 최종 상태는 "먼저 달고 나중에 숨김·삭제"와 같습니다. 4.2의 자리 규칙으로 처리되므로 문제로 보지 않습니다.
> - **트랜잭션**: 클래스는 `readOnly`이고, 쓰는 메서드 세 개에는 `@Transactional`이 붙어 있습니다.
> - **N+1 (6.6)과 소프트 삭제 (6.7)**
>   - `findAllForTree` 한 번에 작성자를 fetch join합니다. 부모 id는 프록시 `getId()`로 읽어 추가 쿼리가 없습니다. 목록 쿼리는 사용자·글·댓글 세 번입니다.
>   - 지운 답글은 쿼리에서 빠집니다. 지운 최상위 댓글은 자리 계산 때문에 함께 읽습니다.
>   - 새 리포지토리 메서드에 모두 삭제 조건이나 서비스의 삭제 확인이 있습니다.
> - **자리 표시 (4.2)**: `content`·`author`는 null, `mine`·`edited`는 false입니다. "보이는 답글"을 보는 사람 기준으로 계산하고, 답글이 없으면 자리도 빠집니다.
> - **입력 검증 (D3)**: compact 생성자에서 `CommunityText.strip`이 먼저 실행되고 그다음 `@NotBlank`·`@Size(max=1000)`가 검사합니다. 글 DTO와 같은 방식입니다.
>
> ## 의심 (설계 판단 필요)
> 1. **남의 글이 숨겨지면 그 글에 단 내 댓글을 지울 수 없습니다.**
>    - 위치: `backend/src/main/java/com/gutlog/domain/community/service/CommunityCommentService.java`의 `getOwnCommentForUpdate` 안 `|| !isVisible(comment.getPost(), user)`
>    - 4.1은 "글이 404이면 댓글 **목록·작성·신고**도 404"라고만 적었고 삭제는 말하지 않습니다. D8은 숨겨진 대상에 대해 작성자가 삭제할 수 있다고 하지만, 이 경우 숨겨진 대상은 내 댓글이 아니라 남의 글입니다.
>    - 지금 동작: 글이 숨겨져 있는 동안 내 댓글을 지울 방법이 없습니다. 테스트 `ownCommentOnOthersHiddenPost`가 이 동작을 그대로 고정합니다.
>    - 6.3("권한은 글을 찾은 뒤 그 글의 게시판으로")과 4.1의 취지로는 맞는 동작으로 보입니다. 다만 설계 문서에 명시된 결정이 아니므로 개발자 확인을 권합니다.
>    - 재현: B가 A의 글에 댓글 → 글을 숨김 처리(DB) → B가 `DELETE /api/community/comments/{B의 댓글 id}` → 404 CM003
>
> ## 참고 (문제 아님)
> - 같은 숨김 상황에서 글 쪽 경로는 CM002, 댓글 수정·삭제는 CM003으로 문구가 다릅니다. 둘 다 404라 Q4에 어긋나지 않습니다.
> - 수정 응답의 `replies`는 `findRepliesForTree`로 따로 읽습니다. 답글 수와 관계없이 쿼리 한 번이라 N+1은 아닙니다.
>
> ## 관련 파일
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityCommentService.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\repository\CommunityCommentRepository.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\response\CommentResponse.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\request\CommentCreateRequest.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\request\CommentUpdateRequest.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\controller\CommunityCommentController.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\global\exception\ErrorCode.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\docs\community\design.md

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| S1: 답글을 달 때 부모를 잠그지 않아, 그 틈에 지워지거나 숨겨진 부모 밑에 답글이 생길 수 있다 | 둘 다 (S1·리뷰어 동시성 확인) | 취향 | 최종 상태가 "먼저 달고 나중에 지움·숨김"과 같고 4.2의 자리 규칙으로 보인다. 부모를 잠그면 같은 댓글에 답글이 몰릴 때 차례로 기다리게 된다 |
| S2: 댓글을 달 때 글을 잠그지 않는다 | 둘 다 (S2·리뷰어 동시성 확인) | 취향 | 계획에서 확인받은 판단 4다. INSERT만 하므로 글의 숨김·삭제를 덮어쓰지 않는다 |
| S3: 답글 없는 지운 최상위 댓글도 읽는다 | 셀프 | 오탐 | 자리 판단에 필요해서 일부러 읽고, 주석에 적었다. 응답에는 나가지 않는다 |
| 남의 글이 숨겨지면 그 글에 단 내 댓글을 지울 수 없다 | 둘 다 (S4·리뷰어 의심 1) | 취향 | 계획에서 확인받은 판단 1이다. 6.3·4.1대로 글이 보이지 않으면 그 글의 댓글은 모든 동작이 404다. 테스트 `ownCommentOnOthersHiddenPost`가 이 동작을 고정한다 |
| 글이 보이지 않을 때 경로마다 CM002·CM003으로 문구가 다르다 | 둘 다 (S5·리뷰어 참고 1) | 취향 | 둘 다 404라 Q4에 맞다. 요청한 대상(글 경로는 글, 댓글 경로는 댓글)에 맞춘 문구다 |
| S6: 자리 댓글에 `createdAt`·`hidden: true`가 드러난다 | 셀프 | 오탐 | 4.2의 "숨겨진 댓글입니다"·"삭제된 댓글입니다" 표시와 순서에 필요하다. 누가 썼는지는 드러나지 않는다 |
| S7: 쓰지 않는 작성자 join | 셀프 | 취향 | 쿼리 수는 같고 한 줄 join이다. 메서드를 하나 더 만드는 것보다 단순함을 택했다 |
| S8: 테스트 도우미 복사, 이 클래스에만 있는 `parent_id = null` 정리 | 셀프 | 취향 | C05 S7과 같다. C09 통합 테스트 때 공통으로 뽑을지 본다 |
| S9: `org.hamcrest.Matchers.contains` 전체 이름 | 셀프 | 취향 | 간단해서 import로 고쳤다 |
| S10: 동시성 테스트가 H2 전용이다 | 셀프 | 취향 | C04 S7과 같다. 테스트 DB를 PostgreSQL로 바꿀 때 고친다 |
| 수정 응답의 `replies`를 따로 읽는다 | 리뷰어 (참고 2) | 오탐 | 리뷰어도 문제 아님으로 적었다. 답글 수와 관계없이 한 번이다 |

**결정한 것**
- 숨긴 내 글에 단 내 댓글은 수정 400, 삭제는 허용한다. 글이 숨겨지면 다른 사람이 그 글에 단 댓글은 수정·삭제 모두 404다 (2026-12-16 개발자 확인, 계획의 판단 1).
- 최상위 댓글 수정 응답의 `replies`는 목록과 같은 규칙으로 지금 보이는 답글을 채운다. 작성 응답의 `replies`는 항상 `[]`다 (2026-12-16 개발자 확인, 판단 2).
- 자리를 남길지 정하는 "보이는 답글"은 보는 사람 기준이다. 지운 댓글 밑에 내 숨긴 답글만 있으면 나에게만 자리와 답글이 보인다 (2026-12-16 개발자 확인, 판단 3).
- 댓글 작성은 글 행을 잠그지 않는다 (2026-12-16 개발자 확인, 판단 4).
- 완료 조건의 "숨긴 글·삭제한 글 (작성자 400, 다른 사람 404)"에서 400은 숨긴 글에만 해당한다. 삭제한 글은 4.1대로 작성자에게도 404다 (계획에 적어 확인받음).

**다음 할 일**
- 다음 세션은 C07(신고와 자동 숨김)을 진행한다. 신고 저장 전에 대상 행(글·댓글)을 `PESSIMISTIC_WRITE`로 잠근다 (6.1). 댓글 신고는 댓글 → 글 → 게시판 순서로 따라가며, 글이 숨겨지거나 지워진 댓글은 볼 수 없는 것으로 본다 (6.3). 이번에 만든 "보이는 댓글" 판단(`isShown`·`isVisible`)과 같은 규칙을 쓴다.
- C07·C08에서 잠금을 오래 잡는 경로가 생기면 잠금 대기 초과가 500이 되는지 다시 본다 (C04 S2).
- C08을 시작하기 전에 관리자 판단 기준(DB / 토큰)을 개발자와 정한다.
- C13 프론트: 자리 댓글은 `deleted`면 "삭제된 댓글입니다", `hidden`이면 "숨겨진 댓글입니다"를 보여 주고 답글 버튼을 숨긴다. 댓글 작성자가 다른 사람의 숨긴 글을 볼 수 없으므로 그 댓글도 지울 수 없다는 점을 감안한다.

### 2026-12-16 · C07 신고 접수와 자동 숨김

**한 일**
- 계획을 보여주고 개발자 확인을 받았다. 시작할 때 작업 트리에 개발자가 다른 세션에서 진행 중인 보호자 패키지 이동이 있어, 개발자 지시대로 C07 파일만 골라 스테이징했다 (패키지 이동은 그 세션이 `9775888`로 커밋).
- `CommunityReportController`(`POST /api/community/reports`, `data: null`), `CommunityReportService`, `ReportCreateRequest`를 만들었다. `ReportCreateRequest`는 `@NotNull` 세 개와 `detail`의 `@Size(max=200)`를 건다. compact 생성자에서 OTHER면 `CommunityText.strip`, 아니면 `null`로 바꾼다. `ErrorCode`에 CM006·CM007·CM008을 추가했다.
- `CommunityReportRepository`에 `existsByReporterIdAndTargetTypeAndTargetId`(상태와 관계없이), `countByTargetTypeAndTargetIdAndStatus`를 추가했다.
- 판단 순서: OTHER인데 detail이 비면 400 CM008 → 대상 행을 `findByIdForUpdate`로 잠근 뒤 볼 수 없으면 404(글 CM002, 댓글 CM003) → 내 글·댓글이면 400 CM007 → 이미 신고했으면 409 CM006 → 저장하고 PENDING 수가 3 이상이면 대상의 `hide`.
- 댓글 신고는 댓글 행만 잠그고, 댓글 → 글 → 게시판 순으로 따라간다. 보이는 판단(`isShown`·`isVisible`)은 댓글 서비스와 같은 규칙을 신고 서비스에 복사했다.
- 테스트: `CommunityReportControllerTest` 104개.
  - 신고 접수 14, detail 17, 입력 검증 11, 중복 5, 자기 신고 3, 볼 수 없는 대상 25, 자동 숨김 9, 동시성 20
  - 동시성 20개의 구성
    - 대상 잠금을 둘이 함께 기다리는 경우 4개: 서로 다른 2명, 같은 사람 2번 × 글·댓글
    - 동시 출발 경쟁 15개: 서로 다른 2명 글·댓글 각 5회, 같은 사람 5회
    - 수정 중 3번째 신고 1개
- 동시성 테스트 확인: 다른 트랜잭션이 대상 행을 잠근 채, 요청 둘이 모두 잠금을 기다리는 것을 H2 `information_schema.sessions.blocker_id`로 확인한 뒤 커밋한다. 신고 서비스만 `findById`(잠금 없음)로 잠시 바꾸면 동시성 20개 중 14개가 실패하는 것을 확인했고(경쟁 10개, 잠금 대기 4개), 되돌렸다. 같은 사람 동시 신고 경쟁 5개는 잠금이 없어도 UNIQUE가 막아 통과한다 (6.2대로).
- 커뮤니티 테스트 438개 통과(9분 42초).
- 분류 뒤 리뷰어 의심 2에 따라 주석을 추가하고, S8의 필요 없는 UPDATE 한 줄을 지웠다. design.md 6.3에 숨긴 글 작성자 예외를 적었다.
- 완료 확인용 `./gradlew test`는 전체 1957개 통과(실패 0, 오류 0, 31분 22초).
- 완료 조건 6개(각 사유 신고·OTHER detail 400, 409·400·404, 3건 자동 숨김, 서로 다른 2명 동시 신고, 같은 사람 동시 두 번, `./gradlew test`)를 모두 확인해 C07을 `passes: true`로 바꿨다.

**셀프 리뷰**
- S1: 같은 대상에 신고가 몰리면 행 잠금을 차례로 기다리고, 잠금 대기 시간을 넘기면 500이다 (C04 S2와 같음). 신고 트랜잭션은 짧다.
- S2: 댓글 신고는 댓글 행만 잠그고 글 행은 잠그지 않는다. 확인과 INSERT 사이에 글이 숨겨지거나 지워지면 보이지 않게 된 글의 댓글에 신고가 저장된다. 최종 상태는 "먼저 신고, 나중에 숨김"과 같다.
- S3: 자동 숨김은 신고를 PENDING으로 둔 채 숨긴다. 5.5의 restore는 ACCEPTED만 DISMISSED로 바꾸므로, 관리자가 자동 숨김 대상에 restore를 누르면 PENDING 3건이 남아 다음 신고 1건으로 바로 다시 숨겨진다. D10의 "되살리면 대기 신고가 0건"과 어긋난다. C07 코드가 아니라 C08 설계의 틈이다.
- S4: 중복 검사는 상태와 관계없이 본다. 기각 뒤 작성자가 글을 나쁘게 고쳐도 같은 사람은 다시 신고할 수 없다. UNIQUE(Q17)와 같은 범위다.
- S5: `isShown`·`isVisible`을 댓글 서비스에서 복사했다(확인받음). 한쪽만 고치면 어긋날 수 있어 주석에 "같은 규칙"이라고 적었다.
- S6: 관리자도 신고할 수 있고 관리자의 신고도 3건에 든다. 설계에 언급이 없다.
- S7: detail 길이 문구("200자 이하로 입력해주세요.")와 CM008 문구("입력해 주세요.")의 띄어쓰기가 다르다. 기존 DTO 문구와 design 5.6 문구를 각각 따랐다.
- S8: 테스트 도우미를 네 번째로 복사했다. `Duplicate.afterHandled`에 필요 없는 `hidden_at = null` UPDATE가 남아 있다.
- S9: 동시성 테스트가 H2 `information_schema.sessions.blocker_id`에 기댄다 (C04 S7과 같음).
- 확인한 것: 잠금은 기존 `findByIdForUpdate`(id 조건만, fetch join 없음)를 쓰고, 빼면 동시성 테스트 14개가 실패한다. 판단 순서는 CM008 → 404 → CM007 → CM006이고, 숨긴 내 글·댓글은 400이다. 기타가 아닌 사유의 detail은 DTO에서 null이 된다.

**리뷰어**

> C07 신고 리뷰 결과 (범위: git diff --cached, 기준: docs/community/design.md)
>
> 확정된 결함은 없다. 아래 의심 1번은 개발자가 정해 줘야 한다.
>
> ## 결함 (확정)
> 없음.
>
> ## 점검 항목별 결과
>
> 1. **역할·게시판 권한**: 문제 없다 (3.1, 6.3).
>    - 글 신고와 댓글 신고 모두 `CommunityAccessChecker.canRead`로 판단한다 (`CommunityReportService.java:105`).
>    - 댓글은 댓글 → 글 → 게시판 순으로 따라간다 (`:73-76`). 글이 삭제됐으면 404다.
>    - 관리자는 DB의 `authority`로 판단한다 (D2).
>    - 일반 API에서는 관리자도 남의 숨긴 글을 볼 수 없고 404다 (4.1).
>
> 2. **작성자 본인 확인**: 문제 없다 (3.2).
>    - 자기 신고는 보이는지 확인한 뒤에 400 CM007로 막는다. 그래서 숨겨진 내 글·댓글은 404가 아니라 400이다. 설계와 맞다.
>
> 3. **거부 응답 규칙**: 문제 없다.
>    - 403을 쓰지 않는다.
>    - 볼 수 없는 대상은 404, 중복은 409 CM006, OTHER인데 detail이 비면 400 CM008이다.
>    - 판단 순서(detail 400 → 404 → 자기 신고 400 → 중복 409)는 대상이 있는지 드러내지 않는다.
>    - 글이 404여서 댓글 신고가 막힐 때는 CM003 문구가 나간다. 상태 코드는 4.1과 같은 404라 문제 아니다.
>
> 4. **동시성**: 설계대로다 (6.1, 6.2, C04 S4).
>    - 대상 행을 `findByIdForUpdate`로 먼저 잠근 뒤, 같은 트랜잭션 안에서 중복 확인 → 저장 → PENDING 수 세기 → 숨김 순서로 한다.
>    - 잠그기 전에 대상 엔티티를 읽지 않는다. 그래서 잠근 뒤에 예전 값으로 판단하는 문제(C04 S4)가 없다.
>    - 숨김은 잠근 행에만 쓴다. 댓글 신고에서 글 행은 읽기만 하고 고치지 않으므로, Hibernate가 모든 컬럼을 UPDATE해서 숨김·삭제를 덮어쓰는 일이 없다.
>    - 잠그는 행이 하나뿐이라 잠금 순서가 엇갈려 생기는 교착은 없다.
>    - 중복 신고가 경쟁해서 지나가더라도 UNIQUE 제약과 `GlobalExceptionHandler`가 409를 돌려준다.
>
> 5. **트랜잭션**: 문제 없다.
>    - 클래스는 `readOnly = true`이고, `report()`만 쓰기 트랜잭션으로 덮어쓴다.
>    - id 생성이 IDENTITY라 `save` 때 INSERT가 바로 나간다. 그래서 이어지는 count가 방금 저장한 신고를 포함해 센다.
>
> 6. **DTO**: 문제 없다 (D11, 5.4).
>    - detail은 사유가 OTHER일 때만 compact constructor에서 앞뒤 공백을 지우고, 아니면 null로 바꾼다.
>    - `@Size(max=200)`는 공백을 지운 값에 걸린다.
>    - 공백만 보내면 빈 문자열이 되어 CM008이다.
>
> ## 의심 (개발자 확인 필요)
>
> 1. **숨긴 내 글에 남이 단 댓글을 글 작성자가 신고할 수 있다**
>    - 위치: `CommunityReportService.java:74-76`. 테스트 `CommunityReportControllerTest.java:175-183`이 이 동작을 고정한다.
>    - 내용: `isVisible`은 글 작성자에게 숨긴 글을 보이는 것으로 친다. 그래서 숨긴 글의 작성자는 그 글에 달린 남의 댓글을 신고할 수 있다 (200).
>    - 설계와 다른 점:
>      - 6.3에는 "글이 숨겨지거나 삭제된 댓글도 볼 수 없는 것으로 본다"고 작성자 예외 없이 적혀 있다. progress.md 713행도 같다.
>      - D8은 숨겨진 대상에 작성자가 할 수 있는 일을 "보기와 삭제만"으로 정했다. 숨긴 글에는 댓글 쓰기도 400으로 막는다 (4.2).
>      - 반면 progress.md 713행에는 "`isShown`·`isVisible`과 같은 규칙을 쓴다"는 말도 있다. 그대로 따르면 지금 코드가 맞다. 문서 안에서 두 지시가 서로 어긋난다.
>    - 정해야 할 것: 200으로 둘지, 404나 400 CM005로 바꿀지.
>    - 재현: patient1의 글을 숨긴 상태(hidden_at 채움)에서 patient2가 그 글에 단 댓글 id로, patient1 토큰으로 `POST /api/community/reports {"targetType":"COMMENT","targetId":<댓글id>,"reason":"SPAM"}` → 지금은 200. 6.3을 글자 그대로 읽으면 404여야 한다.
>
> 2. **자동 숨김이 READ COMMITTED 격리 수준에 기대고 있다** (PostgreSQL 전환 때 주의)
>    - 위치: `CommunityReportService.java:94`
>    - 내용: 잠금을 얻은 뒤의 count가 먼저 커밋된 다른 사람의 신고를 볼 수 있는 것은, 문장마다 새 스냅샷을 잡는 READ COMMITTED이기 때문이다.
>    - 격리 수준을 REPEATABLE READ 이상으로 올리면 이렇게 된다. 2번째 신고는 대상 행을 고치지 않으므로, 3번째 신고는 잠금을 얻은 뒤에도 트랜잭션을 시작할 때(getUser 시점)의 스냅샷으로 센다. 그러면 2건만 보여 숨기지 않는다. 6.1의 경쟁이 다시 생긴다.
>    - H2와 PostgreSQL의 기본값은 READ COMMITTED라 지금은 문제가 없다.
>    - 재현(격리 수준을 바꿨을 때만): 신고 1건이 있는 글에 서로 다른 두 사람이 동시에 `POST /api/community/reports {"targetType":"POST","targetId":<글id>,"reason":"SPAM"}` → 숨겨지지 않는다.
>
> 3. **잠금 대기 시간을 넘기면 500이 된다** (C04 S2에서 이어진 확인 항목)
>    - 위치: `CommunityReportService.java:61`, `:73`
>    - 내용: 신고는 잠근 채로 쿼리 3번(exists, insert, count)을 한다. 그래도 짧아서 지금 당장 문제는 아니다.
>    - 같은 대상에 신고가 몰리면 잠금 대기를 넘긴 요청이 일반 `Exception` 처리로 500이 된다. progress.md의 "C07·C08에서 다시 본다"는 항목을 이번에 닫을지 정해야 한다.
>    - 재현: 대상 행을 다른 트랜잭션이 H2 잠금 제한 시간보다 오래 잡고 있는 동안 `POST /api/community/reports ...` → 500.
>
> ## 관련 파일
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityReportService.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\dto\request\ReportCreateRequest.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\repository\CommunityReportRepository.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\controller\CommunityReportController.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\global\exception\ErrorCode.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\controller\CommunityReportControllerTest.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\docs\community\design.md (3.1, 3.2, 4.1, 4.2, 5.4, 6.1~6.3, D8, D10, D11)
> - c:\Users\myhome\Desktop\gutlog\gutlog\docs\community\progress.md (713행)

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| 잠금 대기 시간을 넘기면 500 | 둘 다 (S1·리뷰어 의심 3) | 취향 | 개발자 결정: 받아들이고 닫는다. 신고는 쿼리 3~4번이라 지금 규모에서 넘기기 어렵다. C04 S2부터 이어진 항목도 함께 닫는다 |
| S2: 댓글 신고 때 글 행을 잠그지 않는다 | 셀프 | 취향 | 글에 쓰지 않아 숨김·삭제를 덮어쓰지 않는다. 최종 상태가 "먼저 신고, 나중에 숨김"과 같다. C06 판단 4와 같은 이유다 |
| S3: restore가 PENDING을 남겨 바로 다시 숨겨질 수 있다 | 셀프 | 진짜 문제 (C08 설계) | C07 코드는 D10대로다. 개발자 결정으로 C08 계획 때 restore의 범위를 정한다 |
| S4: 기각 뒤에도 같은 사람은 다시 신고할 수 없다 | 셀프 | 오탐 | Q17·UNIQUE 제약과 같은 범위로 설계된 동작이다 |
| S5: 보이는 판단 복사 | 셀프 | 취향 | 계획에서 확인받았다. 주석에 같은 규칙임을 적었다 |
| S6: 관리자의 신고도 3건에 든다 | 셀프 | 취향 | 관리자도 일반 API에서는 한 명의 사용자다. 관리자는 C08 hide로 바로 숨길 수 있다 |
| S7: 문구의 띄어쓰기 차이 | 셀프 | 취향 | 기존 DTO 문구와 design 5.6 문구를 각각 그대로 따랐다 |
| S8: 테스트 도우미 복사, 필요 없는 UPDATE 한 줄 | 셀프 | 취향 | UPDATE 한 줄은 지웠다. 도우미 공통화는 C09 때 본다 (C06 S8과 같음) |
| S9: 동시성 테스트가 H2 전용 | 셀프 | 취향 | C04 S7과 같다. 테스트 DB를 PostgreSQL로 바꿀 때 고친다 |
| 숨긴 내 글에 남이 단 댓글을 글 작성자가 신고할 수 있다 | 리뷰어 (의심 1) | 취향 | 개발자 결정: 200으로 둔다. 작성자에게는 글과 댓글이 보인다(C06). design.md 6.3에 예외를 적었다 |
| 자동 숨김이 READ COMMITTED에 기댄다 | 리뷰어 (의심 2) | 진짜 문제 (잠재) | 지금은 문제없다. 개발자 결정으로 count 위에 격리 수준 전제를 주석으로 적었다 |

**결정한 것**
- 사유가 OTHER가 아니면 detail은 길이와 관계없이 무시하고 접수한다. DTO에서 null로 바꾼다 (2026-12-16 개발자 확인).
- 보이는 판단(`isShown`·`isVisible`)은 신고 서비스에 복사하고 C04·C06 코드는 건드리지 않는다 (2026-12-16 개발자 확인).
- 숨긴 글의 작성자는 그 글에 다른 사람이 단 댓글을 신고할 수 있다(200). design.md 6.3에 적었다 (2026-12-16 개발자 결정).
- 잠금 대기 초과로 500이 되는 것은 받아들이고 닫는다. C04 S2부터 미뤄 온 확인 항목도 여기서 닫는다 (2026-12-16 개발자 결정).
- 자동 숨김의 READ COMMITTED 전제는 서비스 주석으로 남긴다 (2026-12-16 개발자 결정).

**다음 할 일**
- 다음 세션은 C08(관리자 신고 목록과 처리)을 진행한다. 관리자 처리도 대상 행을 `findByIdForUpdate`로 잠근다 (6.1).
- C08 계획 때 정할 것:
  - 관리자 판단 기준(DB / 토큰)
  - S3: 자동 숨김된 대상(신고가 PENDING)에 restore를 누르면 PENDING이 남는다. restore가 PENDING도 DISMISSED로 바꿀지, PENDING이 있으면 restore를 막고 dismiss를 쓰게 할지 정한다.
- C14 프론트: 신고 응답은 `data: null`이다. 3건째로 숨겨져도 신고한 사람에게 따로 알려 주지 않는다. 다시 불러오면 404이므로 목록으로 돌아간다.

### 2026-12-17 · C08 관리자 신고 목록과 처리

**한 일**
- 계획을 보여주고 개발자 확인을 받았다. 설계에 없던 네 가지를 물어 정했다 (아래 "결정한 것").
- `AdminCommunityReportController`(`GET /api/admin/community/reports?status=PENDING|HIDDEN`, `PATCH .../{targetType}/{targetId}/hide|dismiss|restore`, 처리 응답 `data: null`)와 `AdminCommunityReportService`, `AdminReportTargetResponse`, `AdminReportView`를 만들었다. `ErrorCode`에 CM009 `REPORT_TARGET_NOT_FOUND`(404), CM010 `COMMUNITY_ADMIN_REQUIRED`(403)를 추가했다.
- 글·댓글 엔티티가 `ReportTarget`(isHidden·hide·unhide)을 구현하게 해서 처리 코드가 대상 종류와 관계없이 숨기고 풀게 했다. 메서드는 원래 있던 것이다.
- 리포지토리: 신고 `findAllByTargetTypeAndTargetIdAndStatusIn`, `countOpenByTargetAndReason`(대상·사유별 GROUP BY), `findOpenOtherDetails`. 글 `findAllWithAuthorByIdIn`, 댓글 `findAllWithAuthorAndPostByIdIn`.
- 처리 순서: DB 관리자 확인(403) → 대상 행 `findByIdForUpdate`(없으면 404) → hide·dismiss는 PENDING이 없으면 404, restore는 숨겨지지 않았으면 404 → 상태 변경. 404 판단은 모두 바꾸기 전에 한다.
- 목록: 기각되지 않은 신고를 대상·사유별로 한 번에 세고, 기타 상세·글·댓글을 한 번씩 읽어 대상별로 묶는다. PENDING은 `pendingCount > 0`, HIDDEN은 `hidden`인 줄만 남긴다. 마지막 신고 시각 내림차순(같으면 신고 id 내림차순).
- design.md 3.2, 5.5, 5.6에 이번 결정을 적었다.
- 테스트: `AdminCommunityReportControllerTest` 98개, `AdminCommunityReportServiceQueryCountTest` 5개.
  - 관리자만 23 (일반 사용자 403 12, 토큰 없음 401 4, DB에서 관리자가 아니게 된 토큰 403 4, 역할과 무관 3)
  - 처리 대기 목록 17, 숨김 목록 4, hide 7, dismiss 5, restore 4, 처리 뒤 다시 숨김 5, 404·400 19, 동시성 14
  - 동시성 14개의 구성: 3번째 신고와 dismiss가 잠금을 함께 기다림 2(글·댓글), 동시 출발 5회 / 3번째 신고와 hide가 잠금을 함께 기다림 2, 동시 출발 5회
  - 쿼리 수: 대상 수(글·댓글 각 1·5·20)와 관계없이 5번, 신고된 댓글이 없으면 4번, 신고가 없으면 2번
- 동시성 테스트 확인: 처리 서비스만 `findById`(잠금 없음)로 잠시 바꾸면 동시성 14개 중 13개가 실패하는 것을 확인했고 되돌렸다.
- 커뮤니티 테스트 541개 통과(8분 49초).
- 분류에서 코드를 고칠 진짜 문제는 없었다. design.md 5.5에 관리자 자기 글 처리와 목록 크기에 대한 결정을 적었다.
- 완료 확인용 `./gradlew test`는 전체 2060개 통과(실패 0, 오류 0, 31분 22초).
- 완료 조건 7개(일반 사용자 403, PENDING 묶음·건수와 HIDDEN 목록, hide·dismiss·restore 상태와 처리자·시각, 처리 뒤 새 3건으로 다시 숨김, 404, 신고와 dismiss 동시성, `./gradlew test`)를 모두 확인해 C08을 `passes: true`로 바꿨다.

**셀프 리뷰**
- S1: 숨김 확정한 대상의 ACCEPTED 신고는 기각되지 않은 채 남는다. 그래서 목록 집계가 지금까지 숨김 확정된 모든 대상의 신고를 매번 세고, 글·댓글 IN 목록도 함께 커진다. 페이지도 없다.
- S2: 목록 필터를 메모리에서 한다. PENDING 목록도 숨김 확정만 된 대상(대기 0건)까지 읽은 뒤 버린다. S1과 같은 뿌리다.
- S3: 관리자가 자기 글·댓글에 쌓인 신고를 직접 dismiss·restore해 되살릴 수 있다. 설계에 언급이 없다.
- S4: 자동 숨김된 대상에는 restore와 dismiss의 결과가 같다 (이번 결정으로 restore도 PENDING을 DISMISSED로 바꾼다). 전제 조건만 다르다. C15 화면에서 버튼 구분을 정해야 한다.
- S5: HIDDEN 목록도 5.5대로 마지막 신고 시각 순이다. 숨긴 시각 순이 아니다.
- S6: 403이 두 모양이다. 토큰이 USER면 Security의 본문 없는 403, 토큰은 ADMIN인데 DB가 USER면 본문 있는 403(CM010). 상태 코드는 같다.
- S7: 대상 행이 없는 신고는 목록에서 조용히 빠진다. API로는 생길 수 없고 테스트도 없다.
- S8: 글·댓글 엔티티에 `implements ReportTarget`을 붙였다. 동작은 바뀌지 않는다.
- S9: 테스트 도우미를 다섯 번째로 복사했다. 동시성 테스트가 H2 `blocker_id`에 기댄다 (C07 S8·S9와 같음).
- 확인한 것: 처리 세 개 모두 잠그기 전에 대상을 읽지 않는다. 잠금을 빼면 동시성 테스트 13개가 실패한다. 404 판단은 바꾸기 전에 한다. 목록 쿼리는 대상 수와 관계없이 5번이다. restore는 이전 처리자를 덮어쓰고 예전에 DISMISSED된 신고는 건드리지 않는다.

**리뷰어**

> C08 관리자 신고 관리 리뷰 결과입니다 (범위: git diff --cached).
>
> 설계 문서 3.1, 3.2, 5.5, 6.1, D10과 어긋나는 확정 버그는 찾지 못했습니다. 의심 항목과 문서·운영 쪽 문제는 아래에 적었습니다.
>
> ## 확인한 것 (문제 없음)
>
> **권한**
> - 토큰 검사: SecurityConfig의 `/api/admin/**` `hasRole("ADMIN")`이 먼저 거릅니다. JwtFilter는 `ROLE_` + authority로 권한을 만듭니다.
> - DB 검사: 서비스의 `getAdmin`이 `users.authority`를 다시 봅니다. 토큰은 ADMIN이지만 DB에서 관리자가 아니면 `COMMUNITY_ADMIN_REQUIRED`(403)를 냅니다. 3.2의 2026-12-17 결정과 같습니다.
> - 목록·hide·dismiss·restore 모두 `getAdmin`을 가장 먼저 부릅니다.
>
> **잠금**
> - hide, dismiss, restore 모두 `findByIdForUpdate`로 대상 행을 잠근 뒤에 숨김 상태와 신고를 읽고 씁니다.
> - 신고 접수(`CommunityReportService`)도 같은 행을 먼저 잠그므로 처리와 자동 숨김이 차례로 실행됩니다 (6.1). 두 쪽 모두 대상 행을 먼저 잠그므로 교착도 없습니다.
> - 대상은 잠근 뒤에만 읽습니다. 그래서 Hibernate의 전체 컬럼 UPDATE가 작성자의 삭제(`deleted_at`)를 덮어쓰는 문제(6.1 둘째 문단)가 없습니다.
>
> **트랜잭션**
> - 클래스는 `readOnly=true`이고, 처리 메서드 3개는 `@Transactional`로 덮어씁니다.
>
> **처리 동작**
> - hide: PENDING만 ACCEPTED로 바꾸고, 이미 숨겨진 대상은 처음 숨긴 시각을 그대로 둡니다.
> - dismiss: PENDING만 DISMISSED로 바꿉니다.
> - restore: PENDING과 ACCEPTED를 모두 DISMISSED로 바꿉니다 (D10, 5.5 표).
> - 404 조건(대기 신고가 없는 hide·dismiss, 숨겨지지 않은 대상의 restore)과 `handled_by`·`handled_at` 기록도 5.5와 같습니다.
> - 작성자가 지운 대상도 처리할 수 있습니다.
>
> **목록 응답**
> - `reasonCounts`는 사유 5개를 0건까지 채웁니다.
> - `otherDetails`는 오래된 순이고 신고자는 담지 않습니다.
> - 댓글의 `postId`·`board`는 댓글이 달린 글의 값입니다.
> - 숨김·삭제된 대상의 내용도 보입니다.
> - 작성자 표시에 사용자 id나 `ibdType`이 들어가지 않습니다 (4.3).
>
> **잘못된 요청**
> - `status` 누락, 잘못된 `status`, 잘못된 `targetType`은 `MissingServletRequestParameterException` 또는 `MethodArgumentTypeMismatchException`이 되어 400입니다.
>
> ## 의심 (확실하지 않거나 설계에 정해지지 않은 것)
>
> 1. **AdminCommunityReportService.java:61-86 (getTargets): 목록 한 줄의 값이 서로 다른 시점에서 올 수 있음**
>    - 무엇이 문제인지: 신고 집계, 기타 상세, 글, 댓글을 잠금 없이 쿼리 4번으로 따로 읽습니다. READ COMMITTED에서는 그 사이에 다른 관리자의 처리가 커밋될 수 있습니다. 그러면 `pendingCount`는 처리 전 값이고 `hidden`은 처리 후 값인 줄이 나옵니다.
>    - 결과: PENDING 목록에서 방금 기각된 대상이 `pendingCount: 3, hidden: false`로 보이고, 그 대상을 누르면 404 `REPORT_TARGET_NOT_FOUND`가 옵니다.
>    - 관련 절: 5.5에 이 경우에 대한 규칙이 없습니다. 영향은 작습니다.
>    - 재현: 관리자 A의 `GET /api/admin/community/reports?status=PENDING`이 집계 쿼리와 글 쿼리 사이에 있을 때, 관리자 B가 `PATCH /api/admin/community/reports/POST/{id}/dismiss`를 커밋합니다.
>
> 2. **AdminCommunityReportService.java:63, 73-74, 82-85: PENDING 목록도 숨겨진 대상을 모두 읽음**
>    - 무엇이 문제인지: 집계 쿼리는 `status in (PENDING, ACCEPTED)`로 전체 테이블을 대상·사유별로 묶습니다. 숨김 확정된 대상의 ACCEPTED 신고는 restore 전까지 계속 쌓입니다. 그런데 view 필터는 글·댓글 엔티티를 다 읽은 뒤에야 걸립니다.
>    - 결과: PENDING 목록을 볼 때도 지금까지 숨김 확정된 모든 대상의 신고를 세고 그 글·댓글 행을 읽습니다. 시간이 지날수록 커집니다.
>    - 관련 절: 5.5는 "페이지는 나누지 않는다"고만 하므로 설계 위반은 아닙니다. 쿼리 조건을 view별로 나누면 줄일 수 있습니다.
>    - 재현: 숨김 확정된 대상이 많은 상태에서 `GET /api/admin/community/reports?status=PENDING`을 부르고 쿼리 로그를 봅니다.
>
> 3. **잠금 대기 시간 초과가 500이 됨 (progress.md C04 S2, 아직 열려 있음)**
>    - 무엇이 문제인지: 이번에 같은 대상 행을 잠그는 경로가 3개 늘었습니다. 잠금 대기가 시간을 넘으면 예외가 `GlobalExceptionHandler`의 일반 `Exception` 처리로 가서 500이 됩니다. 루트 CLAUDE.md는 "동시 요청 충돌"을 409로 정해 두었습니다.
>    - 관련 절: progress.md는 "C07·C08에서 다시 본다"고 적었는데, 이번 변경에서 정리되지 않았습니다.
>    - 재현: 한 트랜잭션이 `POST /api/community/reports`로 대상 행을 잠그고 있는 동안 `PATCH /api/admin/community/reports/POST/{id}/hide`를 동시에 보내 잠금 대기를 넘깁니다.
>
> 4. **관리자가 자기 글·댓글의 신고를 처리할 수 있음 (설계에 정해지지 않음)**
>    - 무엇이 문제인지: 3.2는 일반 신고에서만 작성자 본인을 막습니다. 관리자 처리에서는 작성자 확인이 없습니다. 그래서 관리자가 자기 글에 쌓인 신고를 dismiss해 숨김을 풀 수 있습니다.
>    - 관련 절: 설계에 정해 두지 않은 부분이라 개발자에게 확인이 필요합니다.
>    - 재현: 관리자 X가 쓴 글이 3건 신고로 자동 숨겨진 뒤, X가 `PATCH /api/admin/community/reports/POST/{X의 글 id}/dismiss`를 보내면 200이 오고 숨김이 풀립니다.
>
> 5. **AdminCommunityReportService.java:204 근처 (getAdmin): 토큰의 사용자가 DB에 없으면 403이 아니라 404**
>    - 무엇이 문제인지: 이 경우 404 `USER_NOT_FOUND`(U001)가 나갑니다. 관리자 API 거부 응답이 403과 404 두 가지가 됩니다.
>    - 관련 절: 3.2와 5.5에 이 경우가 없습니다. 기존 서비스들과 같은 패턴이라 의도한 것일 수 있습니다.
>
> ## 문서·절차
>
> 6. **docs/community/design.md의 "2026-12-17 개발자 결정" 기록이 progress.md에 없음**
>    - 해당 결정: 3.2의 DB 재확인, 5.5의 restore가 PENDING까지 기각, 5.5의 목록에서 기각 신고 제외와 `otherDetails` 추가.
>    - progress.md에는 "C08을 시작하기 전에 관리자 판단 기준(DB / 토큰)을 개발자와 정한다"가 아직 열린 항목으로 남아 있습니다 (522, 604, 715줄 등). S3(restore가 PENDING을 남기는 틈, 741줄)에도 결론이 없습니다.
>    - 실제로 개발자가 결정했는지 저는 확인할 수 없습니다. progress.md에 결정과 날짜를 남기고 열린 항목을 닫아야 합니다.
>
> 7. **docs/STATUS.md와 docs/community/progress.md가 스테이징되지 않음**
>    - 루트 CLAUDE.md는 "기능을 끝내면 docs/STATUS.md를 갱신한다"고 정합니다. 커밋 전에 두 파일의 갱신이 필요합니다.
>
> ## 관련 파일
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\AdminCommunityReportService.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\controller\AdminCommunityReportController.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\repository\CommunityReportRepository.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityReportService.java (잠금 순서 비교용)
> - c:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\global\config\SecurityConfig.java
> - c:\Users\myhome\Desktop\gutlog\gutlog\docs\community\design.md
> - c:\Users\myhome\Desktop\gutlog\gutlog\docs\community\progress.md

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| 목록이 숨김 확정된 대상까지 매번 읽고 메모리에서 거른다, 페이지 없음 | 둘 다 (S1·S2·리뷰어 의심 2) | 취향 | 개발자 결정: 지금은 둔다. 쿼리는 대상 수와 관계없이 5번이다. design.md 5.5에 쌓이면 view별 쿼리 분리·페이지를 검토한다고 적었다 |
| 관리자가 자기 글·댓글의 신고를 처리할 수 있다 | 둘 다 (S3·리뷰어 의심 4) | 취향 | 개발자 결정: 그대로 둔다. 처리자가 기록된다. design.md 5.5에 적었다 |
| 잠금 대기 초과로 500 | 리뷰어 (의심 3) | 오탐 | C07에서 받아들이고 닫았다 (2026-12-16 개발자 결정). 리뷰어는 C04 때의 열린 항목을 봤다 |
| 목록 한 줄의 값이 서로 다른 시점에서 올 수 있다 | 리뷰어 (의심 1) | 취향 | 관리자 화면의 잠깐의 어긋남이다. 처리는 잠근 뒤에 다시 판단하므로 상태는 깨지지 않는다. 404가 오면 화면이 목록을 다시 읽는다 (C15) |
| 사용자 행이 없으면 403이 아니라 404 | 리뷰어 (의심 5) | 취향 | 기존 서비스 전체의 `USER_NOT_FOUND` 패턴과 같다 |
| design.md의 결정이 progress.md에 없다 | 리뷰어 (문서 6) | 진짜 문제 (문서) | 이 세션에서 개발자가 답한 결정이다. 아래 "결정한 것"에 적고 C07에서 넘어온 열린 항목(관리자 판단 기준, S3)을 닫았다 |
| STATUS.md·progress.md가 스테이징되지 않았다 | 리뷰어 (문서 7) | progress.md는 진짜 문제, STATUS.md는 오탐 | progress.md는 이 기록과 함께 커밋한다. STATUS.md는 커뮤니티 기능 전체가 끝나는 C16의 완료 조건이다 (보호자도 G25에서 갱신) |
| S4: 자동 숨김된 대상에는 restore와 dismiss의 결과가 같다 | 셀프 | 취향 | 개발자 결정(restore가 PENDING도 기각)의 결과다. C15에서 버튼을 나눌 때 본다 |
| S5: HIDDEN 목록도 마지막 신고 시각 순 | 셀프 | 취향 | design.md 5.5에 적힌 순서 그대로다 |
| S6: 403이 두 모양 | 셀프 | 오탐 | 루트 CLAUDE.md의 "403은 본문 없이 올 수 있다. 상태 코드로 판단"과 맞다 |
| S7: 대상 행이 없는 신고는 목록에서 빠진다 | 셀프 | 취향 | API로는 생길 수 없는 데이터다 |
| S8: 엔티티에 `implements ReportTarget` | 셀프 | 취향 | 원래 있던 메서드에 인터페이스만 붙였다. 동작은 같다 |
| S9: 테스트 도우미 복사, H2 전용 동시성 테스트 | 셀프 | 취향 | C07 S8·S9와 같다. 도우미 공통화는 C09, H2 의존은 테스트 DB를 PostgreSQL로 바꿀 때 본다 |

**결정한 것**
- 관리자 신고 API의 관리자 판단: Security가 토큰으로 거른 뒤 서비스가 DB의 `users.authority`로 다시 확인한다. 토큰은 ADMIN인데 DB에서 관리자가 아니면 403 CM010 `COMMUNITY_ADMIN_REQUIRED` (2026-12-17 개발자 결정). C07 "다음 할 일"의 관리자 판단 기준 항목을 닫는다.
- C07 S3: restore는 ACCEPTED와 PENDING을 모두 DISMISSED로 바꾼다. D10의 "되살리면 대기 신고 0건"을 지킨다 (2026-12-17 개발자 결정).
- 목록의 `reasonCounts`·`lastReportedAt`은 기각되지 않은 신고(PENDING·ACCEPTED)로 센다. `pendingCount`는 PENDING만 센다 (2026-12-17 개발자 결정).
- 목록에 `otherDetails`(기타 사유 상세, 오래된 순, 신고자 없음)를 넣는다 (2026-12-17 개발자 결정).
- 관리자는 자기 글·댓글의 신고도 처리할 수 있다 (2026-12-17 개발자 결정).
- 목록의 view별 쿼리 분리와 페이지는 지금 하지 않는다 (2026-12-17 개발자 결정).

**다음 할 일**
- 다음 세션은 C09(커뮤니티 API 전체 권한 통합 테스트)를 진행한다. 테스트 도우미 공통화(C06 S8, C07 S8, C08 S9)를 함께 본다.
- C15 프론트: 처리 응답은 `data: null`이라 처리 뒤 목록을 다시 읽는다. 처리 중 404(`처리할 신고를 찾을 수 없습니다.`)가 오면 다른 관리자가 먼저 처리한 것이므로 안내 후 목록을 다시 읽는다. 자동 숨김된 대상에는 기각과 되살리기의 결과가 같으니 버튼 구분을 정한다. 403은 본문이 없을 수 있다.

### 2026-12-18 · C09 커뮤니티 API 전체 권한 통합 테스트

**한 일**
- 계획을 보여주고 개발자 확인을 받았다. 세 가지를 물어 정했다 (아래 "결정한 것").
- `src/main`은 바꾸지 않았다. 테스트 `CommunityPermissionMatrixTest`(663개)와 공통 도우미 `community/support/CommunityTestApi`를 만들었다.
- 기대값은 design.md 3.1 표와 4장 표를 테스트 안에 텍스트 표로 그대로 옮겨 적었다. `CommunityAccessChecker`로 기대값을 계산하지 않는다.
- 계정: 환자, 보호자(환자와 미연결, Q6), 기타, 관리자(역할 OTHER), 관리자 글쓴이, 관리자 신고자. 클래스에서 한 번만 만들고, 글·댓글·신고와 바뀐 역할·권한은 테스트마다 되돌린다.
- 거부(404)는 없는 id로 보낸 같은 요청과 상태·본문까지 같은지, 커뮤니티 테이블 3개가 그대로인지 확인한다. 400·403도 테이블이 그대로인지 확인한다.
- 구성
  - 게시판 5 × 사용자 4 × 동작 21 = 420: 게시판 목록, 글 목록, 상세, 댓글 목록, 남의 글에 댓글·답글, 글·댓글 신고, 글쓰기, 남의 글·댓글 수정·삭제, 내 글·댓글 수정·삭제(읽을 수 없게 된 게시판은 잠시 관리자로 바꿔 쓴 뒤 되돌려 만든다), 관리자 목록·숨김 확정·기각·되살리기
  - 토큰은 USER인데 DB에서 ADMIN이 된 사람의 관리자 API 4 (리뷰어 지적 2로 추가)
  - 상태 × 보는 사람 211: 글(4.1) 63, 최상위 댓글 54, 보이는 답글이 달린 최상위 댓글 18, 답글 45, 숨김·삭제된 글의 남의 댓글(6.3) 30, 자리만 남은 댓글이 답글이 사라지면 사라짐 1. 상태 = 보통·숨김·삭제, 보는 사람 = 작성자(환자)·다른 사람(보호자)·관리자
  - 환자 게시판의 id를 다른 경로에 넣기 28: 보호자·기타 × 14개 경로 (상세, 댓글 목록, 댓글·답글 작성, 자유게시판 글에 환자 게시판 댓글을 부모로 답글, 글 수정·삭제, 남의 댓글·내 댓글 수정·삭제, 글·남의 댓글·내 댓글 신고)
- 테스트가 틀린 구현을 잡는지 `src/main`을 잠시 바꿔 확인하고 되돌렸다.
  - 기타 역할에게 환자 게시판 읽기를 열면 실패한다
  - 답글 부모가 같은 글인지 보는 필터를 빼면 2개 실패
  - 댓글 신고에서 글의 게시판·숨김 확인을 빼면 10개 실패
  - Security의 `/api/admin/**` `hasRole("ADMIN")`을 `authenticated()`로 바꾸면 4개 실패
- design.md 3.2에 2026-12-18 결정(내 글·댓글 수정·삭제는 지금 읽을 수 있는 게시판이면 된다)을 적었다.
- 커뮤니티 테스트 1200개 통과(6분 21초). C09 클래스만은 약 16초.
- 리뷰 반영(분류의 진짜 문제 2개) 뒤 C09 클래스 663개 통과. 완료 확인용 `./gradlew test --rerun`은 전체 2723개 통과(실패 0, 오류 0, 21분 2초).
- 완료 조건 4개(게시판 5 × 사용자 4 × 동작, 보통·숨김·삭제 × 작성자·다른 사람·관리자, 환자 게시판 id를 다른 경로에 넣기, `./gradlew test --rerun`)를 모두 확인해 C09를 `passes: true`로 바꿨다.
- 스테이징은 C09 파일만 이름으로 했다. 작업 중에 다른 작업의 프론트 변경(`App.tsx`, `BottomTabBar.tsx`, `GuardianConnectPage.tsx`, `api/community.ts`, `features/community/`)이 작업 트리에 생겨 `git add -A`를 쓰지 않았다.
- 작업 트리에 있던 개발자의 `AdminCommunityReportService` 설명 주석은 개발자 요청으로 따로 커밋했다 (`9da4feb`).

**셀프 리뷰**
- S1: 게시판 매트릭스의 남의 글·댓글은 모두 관리자 글쓴이가 쓴다. 작성자가 관리자인지에 따라 결과가 달라지는 버그는 이 묶음에서 잡히지 않는다. 일반 사용자가 쓴 글은 상태 표와 환자 게시판 묶음에서만 다룬다.
- S2: 관리자 API는 게시판별로 글 대상만 본다. 댓글 대상 × 게시판은 없다.
- S3: 상태 표는 자유게시판과 보는 사람(보호자) 하나뿐이다. 상태와 게시판 권한을 조합하지 않았다.
- S4: 404를 없는 id와 비교하는 것이 몇몇 경우에는 같은 경로의 실패라 증명하는 것이 적다 (예: 숨긴 글의 남의 댓글에 댓글 작성자가 답글 — 글에서 먼저 막힌다).
- S5: 표시 이름의 문자열 인자에 JUnit이 따옴표를 붙인다 (`"PATIENT" 게시판 · OTHER`).
- S6: `@BeforeAll`의 `deleteOwnUsers()`가 커뮤니티 테이블 전체를 지운다. 주석("이 클래스의 계정만")보다 넓다. 테스트 DB는 메모리 H2다.
- S7: 계정을 클래스에서 한 번만 만들어, 테스트 독립성은 `@AfterEach`의 되돌리기에 기댄다. 토큰은 1시간 유효이고 클래스는 16초다.
- S8: 기존 5개 클래스의 복사된 도우미는 그대로이고 `CommunityTestApi`는 C09만 쓴다.
- S9: 게시판 목록 검사가 (게시판, 사용자) 20번 돌지만 결과는 사용자 4명분이다.
- S10: 3.1 표의 "읽기" 한 줄로 댓글·답글·신고·내 글 수정·삭제의 기대값을 만든다. 근거는 3.1(읽기·댓글), Q15, 5.4, 3.2(2026-12-18 결정)다.
- 확인한 것: 기대값은 표를 그대로 옮겼고 운영 코드를 부르지 않는다. 일부러 틀린 구현 네 가지를 모두 잡았다. 거부 시 테이블 전체가 그대로다.

**리뷰어**

> ## 결론
> `git diff --cached`에서 권한, 작성자 본인 확인, 거부 응답, 동시성, 트랜잭션 쪽으로 깨지는 문제는 찾지 못했습니다. 이번 diff에는 `src/main` 변경이 없고, 테스트 2개 파일과 design.md 3.2 한 줄만 바뀌었습니다. 테스트는 돌리지 않았고, 코드를 읽고 판단했습니다.
>
> ## 바뀐 설계(3.2, 2026-12-18)와 기존 코드 대조: 일치
> - 글 수정·삭제: `C:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityPostService.java:117-126`의 `getOwnPostForUpdate`는 `canWrite`가 아니라 `canRead`만 봅니다. 관리자에서 내려간 사람도 정보 게시판의 자기 글을 고치고 지울 수 있고, 역할이 바뀌어 읽을 수 없게 된 게시판의 자기 글은 404(CM002)입니다. 설계와 같습니다.
> - 댓글 수정·삭제: `C:\Users\myhome\Desktop\gutlog\gutlog\backend\src\main\java\com\gutlog\domain\community\service\CommunityCommentService.java:130-140`의 `getOwnCommentForUpdate`가 `isVisible`(canRead + 남의 숨긴 글 제외)로 판단합니다. 설계와 같습니다.
> - 잠금 순서: 두 경로 모두 `findByIdForUpdate`(PESSIMISTIC_WRITE, id 조건만)로 먼저 잠근 뒤 숨김·삭제 여부를 판단합니다. 6.1과 맞습니다.
>
> ## 테스트 기대값과 설계 대조: 일치
> `C:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\CommunityPermissionMatrixTest.java`를 대조했습니다.
> - TABLE_3_1: 3.1 표와 칸 단위로 같습니다.
> - TABLE_POST, TABLE_COMMENT, TABLE_COMMENT_WITH_REPLY, TABLE_REPLY, TABLE_COMMENT_OF_POST: 4.1, 4.2, D6, D8, 6.3(2026-12-16 결정)과 서비스 코드를 줄마다 맞춰 봤고, 어긋나는 칸은 없습니다.
> - 거부 응답: 없는 id로 보낸 요청과 본문 전체가 같은지, DB 스냅샷이 그대로인지 확인합니다. Q4(존재 여부 숨김)를 제대로 검증합니다. `ApiResponse`에 시각 필드가 없어서 본문 비교가 흔들리지도 않습니다.
> - 판단 순서: `REPORT_OWN_COMMENT`(읽을 수 없는 게시판의 자기 댓글 신고 → 400이 아니라 404)가 서비스의 판단 순서(볼 수 없음 404 → 본인 400)와 맞습니다.
>
> ## 고칠 것 (사소함)
> 1. `CommunityPermissionMatrixTest.java:348`
>    - 문제: 주석이 "내 글·댓글 수정·삭제: 지금 읽을 수 있는 게시판이면 된다 (D2)"라고 근거를 D2로 적었습니다. 이 규칙의 근거는 design.md 3.2(2026-12-18 개발자 결정)입니다. D2는 "DB로 판단한다"는 내용이라 근거가 다릅니다.
>    - 재현: 해당 없음(주석).
>
> ## 빠진 검증 (보완 권장)
> 2. 토큰은 USER인데 DB가 ADMIN인 사용자의 관리자 API 호출이 이 파일에도, 다른 테스트에도 없습니다.
>    - 근거: design.md 3.2 "관리자 신고 처리"는 토큰으로 Security가 거른다고 정합니다. 이 테스트의 `asAdmin`(1035-1042줄)이 바로 이 상태를 만들지만 관리자 API는 부르지 않습니다. 반대쪽(토큰 ADMIN, DB USER → CM010)은 `AdminCommunityReportControllerTest.java:140`에 있습니다.
>    - 재현: `update users set authority='ADMIN' where username='c09patient'` 뒤에 `GET /api/admin/community/reports?status=PENDING` (Authorization: 환자의 기존 USER 토큰) → 403이 와야 합니다.
> 3. 숨긴 내 글에 단 내 댓글(수정 400, 삭제 200)은 TABLE_COMMENT_OF_POST에 없습니다. 이 표는 보호자의 댓글만 봅니다. 다만 `CommunityCommentControllerTest.java:645`가 이미 다루므로 매트릭스에 넣을지는 선택입니다.
>
> ## 의심
> 4. design.md 125줄은 "2026-12-18 개발자 결정"이라고 적었는데, `C:\Users\myhome\Desktop\gutlog\gutlog\docs\community\progress.md`에는 12-18 세션 기록이나 이 결정의 근거가 없습니다(grep 결과 C09 세션도 없음). 개발자가 실제로 정한 것인지 확인하고, progress.md에 기록을 남겨야 합니다(backend/CLAUDE.md: 정해지지 않은 판단은 개발자에게 묻는다).
> 5. `C:\Users\myhome\Desktop\gutlog\gutlog\backend\src\test\java\com\gutlog\domain\community\support\CommunityTestApi.java:192-198`의 `deleteCommunityRows`는 이 클래스의 행만이 아니라 커뮤니티 테이블 3개 전체를 지웁니다. 지금은 병렬 실행 설정이 없어 클래스가 차례로 돌기 때문에 문제가 되지 않습니다. 나중에 JUnit 병렬 실행을 켜면 다른 커뮤니티 테스트의 데이터를 지워 서로 영향을 주게 됩니다.
>
> ## 동시성·트랜잭션
> 이번 diff에 운영 코드 변경이 없어 새 위험은 없습니다. 매트릭스 테스트는 MockMvc 단일 스레드라 동시성을 검증하지 않습니다. 동시성은 기존 C07·C08 테스트가 맡습니다.

**분류**
| 지적 | 찾은 쪽 | 분류 | 이유·조치 |
|---|---|---|---|
| 주석의 근거가 D2로 적혀 있다 (3.2 결정이 맞다) | 리뷰어 (1) | 진짜 문제 (주석) | "(3.2, 2026-12-18 결정. 역할·권한은 요청마다 DB로 본다, D2)"로 고쳤다 |
| 토큰 USER·DB ADMIN의 관리자 API 호출 테스트가 없다 | 리뷰어 (2) | 진짜 문제 (빠진 검증) | 3.2에 정해진 규칙인데 어디에도 테스트가 없었다. `promotedInDbOnly` 4개(목록·숨김 확정·기각·되살리기 → 403, DB 그대로)를 추가했다. 토큰 검사를 빼는 변형으로 4개 모두 실패하는 것을 확인했다 |
| 숨긴 내 글에 단 내 댓글이 매트릭스에 없다 | 리뷰어 (3) | 취향 | `CommunityCommentControllerTest`가 이미 다룬다 |
| design.md의 12-18 결정이 progress.md에 없다 | 리뷰어 (4) | 오탐 | 이 세션에서 개발자가 답한 결정이다. 리뷰 시점에 노트를 아직 쓰지 않았을 뿐이다. 아래 "결정한 것"에 적었다 |
| 커뮤니티 테이블 전체를 지운다 | 둘 다 (S6·리뷰어 5) | 취향 | 기존 5개 클래스도 `deleteAllInBatch`로 전부 지운다. 테스트 DB는 메모리 H2이고 병렬 실행 설정이 없다. 병렬 실행을 켤 때 함께 본다 |
| S1: 남의 글은 모두 관리자 글쓴이가 쓴다 | 셀프 | 취향 | 권한 판단은 읽는 사람과 게시판으로만 한다. 일반 사용자가 쓴 글은 상태 표·환자 게시판 묶음과 C04~C06 테스트가 다룬다 |
| S2: 관리자 API는 게시판별로 글 대상만 | 셀프 | 취향 | 관리자 처리는 게시판을 보지 않는다. 댓글 대상은 C08이 다룬다 |
| S3: 상태 표는 자유게시판·보호자 하나 | 셀프 | 취향 | 게시판 권한과 숨김·삭제는 서로 독립된 조건이고, 게시판 쪽은 1번 묶음이 따로 본다 |
| S4: 일부 404 비교는 증명하는 것이 적다 | 셀프 | 취향 | 틀린 검사는 아니다. 상태 코드와 DB 불변은 그대로 확인한다 |
| S5: 표시 이름의 따옴표 | 셀프 | 취향 | 보기에만 관련된 문제다 |
| S7: 계정을 클래스에서 한 번 만든다 | 셀프 | 취향 | 개발자 결정이다. 바뀌는 역할·권한은 `@AfterEach`에서 되돌린다 |
| S8: 기존 클래스의 도우미 복사가 남아 있다 | 셀프 | 취향 | 개발자 결정: C09 커밋 뒤 별도 refactor 커밋으로 옮긴다 |
| S9: 게시판 목록 검사의 중복 | 셀프 | 취향 | 비용이 작고, 표의 한 칸이 한 테스트로 읽혀 실패를 찾기 쉽다 |
| S10: "읽기" 한 줄로 여러 동작의 기대값을 만든다 | 셀프 | 오탐 | 근거(3.1, Q15, 5.4, 3.2)가 모두 설계에 있다 |

**결정한 것**
- C09 공통 도우미: test 쪽에 `CommunityTestApi`를 만들어 C09만 쓴다. 기존 5개 클래스는 C09 커밋 뒤 별도 refactor 커밋으로 옮긴다 (2026-12-18 개발자 결정).
- C09 테스트의 계정은 클래스에서 한 번만 만든다. 글·댓글·신고는 테스트마다 지우고, 바뀐 역할·권한은 `@AfterEach`에서 되돌린다 (2026-12-18 개발자 결정).
- 내 글·댓글 수정·삭제는 그 게시판을 지금 읽을 수 있으면 된다. 글쓰기 권한은 보지 않는다. 관리자에서 내려간 사람도 정보 게시판에 쓴 자기 글을 고치고 지울 수 있다. 역할이 바뀌어 읽을 수 없게 된 게시판의 자기 글·댓글은 404다. 지금 코드 그대로이고 design.md 3.2에 적었다 (2026-12-18 개발자 결정).

**다음 할 일**
- 기존 커뮤니티 테스트 5개 클래스(`CommunityPostControllerTest`, `CommunityPostListControllerTest`, `CommunityCommentControllerTest`, `CommunityReportControllerTest`, `AdminCommunityReportControllerTest`)의 도우미를 `CommunityTestApi`로 옮긴다 (refactor 커밋).
- 다음 항목은 C10(프론트: 커뮤니티 API 모듈·탭·게시판 선택)이다. 작업 트리에 이미 C10으로 보이는 프론트 변경이 있으니, 시작할 때 누가 작업 중인지 개발자에게 확인한다.

### 2026-12-18 · C10 프론트 커뮤니티 API 모듈·하단 탭·게시판 선택

**한 일**
- 개발자 요청으로 C09보다 먼저 C10을 진행했다.
- `frontend/src/api/community.ts`: 게시판·글·댓글·신고(`communityApi`)와 관리자 신고(`adminCommunityApi`) API, 타입(`BoardType`, `ReportTargetType`, `ReportReason`, `AdminReportView`, `Board`, `CommunityAuthor`, `PostSummary`, `PostList`, `PostDetail`, `CommunityComment`, 요청 타입, `AdminReportTarget`). 서버를 켜고 `/v3/api-docs`의 커뮤니티 경로·쿼리 파라미터·응답 필드와 하나씩 맞춰 봤다.
- 하단 탭을 5개(홈 / 기록 / 통계 / 커뮤니티 / 마이페이지)로 늘렸다. 커뮤니티 아이콘은 `forum`.
- `App.tsx`: `/community`, `/community/:board`를 `RequireGuardianLink` 밖의 `TabLayout`에 두었다 (design.md 6.8, Q6). 홈·기록 등은 그대로 가드 안이다.
- 초대 코드 입력 화면에는 하단 탭이 없어서, 미연결 보호자가 들어갈 길로 맨 아래 "커뮤니티 둘러보기" 링크를 로그아웃 위에 두었다.
- 게시판 선택 화면(`CommunityBoardsPage`): 게시판 목록 API가 준 게시판만 서버 순서대로 MenuRow로 그린다. 화면에서 역할로 다시 거르지 않는다. `canWrite: false`면 오른쪽에 "읽기만". 불러오는 중 SkeletonCards, 실패 ErrorRow(다시 시도).
- 게시판을 누르면 가는 `/community/:board`(`CommunityBoardPage`)는 C11 범위라 PageHeader와 "글 목록은 준비 중이에요" 자리만 두었다. 주소의 게시판 값이 enum이 아니면 `/community`로 보낸다.
- `docs/design/README.md`에 하단 탭 5열, 게시판 아이콘, 초대 코드 화면의 링크, 커뮤니티 화면 규칙을 적었다.
- `npm run lint`(경고 0), `npm run build` 통과.
- 브라우저 확인 (백엔드 bootRun + vite, 400×860 창, 새로 가입한 계정 c10pat 환자·c10gua 보호자(미연결)·c10oth 기타, 비밀번호 test1234):
  - c10pat: 로그인 → 홈 하단 탭 "커뮤니티" → `/community`에 자유게시판 · 환자 게시판 · 정보 게시판(읽기만) · 질문 게시판. 보호자 게시판 없음. 환자 게시판을 누르면 `/community/PATIENT`(하단 탭 보임), 뒤로를 누르면 `/community`. `/community/NOPE`는 `/community`로.
  - c10pat 기존 화면: 홈·기록·통계·마이페이지 탭이 각 화면으로 가고 활성 탭이 맞다. 기록 탭에 식사·배변·복약·수면·체중 섹션, 홈 식사 칸 → `/record/meal` 상세, 마이페이지 → 보호자 연결(초대 코드 카드) 모두 그대로 동작.
  - c10gua(연결 없음): 로그인하면 `/guardian/connect`. "커뮤니티 둘러보기" → `/community`에 자유게시판 · 보호자 게시판 · 정보 게시판(읽기만) · 질문 게시판. 환자 게시판 없음. 여기서 홈·기록·통계·마이페이지 탭을 하나씩 누르면 모두 `/guardian/connect`로 간다. `/community`에서 새로고침 3번 모두 `/community`에 머문다. 보호자 게시판을 누르면 `/community/GUARDIAN`(하단 탭 보임).
  - c10oth: 커뮤니티 탭에 자유게시판 · 정보 게시판(읽기만) · 질문 게시판만.
  - 세 계정의 게시판 목록은 design.md 3.1 표의 읽기 열과 같다. API로도 같은 응답을 확인했다.
- 완료 조건 4개를 모두 확인해 C10을 `passes: true`로 바꿨다.

**셀프 리뷰**
- 해당 없음

**리뷰어**
- 해당 없음

**분류**
- 해당 없음

**결정한 것**
- 미연결 보호자가 커뮤니티로 가는 길은 초대 코드 입력 화면의 "커뮤니티 둘러보기" 링크로 한다. 코드 입력 화면에 하단 탭을 두지 않는 기존 디자인은 그대로 둔다. (Claude가 정함, 바꾸려면 알려 주세요)
- 게시판 아이콘: 자유 `chat`, 환자 `group`, 보호자 `supervisor_account`, 정보 `menu_book`, 질문 `help`. 탭은 `forum`.

**다음 할 일**
- C09(커뮤니티 API 전체 권한 통합 테스트)가 아직 `passes: false`다.
- C11: `CommunityBoardPage` 자리를 글 목록으로 바꾼다. 주소로 읽을 수 없는 게시판(예: 기타 계정의 `/community/PATIENT`)에 들어오면 지금은 제목만 보이고, C11에서 목록 API의 404를 받아 안내 후 `/community`로 보낸다.
- `frontend/CLAUDE.md`의 "화면 표시 이름" 표에 게시판·신고 사유 표시 이름을 넣을지 개발자에게 제안한다 (CLAUDE.md는 개발자가 고친다).

### 2026-12-18 · C11 프론트 게시판별 글 목록과 글 상세

**한 일**
- 글 목록 (`CommunityBoardPage`, `/community/:board?page=N`): 최신순 20개씩, "글 N개", 흰 카드 한 장 안의 글 줄, 아래 페이지 번호 줄. 글 줄은 제목(두 줄까지), 작성자 닉네임·역할 배지·시각·"수정됨", 오른쪽 댓글 수, 숨겨진 내 글은 "숨김" 칩.
  - 페이지는 주소의 `page`에 둔다. 상세에서 뒤로 오면 보던 페이지 그대로다. 페이지를 바꾸면 맨 위로 올린다.
  - 보던 페이지가 글 삭제로 비면(`page > totalPages`) 마지막 페이지로 옮긴다 (C05 다음 할 일).
  - 404(읽을 수 없는 게시판을 주소로 연 경우)는 "게시판을 찾을 수 없어요" 안내 → "게시판 목록으로" (C10 다음 할 일).
- 글 상세 (`CommunityPostPage`, `/community/posts/:postId`): 제목, 작성자 줄(닉네임·역할 배지·"12월 18일 (금) 13:05"·"수정됨"), 본문. 숨겨진 내 글이면 위에 "숨겨진 글이에요" 안내.
  - 404는 "글을 찾을 수 없어요 / 삭제되었거나 숨겨진 글이에요." 안내 → "글 목록으로". 목록에서 왔으면 history로 보던 페이지에, 주소로 바로 왔으면 마지막으로 받은 글의 게시판 목록(모르면 게시판 선택)으로 간다.
  - 보던 중 지워지거나 숨겨진 것은 앱으로 돌아올 때(`visibilitychange`) 다시 받아 알아챈다. 목록도 같다. 주기적으로 확인하지는 않는다 (6.9).
- 공통: `components/Pagination.tsx`(‹ 번호 최대 5개 ›, 지금 페이지 ink 면, 첫·마지막에서 ‹ › 비활성, 1페이지 이하면 숨김), `features/community/AuthorLine.tsx`(`RoleBadge`: 환자·보호자 gray-100, 관리자 sky-100 + `verified`, 기타 없음), `format.ts`(시각 표시, page 파싱), `useRefetchOnVisible.ts`. `NotFoundView`에 설명 문구(`description`)를 넣을 수 있게 했다(기본값은 기존 기록 문구).
- `docs/design/README.md`에 Pagination, RoleBadge, 글 목록·상세 규칙을 적었다.
- `npm run lint`(경고 0), `npm run build` 통과.
- 브라우저 확인 준비: 백엔드 bootRun + vite, 400×860 창. 시드 스크립트로 자유게시판에 c10pat·c10gua·c10oth가 번갈아 쓴 글 23개(id 1~23), 21번 글 수정, 23번 글에 댓글 2개·답글 1개, 3번 글(c10pat)을 c10gua·c10oth·c11adm이 신고해 자동 숨김. 관리자 확인용으로 c11adm(PATIENT)을 가입시키고, 서버를 잠시 끄고 H2 Shell로 이 계정만 `authority='ADMIN'`으로 바꾼 뒤 다시 켜서 자유게시판(33번)·정보 게시판(34번)에 글을 썼다. (`application.yaml`의 `h2.console`이 `jwt:` 아래에 들어가 있어 H2 콘솔은 켜져 있지 않다)
- 브라우저 확인:
  - c10pat: 커뮤니티 → 자유게시판. "글 24개", 1페이지 20개, 페이지 줄 "‹(비활성) 1(지금) 2 ›". 배지: c11adm 글은 "관리자"(역할은 PATIENT인데 관리자 배지), c10gua "보호자", c10pat "환자", c10oth 배지 없음. 21번 글 "· 수정됨", 23번 글 댓글 3. 2를 누르면 `?page=2`, 맨 위로 올라가고 4개(4·3·2·1번, 1페이지와 겹치거나 빠진 글 없음), "‹ 1 2(지금) ›(비활성)". 3번 글에 "숨김" 칩 → 누르면 "숨겨진 글이에요" 안내와 본문, 뒤로 → `/community/FREE?page=2`. 21번 글 상세에 "· 수정됨", 본문 "고친 본문".
  - c10gua: 자유게시판 "글 23개"(3번 숨긴 글 없음), 2페이지 3개 → ‹ 를 누르면 1페이지. 관리자 글 상세에 "관리자" 배지. `/community/posts/3`을 주소로 열면 "글을 찾을 수 없어요".
  - 보던 글 삭제: c10gua가 목록에서 5번 글(c10oth)을 연 상태에서 c10oth가 API로 삭제 → 화면은 그대로 → 다른 탭으로 갔다가(visibilityState hidden) 돌아오면 "글을 찾을 수 없어요 / 삭제되었거나 숨겨진 글이에요." → "글 목록으로" → `/community/FREE`, "글 22개", 5번 글 없음.
  - 보던 글 숨김: c10gua가 8번 글(c10oth)을 연 상태에서 c10pat·c11adm·c10gua가 API로 신고해 자동 숨김 → 다른 탭에 갔다가 돌아오면 같은 안내 → "글 목록으로" → "글 21개", 8번 글 없음.
  - 빈 페이지: c10gua가 2페이지(1번 글 하나)를 보는 중 1번 글을 API로 삭제 → 돌아오면 `/community/FREE`(1페이지), "글 20개", 20개, 페이지 줄 없음.
  - c10oth: `/community/PATIENT`를 주소로 열면 "게시판을 찾을 수 없어요 / 볼 수 없는 게시판이에요." → "게시판 목록으로" → `/community`. 질문 게시판은 "아직 글이 없어요".
- 완료 조건 4개(페이지 번호와 처음·끝의 이전·다음 비활성, 환자·보호자·관리자 배지와 기타 배지 없음, 보던 글 삭제·숨김 시 안내 후 목록, lint·build)를 모두 확인해 C11을 `passes: true`로 바꿨다.

**셀프 리뷰**
- 해당 없음

**리뷰어**
- 해당 없음

**분류**
- 해당 없음

**결정한 것**
- 관리자 배지는 sky-100 면 + sky-800 + `verified`, 환자·보호자 배지는 gray-100 면 + gray-700으로 한다. 보호자 작성 배지(sky-50 + `supervisor_account`)와 겹치지 않게 했다. (Claude가 정함)
- 보던 글의 삭제·숨김은 앱으로 돌아올 때 다시 받아 알아챈다. 주기적으로 확인하지 않는다(보호자 공개 범위 변경과 같은 방식). 안내는 기존 찾을 수 없음 화면(NotFoundView)을 쓰고, 버튼을 눌러 목록으로 돌아간다. (Claude가 정함)
- 글 상세에는 댓글 수를 두지 않았다. 상세 응답에 `commentCount`가 없고, 댓글 목록은 C13에서 상세 아래에 붙인다.

**다음 할 일**
- C12(글쓰기·수정·삭제): 목록 헤더에 글쓰기 버튼(`canWrite`일 때만). 상세의 내 글에 수정·삭제, 숨겨진 내 글은 삭제만. 수정·삭제가 404면 이 세션의 404 안내를 그대로 쓴다.
- 테스트 데이터: 개발 DB에 c10pat·c10gua·c10oth(USER), c11adm(ADMIN)과 자유게시판 글이 남아 있다. 비밀번호는 모두 test1234.

### 2026-12-18 · C12 프론트 글쓰기·수정·삭제

**한 일**
- 글쓰기·수정 화면 (`CommunityPostFormPage`, `/community/:board/new`, `/community/posts/:postId/edit`): 기록 입력 화면과 같은 틀(`RecordFormLayout`, 흰 전체 화면 + 하단 탭). 맨 위에 건강정보 공개 주의 안내(Q20, 동의 저장 없음) → 제목 → 내용 → 아래 고정 저장 버튼.
  - 길이는 서버처럼 앞뒤 공백을 지운 글자 수로 센다(제목 1~100, 내용 1~5000). 넘겨 써도 막지 않고 칸 아래 "제목은 100자 이하로 입력해 주세요 (n자 초과)", 버튼 "제목을 100자 이하로 줄여 주세요". 비었으면 버튼 "제목을 입력하세요"·"내용을 입력하세요", 수정에서 바뀐 게 없으면 "바꾼 내용이 없어요". 보내는 중에는 버튼·칸을 막는다.
  - 글쓰기: 들어올 때 게시판 목록 API로 `canWrite`를 확인한다. 없으면 "글을 쓸 수 없는 게시판이에요" 안내. 올리면 토스트 "글을 올렸어요"와 함께 새 글 상세로 바꾼다(상세에서 뒤로 = 목록).
  - 수정: 글을 받아 채운다. 남의 글·숨겨진 내 글이면 상세로 보낸다. 저장하면 "글을 고쳤어요" → 상세. 보내다 404면 "글을 찾을 수 없어요", 그 밖의 오류(숨겨짐 400 등)는 서버 문구를 버튼 위에 보인다.
- 글 목록: 헤더 오른쪽 "＋ 글쓰기"를 게시판 목록의 `canWrite`가 true일 때만 둔다.
- 글 상세: 내 글이면 헤더 오른쪽에 수정·삭제 아이콘 버튼. 숨겨진 내 글은 삭제만(안내 문구에도 "고칠 수는 없고 삭제만 할 수 있어요"). 삭제는 확인창 → "글을 삭제했어요" → 글 목록. 삭제가 404면 찾을 수 없음 화면, 다른 오류는 문구.
- `docs/design/README.md`에 글쓰기 버튼, 글쓰기·수정 화면, 상세의 수정·삭제 규칙을 적었다.
- `npm run lint`(경고 0), `npm run build` 통과. 빌드에서 묶음 크기가 500kB를 넘었다는 vite 경고가 처음 나왔다(오류 아님).
- 브라우저 확인 (백엔드 bootRun + vite, 400×860 창, C11의 테스트 계정·데이터):
  - c10pat: 자유게시판 헤더 "＋ 글쓰기" → `/community/FREE/new`. 헤더 "자유게시판 글쓰기", 맨 위에 "글은 자유게시판을 볼 수 있는 회원 모두에게 공개돼요. …" 안내, "100자 남음"·"5000자 남음", 버튼 "제목을 입력하세요"(비활성).
  - 길이 제한: 제목에 101자를 치면 "제목은 100자 이하로 입력해 주세요 (1자 초과)"와 버튼 "제목을 100자 이하로 줄여 주세요"(비활성). 본문 5001자는 "내용은 5000자 이하로 입력해 주세요 (1자 초과)"와 "내용을 5000자 이하로 줄여 주세요".
  - 고쳐서 "올리기" → `/community/posts/65` 상세, 헤더에 수정·삭제. 수정 → `/community/posts/65/edit`, 제목·본문이 채워지고 버튼 "바꾼 내용이 없어요"(비활성) → 본문을 고치면 "저장" → 상세에 "· 수정됨"과 고친 본문.
  - 삭제 → 확인창 "이 글을 삭제할까요? / 삭제한 글은 복구할 수 없어요. 글에 달린 댓글도 더 볼 수 없어요. / 취소 · 삭제" → 삭제 → `/community/FREE`, 목록에 없음, API로 조회하면 404.
  - c10pat 정보 게시판: 헤더에 글쓰기 없음. `/community/INFO/new`를 주소로 열면 "글을 쓸 수 없는 게시판이에요 / 이 게시판은 읽기만 할 수 있어요."
  - c10pat 숨겨진 내 글(3번): 헤더 버튼은 뒤로·"글 삭제"뿐(수정 없음), 안내 "… 고칠 수는 없고 삭제만 할 수 있어요." `/community/posts/3/edit`를 주소로 열면 `/community/posts/3`으로. 삭제 → 확인창 → `/community/FREE`, API 404.
  - c11adm: 게시판 5개 모두 보이고 정보 게시판에 "＋ 글쓰기"("정보 게시판에 글쓰기"). 화면에서 글을 올리면 상세에 "관리자" 배지 → 뒤로 → 정보 게시판 맨 위에 그 글. 글쓰기 화면의 닫기(X) → `/community/INFO`.
  - 자동화 메모: 확인창의 첫 삭제 클릭은 브라우저 도구의 창 크기 설정이 풀려 좌표가 어긋나 바탕을 눌렀다(확인창이 닫히고 삭제되지 않음). 창 크기를 다시 맞춘 뒤 같은 절차로 삭제했다. 앱 문제가 아니다.
- 완료 조건 5개(쓰기·수정됨·확인창 삭제, 정보 게시판 쓰기 버튼 일반 없음·관리자 있음, 주의 안내·길이 안내, 숨긴 내 글 삭제만, lint·build)를 모두 확인해 C12를 `passes: true`로 바꿨다.

**셀프 리뷰**
- 해당 없음

**리뷰어**
- 해당 없음

**분류**
- 해당 없음

**결정한 것**
- 건강정보 공개 주의 문구는 위 README에 적은 대로 Claude가 정했다. 법적 문구가 아니라 안내이며, 약관 작업 때 바꿀 수 있다.
- 길이 제한은 입력을 자르지 않고(긴 글을 붙여넣어도 잃지 않게) 넘친 만큼 안내한다.
- 수정·삭제 버튼은 상세 헤더에 둔다. 수정 화면에는 삭제를 두지 않는다.

**다음 할 일**
- C13(댓글·답글): 상세의 글 카드 아래에 댓글 목록과 입력. 글이 숨겨진 상태면(작성자) 댓글을 달 수 없다(400).
- 묶음 크기 경고: 화면별 지연 로딩(`React.lazy`)을 검토할지 개발자에게 묻는다.

### 2026-12-18 · C13 프론트 댓글·답글 작성·수정·삭제

**한 일**
- 댓글 영역 (`CommentSection`, 글 상세의 글 카드 아래): "댓글 N", 최상위 댓글과 각 댓글 아래 들여 쓴 답글(둘 다 오래된 순, 서버 순서 그대로), 맨 아래 새 댓글 입력칸.
  - "답글" 버튼은 최상위 댓글에만 있다. 숨겨진 내 글이거나 숨겨진 내 댓글이면 없다(D8 400). 내 댓글에 "수정"(숨겨진 것 제외)·"삭제".
  - 자리만 남은 댓글(`content`·`author`가 null)은 `deleted`면 "삭제된 댓글입니다", 아니면 "숨겨진 댓글입니다"만 보이고 버튼이 없다 (C06 다음 할 일).
  - 숨겨진 내 댓글은 "숨김" 칩 + "나에게만 보여요", 버튼은 삭제만.
  - 입력칸(새 댓글·답글·수정 공용): 1~1000자를 앞뒤 공백을 지운 뒤 센다. 넘겨 써도 자르지 않고 안내, 버튼 비활성. 수정은 바뀐 게 없으면 저장 비활성. 보내는 중에는 막는다. 실패 문구는 입력칸 아래.
  - 쓰거나 고치거나 지우면 목록을 다시 받는다. 자리 남김·사라짐은 서버가 응답을 만들 때 계산하므로 화면에서 따로 계산하지 않는다. 앱으로 돌아올 때도 다시 받는다.
  - 댓글 동작이 404면 목록과 글을 다시 받는다(글이 지워졌거나 숨겨졌으면 글 상세가 찾을 수 없음 화면으로 바뀐다).
  - "댓글 N"은 글 목록의 `commentCount`와 같은 기준(자리 댓글·숨겨진 댓글 제외)으로 센다 (C05 다음 할 일).
  - 숨겨진 내 글이면 입력칸 대신 "숨겨진 글에는 댓글을 달 수 없어요."
- `docs/design/README.md`에 댓글 규칙을 적었다.
- `npm run lint`(경고 0), `npm run build` 통과.
- 브라우저 확인 (백엔드 bootRun + vite, 400×860 창, c10oth가 API로 쓴 97번 글 "C13 댓글 테스트 글"):
  - c10pat: 자유게시판 목록에서 이 글의 댓글 수 0 → 글을 열면 "댓글 0 / 아직 댓글이 없어요" → 댓글 "환자가 단 첫 댓글" 등록 → "댓글 1", 입력칸이 비워짐, 그 댓글에 답글·수정·삭제.
  - 답글 여러 개: "답글"을 눌러 열린 칸(포커스가 감)에 "첫 번째 답글" 등록, 다시 "답글"로 "두 번째 답글" 등록 → 한 댓글 아래 답글 2개, "댓글 3". 답글들의 버튼은 수정·삭제뿐("답글" 없음).
  - 댓글 수: 뒤로 가서 목록을 보면 이 글의 댓글 수 3.
  - 답글 수정 → "· 수정됨".
  - 답글이 달린 첫 댓글 삭제 → 확인창 "이 댓글을 삭제할까요?" → 삭제 → 그 자리에 "삭제된 댓글입니다"(버튼 없음), 아래 답글 2개는 그대로, "댓글 2".
  - 답글 2개를 하나씩 삭제 → 1개 남았을 때는 자리 그대로, 둘 다 지우자 자리도 사라지고 "댓글 0 / 아직 댓글이 없어요". 목록으로 가면 댓글 수 0.
  - 숨긴 댓글: API로 c10gua 댓글에 c10oth 답글을 달고 c10pat·c10oth·c11adm이 신고해 자동 숨김. c10pat에게는 "숨겨진 댓글입니다"와 그 아래 c10oth 답글, "댓글 1". c10gua(작성자)에게는 "숨김 · 나에게만 보여요"와 내용, 버튼은 삭제뿐.
  - c10gua: 새 댓글을 쓰고 수정을 누르면 커서가 글 끝에 있어 이어 쓴 글이 끝에 붙는다. 새 댓글 칸에 1001자를 넣으면 "댓글은 1000자 이하로 입력해 주세요 (1자 초과)", 등록 비활성.
- 완료 조건 4개(한 댓글에 답글 여러 개·답글에 답글 버튼 없음, 답글 달린 댓글 삭제 시 자리·답글까지 지우면 사라짐, 쓰거나 지우면 목록 댓글 수가 바뀜, lint·build)를 모두 확인해 C13을 `passes: true`로 바꿨다.

**셀프 리뷰**
- 해당 없음

**리뷰어**
- 해당 없음

**분류**
- 해당 없음

**결정한 것**
- 댓글 목록은 페이지 없이 글 상세 아래에 모두 보인다(D5 그대로). 입력칸은 한 번에 하나만 연다.
- 댓글 등록에는 토스트를 띄우지 않는다(바로 목록에 보이므로). 삭제만 "댓글을 삭제했어요".
- 숨겨진 내 글의 댓글에는 다른 사람 댓글이 보여도 답글을 달 수 없다(서버 400과 같게 버튼을 뺀다).

**다음 할 일**
- C14(신고): 남의 글·댓글에 신고 버튼, 사유 시트. 신고 응답은 `data: null`이고 3건째로 숨겨져도 신고한 사람에게 따로 알리지 않는다.

### 2026-12-18 · C14 프론트 글·댓글 신고

**한 일**
- 신고 시트 (`ReportSheet`, 글·댓글 공통): BottomSheet "글 신고"/"댓글 신고", 사유 5개 OptionList(미리 고르지 않음). "기타"를 고를 때만 사유 입력칸(1~200자, 앞뒤 공백을 지운 뒤 센다, 넘겨 써도 자르지 않고 안내)이 나오고, 다른 사유로 보낼 때는 `detail`을 보내지 않는다(D11).
  - 신고 버튼은 비활성일 때 "신고 사유를 선택하세요" · "신고 사유를 입력하세요" · "사유를 200자 이하로 줄여 주세요"로 무엇이 빠졌는지 알린다. 보내는 중에는 "신고하는 중…", 닫히지 않는다.
  - 실패하면 서버 문구(409 "이미 신고했습니다." 등)를 버튼 위에 그대로 보이고, 사유나 입력을 바꾸면 지운다.
  - 성공하면 시트를 닫고 토스트 "신고했어요", 글·댓글을 다시 받는다. 이 신고로 숨겨졌으면 글은 "글을 찾을 수 없어요", 댓글은 자리만 남거나 빠진다.
- 글 상세: 남의 글이면 머리 오른쪽에 `flag` 아이콘 버튼("글 신고"). 내 글은 수정·삭제만.
- 댓글: 남의 댓글이면 버튼 줄 오른쪽 끝에 "신고". 내 댓글에는 없다. 자리만 남은 댓글은 버튼이 없어 신고할 수 없다.
- 상수: `REPORT_REASONS`(표시 이름), `REPORT_DETAIL_MAX = 200`.
- `docs/design/README.md`에 신고 버튼과 신고 시트 규칙을 적었다.
- `npm run lint`(경고 0), `npm run build` 통과.
- 브라우저 확인 (백엔드 bootRun + vite, 400×860 창, c10oth가 API로 쓴 129번 글 "C14 신고 테스트 글"과 c10gua가 단 65번 댓글):
  - c10gua: 글 머리에 깃발 버튼, 내 댓글에는 답글·수정·삭제만(신고 없음). 깃발 → "글 신고" 시트, 버튼 "신고 사유를 선택하세요"(비활성). "기타"를 고르면 사유 칸과 "200자 남음", 버튼 "신고 사유를 입력하세요". "욕설·비방"으로 바꾸면 칸이 사라지고 "신고하기". 다시 "기타" + 사유 입력 → 신고 → 시트가 닫히고 "신고했어요".
  - c10gua가 같은 글을 "광고·도배"로 다시 신고 → 버튼 위에 "이미 신고했습니다.", 시트는 열린 채.
  - c10pat: 글에 깃발, c10gua 댓글 줄 오른쪽 끝에 "신고" → "댓글 신고" 시트 → 신고 성공. 글도 "잘못된 의료정보"로 신고 성공(2건째).
  - c11adm: 글을 "개인정보 노출"로 신고(3건째) → 다시 받으며 "글을 찾을 수 없어요 / 삭제되었거나 숨겨진 글이에요."로 바뀜.
  - c10pat 자유게시판 목록에서 이 글이 사라짐. c10oth(작성자) 목록에는 "숨김" 칩과 함께 보이고, 상세는 "숨겨진 글이에요" 안내 + 삭제 버튼만(깃발 없음).
  - 숨겨진 내 글 아래 남의 댓글에도 "신고"가 보인다. 신고는 "볼 수 있는 대상"이면 되므로(5.4) API로 c10oth가 65번 댓글을 신고해 200을 확인했다.
- 완료 조건 4개(남의 글·댓글만 신고 버튼, 재신고 시 서버 문구, 3개 계정 신고로 숨김·작성자에게는 숨겨진 글, lint·build)를 모두 확인해 C14를 `passes: true`로 바꿨다.

**셀프 리뷰**
- 해당 없음

**리뷰어**
- 해당 없음

**분류**
- 해당 없음

**결정한 것**
- 사유는 미리 고르지 않는다(신고는 사용자가 사유를 직접 골라야 의미가 있다).
- 신고한 뒤 숨겨졌는지 따로 알리지 않는다. 다시 받은 결과(찾을 수 없음 화면·자리 댓글)로만 보인다.
- 댓글의 "신고"는 답글·수정·삭제와 떨어뜨려 줄 오른쪽 끝에 둔다(잘못 누르지 않게).

**다음 할 일**
- C15(관리자 신고 관리 화면): 처리 대기·숨김 목록과 숨김 확정·기각·되살리기.

### 2026-12-18 · C15 프론트 관리자 신고 관리 화면

**한 일**
- 관리자 신고 관리 화면 (`/admin/reports`, `AdminReportsPage`): 기존 관리자 약 관리와 같이 `RequireAdmin` 안, 하단 탭 없는 전체 화면. 마이페이지 메뉴에 관리자만 "신고 관리 (관리자)".
  - "처리 대기" / "숨김" 두 목록(숨김은 주소 `?view=HIDDEN`). 서버가 대상별로 묶어 최근 신고 순으로 준 그대로 보인다.
  - 카드: 글/댓글, 게시판, 숨김·작성자가 삭제 칩, 마지막 신고 시각, 제목·내용(200자나 6줄을 넘으면 접고 "전체 보기"), 작성자, 사유별 건수(1건 이상만), 기타 사유 상세.
  - 처리 대기는 "기각"·"숨김 확정", 숨김은 "되살리기". 모두 확인창을 거친다. 확인창에 숨김이 풀리는지, 되돌릴 수 없는지, 새 신고 3건이 쌓여야 다시 숨겨진다는 것(D10)을 적었다.
  - 처리 뒤 토스트와 함께 목록을 다시 받는다. 404(다른 관리자가 먼저 처리 등)면 안내 문구를 보이고 다시 받는다. 앱으로 돌아올 때도 다시 받는다.
- `docs/design/README.md`에 관리자 신고 관리 화면 규칙을 적었다.
- `npm run lint`(경고 0), `npm run build` 통과.
- 브라우저 확인 (백엔드 bootRun + vite, 400×860 창):
  - c10pat(일반): `/admin/reports`를 주소로 열면 홈으로 보내진다. 마이페이지에 "신고 관리" 메뉴가 없다.
  - c11adm(관리자): 마이페이지 → "신고 관리 (관리자)" → 처리 대기 5건. 129번 글(자동 숨김 · 처리 대기 3건, 잘못된 의료정보 1 · 개인정보 노출 1 · 기타 1, 기타 상세 "테스트용 기타 사유")과 65번 댓글(처리 대기 2건) 등의 내용·사유별 건수가 보인다.
  - 129번 글 "기각" → 확인창("숨김이 풀려 이 글이 다시 보여요. 대기 신고 3건이 기각되고…") → 토스트 "신고를 기각했어요", 목록 4건. c10pat 자유게시판 목록과 상세에 그 글이 다시 보인다.
  - 65번 댓글 "숨김 확정" → 토스트 "숨김을 확정했어요", 처리 대기에서 빠짐. c10pat이 129번 글을 열면 "댓글 0".
  - "숨김" 목록(`?view=HIDDEN`)에 65번 댓글이 "숨김 확정 · 신고 2건"으로 보임 → "되살리기" → 토스트 "다시 보이게 했어요", 목록에서 빠짐. c10pat에게 그 댓글이 다시 보인다("댓글 1").
  - API로 10줄짜리 글(161번)을 쓰고 1건 신고 → 카드에서 6줄로 접혀 있다가 "전체 보기"로 펼쳐짐.
- 완료 조건 3개(관리자 화면에서 내용·사유별 건수를 보고 숨김 확정·기각·되살리기, 결과가 일반 계정 화면에 반영, 일반 계정은 들어갈 수 없음, lint·build)를 모두 확인해 C15를 `passes: true`로 바꿨다.

**셀프 리뷰**
- 해당 없음

**리뷰어**
- 해당 없음

**분류**
- 해당 없음

**결정한 것**
- 처리 세 가지 모두 확인창을 띄운다. 기각·되살리기는 신고가 기각되어 되돌릴 수 없고, 숨김 확정은 남에게 글이 보이지 않게 되므로.
- 숨김 목록에는 "되살리기"만 둔다. 자동 숨김 뒤 처리하지 않은 대상은 처리 대기 목록에도 있어 거기서 숨김 확정·기각을 한다.
- 관리자 화면에서 글 상세로 가는 링크는 두지 않는다. 일반 API에서는 관리자도 숨겨진 남의 글을 볼 수 없어(design.md 4장) 404가 나기 쉽고, 내용은 카드에 다 보인다.
- 신고자는 보이지 않는다(서버도 주지 않는다).

**다음 할 일**
- C16(전체 시나리오 확인)과 `docs/STATUS.md` 갱신.

### 2026-12-18 · C16 전체 시나리오 확인

**한 일**
- 새 계정으로 실제 앱에서 처음부터 끝까지 진행했다 (백엔드 bootRun + vite, 400×860 창). 비밀번호는 모두 `test1234`.
  - c16oth(기타): 회원가입 화면에서 가입(중복 확인 → 비밀번호 → 닉네임 "c16기타" → 기타 → 전체 동의 → 가입하기) → 홈.
  - c16pat(환자, 궤양성대장염)·c16gua(보호자, c16pat과 초대 코드로 연결)·c16ung(보호자, 연결 안 함)은 API로 가입·연결했다(가입·연결 화면은 v1·보호자 연결에서 확인).
  - 관리자는 c11adm(환자 + `authority=ADMIN`).
- 1) 게시판별 읽기·쓰기 권한: 계정마다 게시판 선택 화면과 게시판 5개를 주소로 열어 확인. design.md 3.1 표와 같다.
  - c16oth: 자유·정보·질문, 정보는 읽기만. 환자·보호자 게시판 주소는 "게시판을 찾을 수 없어요".
  - c16pat: + 환자 게시판. c16gua·c16ung: + 보호자 게시판. 정보는 읽기만.
  - c11adm: 5개 모두, 정보 게시판에 "＋ 글쓰기"가 있고 실제로 글(194번)을 올렸다. c16oth에게 "관리자" 배지와 함께 보이고, 정보 게시판 글쓰기 주소는 "글을 쓸 수 없는 게시판이에요".
  - c16ung: 로그인하면 초대 코드 입력 화면 → "커뮤니티 둘러보기"로 커뮤니티에 들어가고, 하단 탭 "홈"을 누르면 다시 코드 입력 화면으로 간다.
- 2) 글쓰기: c16pat이 자유게시판 "＋ 글쓰기"로 "C16 시나리오 글"을 올림(193번) → 글 상세.
- 3) 댓글·답글: c16oth 댓글 → c16ung·c16pat이 그 댓글에 답글 → c16gua 댓글. "댓글 4", 답글에는 "답글" 버튼 없음, 각자 내 것에만 수정·삭제, 남의 것에 신고.
- 4) 수정·삭제: c16pat이 글 제목을 "C16 시나리오 글 (수정)"으로 고침 → "· 수정됨". c16oth가 댓글을 고침 → "· 수정됨". c16ung이 답글을 지움(확인창) → "댓글 3".
- 5) 신고 3건 자동 숨김: c16oth(광고·도배)·c16gua(잘못된 의료정보)·c16ung(광고·도배)이 신고 시트로 신고. 3건째에 c16ung 화면이 "글을 찾을 수 없어요"로 바뀌고, c16ung·c16oth 목록에서 글이 빠짐. c16pat(작성자) 목록에는 "숨김" 칩, 상세는 "숨겨진 글이에요" 안내 + 삭제만.
- 6) 관리자 기각 → 다시 보임: c11adm 마이페이지 → 신고 관리 → 처리 대기에 "자동 숨김 · 처리 대기 신고 3건, 광고·도배 2 · 잘못된 의료정보 1" → 기각(확인창) → 목록에서 빠짐. c16oth 목록과 상세에 글과 댓글 3개가 다시 보인다.
- `./gradlew test --rerun` 통과(BUILD SUCCESSFUL, 2723개 실패 0), `npm run lint`(경고 0), `npm run build` 통과.
- `docs/STATUS.md`에 커뮤니티 완료(백엔드·프론트 범위, 범위 밖 항목)를 적었다.
- 완료 조건 3개를 모두 확인해 C16을 `passes: true`로 바꿨다. 커뮤니티 C01~C16이 모두 끝났다.

**셀프 리뷰**
- 해당 없음

**리뷰어**
- 해당 없음

**분류**
- 해당 없음

**결정한 것**
- 없음(확인만 했다).

**다음 할 일**
- 개발자에게 확인할 것: `application.yaml`에서 `h2.console`이 `jwt:` 아래에 들여 써져 있어 H2 콘솔이 켜지지 않는다(관리자 계정은 H2 Shell로 `authority`를 바꿔 만들었다). 프론트 빌드의 500kB 넘는 청크 경고(화면별 `React.lazy` 검토).
