# 커뮤니티 설계 (C01)

**상태: 확정 (2026-12-14 개발자 확인).** Q1~Q23의 결정은 [progress.md](progress.md)에 있다. 이 문서는 그 결정과 현재 코드(`Role`, `Authority`, `SecurityConfig`, `JwtProvider`)를 기준으로 했다. 1장의 D1~D12는 Q23에 따라 Claude가 정하고 개발자가 확인한 세부 사항이다.

범위: 게시물, 댓글, 신고. 좋아요·이미지·알림·검색·조회수·공지 고정·답변 채택·도배 방지·회원 탈퇴 처리는 범위 밖이다.

## 1. Claude가 정한 세부 사항 (D1~D12, 확인 필요)

| 번호 | 정한 것 | 결정 |
|---|---|---|
| D1 | 관리자의 글쓰기 범위 | 관리자는 5개 게시판 모두 읽고 쓸 수 있다. 관리자가 쓴 글과 댓글에는 역할 배지 대신 "관리자"를 표시한다 |
| D2 | 관리자 판단 근거 | 토큰의 권한이 아니라 DB의 `users.authority`로 판단한다. 역할도 DB에서 읽어야 하므로 요청마다 사용자 행을 한 번 읽어 둘 다 확인한다 (3.1) |
| D3 | 댓글 길이 | 1~1000자. 앞뒤 공백만 있으면 400 |
| D4 | 대댓글 구조 (Q13) | `parent_id`는 최상위 댓글만 가리킬 수 있다. 답글에 답글을 달면 400이다. 최상위 댓글 하나에 달 수 있는 답글 수에는 제한이 없다 |
| D5 | 댓글 목록 | 페이지 없이 글의 댓글을 전부 준다. 최상위 댓글은 오래된 순이고, 답글은 각 댓글 아래에 오래된 순으로 붙는다 |
| D6 | 댓글 수 | 컬럼에 저장하지 않고 목록을 조회할 때 한 번의 묶음 쿼리로 센다. 보이는 댓글(삭제·숨김이 아닌 것)만, 답글까지 포함해 센다 |
| D7 | "수정됨" 표시 | `edited_at` 컬럼을 따로 둔다. `updated_at`은 숨김·삭제 때도 바뀌어 기준으로 쓸 수 없다 |
| D8 | 숨겨진 대상에 대한 작성자의 동작 | 작성자는 보기와 삭제만 할 수 있다. 수정·댓글·답글은 400이다. 다른 사람에게는 대상이 없는 것처럼 404다 |
| D9 | 신고 대상 저장 방식 | `target_type` + `target_id` 한 쌍으로 저장한다 (FK 없음). 글과 댓글은 지우지 않고 삭제 표시만 남기므로 대상 행이 사라지지 않는다 |
| D10 | 자동 숨김 기준 | 그 대상의 **처리 대기(PENDING)** 신고가 3건이 되면 숨긴다. 관리자가 기각하거나 되살리면 대기 신고가 0건이 되어, 새로 3건이 쌓여야 다시 숨겨진다 |
| D11 | "기타" 외 사유의 상세 입력 | 사유가 `OTHER`가 아니면 `detail`을 보내지 않는다. 보내도 저장하지 않는다 |
| D12 | ErrorCode 접두사 | `CM` (예: `CM001`) |

## 2. ERD

`users`는 이번에 바뀌지 않는다. 새 테이블 3개 모두 `created_at`, `updated_at`(`BaseTimeEntity`)을 가지며 아래에서는 생략했다.

