# PRD (MVP v0.2) — 필사코치 (Pilsa Coach)

- **버전**: v0.2 (확정 초안)
- **작성일**: 2026-12-28
- **플랫폼**: Android Tablet (Galaxy Tab + S Pen First, **세로(Portrait) 우선**)
- **관련 문서**:
  - [초기 기획 방향 (`01-product-direction.md`)](01-product-direction.md)
  - [MVP 상세 기술 설계서 (`03-tech-spec.md`)](03-tech-spec.md)

---

## 1. Product Vision & Target User

### Vision
종이 따라쓰기 책의 한계(고정된 두께·폰트, 피드백 부재, 작심삼일)를 넘어, **S펜으로 쓸수록 내 약점 한글 조합을 정확히 찾아내고 칭찬하며 키워주는 개인 맞춤형 손글씨·필사 트레이너**를 만든다.

### Primary Target User
- **갤럭시탭 + S펜 보유자** 중 글씨체를 단정하게 다듬고 싶거나 필사를 취미로 시작하고 싶은 **초보자**
- 종이 필사 책이나 굿노트 PDF 속지를 써봤지만 "그리는 느낌", "잘 쓰고 있는지 모르겠음", "며칠 못 가 포기함"을 경험한 사용자
- **1차 검증 사용자(도그푸딩)**: 프로젝트 기획자/개발자 본인

### 화면 방향 & 시각 톤 (MVP)
- **세로(Portrait) 고정/우선 최적화**: 11인치급 태블릿 세로(`~800×1280dp`) 기준 종이 필사 책 비율로 설계한다. *(가로(Landscape) 대응은 v0.2+)*
- **공책 종이 톤 라이트 테마 단일 집중**: 흰 종이 캔버스(`#FDFEFC`), 연한 초록 서피스(`#EFF5F1`), 먹색(`#1B1D1C`) 잉크, 인쇄 초록(`#1E5B49`) 포인트, 코치의 빨간 펜(`#B5371F`)을 사용한다. *(다크 테마는 v0.2+)*

---

## 2. 핵심 문제 ↔ 기능 매핑

| # | 사용자 페인포인트 | MVP 해결 기능 | 우선순위 |
| :-: | :--- | :--- | :-: |
| 1 | 인쇄 글씨와 펜 두께가 달라 **'그리는 느낌'** | **F1.** 온디바이스 실시간 중심선(스켈레톤) 1:1 두께 동기화 + 3칸 단계별 연습(가이드→페이드→빈 칸) + S펜 사이드 버튼 획 단위 지우개 | P0 |
| 2 | 내가 **원하는 글씨체(폰트)**로 연습 불가 | **F2.** SIL OFL 4종 내장 + 기기 내 개인 TTF/OTF 파일 로컬 불러오기(Android SAF) + 실시간 전환 | P0 |
| 3 | 초보자에게 **단계 · 할당량 · 줄맞춤 채점** 부재 | **F3.** 매일 믹스 루틴(숙련도 티어별 비중 자동 조절) + 5/10/15분 카드 세트 환산(당일 이어하기) + 줄노트 시각감 고정 칸 매핑 + 내 문장 직접 입력 | P0 |
| 4 | **`'가'`는 쉬운데 `'능'`은 어려움** — 조합별 약점 파악 불가 | **F4.** 한글 유니코드 6대 조합 구조 분해 + 획순 비강제 온디바이스 기하 5대 채점 + 약점 자동 처방 | P0 (Killer) |
| 5 | **칭찬 · 리액션 부재**로 작심삼일 | **F5.** 무음 시각 애니메이션 + 미세 햅틱, 구체적 지표 기반 칭찬, 스트릭, Day 1 진단 원본 비포/애프터 비교 | P1 |

---

## 3. 핵심 유저 플로우 & 화면 구성

