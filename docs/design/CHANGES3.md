# 것로그 디자인 시스템 v3 — 바뀐 점

v2(`docs/design/README.md`) → v3. 기능·화면 흐름·문구는 그대로 두고 **모양 규칙만** 정리했다.
토큰 값은 같이 보낸 `index.css`에 있고, 화면 시안은 디자인 캔버스(페이지 4개: 디자인 시스템 / 환자 화면 / 보호자 화면 / 관리자·공통 상태·통계 시안)에 있다.

## 한눈에

| | v2 | v3 |
|---|---|---|
| 회색 | 9단계 (450·150 포함) | **7단계** (700·500·400·300·200·100·50) |
| 하늘 | 800·700·300·100·50 | **800·700·100·50** |
| 모서리 | input 10 · btn 12 · tile 12 · card 16 · sheet 20 + 임의값 8·14 | **inner 8 · control 12 · card 16 · sheet 20** |
| 테두리 | 1px, `border-[1.5px]` 25곳 | **`border`(1px) · `border-control`(1.5px)** 유틸리티 |
| focus | 링 2px + `ring-[3px]` 12곳 | **`focus-ring` · `focus-field`** 유틸리티 |
| 그림자 | seg · toast | **seg · float** |
| 선택 표시 | 먹색 채움 / 하늘 면 두 체계 | **하늘 하나** (먹색은 버튼과 "보고 있는 날"만) |
| 스테퍼 | 3가지 | **1가지** |
| 칩 | 3가지 | **1가지** (+ 행동 칩) |
| 헤더 | 화면마다 직접 | **TabHeader · PageHeader · FormHeader · SheetHeader** |
| 빈 상태 | 8곳 각자 | **EmptyState 1개** |

---

## 5절 항목별 결정

### 1. 선택 상태가 두 체계 → **"하늘 = 내가 고른 값" 하나로**
- **어떻게**: 고르는 컨트롤은 전부 같은 모양이다. 비선택 = 흰 면 + 1.5px gray-400 + 500, 선택 = sky-100 면 + 1.5px sky-700 + 700. 아이콘이 들어가는 것(타일·목록·칩)은 선택하면 `check`/`check_circle`도 함께 바뀐다.
  - 하늘로 바뀌는 것: 통증 척도, 하루 복용 횟수, 투여 간격 빠른 버튼, 배변 필터(혈변·통증·형태), 식사 시간대(원래 하늘), 선택 타일·약 선택(원래 하늘).
  - **먹색 채움은 두 곳에만**: 주 버튼(누르면 실행) · 달력의 "보고 있는 날"(지금 위치 표시).
  - 세그먼트는 그대로(흰 면이 떠오름). "무엇을 보는지·어떤 설정인지" 고르는 데 쓰고, 모양이 달라 섞이지 않는다.
  - 복약 회차 체크(med 면)는 선택이 아니라 **기록 상태**라서 그대로 둔다.
- **왜**: 먹색 채움은 주 버튼과 같은 모양이라 "고른 값"인지 "누르면 실행되는 것"인지 헷갈렸다. 색 하나에 뜻 하나만 남긴다. 고른 칸의 ink 글자는 sky-100 위 12.8:1로 충분하다.

### 2. ± 스테퍼 세 모양 → **칸 안 아이콘 하나로** (`Stepper`)
- **어떻게**: 48px 입력칸 하나(1.5px gray-400, radius 12) 안 양쪽에 − / ＋ 아이콘 버튼(44×44), 가운데 값. 끝값이면 아이콘 gray-400 + `disabled`. 값을 누르면 식사 시간·수면 시간은 네이티브 선택기, 복용량은 직접 입력이다(단위 글자는 값 옆).
- **왜**: 식사 화면의 반 칸(175px)에도 들어가는 건 이 모양뿐이다. 칸 하나 = 값 하나로 읽혀서 입력칸과 같은 focus·오류 규칙을 그대로 쓴다. 회색 면 버튼은 흰 바탕에서 경계가 1.1:1이라 3:1 규칙에 맞지 않았다.

### 3. 빠른 선택 칩 세 모양 → **`Chip` 하나** (rounded-full, 높이 44, 1.5px)
- **어떻게**: 선택 칩(시간대·투여 간격·배변 필터·약 제형/분류)은 1번 규칙을 따르고, 고르면 앞에 `check` 16. 행동 칩(자주 먹은 음식)은 같은 모양에 앞에 `add` 16을 붙이고 `aria-pressed`는 없다.
- **왜**: 사각(radius 12)은 **설명이 있는 큰 선택지 = SelectTile**에, 알약(pill)은 **짧은 값 = Chip**에 쓴다. 모양만 보고 종류를 알 수 있다.