```mermaid
erDiagram
    users ||--o{ community_post : "author_id"
    users ||--o{ community_comment : "author_id"
    users ||--o{ community_report : "reporter_id"
    users ||--o{ community_report : "handled_by"
    community_post ||--o{ community_comment : "post_id"
    community_comment ||--o{ community_comment : "parent_id (최상위 댓글만)"
    community_post ||..o{ community_report : "target_type=POST, target_id"
    community_comment ||..o{ community_report : "target_type=COMMENT, target_id"

    users {
        bigint id PK
        varchar nickname UK
        varchar role "PATIENT, GUARDIAN, OTHER"
        varchar authority "USER, ADMIN"
    }
    community_post {
        bigint id PK
        varchar board "FREE, PATIENT, GUARDIAN, INFO, QUESTION"
        bigint author_id FK
        varchar title "1~100자"
        varchar content "1~5000자"
        timestamp edited_at "null이면 수정 안 함"
        timestamp hidden_at "null이면 보임"
        timestamp deleted_at "null이면 삭제 안 됨"
    }
    community_comment {
        bigint id PK
        bigint post_id FK
        bigint author_id FK
        bigint parent_id FK "null이면 최상위 댓글"
        varchar content "1~1000자"
        timestamp edited_at
        timestamp hidden_at
        timestamp deleted_at
    }
    community_report {
        bigint id PK
        bigint reporter_id FK
        varchar target_type "POST, COMMENT"
        bigint target_id
        varchar reason "ABUSE, SPAM, MISINFORMATION, PRIVACY, OTHER"
        varchar detail "OTHER일 때만, 1~200자"
        varchar status "PENDING, ACCEPTED, DISMISSED"
        bigint handled_by FK "처리한 관리자"
        timestamp handled_at
    }
```

### 제약과 인덱스

| 테이블 | 제약·인덱스 | 이유 |
|---|---|---|
| `community_post` | 인덱스 `(board, id)` | 게시판별 최신순 페이지 조회 |
| `community_comment` | 인덱스 `(post_id, id)` | 글의 댓글 조회, 댓글 수 집계 |
| `community_report` | UNIQUE `(reporter_id, target_type, target_id)` | 같은 사람의 중복 신고 막기 (Q17) |
| `community_report` | 인덱스 `(target_type, target_id, status)` | 자동 숨김 판단, 관리자 목록 |

### enum

| enum | 값 | 화면 이름 |
|---|---|---|
| `BoardType` | `FREE`, `PATIENT`, `GUARDIAN`, `INFO`, `QUESTION` | 자유게시판, 환자 게시판, 보호자 게시판, 정보 게시판, 질문 게시판 |
| `ReportTargetType` | `POST`, `COMMENT` | 글, 댓글 |
| `ReportReason` | `ABUSE`, `SPAM`, `MISINFORMATION`, `PRIVACY`, `OTHER` | 욕설·비방, 광고·도배, 잘못된 의료정보, 개인정보 노출, 기타 |
| `ReportStatus` | `PENDING`, `ACCEPTED`, `DISMISSED` | 처리 대기, 숨김 확정, 기각 |

## 3. 게시판 × 역할 권한

### 3.1 권한 표

"관리자"는 역할이 아니라 `authority = ADMIN`이다. 관리자도 역할(환자·보호자·기타)을 가지며, 관리자이면 역할과 관계없이 관리자 열을 따른다.

| 게시판 | 동작 | PATIENT | GUARDIAN | OTHER | 관리자 |
|---|---|---|---|---|---|
| 자유 `FREE` | 읽기·댓글 | O | O | O | O |
| | 글쓰기 | O | O | O | O |
| 환자 `PATIENT` | 읽기·댓글 | O | ✕ (404) | ✕ (404) | O |
| | 글쓰기 | O | ✕ (404) | ✕ (404) | O |
| 보호자 `GUARDIAN` | 읽기·댓글 | ✕ (404) | O | ✕ (404) | O |
| | 글쓰기 | ✕ (404) | O | ✕ (404) | O |
| 정보 `INFO` | 읽기·댓글 | O | O | O | O |
| | 글쓰기 | ✕ (404) | ✕ (404) | ✕ (404) | O |
| 질문 `QUESTION` | 읽기·댓글 | O | O | O | O |
| | 글쓰기 | O | O | O | O |