```text
[온보딩 (3스텝)]
  목표 폰트 선택 → 하루 할당량(5/10/15분) → 초기 6대 조합 자력 진단(6글자: 가·고·과·달·능·관, ~1분)
        ↓
[홈 (Home)]
  오늘의 할당량 카드(진행률 / 당일 이어하기 Resume) / 연속 스트릭 / 가장 약한 조합 Top 2
  CTA: "오늘 연습 시작(또는 이어하기)"  |  보조 진입: "약점 조합 집중 연습" · "자유 연습(내 문장 입력)"
        ↓
[트레이닝 캔버스 (Practice Canvas — 세로 고정)]
  워밍업(선 긋기 2~3획) → 약점 글자(가로 3칸) → 약점 단어(고정 칸) → 짧은 문장(줄노트 고정 칸)
        ↓
[세션 리포트 (Session Report)]
  오늘 평균 점수 / 조합별 변화(+N점) / 구체적 칭찬 메시지 / Day 1 진단 원본 vs 오늘 글자 비교
        ↓
[약점 분석 & 성장 대시보드 (Analytics)]
  한글 6대 구조 히트맵 / 자음·모음·받침 취약 순위 / 폰트별 기록 / 연습 히스토리 / 약점 집중 바로가기
```

### 주요 화면 5종 (+ 자유 연습 · 설정)
1. **온보딩**: 최소 3스텝(목표 글씨체 선택 → 하루 시간 선택 → 초기 진단 6글자).
   - 초기 진단은 6대 구조당 대표 1글자(`가·고·과·달·능·관`)를 **'본보기는 칸 상단 외부, 필기 칸은 격자만 있는 빈 칸 자력 쓰기'**(~1분)로 수행한다.
   - 진단 결과로 초기 약점 Top 2를 도출하며, 이때의 필기 획은 **Day 1 비포/애프터 원본(`isBaseline = true`)**으로 영구 보존한다.
2. **홈**: 단일 주요 CTA(`오늘의 연습 시작` 또는 중간 이탈 시 `이어하기`) + 오늘의 믹스 루틴 미리보기 + 스트릭 배지 + 최근 약점 조합 요약 + 보조 진입점(`약점 조합 집중 연습`, `자유 연습`).
3. **트레이닝 캔버스 (세로 기준)**:
   - 상단 바: 진행 바, 현재 글자 구조 태그(예: `가로모음 + 받침`), 폰트 빠른 전환, 실행 취소/지우개/칸 비우기, 가이드 옵션(스켈레톤/원본 옅게 보기, 투명도 10~80%, 페이드), 펜 굵기·획 보정 슬라이더.
   - 중앙 필기 영역:
     - **한 글자 집중 모드(Level 1~2)**: 같은 글자 **가로 3칸 연속 배치** (`① 중심선 가이드` → `② 페이드 가이드` → `③ 빈 칸 자력 쓰기`, 11인치 세로 기준 한 칸 약 3.5~4cm).
     - **단어/문장 모드(Level 3~4)**: 내부 고정 글자 칸 그리드(한 줄 8~10칸). 문장 모드에서는 세로 구분선을 숨기고 베이스라인·중심선·미세 간격 눈금만 표시해 줄노트 시각감을 제공한다.
   - 하단 팜 레스트 & 액션 영역: 넉넉한 손목 여백을 두고, `이전 / 다음` 및 `채점하기` 버튼을 캔버스 바로 아래 안전 영역에 배치한다. 채점 직후 점수·1줄 팁·최약 지표 오버레이 하이라이트가 표시되며, **65점 미만**일 때는 `'한 번 더 써볼까요?'` 부드러운 재도전을 권유한다(항상 `다음` 가능).
4. **세션 리포트**: 무음 점수 카운트업 카드, 이전 기록 대비 성장 폭, 구체적 칭찬 1~2줄, Day 1 진단 원본 vs 오늘 글자 나란히 비교(벡터 리플레이).
5. **약점 분석 대시보드**: 한글 6대 조합 점수 막대/히트맵, 초성/중성/받침별 평균 점수 랭킹, `"이 조합만 바로 연습하기"` 버튼.
6. **자유 연습 & 설정**: 내 문장 직접 입력해 필사하기(로컬 비공개), 개인 TTF/OTF 폰트 불러오기(SAF), 개발/테스트용 손가락 필기 허용 토글, OFL 폰트 라이선스·출처 고지 화면.