### 4. 직접 만든 입력칸 → **`InputBox` 한 모양 + 붙이는 조각**
- **어떻게**: `Field`(라벨 · 컨트롤 · 힌트 · 남은 글자)와 `InputBox`(h-12, 1.5px gray-400, radius 12, 흰 면, 15px)로 나눈다. InputBox에 붙이는 것은 세 가지다.
  - `lead` 왼쪽 아이콘(음식 검색·약 검색)
  - `unit` 오른쪽 단위 글자(투여 간격 "일마다", 복용량 "정")
  - `trail` 오른쪽 44 버튼(비밀번호 보기·검색어 지우기)
  - 같은 틀을 `PickerField`(날짜·시간), `Stepper`, 도구 칸(배변 필터·내 약 관리)이 함께 쓴다.
  - 라벨은 두 가지다. 계정·설정 폼은 13/600 gray-700(`label`), 기록 입력 화면은 질문 15/700(`question`).
- **왜**: 약 메모·투여 간격·복용량·음식 검색·수면 시간이 각자 같은 모양을 다시 그리면서 focus 링·오류 테두리가 곳마다 조금씩 달랐다.

### 5. 헤더 → **4종 + 띠 하나**
| 종류 | 모양 | 쓰는 곳 |
|---|---|---|
| `TabHeader` | 22/700 왼쪽, 위 20 아래 12 | 기록·통계·마이페이지 (홈은 인사말이 대신함) |
| `PageHeader` | 뒤로 44 + 16/700, 52px, 선 없음, 오른쪽 동작 자리 | 기록 상세 · 수면 · 체중 · 내 약 관리(화면) · 보호자 연결 · 연결된 환자 · 회원가입 |
| `FormHeader` | 닫기 44 + 카테고리 아이콘 20 + 16/700, 수정이면 오른쪽 삭제, 52px + 아래 1px | 식사·배변·약 입력, 관리자 약 화면 |
| `SheetHeader` | 16/700 + X 44 | 모든 아래 시트 |
| `OwnerBand` | sky-100 띠 "{환자}님의 기록으로 저장돼요" | FormHeader 바로 아래(보호자 '수정 가능') |

### 6. 빈 상태 8곳 → **`EmptyState` 하나**
- 점선 1px gray-300, radius 16, 흰 60% 면(gray-50 위든 카테고리 면 위든 같은 값), 가운데 15 gray-500. 동작이 있으면 아래 "＋ ○○ 기록하기"(15/600 sky-700, 44px)를 두고 위 12 · 아래 2 패딩, 문구만 있으면 위아래 12.
- 검색·필터 결과 없음("‘피자’에 맞는 식사가 없어요"), 그래프 빈 상태, 약 목록 빈 상태도 모두 이 상자를 쓴다. 통계 "준비 중"만 아이콘이 들어간 큰 변형(py-8)이다.