- 근거: Q1(OTHER는 자유·정보·질문만), Q2(환자·보호자 게시판은 읽기도 막기), Q3(정보 글은 관리자만, 댓글은 모두), Q7·D1(관리자는 전부), Q15(읽을 수 있으면 댓글도 가능).
- 거부는 모두 404다 (Q4). 읽을 수 없는 게시판의 글·댓글을 id로 요청해도 "없음"과 똑같이 404다. 정보 게시판에 일반 사용자가 글을 쓰면 `COMMUNITY_BOARD_NOT_FOUND`(404)다.
- 아직 환자와 연결되지 않은 보호자도 똑같이 쓸 수 있다 (Q6). `GuardianOwnRecordInterceptor`는 `/api/community/**`에 걸리지 않는다.
- 판단은 한 곳(`CommunityAccessChecker`)에 모은다. 서비스는 각자 판단하지 않고 이것만 부른다.
- 역할을 토큰에 넣지 않는다. 토큰에는 `userId`와 `authority`만 있다 (`JwtProvider`). 요청마다 `users` 행을 읽어 역할과 관리자 여부를 함께 판단한다 (D2).

### 3.2 작성자 본인 확인

| 동작 | 누가 | 아니면 |
|---|---|---|
| 글·댓글 수정, 삭제 | 작성자 본인만 (관리자도 남의 글은 못 고친다). 그 게시판을 **지금 읽을 수 있어야** 한다. 글쓰기 권한은 보지 않는다: 관리자에서 내려간 사람도 예전에 정보 게시판에 쓴 자기 글을 고치고 지울 수 있다. 역할이 바뀌어 읽을 수 없게 된 게시판의 자기 글·댓글은 404다 (2026-12-18 개발자 결정) | 404 |
| 신고 | 작성자가 아닌 사람만 | 400 `COMMUNITY_SELF_REPORT` |
| 관리자 신고 처리 | `authority = ADMIN`. 토큰으로 Security가, DB의 `users.authority`로 서비스가 한 번 더 확인한다 (2026-12-17 개발자 결정) | 403 (Security의 `/api/admin/**`. 토큰은 ADMIN인데 DB에서 관리자가 아니면 `COMMUNITY_ADMIN_REQUIRED`) |

## 4. 보이는 규칙

### 4.1 글

| 상태 | 작성자 | 다른 사람 (관리자 포함) |
|---|---|---|
| 보통 | 보임 | 보임 |
| 숨김 (`hidden_at`) | 목록·상세에 `hidden: true`로 보임. 삭제만 할 수 있다 (D8) | 목록에서 빠지고 상세는 404 |
| 삭제 (`deleted_at`) | 404 | 404 |

- 글이 404이면 그 글의 댓글 목록·댓글 작성·신고도 404다.
- 일반 API에서는 관리자도 숨겨진 남의 글을 볼 수 없다. 관리자는 신고 관리 API에서 대상 내용을 본다 (5.5).

### 4.2 댓글

| 상태 | 작성자 | 다른 사람 |
|---|---|---|
| 보통 | 보임 | 보임 |
| 숨김 | `hidden: true`와 내용이 보임. 삭제만 할 수 있다 | 최상위 댓글이고 보이는 답글이 있으면 "숨겨진 댓글입니다" 자리만 남기고, 없으면 빠진다 |
| 삭제 | 보이는 답글이 있으면 "삭제된 댓글입니다" 자리만 남기고, 없으면 빠진다 | 작성자와 같다 |

- 자리만 남은 댓글은 `content: null`, `author: null`로 응답한다. 누가 썼는지 드러내지 않는다.
- 자리만 남은 댓글에는 답글을 달 수 없다 (404). 답글이 모두 사라지면 자리도 사라진다. 응답을 만들 때 계산하므로 따로 저장하지 않는다.
- 숨겨진 글에는 작성자도 댓글을 달 수 없다 (400, D8).