---

## 4. MVP 기능 요구사항 상세

### F1. S펜 필기 캔버스 & '그리지 않고 쓰는' 가이드 시스템
- **저지연 입력 (`androidx.ink:ink-*:1.1.0-alpha14`)**: Wet Ink(`InProgressStrokes`) ↔ Dry Ink(`CanvasStrokeRenderer`) 2단계 렌더링 및 모션 예측 적용.
- **실시간 획 보정(Stroke Stabilization) & 커스텀 펜촉**: 공식 `BrushFamily.InputModel.SlidingWindowModel`로 0~100% 단계 조절을 제공해 유리 화면 위 떨림을 보정하고, `BrushBehavior`로 필압·기울기를 자연스럽게 반영한다.
- **팜 리젝션**: 기본 `TOOL_TYPE_STYLUS` 입력만 필기로 허용하며, 설정에 `'손가락 필기 허용(개발/테스트용)'` 토글을 둔다.
- **S펜 사이드 버튼 지우개**: 표준 Android `MotionEvent.BUTTON_STYLUS_PRIMARY` 홀드를 **획 단위 지우개(Stroke Eraser)**(`androidx.ink.geometry.Intersection.intersects`)로 매핑한다(삼성노트 동일 UX; Air Actions 제외).
- **펜 두께 1:1 동기화 & 실시간 중심선(스켈레톤) 가이드**:
  - 오프스크린 `256×256` 렌더링 → Zhang-Suen 세선화 → 잔가지 제거(Spur Pruning)로 중심선(스켈레톤)을 실시간 추출하고 메모리 LRU + 디스크에 캐시한다. *(Phase 2 채점 기준 데이터로 재사용)*
  - 스켈레톤 획 두께를 사용자 펜 굵기(dp/mm)와 **1:1 동기화** 렌더링한다.
  - `'원본 폰트 옅게 보기'` 전환 옵션, 가이드 투명도(10~80%), 첫 터치 시 서서히 옅어지는 페이드 모드를 제공한다.
- **단계별 3칸 연습 & 고정 칸 줄노트**:
  - 한 글자 집중(Level 1~2): 가로 3칸(`① 중심선 가이드 → ② 페이드 가이드 → ③ 빈 칸`)으로 따라쓰기에서 자력 쓰기로 자연스럽게 전환한다.
  - 단어·문장(Level 3~4): 내부적으로 한 줄 `8~10칸` 고정 글자 그리드를 사용해 ML 없이 획→글자를 100% 결정론적으로 매핑한다. 문장 모드는 세로 구분선을 숨기고 베이스라인·중심선·미세 간격 눈금만 표시한다.

### F2. 글씨체(폰트) 선택 & 개인 폰트 가져오기
- **SIL OFL 4종 내장** *(교보손글씨는 재배포 금지 조항으로 앱 내장에서 제외)*:
  1. **정자 명조**: `마루 부리 Regular` (11,172자 완비, 기본 폴백 폰트)
  2. **단정 펜글씨**: `나눔바른펜 Regular`
  3. **감성 손글씨**: `나눔손글씨 펜` *(클로바 나눔손글씨 계열 1종)*
  4. **깔끔한 민부리**: `고운돋움 Regular` (11,172자 완비)
- **개인 TTF/OTF 로컬 불러오기 (MVP 포함)**: Android SAF(`ACTION_OPEN_DOCUMENT`)로 기기 내 폰트를 선택해 앱 내부 private storage(`filesDir/user_fonts/`)에 복사·등록한다. 실시간 스켈레톤 엔진 덕분에 임의 폰트도 저작권 부담 없이 연습·채점할 수 있다.
- **미지원 글리프 폴백**: `Paint.hasGlyph()` 검사로 누락된 글자는 `마루 부리 Regular`로 자동 폴백한다.
- **라이선스 고지**: 설정 화면 내 내장 OFL 폰트 출처·라이선스 전문 고지 화면을 제공한다.