### 7. 토큰 밖 임의값
- `border-[1.5px]` → `border-control`. `focus-within:ring-[3px] …` → `focus-field`(오류는 `focus-field-error`를 더함). 버튼·링크는 `focus-ring`.
- 모서리 8px(아이콘 상자) → `rounded-inner`, 14px(로고) → `rounded-control`. 로고는 `LogoMark` 한 곳에서 "것" 글자만 바꾸면 되게 한다.
- `h-[25px]`(홈 요약 수치 자리) → 지운다. `text-heading`의 줄 높이(18 × 1.4 = 25.2)가 같은 높이를 만든다. "약 없음" 같은 안내도 `text-label`에 `h-7` 줄 안에서 가운데 맞춘다.
- `med-mid` → **`med-border`**(#A392E4)로 이름을 바꾸고 문서에 넣는다(범위 밖 회차 점선, `blood-border`·`error-border`와 같은 짝).
- `gray-450`(placeholder) → gray-500(흰 위 6.0:1). `gray-150`(비활성 면) → gray-200(gray-500 글자 4.8:1). 두 값이 바로 옆 단계와 눈으로 구분되지 않았다. `sky-300`(토스트 아이콘 하나) → sky-100(ink 위 12.8:1). `shadow-toast` → `shadow-float`(확인창·시트·말풍선도 씀).

### 8. 체중·수면 색 → **색을 만들지 않고 "하루 한 값" 묶음으로 둔다**
- **어떻게**: 식사·배변·복약(하루 여러 번 남기는 기록)만 카테고리 색을 쓴다. 체중·수면은 gray-100 면 + gray-700 아이콘이고, 이 짝을 문서에 "하루 한 값" 규칙으로 적는다.
- **왜**: 남은 색이 모두 다른 뜻을 갖고 있다. 파랑은 sky(강조·선택), 주황·노랑은 error, 빨강은 혈변이다. 새 색을 넣으면 기존 뜻과 겹치거나 비슷한 녹색·청록이 더 생겨 구분이 흐려진다. 두 기록은 "하루에 한 번, 숫자 하나"라는 공통점이 있어 회색 묶음 자체가 뜻이 된다.

### 9. 기록 종류마다 다른 자리 → **5종 모두 같은 자리**
- **어떻게**:
  - 기록 탭: 식사 · 배변 · 복약 · 수면 · **체중**. 체중을 수면과 같은 흰 섹션(입력칸이 섹션 안)으로 넣는다.
  - 홈 "오늘의 기록" 카드: 세 칸 아래 줄을 혈변 → 수면 → **체중** 순서로 둔다. 체중 줄은 수면 줄과 같은 모양이고, 누르면 체중 기록 화면으로 간다.
  - 홈의 체중 카드(입력 + 30일 그래프)는 뺀다. 그래프는 체중 기록 화면의 추이 카드에 있다.
- **왜**: 수면은 기록 탭 섹션 + 홈 한 줄, 체중은 홈 카드에만 있어서 "어제 체중을 고치려면 어디로 가지?"의 답이 종류마다 달랐다. 이제 모든 기록이 "홈 = 오늘 요약, 기록 탭 = 날짜별로 보고 쓰기, 상세 = 모아 보기"다.
- **잃는 것**: 홈에서 바로 체중을 입력하던 흐름이 한 번 더 누르게 된다(체중 줄 → 체중 기록 화면 맨 위 입력). 매일 아침 체중을 바로 넣는 사용이 많다면 홈 체중 줄 오른쪽에 식사·배변 칸과 같은 ＋를 붙이는 것까지는 규칙 안이다.

### 10. 마이페이지 vs 프로필 시트 → **역할을 나누고 메뉴 모양은 하나로**
- **어떻게**:
  - 프로필 시트는 "지금 누구의 무엇을 보는지" 확인하고 바꾸는 곳이다. 환자는 내 정보 + 보호자 상태 + 마이페이지로 가는 길, 보호자는 환자 선택만 둔다.
  - 마이페이지는 설정 메뉴를 모아 둔 곳이다.
  - 두 곳 모두 메뉴를 `ListGroup`(카드 한 장 안에 `MenuRow`를 쌓고 줄 사이 1px) 하나로 그린다. v2의 마이페이지는 메뉴마다 카드 한 장이었다.
- **왜**: 같은 "아이콘 + 이름 + 값 + ›" 줄이 시트와 마이페이지에서 다르게 생겼고, 카드가 메뉴 수만큼 늘어나 화면이 길었다.

### 11. 링크 문구 → **링크 3종 + 문구 규칙**
| 종류 | 모양 | 문구 |
|---|---|---|
| 이동 링크 | 13/600 sky-700 + `chevron_right` 18, 높이 44 | 더 넓은 보기로 가면 **"전체 보기 ›"** (홈 "바로가기" → "전체 보기") |
| 추가 링크 | `add` 18 + "추가" | **"＋ 추가"** (aria-label은 "식사 추가"처럼 종류를 붙임) |
| 시트 열기 | 이동 링크와 같은 모양 | 시트 이름 **"내 약 관리 ›"** |
- 빈 상태 안의 동작만 15/600 "＋ ○○ 기록하기"다. "기록 관리 ›"는 홈 체중 카드가 빠지면서 없어진다.

---

## 같이 바꾼 것 (5절 밖)
- **UI 경계 3:1**: 누를 수 있는 컨트롤의 비선택 테두리를 모두 gray-400(3.1:1)으로 맞췄다. v2의 선택 타일·시간대 버튼은 gray-300(1.6:1), 통증·횟수 버튼은 gray-100 면(테두리 없음)이었다. 원칙 6의 "UI 경계 3:1"을 실제로 지킨다.
- **복약 체크 안 먹음**: gray-100 면 → 흰 면 + gray-400 테두리 + 빈 원(같은 이유). 먹음(med 면 + 흰 글자 6.1:1)은 그대로다.
- **기록 종류 전환 버튼**(상세 화면 위): 세그먼트 모양 + 카테고리색 아이콘. 보기 전환이라 세그먼트 규칙을 따른다. v2처럼 지금 화면 버튼에 카테고리 면을 쓰지 않는다.
- **카드·섹션 사이 간격**: 홈 20 → 16. 모든 탭 화면이 16이다.
- **통증 칩 색**: `painLevelInfo().color`는 늘 gray-700이므로 `StatusChip` 하나로 그린다.
- **오류 상자**: 요청 오류(로그인 실패 등) `NoticeBox`와 불러오기 실패 `ErrorRow` 둘 다 1px error-border + error-bg다(v2 TrendBody는 테두리가 없었다).

## 바꾸지 않은 것
- 3절 원칙 1–8 전부(빨강은 혈변만, 색 + 아이콘 + 문구, 차분한 말투, 기본값 없음, waves, 접근성, 보기만은 누를 것 없애기, Pretendard + Material Symbols).
- 글자 8단계와 크기·줄 높이, 색 값 자체(남긴 토큰의 hex는 v2와 같다), 확인창·안내창·토스트·시트의 동작 규칙, 혈변 카드·배지 규칙, 달력 날짜 규칙, 선 그래프 규칙.

---

## 컴포넌트 목록 (v3)

| 묶음 | 컴포넌트 | 대신하는 v2 코드 |
|---|---|---|
| 버튼 | `Button` primary · secondary · outline · destructive, size md(48)/sm(44) | Button + 줄 안 버튼(중복 확인·비활성화) 직접 클래스 |
| | `TextLink` go · add · sheet, `IconButton`(44) | 화면마다 쓴 링크·아이콘 버튼 클래스 |
| 입력 | `Field`(label/question), `InputBox`(lead · unit · trail), `PickerField`, `Stepper`, `TextArea`, `FieldHint`, `NoticeBox` | TextInput, DateTimeFields의 PickerField, SearchBox, 투여 간격·복용량·메모 입력, SleepDurationPicker, 식사 StepButton |
| 선택 | `SelectTile`(sky · blood), `OptionList`, `Chip`(선택 · 행동), `NumberScale`, `SegmentedControl`, `CheckRow`, `DoseButton`/`DoseStatus` | SelectTile, BristolSelect, BleedingChoice, PainScale, 하루 횟수, 투여 간격, 식사 시간대, 배변 필터, 약관 행, 동의 체크 |
| 컨테이너 | `Card`, `RecordSection`(카테고리 · 하루 한 값), `ListGroup` + `MenuRow` · `DateRow`, `MoreButton` | RecordSection, SleepSection, WeightCard, MenuLink, SheetLink, 체중·수면 날짜 목록 |
| 헤더 | `TabHeader`, `PageHeader`, `FormHeader`, `SheetHeader`, `OwnerBand`, `BottomTabBar` | 6개 화면의 뒤로 헤더, RecordFormScreen 헤더, 시트 헤더 |
| 배지 | `BleedingBadge`, `GuardianWrittenBadge`, `StatusChip`, `ChangedMark` | 같은 이름 + 복용 중단·비활성·복용 중·통증 칩 |
| 상태 | `EmptyState`, `Skeleton`, `ErrorRow`, `NotFound`, `FullScreenStatus` | EmptyBox·EmptyWithLink·NoMatch·TrendBody 빈 상태 등 8곳 |
| 겹치는 것 | `BottomSheet`, `ConfirmDialog`(+ 안내창), `Toast` | 같음 |
| 달력·그래프 | `MonthCalendar`, `PeriodCalendar`(주·월·년, 표시 점·물방울·●◐○), `LineChart` | 같음 |

## 클래스 바꾸기 표 (찾아 바꾸기용)

| v2 | v3 |
|---|---|
| `rounded-input` · `rounded-btn` · `rounded-tile` · `rounded-[14px]` | `rounded-control` |
| `rounded-[8px]` | `rounded-inner` |
| `border-[1.5px]` | `border-control` |
| `focus-within:border-sky-700 focus-within:ring-[3px] focus-within:ring-sky-100` | `focus-field` |
| `focus:border-sky-700 focus:ring-[3px] focus:ring-sky-100` (textarea·input 직접) | `focus-field` (감싼 칸에) |
| `focus-visible:ring-2 focus-visible:ring-sky-700 …` | `focus-ring` |
| `text-gray-450` · `placeholder` 색 | `text-gray-500` |
| `bg-gray-150` · `hover:bg-gray-150` · `disabled:bg-gray-150` | `bg-gray-200` … |
| `text-sky-300` | `text-sky-100` |
| `border-med-mid` | `border-med-border` |
| `shadow-toast` | `shadow-float` |
| `h-[25px]` | 지움 (`text-heading` 줄 높이) |
| 비선택 `border-gray-300`(타일·시간대) · `bg-gray-100`(척도·횟수·회차) | `border-control border-gray-400 bg-white` |
| 선택 `bg-ink text-white`(척도·횟수·간격·필터) | `border-control border-sky-700 bg-sky-100 font-bold text-ink` |