### 4.3 작성자 표시 (Q8)

```json
"author": { "nickname": "장건강", "role": "PATIENT", "admin": false }
```

- 화면에는 닉네임과 역할 배지(환자·보호자)만 보인다. `OTHER`는 배지가 없다. `admin`이 `true`면 역할 배지 대신 "관리자"를 표시한다.
- 질환 종류(`ibdType`)와 사용자 id는 응답에 넣지 않는다. 대신 `mine: true/false`로 내 글인지 알려 준다.

## 5. API

모든 경로는 로그인이 필요하다. 응답은 공통 응답 형태로 감싼다. 시각은 `yyyy-MM-ddTHH:mm:ss`이다.

### 5.1 게시판

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/community/boards` | 내가 읽을 수 있는 게시판 목록. `[{ board, canWrite }]`. 순서는 `FREE, PATIENT, GUARDIAN, INFO, QUESTION` |

### 5.2 글

| 메서드 | 경로 | 요청 | 응답 `data` |
|---|---|---|---|
| GET | `/api/community/posts?board=FREE&page=1&size=20` | `board` 필수. `page`는 1 이상이고 기본값은 1. `size`는 1~50이고 기본값은 20 | `{ posts: [PostSummary], page, size, totalCount, totalPages }`. 마지막 페이지보다 큰 `page`는 `posts: []`이고 개수는 그대로 온다. 글이 없으면 `totalPages: 0` |
| GET | `/api/community/posts/{postId}` | | `PostDetail` |
| POST | `/api/community/posts` | `{ board, title, content }` | `PostDetail` |
| PUT | `/api/community/posts/{postId}` | `{ title, content }` (전체 교체, 게시판은 못 바꾼다, Q10) | `PostDetail` |
| DELETE | `/api/community/posts/{postId}` | | `null` |

- `PostSummary`: `id, board, title, author, mine, hidden, edited, commentCount, createdAt`
- `PostDetail`: `PostSummary`에서 `commentCount`를 빼고 `content, editedAt`을 더한다.
- 목록은 최신순(`id` 내림차순)이고 페이지 번호 방식이다 (Q12, 2026-12-16 커서 방식에서 변경). `page`가 1 미만이거나 `size`가 범위 밖이면 400이다.
- 보는 사람 기준 개수(`totalCount`)를 먼저 세고, `page`가 범위 안일 때만 그 페이지의 글을 읽는다. `totalPages`는 `totalCount / size`를 올림한 값이다.
- `title`, `content`는 앞뒤 공백을 지운 뒤 길이를 검사한다. 제목 1~100자, 본문 1~5000자다 (Q9).

### 5.3 댓글

| 메서드 | 경로 | 요청 | 응답 `data` |
|---|---|---|---|
| GET | `/api/community/posts/{postId}/comments` | | `[Comment]` (최상위 댓글, 각자 `replies` 포함) |
| POST | `/api/community/posts/{postId}/comments` | `{ content, parentId }` (`parentId`는 답글일 때만) | `Comment` |
| PUT | `/api/community/comments/{commentId}` | `{ content }` | `Comment` |
| DELETE | `/api/community/comments/{commentId}` | | `null` |

- `Comment`: `id, author, mine, content, deleted, hidden, edited, createdAt, replies`. 답글의 `replies`는 항상 빈 배열이다.
- `parentId`가 다른 글의 댓글이거나 보이지 않는 댓글이면 404, 답글이면 400이다 (D4).

### 5.4 신고

| 메서드 | 경로 | 요청 | 응답 `data` |
|---|---|---|---|
| POST | `/api/community/reports` | `{ targetType, targetId, reason, detail }` | `null` |

- 신고하는 사람이 볼 수 있는 대상만 신고할 수 있다. 볼 수 없으면 404다.
- `reason`이 `OTHER`면 `detail`(1~200자)이 필수다 (400). 다른 사유면 저장하지 않는다 (D11).
- 같은 대상을 다시 신고하면 409, 자기 글·댓글을 신고하면 400이다 (Q17).

### 5.5 관리자

`/api/admin/**`이므로 Security가 ADMIN만 통과시킨다 (일반 사용자는 403).

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/admin/community/reports?status=PENDING` | 처리 대기 신고가 있는 대상 목록 |
| GET | `/api/admin/community/reports?status=HIDDEN` | 지금 숨겨져 있는 대상 목록 (되살리기용) |
| PATCH | `/api/admin/community/reports/{targetType}/{targetId}/hide` | 숨김 확정. 대상을 숨기고(이미 숨겨져 있으면 그대로) 대기 신고를 `ACCEPTED`로 바꾼다 |
| PATCH | `/api/admin/community/reports/{targetType}/{targetId}/dismiss` | 기각. 숨김을 풀고 대기 신고를 `DISMISSED`로 바꾼다 |
| PATCH | `/api/admin/community/reports/{targetType}/{targetId}/restore` | 되살리기. 숨김을 풀고 기각되지 않은 신고(`ACCEPTED`와, 자동 숨김 뒤 처리 전인 `PENDING`)를 `DISMISSED`로 바꾼다. `PENDING`도 바꿔야 대기 신고가 0건이 되어 다음 신고 1건으로 바로 다시 숨겨지지 않는다 (D10, 2026-12-17 개발자 결정) |

- 목록 한 줄(대상별로 묶는다, Q19): `targetType, targetId, postId, board, title(글일 때), content, author, hidden, deleted, pendingCount, reasonCounts, otherDetails, lastReportedAt`. 마지막 신고가 최근인 순서다. 페이지는 나누지 않는다.
  - `pendingCount`는 `PENDING` 신고 수다. `reasonCounts`·`otherDetails`·`lastReportedAt`은 기각되지 않은 신고(`PENDING`·`ACCEPTED`)로 만든다. 예전에 기각된 신고는 빠진다 (2026-12-17 개발자 결정).
  - `reasonCounts`에는 사유 5개가 0건까지 모두 들어간다. `otherDetails`는 기타 사유의 상세 내용을 오래된 순으로 담고, 신고자는 담지 않는다 (2026-12-17 개발자 결정).
  - 댓글이면 `postId`·`board`는 댓글이 달린 글의 값이다. 관리자는 숨기거나 지운 대상의 내용도 본다.
  - `PENDING` 목록은 대기 신고가 있는 대상(자동 숨김된 대상 포함), `HIDDEN` 목록은 지금 숨겨진 대상(자동 숨김·숨김 확정 모두)이다.
- 처리 응답의 `data`는 `null`이다. 처리는 신고 접수와 같은 대상 행을 잠근다 (6.1).
- 관리자는 자기 글·댓글에 들어온 신고도 처리할 수 있다. 처리자(`handled_by`)가 남는다 (2026-12-17 개발자 결정).
- 목록은 기각되지 않은 신고를 모두 읽은 뒤 view별로 거른다. 숨김 확정된 대상이 많이 쌓이면 view별 쿼리 분리와 페이지를 검토한다 (2026-12-17 개발자 결정).
- 처리할 때 바뀐 신고마다 `handled_by`, `handled_at`을 기록한다. 되살리기는 이전 처리자를 덮어쓴다.
- 대기 신고가 없는 대상에 hide·dismiss를 하거나, 숨겨지지 않은 대상에 restore를 하면 404 `REPORT_TARGET_NOT_FOUND`다.
- 작성자가 지운 대상도 목록에 `deleted: true`로 남고, 처리도 할 수 있다.

### 5.6 추가할 ErrorCode

| 이름 | 상태 | 코드 | 문구 |
|---|---|---|---|
| `COMMUNITY_BOARD_NOT_FOUND` | 404 | CM001 | 게시판을 찾을 수 없습니다. |
| `COMMUNITY_POST_NOT_FOUND` | 404 | CM002 | 게시글을 찾을 수 없습니다. |
| `COMMUNITY_COMMENT_NOT_FOUND` | 404 | CM003 | 댓글을 찾을 수 없습니다. |
| `COMMUNITY_REPLY_DEPTH` | 400 | CM004 | 답글에는 답글을 달 수 없습니다. |
| `COMMUNITY_HIDDEN_CONTENT` | 400 | CM005 | 숨겨진 글이나 댓글에는 할 수 없는 작업입니다. |
| `COMMUNITY_DUPLICATE_REPORT` | 409 | CM006 | 이미 신고했습니다. |
| `COMMUNITY_SELF_REPORT` | 400 | CM007 | 내 글이나 댓글은 신고할 수 없습니다. |
| `COMMUNITY_REPORT_DETAIL_REQUIRED` | 400 | CM008 | 신고 사유를 입력해 주세요. |
| `REPORT_TARGET_NOT_FOUND` | 404 | CM009 | 처리할 신고를 찾을 수 없습니다. |
| `COMMUNITY_ADMIN_REQUIRED` | 403 | CM010 | 권한이 없습니다. |

## 6. 구현 함정

### 6.1 자동 숨김 경쟁 (C07)

신고를 저장한 뒤 대기 신고 수를 세어 3이면 숨긴다. 이미 1건이 커밋된 상태에서 2번째와 3번째 신고가 동시에 들어오면, 두 트랜잭션 모두 자기 것을 포함해 2건만 보고 숨기지 않는다. 신고를 저장하기 전에 **대상 행(글 또는 댓글)을 `PESSIMISTIC_WRITE`로 잠근다.** 관리자의 처리 API도 같은 행을 잠가, 처리와 자동 숨김이 엇갈리지 않게 한다.

**작성자의 수정·삭제도 대상 행을 `PESSIMISTIC_WRITE`로 잠그고 읽는다 (C04 글, C06 댓글).** Hibernate는 UPDATE에 모든 컬럼을 쓰므로, 잠그지 않으면 수정하는 사이에 커밋된 `hidden_at`·`deleted_at`을 예전 값(null)으로 덮어써 숨김이나 삭제가 풀린다. 숨김·삭제 여부는 잠근 뒤에 읽은 값으로 판단한다. (2026-12-15 개발자 결정)

### 6.2 중복 신고 경쟁 (C07)

`exists` 검사만 하면 같은 사람의 신고 두 개가 동시에 통과한다. UNIQUE 제약이 막고, 이때 나는 `DataIntegrityViolationException`은 `GlobalExceptionHandler`가 409로 바꾼다. 문구는 일반 문구("이미 처리된 요청이에요...")가 된다. 6.1의 잠금이 있으면 같은 대상의 신고는 차례로 처리되므로 보통은 `exists` 검사의 409(`CM006`)가 먼저 나간다.

### 6.3 권한 검사 누락

권한은 "글을 찾은 뒤 그 글의 게시판으로" 판단한다. 다음 경로는 게시판이 요청에 드러나지 않아 빠뜨리기 쉽다.
- `GET /posts/{postId}`, `PUT·DELETE /comments/{commentId}`, `GET /posts/{postId}/comments`
- 신고: 댓글을 신고할 때는 댓글 → 글 → 게시판 순으로 따라가서 판단한다. 글이 숨겨지거나 삭제된 댓글도 볼 수 없는 것으로 본다. 단 숨긴 글의 작성자에게는 그 글이 보이므로, 그 글에 다른 사람이 단 댓글을 신고할 수 있다 (2026-12-16 개발자 결정).
- `parentId`: 부모 댓글이 같은 글에 속하는지 확인한다. 다른 글의 댓글 id를 넣어도 404다.

### 6.4 페이지와 숨긴 글

목록과 개수는 같은 조건 `board = ? AND deleted_at IS NULL AND (hidden_at IS NULL OR author_id = 나)`을 쓴다. 작성자에게만 숨긴 글이 보이므로 같은 게시판도 사람마다 `totalCount`와 페이지 내용이 다르다. 두 쿼리의 조건이 다르면 페이지 번호와 실제 글이 어긋나므로 한쪽만 고치지 않는다.

정렬은 `id` 내림차순이다. `id`는 겹치지 않아 페이지 경계에서 순서가 흔들리지 않는다. 시각(`created_at`)으로 정렬하면 같은 시각의 글 순서가 요청마다 달라질 수 있어 쓰지 않는다.

페이지 번호 방식이라, 페이지를 넘기는 사이에 새 글이 생기면 앞 페이지의 마지막 글이 다음 페이지에 한 번 더 보이고, 글이 지워지면 하나를 건너뛸 수 있다. 이것은 받아들인다.

`page`가 아주 크면 offset(`(page - 1) × size`)이 Hibernate의 `int` 범위를 넘는다. 개수를 먼저 세어 범위 밖이면 글 쿼리를 보내지 않는다.

### 6.5 댓글 수 N+1 (C05)

글마다 `count`를 따로 부르면 한 페이지에 쿼리가 21번 나간다. 이번 페이지 글 id 목록으로 `GROUP BY post_id` 한 번에 센다 (D6).

### 6.6 대댓글 조회 N+1 (C06)

댓글 엔티티의 `replies` 컬렉션을 지연 로딩으로 따라가지 않는다. 글의 댓글을 한 번에 모두 읽어 서비스에서 `parent_id`로 묶는다. 작성자 닉네임도 함께 가져오도록 fetch join이나 `@EntityGraph`를 쓴다.

### 6.7 소프트 삭제 누락

삭제는 `deleted_at`만 채운다. 새 리포지토리 메서드마다 `deleted_at IS NULL` 조건이 있는지 확인한다. 글을 지워도 댓글 행은 그대로 두며, 글이 404이므로 댓글에도 닿지 않는다.

### 6.8 프론트: 미연결 보호자

지금 `App.tsx`에서 탭 화면 전체가 `RequireGuardianLink` 안에 있어서, 연결 전 보호자는 어디로 가도 코드 입력 화면으로 간다. 커뮤니티 경로는 이 가드 밖에 두되 하단 탭은 보여야 한다 (Q6). 그때 홈·기록 탭을 누르면 지금처럼 코드 입력 화면으로 가는지 확인한다.

### 6.9 프론트: 응답 상태별 처리

글을 보다가 숨겨지거나 지워지면 404가 온다. "찾을 수 없음" 안내 후 그 게시판 목록으로 돌아간다. 409(중복 신고)와 400(숨김·사유 미입력)은 `message`를 그대로 보여 준다.

## 7. CLAUDE.md 추가 제안

CLAUDE.md는 개발자가 수정한다. 루트 `CLAUDE.md` 동작 규칙에 추가할 내용:

```markdown
**커뮤니티**
- 설계: `docs/community/design.md` / 진행: `docs/community/progress.md`
- 게시판은 `FREE`(자유), `PATIENT`, `GUARDIAN`, `INFO`, `QUESTION`이다. 권한은 design.md 3.1 표를 따른다.
- 관리자는 역할이 아니라 `authority = ADMIN`이다. 관리자는 모든 게시판을 읽고 쓴다.
- 권한 없는 게시판, 숨겨진 남의 글, 삭제된 글은 모두 404다.
- 목록은 페이지 번호 방식이다. `page`는 1부터이고, 응답의 `totalPages`로 마지막 페이지를 안다.
- 대기 신고가 3건이 되면 자동으로 숨겨진다. 같은 대상을 다시 신고하면 409다.
```