### F3. 일일 믹스 커리큘럼, 할당량 환산 & 콘텐츠
- **매일 믹스 루틴 (1세션 완결)**:
  - `Level 0 워밍업(선 긋기 2~3획)` → `약점 글자(3칸)` → `약점 단어(고정 칸)` → `짧은 문장(줄노트 고정 칸)` 흐름으로 한 세션을 완결한다.
  - 누적 세션 수와 EMA 평균 점수 기반 **숙련도 티어(초급 · 중급 · 심화)**에 따라 기초 글자 vs 문장 비중을 자동 조절한다.
  - 홈/대시보드에서 **`특정 약점 조합 집중 연습`** 및 **`자유 연습`** 진입점을 제공한다.
- **하루 할당량 환산 & 당일 이어하기**:
  - `5분 / 10분 / 15분`을 예상 분량 카드 세트로 환산한다(타이머 압박 없음; 세트 완료 시 오늘 할당량 완료 및 스트릭 인정, 실제 소요 시간은 참고 기록).
  - 세션 진행 상태를 Room에 카드 단위로 즉시 저장해 중간 이탈 시 당일 `이어하기(Resume)`를 지원한다.
  - 상세 티어별·할당량별 카드 수 표는 [`03-tech-spec.md` §7](03-tech-spec.md)에 정의한다.
- **콘텐츠 & 내 문장 직접 입력 (MVP 포함)**:
  - 내장 커리큘럼 팩: 자모·6대 조합 대표 글자·일상 약점 단어 + 퍼블릭 도메인 속담/전통 시조/고전 문장 **60~100줄**.
  - 자유 연습 내 **`내 문장 직접 입력해 필사하기(로컬 비공개)`**: 사용자가 원하는 문장을 입력하면 즉시 줄바꿈(한 줄 8~10칸) 및 실시간 스켈레톤/채점이 적용된다.

### F4. 온디바이스 채점 엔진 & 한글 조합별 약점 분석 (Killer Feature)

#### (1) 한글 유니코드 분해 및 6대 조합 구조 분류
완성형 한글 음절(`0xAC00` ~ `0xD7A3`)은 유니코드 수식으로 100% 정확하게 분해된다.

```text
sIndex    = codePoint - 0xAC00
choIndex  = sIndex / (21 * 28)          // 초성 19자
jungIndex = (sIndex % (21 * 28)) / 28   // 중성 21자
jongIndex = sIndex % 28                 // 종성 28자 (0 = 받침 없음)
```

| 구조 코드 | 이름 | 모음 유형 | 받침 유무 | 진단/예시 글자 |
| :--- | :--- | :--- | :-: | :--- |
| `S1_V_NO` | 세로모음 민글자 | 세로 (`ㅏ ㅑ ㅓ ㅕ ㅣ ㅐ ㅒ ㅔ ㅖ`) | X | **`가`**, `나`, `시` |
| `S2_H_NO` | 가로모음 민글자 | 가로 (`ㅗ ㅛ ㅜ ㅠ ㅡ`) | X | **`고`**, `누`, `므` |
| `S3_C_NO` | 복합모음 민글자 | 복합 (`ㅘ ㅙ ㅚ ㅝ ㅞ ㅟ ㅢ`) | X | **`과`**, `되`, `의` |
| `S4_V_YES` | 세로모음 + 받침 | 세로 | O | **`달`**, `간`, `빛` |
| `S5_H_YES` | 가로모음 + 받침 | 가로 | O | **`능`**, `몽`, `공` |
| `S6_C_YES` | 복합모음 + 받침 | 복합 | O | **`관`**, `밝`, `권` |

#### (2) 획순 비강제 온디바이스 기하 5대 지표 + 무효 입력 방어
성인 필체 자유도와 임의 TTF 폰트 지원을 위해 **획순은 강제하지 않고**, `Stroke` 좌표와 기준 스켈레톤/Distance Transform을 비교해 즉시 채점한다.
- **무효 입력 방어 (`Ink Length Ratio`)**: 사용자 총 획 길이 / 기준 스켈레톤 길이 비율이 `< 0.35` 또는 `> 2.5`일 때 감점/안내(`TOO_SHORT` / `TOO_DENSE`)한다.
- **5대 기하 지표 (가중 합산 0~100점, 상세 수식은 [`03-tech-spec.md` §6](03-tech-spec.md))**:
  1. **중심 · 줄맞춤 편차 (Alignment, 20%)**: 기준 무게중심(문장은 행 베이스라인 포함) 대비 위치 오차
  2. **크기 일관성 (Size & Proportion, 15%)**: 정규화 바운딩 박스 비율 오차 (문장 내 글자 간 크기 편차 포함)
  3. **형태 유사도 (Shape Similarity, 30%)**: 기준 스켈레톤 대비 **양방향 Chamfer 거리**
  4. **초·중·종성 영역 균형 (Zone Balance, 25%)**: `S1~S6` 구조별 **Reference-Relative Zone Balance** (임의 폰트 자동 적응)
  5. **기울기 안정성 (Tilt Stability, 10%)**: 수평·수직 기준축 대비 기울어짐 편차

#### (3) 점수 반영, 재도전 UX & 약점 처방
- **하드 블로킹 없음**: 채점 결과와 무관하게 항상 `다음`으로 진행할 수 있다.
- **③번 빈 칸 주 기준 반영**: 3칸 연습에서는 **③번 빈 칸(자력 쓰기)** 점수를 `HangulStat` EMA(`alpha = 0.25`)의 주 기준으로 반영한다. *(①·②번 칸 점수는 참고/전이도 지표로 `CharacterAttempt`에 저장)*
- **부드러운 재도전 권유**: `65점 미만`일 때만 `'한 번 더 써볼까요?'`를 부드럽게 권유하며, 가장 낮은 1개 지표 영역을 ③번 칸 위에 시각적 오버레이로 하이라이트하고 한 줄 팁(예: *"받침 `ㅇ`이 왼쪽으로 조금 치우쳤어요"*)을 보여준다.
- **약점 자동 처방**: 최근 시도 데이터 기준 점수가 낮은 상위 2개 구조/자모를 '현재 약점'으로 선정해 다음 세션 글자·단어 풀의 60~70% 비중으로 자동 편성한다.

### F5. 무음 리액션 · 칭찬 · 습관화 장치
- **무음 설계 (MVP 사운드 전면 제외)**: 채점·콤보·세션 완료 시 사운드 없이 **시각 애니메이션**(점수 카운트업, 콤보 배지, 지표 상승 칩)과 **미세 햅틱 피드백**(`HapticFeedbackType` / `VibrationEffect`)으로 조용하고 집중력 있는 경험을 제공한다.
- **구체적 칭찬 메시지**: 막연한 "잘했어요" 대신 실제 지표 변화를 언급한다.
  - 예: *"지난 세션보다 `능`의 가로·받침 균형이 +12점 올랐어요!"*
  - 예: *"오늘 `가로모음+받침` 조합에서 처음으로 80점을 넘겼어요."*
- **연속 출석 스트릭**: 하루 예상 분량 카드 세트를 완료하면 스트릭 +1.
- **비포/애프터 비교**: 온보딩 초기 진단 시 영구 저장한 **Day 1 원본(`isBaseline = true`)**과 오늘 기록을 `ink-storage` 벡터 데이터로 나란히 렌더링해 체감 성장을 시각화한다.

---

## 5. 기술 아키텍처 (MVP)

### 스택
- **언어 / UI**: Kotlin 2.x, Jetpack Compose + Material 3 (세로 우선, 라이트 종이 톤 단일)
- **필기 엔진**: Jetpack Ink API **`androidx.ink:ink-*:1.1.0-alpha14`** (`ink-authoring`, `ink-authoring-compose`, `ink-brush`, `ink-brush-compose`, `ink-geometry`, `ink-geometry-compose`, `ink-rendering`, `ink-storage`, `ink-strokes`)
- **로컬 DB / DI / 네비게이션**: Room (SQLite, KSP), Hilt, Navigation Compose, Coroutines / StateFlow
- **SDK 기준**: `minSdk = 29` (Android 10) / `targetSdk = 35` / `compileSdk = 35`

### 핵심 로컬 데이터 모델 요약
> 전체 ERD, 인덱스, BLOB 용량 예산 및 DAO 명세는 [상세 기술 설계서 (`03-tech-spec.md`) §8](03-tech-spec.md)을 따른다.

```kotlin
// 1. 폰트 프로필 (SIL OFL 4종 내장 + SAF 사용자 불러오기)
data class FontProfile(
    val id: String,
    val displayName: String,
    val storagePath: String,         // assets/fonts/... 또는 filesDir/user_fonts/...
    val licenseNote: String,
    val isUserImported: Boolean,
    val isSelected: Boolean
)

// 2. 연습 세션 (당일 이어하기 지원)
data class PracticeSession(
    val id: Long,
    val sessionType: String,         // DIAGNOSTIC, DAILY_MIX, WEAK_FOCUS, FREE_PRACTICE
    val status: String,              // IN_PROGRESS, COMPLETED, ABANDONED
    val targetMinutes: Int,          // 5, 10, 15
    val currentCardIndex: Int,       // 카드 단위 즉시 저장 (이어하기용)
    val totalCards: Int,
    val planJson: String,            // 고정 생성된 세션 카드 계획
    val fontId: String,
    val startedAt: Long,
    val completedAt: Long?,
    val elapsedMillis: Long,         // 참고 기록 (완료 조건 아님)
    val averageScore: Float?
)

// 3. 글자 단위 시도 기록 (ink-storage 바이너리 벡터 저장)
data class CharacterAttempt(
    val id: Long,
    val sessionId: Long,
    val targetChar: String,          // 예: "능"
    val cellStage: String,           // GUIDE, FADE, BLANK, WORD_CELL, SENTENCE_CELL, DIAGNOSTIC
    val isBaseline: Boolean,         // 온보딩 Day 1 진단 원본 영구 보존 여부
    val choIndex: Int,
    val jungIndex: Int,
    val jongIndex: Int,              // 0 = 받침 없음
    val structureType: String,       // S1_V_NO ~ S6_C_YES
    val strokesBlob: ByteArray,      // androidx.ink.storage 직렬화 StrokeInputBatch
    val scoreTotal: Float,
    val scoreAlignment: Float,
    val scoreSize: Float,
    val scoreSimilarity: Float,
    val scoreZoneBalance: Float,
    val scoreTilt: Float,
    val weakMetric: String?,         // 하이라이트 대상 최약 지표
    val tipCode: String?,            // 예: "JONG_SHIFT_LEFT"
    val createdAt: Long
)

// 4. 한글 구조/자모 누적 통계 (③번 빈 칸 / 자력 쓰기 주 기준 EMA)
data class HangulStat(
    val key: String,                 // 예: "STRUCT:S5_H_YES", "JONG:ㅇ"
    val attemptCount: Int,
    val emaScore: Float,
    val lastUpdatedAt: Long
)

// 5. 일일 스트릭
data class DailyStreak(
    val dateEpochDay: Long,          // PK
    val completedMinutes: Int,       // 환산 할당량
    val actualElapsedMillis: Long,
    val completedChars: Int,
    val goalMet: Boolean
)

// 6. 사용자 직접 입력 문장 (로컬 비공개)
data class CustomTextItem(
    val id: Long,
    val title: String,
    val content: String,
    val lastPracticedAt: Long?,
    val createdAt: Long
)
```

---

## 6. MVP Non-Goals (명시적 제외 범위)

초기 검증 속도를 지키기 위해 다음 항목은 MVP에서 제외한다.

- 서버 / 회원가입 / 로그인 / 클라우드 동기화
- 공개 커뮤니티 피드 및 타인 필사 공유
- iOS / iPadOS 및 웹 버전
- 클라우드 기반 또는 무거운 온디바이스 딥러닝(ML) 채점 모델
- 유료 구독 / 광고 / 결제 모듈
- 범용 PDF 불러오기·자유 필기·폴더 관리(굿노트 대체 기능)
- **가로(Landscape) 모드 및 다크 테마** *(v0.2+)*
- **사운드 / 필기 마찰음(ASMR)** *(MVP 무음 + 미세 햅틱 집중)*
- **획순(Stroke Order) 강제 채점** *(기하 5대 지표 + Ink Length Ratio로 대체)*
- **삼성 S펜 에어 액션(BLE)** *(표준 `BUTTON_STYLUS_PRIMARY` 지우개만 지원)*

---

## 7. 마일스톤 & 결정 완료 사항

### 마일스톤

| Phase | 목표 | 완료 기준 (Exit Criteria) |
| :--- | :--- | :--- |
| **Phase 0** | 경쟁 앱 벤치마킹 (병행 참고) | `달필`, `글씨 교정 AI 채점`, `채움펜`, `바른펜 2.0` 실사용 비교 메모 작성 |
| **Phase 1** | S펜 캔버스 · 스켈레톤 · 폰트 | 세로 고정 레이아웃, `androidx.ink 1.1.0-alpha14` 필기·`SlidingWindowModel` 획 보정, 실시간 스켈레톤 1:1 두께 동기화, 3칸 배치, OFL 4종 + SAF 폰트 불러오기, S펜 버튼 획 단위 지우개 동작 |
| **Phase 2** | 채점 & 약점 분석 엔진 | 유니코드 6대 구조 분해 + 기하 5대 지표·`InkLengthRatio` + ③번 빈 칸 EMA 누적 + 최약 지표 하이라이트 + 약점 대시보드 연동 |
| **Phase 3** | 커리큘럼 · 리액션 · 도그푸딩 | 6글자 온보딩 진단(`isBaseline`), 믹스 커리큘럼·이어하기, 내 문장 직접 입력, 무음+햅틱 리포트·Day 1 비교, **본인 2주 실사용 회고** |

### v0.1 오픈 이슈 해결 요약

| 기존 오픈 이슈 | 확정 결론 | 비고 |
| :--- | :--- | :--- |
| **폰트 임베딩 라이선스** | **SIL OFL 4종 내장 + 개인 TTF/OTF SAF 불러오기** | 교보손글씨는 재배포 금지로 제외. `마루 부리 Regular` 폴백 |
| **중심선(스켈레톤) 생성 방식** | **온디바이스 실시간 추출(256×256 Zhang-Suen + 잔가지 제거) + 2계층 캐시** | 모든 임의 폰트·11,172자 대응, Phase 2 채점 재사용 |
| **채점 정책 & 기준** | **획순 비강제 기하 5대 지표 + Ink Length Ratio**, ③번 빈 칸 주 기준, 65점 미만 부드러운 재도전 | 2주 도그푸딩 데이터로 가중치·점수 곡선 미세 캘리브레이션 예정 |
| **S펜 버튼 연동 여부** | **`BUTTON_STYLUS_PRIMARY` 홀드 = 획 단위 지우개** (삼성노트 동일 UX) | 에어 액션(BLE)은 제외 |

### 추후 미세 튜닝 항목 (구현 이후)
1. **채점 가중치·점수 매핑 곡선 캘리브레이션**: 본인 2주 도그푸딩 데이터를 바탕으로 폰트별 편차와 초보자 관대함 곡선을 조정한다.
2. **Phase 0 경쟁 앱 벤치마킹 메모**: 실사용 비교 중 발견되는 소소한 UX 개선점을 v0.2 백로그에 반영한다.

