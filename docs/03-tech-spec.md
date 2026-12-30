# MVP 상세 기술 설계서 (Tech Spec v1.0) — 필사코치 (Pilsa Coach)

- **버전**: v1.0
- **작성일**: 2026-12-28
- **대상 범위**: MVP (Phase 1 ~ Phase 3)
- **관련 문서**:
  - [초기 기획 방향 (`01-product-direction.md`)](01-product-direction.md)
  - [MVP 제품 요구사항 정의서 PRD v0.2 (`02-prd.md`)](02-prd.md)

---

## 1. 문서 개요 & 설계 원칙

본 문서는 `/grill-me` 인터뷰를 통해 확정된 16가지 MVP 설계 결정을 바탕으로, Phase 1~3 개발 시 추가 의사결정 없이 즉시 구현에 착수할 수 있도록 아키텍처·알고리즘·레이아웃·DB 스키마·화면 상태를 정의한다.

### 핵심 설계 원칙
1. **세로(Portrait) 고정 우선**: 11인치급 태블릿 세로(`~800×1280dp`) 종이 필사 책 비율을 기준으로 설계한다. (`android:screenOrientation="portrait"`, 가로 대응은 v0.2+)
2. **오프라인 퍼스트**: 네트워크·서버·외부 API 없이 모든 필기·스켈레톤 추출·채점·통계·로컬 문장 필사가 완결된다.
3. **결정론적 온디바이스 채점**: ML 모델이나 획순 강제 없이, 고정 칸 슬롯 매핑 + 기하 5대 지표 + Distance Transform 기반 양방향 Chamfer 거리로 즉시(< 20ms 목표) 채점한다.
4. **저지연 S펜 파이프라인**: `androidx.ink:1.1.0-alpha14`의 Wet/Dry 2단계 렌더링과 `SlidingWindowModel` 실시간 획 보정을 그대로 활용한다.
5. **무음 · 종이 감성 UX**: MVP 사운드는 전면 제외하고, 따뜻한 미색 종이 톤 + 시각 애니메이션 + 미세 햅틱 피드백에만 집중한다.

### UI 디자인 토큰 (MVP 라이트 테마 단일)

| 토큰 | 값 | 용도 |
| :--- | :--- | :--- |
| `CanvasPaper` | `#FDFEFC` | 필기 캔버스·앱 기본 배경 (흰 종이) |
| `SurfaceTint` | `#EFF5F1` | 도구 줄·카드 배경 |
| `SurfaceElevated` | `#FFFFFF` | 선택 칸·강조 카드 |
| `InkPrimary` | `#1B1D1C` | 본문·사용자 펜 잉크·**내가 고른 항목**의 테두리 |
| `TextMuted` | `#55605B` | 보조 설명 |
| `PrintGreen` | `#1E5B49` | **공책에 인쇄된 것**: 본보기·가이드·주요 버튼·진행 바, 좋은 점수 |
| `PrintLine` / `PrintLineFaint` | `#A9CDBF` / `#CFE3DA` | 칸 테두리·구분선 / 칸 안 보조선 |
| `PrintRule` / `PrintDot` | `#9CC6B6` / `#5F9E88` | 줄 노트의 선 / 점 노트의 점 |
| `DeskMat` | `#2F6554` | 설정을 열었을 때 줄어든 화면 뒤의 고무판 |
| `CoachRed` | `#B5371F` | **코치가 권하는 것**: 추천 표시·재도전 권유·최약 지표 |
| `Typography` | Gothic A1(UI) / 선택 폰트(본보기) / 나눔손글씨 펜(추천 표시) | UI 가독성과 연습 글씨체를 명확히 분리 |
| `Shape` | `4dp` | 버튼·카드·선택 칸 공통 모서리 |
| `GridBaseline` | `800×1280dp` (세로 기준) | 좌우 안전 여백 `40dp`, 콘텐츠 유효 폭 `720dp` |

---

## 2. 시스템 & 패키지 아키텍처

### 모듈 & 패키지 구조
MVP는 빌드 속도와 리팩토링 단순성을 위해 **단일 모듈(`:app`)** + **Clean Feature/Layer 패키지 분리**로 구성한다.

```text
app/src/main/java/com/pilsacoach/app/
├── PilsaCoachApp.kt              // @HiltAndroidApp
├── MainActivity.kt               // Portrait 고정, Edge-to-Edge, NavHost
├── di/                           // Hilt 모듈 (Database, Font, Scoring, Dispatchers)
├── core/
│   ├── ink/                      // BrushFactory, SlidingWindowModel, EraserHitTester, StrokeCodec
│   ├── font/                     // FontRepository, SafFontImporter, FallbackTypefaceResolver
│   ├── skeleton/                 // ZhangSuenThinning, SpurPruner, DistanceTransform, GlyphGuideCache
│   ├── hangul/                   // HangulDecomposer, StructureType, JamoTables
│   ├── scoring/                  // ScoringEngine, MetricsCalculator, TipGenerator, WeakOverlayBuilder
│   ├── curriculum/               // SessionPlanner, QuotaConfig, CorpusRepository, TextLineTokenizer
│   └── database/                 // PilsaDatabase, entities/, dao/, mappers/
└── ui/
    ├── theme/                    // Color, Type, Theme (따뜻한 종이 라이트 단일)
    ├── navigation/               // NavRoutes, PilsaNavHost
    ├── components/               // PracticeGrid, ScoreChip, BeforeAfterCanvas, HapticHelper
    ├── onboarding/               // 폰트 선택, 할당량, 6글자 자력 진단
    ├── home/                     // 할당량/이어하기 카드, 스트릭, 약점 Top 2, 보조 진입
    ├── practice/                 // 3칸 한 글자 / 단어·문장 줄노트 캔버스 + 채점 오버레이
    ├── report/                   // 세션 요약, 칭찬 문구, Day 1 vs 오늘 비교
    ├── analytics/                // 6대 구조 히트맵, 자모 취약 랭킹, 약점 집중 바로가기
    └── settings/                 // SAF 폰트 불러오기, 손가락 필기 토글, OFL 라이선스 고지
```

### Gradle / SDK 구성 & 의존성

| 항목 | 설정 값 |
| :--- | :--- |
| `compileSdk` / `targetSdk` | `35` |
| `minSdk` | `29` (Android 10, `androidx.ink` 및 갤럭시탭 S펜 호환) |
| 언어 / 컴파일러 | Kotlin 2.x, Java 17 bytecode, KSP |
| UI | Jetpack Compose BOM, Material 3, Navigation Compose |
| DI / 비동기 | Hilt, Kotlin Coroutines, StateFlow |
| 로컬 저장 | Room (SQLite, schema export 활성화), DataStore Preferences(펜 두께/보정/가이드 설정 등 경량 값) |
| 필기 엔진 | **`androidx.ink` `1.1.0-alpha14`** (아래 11개 아티팩트 + `input-motionprediction:1.0.1` 명시) |

```kotlin
// gradle/libs.versions.toml 기준
val inkVersion = "1.1.0-alpha14"

implementation("androidx.ink:ink-authoring:$inkVersion")
implementation("androidx.ink:ink-authoring-android:$inkVersion") // 누락 시 런타임 ClassNotFoundException
implementation("androidx.ink:ink-authoring-compose:$inkVersion")
implementation("androidx.ink:ink-brush:$inkVersion")
implementation("androidx.ink:ink-brush-compose:$inkVersion")
implementation("androidx.ink:ink-geometry:$inkVersion")
implementation("androidx.ink:ink-geometry-compose:$inkVersion")
implementation("androidx.ink:ink-nativeloader:$inkVersion")      // 누락 시 런타임 UnsatisfiedLinkError
implementation("androidx.ink:ink-rendering:$inkVersion")
implementation("androidx.ink:ink-storage:$inkVersion")
implementation("androidx.ink:ink-strokes:$inkVersion")
implementation("androidx.input:input-motionprediction:1.0.1")
```

> **주의**: `BrushFamily(...)` 프로그래밍 생성자, `BrushBehavior`, `BrushFamily.InputModel.SlidingWindowModel`은 `1.1.0-alpha03` 이상에서 공개 API로 승격되었으므로 `1.1.0-alpha14` 사용 시 `@OptIn` 없이 직접 사용한다.

---

## 3. Jetpack Ink (`androidx.ink 1.1.0-alpha14`) 필기 파이프라인

### 3.1 Wet Ink ↔ Dry Ink 2단계 수명주기
1. **Wet Ink (실시간 입력 중)**: `InProgressStrokes` (Compose)로 프론트 버퍼 렌더링 + 모션 예측을 적용해 수 ms대 지연을 유지한다.
2. **Dry Ink (획 확정 후)**: `onStrokesFinished` 콜백에서 전달받은 불변 `Stroke` 객체를 `PracticeCellState`의 해당 슬롯 목록에 추가하고, `CanvasStrokeRenderer`로 그린다.
3. **상태 분리**: 가이드(격자 + 스켈레톤) 레이어는 하단 `Canvas`에 두고, Dry Ink 레이어와 Wet Ink 레이어를 그 위에 분리 배치하여 획을 쓸 때마다 가이드가 재계산되지 않게 한다.

### 3.2 `BrushFamily` & 실시간 획 보정(`SlidingWindowModel`)
수동 `quadTo`/`cubicTo` 베지어 보정이나 터치 리스너 내 수동 두께 스케일링을 금지하고, `androidx.ink` 공식 브러시 모델을 사용한다.

- **팁(`BrushTip`) & 동적 동작(`BrushBehavior`)**:
  - 기본 먹색 펜: 원형/약간 둥근 `BrushTip(scaleX = 1f, scaleY = 1f, cornerRounding = 1f)`
  - 필압 매핑: `SourceNode(Source.NORMALIZED_PRESSURE)` → `ResponseNode` → `TargetNode(Target.SIZE_MULTIPLIER)` (범위 `0.70f .. 1.25f`, 미세한 펜글씨 강약 표현)
  - 기울기 매핑: `SourceNode(Source.TILT_IN_RADIANS)` → `DampingNode` → `TargetNode(Target.SIZE_MULTIPLIER)` (미세 반영, 과도한 캘리그래피 변형 억제)
- **실시간 획 보정 슬라이더(0~100% → `SlidingWindowModel`)**:
  - 사용자 설정 `stabilization: Float` (`0f..1f`)를 `BrushFamily.InputModel.SlidingWindowModel` 윈도우 시간/샘플 파라미터로 선형 매핑한다.
  - `0%` → 최소 스무딩(원본 필기 반응 최우선, 예: `windowDurationMillis = 0L` 또는 기본 `NaiveModel` 수준).
  - `100%` → 유리 화면 떨림을 매끄럽게 잡되 지연 체감을 억제한 상한값(예: `windowDurationMillis = 36L`, `upsamplingFrequencyHz` 기본값 — Phase 1 실기기 테스트에서 튜닝).
  - 슬라이더 변경 시 새 `BrushFamily`를 생성해 다음 획부터 즉시 적용한다.

### 3.3 팜 리젝션 (Palm Rejection)
```kotlin
fun isAllowedDrawingInput(event: MotionEvent, pointerIndex: Int, allowFingerForTesting: Boolean): Boolean {
    return when (event.getToolType(pointerIndex)) {
        MotionEvent.TOOL_TYPE_STYLUS,
        MotionEvent.TOOL_TYPE_ERASER -> true
        MotionEvent.TOOL_TYPE_FINGER -> allowFingerForTesting
        else -> false
    }
}
```
- 기본값은 `allowFingerForTesting = false`(S펜 전용).
- 설정의 `'손가락 필기 허용(개발/테스트용)'` 토글 활성화 시에만 손가락 입력을 허용한다.

### 3.4 S펜 사이드 버튼 획 단위 지우개 상태 머신
표준 Android `MotionEvent`만 사용하며 삼성 전용 BLE/Air Actions SDK에 의존하지 않는다.

- **트리거 조건**:
  - `(event.buttonState and MotionEvent.BUTTON_STYLUS_PRIMARY) != 0` (S펜 사이드 버튼 홀드)
  - 또는 `event.getToolType(pointerIndex) == MotionEvent.TOOL_TYPE_ERASER`
- **상태 전이**:
  1. `DRAWING` → `ACTION_DOWN` 또는 `ACTION_MOVE`에서 지우개 조건 감지 → 현재 진행 중인 Wet Ink가 있다면 `cancelStroke()`로 즉시 취소하고 `ERASING` 상태로 전환.
  2. `ERASING` → 포인터 이동 경로의 작은 원형/선분 브러시(`radius = eraserRadiusPx`)와 각 확정 `Stroke.shape`를 `androidx.ink.geometry.Intersection.intersects`로 판정해 교차하는 `Stroke`를 **획 단위로 즉시 삭제** + 미세 햅틱 1회(`TextHandleMove` 또는 약한 tick).
  3. 삭제 이력은 슬롯별 Undo 스택(`EraseStrokeAction`)에 푸시되어 `실행 취소`로 복원 가능하다.
  4. `ACTION_UP` / `ACTION_CANCEL` 또는 버튼 해제 시 `DRAWING` 상태로 복귀.

### 3.5 스트로크 저장 포맷 (`androidx.ink:ink-storage`) & 정규화
- `strokesJson: String` 대신 **`androidx.ink.storage` 바이너리 인코딩**으로 `StrokeInputBatch`를 직렬화하여 Room `BLOB`(`strokesBlob: ByteArray`)에 저장한다.
- **좌표 정규화 규칙**:
  - 저장 및 채점 전, 각 `Stroke`의 좌표를 해당 **필기 칸(`CellSlot.rectInCanvas`) 기준 로컬 정규화 좌표 `[0f, 1f] × [0f, 1f]`**로 변환한다.
  - 이를 통해 기기 해상도나 추후 칸 크기가 달라져도 Day 1 진단 원본 vs 오늘 기록을 동일 스케일로 무손실 벡터 리플레이할 수 있다.
  - `BrushFamily` 식별자/두께(`brushSizeRatio`, 칸 폭 대비 비율)를 메타데이터로 함께 유지한다(필요 시 `strokesBlob` 헤더 또는 별도 컬럼).

---

## 4. 폰트 관리 & 온디바이스 스켈레톤(중심선) 엔진

### 4.1 내장 폰트 (SIL OFL 4종) & 개인 TTF/OTF 불러오기

> **라이선스 원칙**: `교보손글씨`는 재배포 금지 조항으로 앱 내장에서 제외한다. 모든 내장 폰트는 앱 번들링·수정/윤곽 추출이 허용된 SIL OFL 계열로 구성하며, 설정 화면에 출처 및 OFL 라이선스 전문을 고지한다.

| `fontId` | 표시 이름 | 파일 위치 | 역할 / 특징 |
| :--- | :--- | :--- | :--- |
| `maruburi_regular` | 마루 부리 | `assets/fonts/MaruBuri-Regular.ttf` | 정자 명조, **11,172자 지원**, 기본 폴백 폰트 |
| `nanum_barunpen_regular` | 나눔바른펜 | `assets/fonts/NanumBarunpenR.ttf` | 단정 펜글씨 (초보자 입문 추천) |
| `nanum_handwriting_pen` | 나눔손글씨 펜 | `assets/fonts/NanumPenScript-Regular.ttf` | 감성 손글씨 (클로바/나눔손글씨 계열 1종) |
| `gowun_dodum_regular` | 고운돋움 | `assets/fonts/GowunDodum-Regular.ttf` | 깔끔한 민부리, **11,172자 지원** |
| `user_<uuid>` | 사용자 폰트명 | `filesDir/user_fonts/<uuid>.(ttf\|otf)` | SAF로 가져온 로컬 전용 폰트 (`isUserImported = true`) |

- **개인 폰트 불러오기(SAF) 흐름**:
  1. `Intent(Intent.ACTION_OPEN_DOCUMENT)` (MIME: `font/ttf`, `font/otf`, `application/x-font-ttf`, `application/octet-stream` 확장자 검증).
  2. 선택한 URI 스트림을 `filesDir/user_fonts/<uuid>.ttf`(또는 `.otf`)로 복사한다. (파일 크기 상한 예: 30MB)
  3. `Typeface.createFromFile(file)` 로드 성공 여부 및 `Paint.hasGlyph("가")` 최소 검증 실패 시 파일을 삭제하고 안내 토스트를 띄운다.
  4. 성공 시 `FontProfileEntity(isUserImported = true)` 저장.
- **미지원 글리프 폴백**:
  - 특정 폰트가 대상 음절(`targetChar`)에 대해 `Paint.hasGlyph(targetChar) == false`이면, 해당 글자 렌더링 및 스켈레톤 추출 시 **`maruburi_regular`**로 자동 폴백하고 캔버스 태그에 작은 `"기본체 대체"` 힌트를 표시한다.

### 4.2 실시간 스켈레톤(중심선) 추출 파이프라인
`Dispatchers.Default` 백그라운드에서 실행되며, **현재 카드 표시 시 다음 1~2개 카드의 글자를 미리 프리페치(Prefetch)**한다.

```text
[1. 오프스크린 렌더 (256×256)]
  대상 글리프를 중앙 정렬·여백 패딩 12%로 Bitmap(ALPHA_8)에 그린다.
        ↓
[2. 이진화 (Threshold)]
  alpha > 110 → foreground(1), 나머지 background(0).
  (가느다란 폰트 획이 끊기지 않도록 필요 시 1px 팽창 후 처리 여부 PoC 검증)
        ↓
[3. Zhang-Suen 세선화 (Thinning)]
  Step 1 / Step 2 반복 → 변화 없을 때까지 1px 중심선 마스크 생성.
        ↓
[4. Spur Pruning (잔가지 제거)]
  분기점(8-이웃 수 >= 3)에서 뻗어나온 끝가지 중 길이 < 7px인 노이즈 가지를 반복 제거.
        ↓
[5. 폴리라인 추출 & 정규화]
  연결 성분을 추적해 [0, 1]×[0, 1] 정규화 폴리라인 목록(List<List<PointF>>)으로 변환
  + 선택적 RDP 단순화(epsilon = 0.004)로 렌더링·채점 포인트 수 최적화.
        ↓
[6. Distance Transform (DT) 사전 계산]
  128×128 (또는 256×256) 해상도에서 스켈레톤 픽셀까지의 2-pass Chamfer/Euclidean DT 배열 생성
  → Phase 2 채점 시 O(1) 룩업으로 양방향 Chamfer 거리를 계산한다.
```

- **산출물 (`GlyphGuideData`)**:
  - `polylines`: 정규화된 중심선 좌표 리스트 (렌더링 + `refToUser` 방향 Chamfer 거리 샘플)
  - `totalRefLength`: 정규화 기준 총 획 길이 (`InkLengthRatio` 분모)
  - `centroid`: 기준 잉크 무게중심 `(cx, cy)`
  - `bounds`: 기준 바운딩 박스 `(left, top, right, bottom)`
  - `zoneRatios`: `S1~S6` 구조별 기준 영역 잉크 비율 배열 (`Reference-Relative Zone Balance`)
  - `distanceField`: `ShortArray` 또는 `FloatArray` (DT 룩업 테이블, 128×128 기준 32KB)
- **2계층 캐시**:
  - **L1 (메모리)**: `LruCache<GlyphCacheKey(fontId, codePoint), GlyphGuideData>` (최대 약 200글자 ≈ ~8~12MB)
  - **L2 (디스크)**: `cacheDir/skeletons/{fontId}/{codePoint}.bin` (알고리즘 버전 헤더 포함; 앱 업데이트로 `SKELETON_ALGO_VERSION` 증가 시 자동 무효화)

### 4.3 펜 두께 1:1 동기화 & 가이드 렌더링
- **두께 동기화**: 현재 사용자 펜 크기 `brushSizePx`를 스켈레톤 `Path` 스트로크의 `strokeWidth`에 **1:1 동일 값**으로 적용한다(`StrokeCap.Round`, `StrokeJoin.Round`).
- **보기 모드 전환**:
  - `SKELETON` (기본): 추출된 중심선 폴리라인을 사용자 펜 두께와 동일하게 표시
  - `ORIGINAL_FAINT`: 원본 TTF 글리프를 연하게 표시 (얇은 펜글씨 폰트나 비교 감상용)
- **투명도**: 사용자 슬라이더 `20% ~ 90%` (기본값 `50%`).
- **페이드 모드 (On/Off)**:
  - 3칸 연습의 **②번 칸**은 페이드 모드가 기본 활성이다.
  - 해당 칸에 첫 `ACTION_DOWN`이 감지되면 `animateFloatAsState`로 가이드 알파가 약 `600ms` 동안 `targetAlpha → 0.06f`(거의 보이지 않는 잔상)로 서서히 감쇠한다. 칸을 비우면 다시 원래 알파로 복원된다.

---

## 5. 세로(Portrait) 캔버스 레이아웃 & 고정 칸 매핑 명세

11인치급 태블릿 세로(`800×1280dp`, 좌우 여백 `40dp` → 유효 폭 `720dp`) 기준 레이아웃이다.

### 5.1 상단 · 하단 공통 프레임
- **상단 툴바 (~64dp)**: 뒤로가기, 세션 진행 바, 구조 태그 칩(예: `S5 · 가로모음+받침`), 폰트 빠른 전환 드롭다운.
- **보조 컨트롤 바 (~56dp)**: 실행 취소, 지우개 토글(버튼 홀드 외에도 보조 제공), 현재 칸/전체 비우기, 펜 굵기 슬라이더, 획 보정(0~100%) 팝오버, 가이드 설정 팝오버(스켈레톤/원본, 투명도, 페이드).
- **중앙 필기 영역**: 아래 3가지 모드 중 하나 렌더링.
- **액션 바 (~64dp)**: `이전` | `채점하기` (또는 채점 후 `다시 쓰기` / `다음`).
- **하단 팜 레스트 여백 (최소 ~180~260dp)**: S펜 필기 시 손바닥이 화면 아래에 편안히 놓이도록 비워 두며, 오터치 방지를 위해 팜 레스트 영역에는 클릭 가능한 버튼을 두지 않는다.

### 5.2 모드별 칸 규격

#### (A) Level 0 워밍업 모드
- 카드당 1개의 넓은 캔버스(예: `720×340dp`) 위에 가로선/세로선/대각선/동그라미 중심선 2~3획을 배치.
- 완료 시 채점 점수 없이 선 직진성/안정성 간단 배지만 표시하고 다음으로 넘어간다.

#### (B) Level 1~2 한 글자 집중 모드 (가로 3칸)
- 유효 폭 `720dp` = `칸 224dp × 3 + 간격 16dp × 2` → **한 칸 약 3.5~4cm 정사각(`224×224dp`)**.
- 칸 상단 외부에 해당 글자의 깔끔한 본보기 미리보기 + 라벨 표시:
  - **①번 칸 (`GUIDE`)**: 중심선 가이드 항상 유지 (펜 두께 1:1 동기화)
  - **②번 칸 (`FADE`)**: 첫 터치 후 가이드가 서서히 옅어짐 (페이드 모드)
  - **③번 칸 (`BLANK`)**: 4분할/9분할 격자만 표시 (자력 쓰기, **약점 통계 EMA 주 기준**)
- 격자 옵션: 4분할 십자선(기본) / 9분할 원고지 보조선.
- 채점 시 최약 지표 오버레이는 **③번 칸** 위에 표시한다.

#### (C) Level 3 단어 & Level 4 문장 모드 (고정 칸 그리드)
- 한 줄 최대 **8~10칸** (예: 유효 폭 `720dp` 기준 8칸 = `84dp`/칸, 9칸 = `74dp`/칸, 10칸 = `66dp`/칸; 세로 간격 여유 확보).
- **단어 모드**: 2~5글자 단어를 행 중앙에 정렬하고 칸 테두리를 옅게 표시한다.
- **문장 모드**: 내부적으로는 동일한 `CellSlot` 고정 칸을 유지하되, **세로 구분선을 숨기고 베이스라인 · 중심선 · 미세 간격 눈금만 표시**해 줄노트 시각감을 제공한다. (최대 2~3줄)
- **획 → 글자 결정론적 매핑 (`CellSlot`)**:
  ```kotlin
  data class CellSlot(
      val index: Int,
      val row: Int,
      val col: Int,
      val targetChar: Char,      // 공백(' ')은 채점 대상 제외
      val rectInCanvas: RectF
  )
  ```
  - 각 확정 `Stroke`의 바운딩 박스 중심점 `(cx, cy)`가 속한 `CellSlot`에 1차 매핑한다.
  - 중심점이 칸 경계 여백에 걸친 경우, `Stroke` 바운딩 박스와 겹치는 면적(`overlapArea`)이 가장 큰 슬롯을 선택한다(공백 슬롯은 건너뛴다).

---

## 6. 온디바이스 채점 엔진 & 6대 조합 약점 분석 명세

### 6.1 한글 유니코드 분해 & 6대 구조 분류 (`core/hangul`)
대상 문자가 완성형 한글(`0xAC00..0xD7A3`)일 때 아래 수식으로 분해한다.

```kotlin
val sIndex = codePoint - 0xAC00
val choIndex = sIndex / (21 * 28)          // 0..18
val jungIndex = (sIndex % (21 * 28)) / 28  // 0..20
val jongIndex = sIndex % 28                // 0..27 (0 = 받침 없음)
```

- **중성(`jungIndex`) 유형 분류**:
  - **세로(V)**: `ㅏ(0), ㅐ(1), ㅑ(2), ㅒ(3), ㅓ(4), ㅔ(5), ㅕ(6), ㅖ(7), ㅣ(20)`
  - **가로(H)**: `ㅗ(8), ㅛ(12), ㅜ(13), ㅠ(17), ㅡ(18)`
  - **복합(C)**: `ㅘ(9), ㅙ(10), ㅚ(11), ㅝ(14), ㅞ(15), ㅟ(16), ㅢ(19)`
- **6대 구조 매핑**:
  - 받침 없음(`jongIndex == 0`): V→`S1_V_NO`, H→`S2_H_NO`, C→`S3_C_NO`
  - 받침 있음(`jongIndex > 0`): V→`S4_V_YES`, H→`S5_H_YES`, C→`S6_C_YES`

*(비한글 문자나 구두점은 채점에서 제외하고 표시용으로만 유지한다.)*

### 6.2 무효 입력 방어 (`Ink Length Ratio`)
채점 시작 전 아래 가드를 통과해야 5대 지표 채점을 수행한다.
- `strokes.isEmpty()` → 미작성 안내 (`EMPTY_CELL`, 채점 차단 없이 `"글자를 먼저 써주세요"` 토스트).
- `inkLengthRatio = userTotalStrokeLength / refSkeletonLength`
  - `< 0.35f` → **`TOO_SHORT`** (점 찍기·획 누락 방어): 형태 유사도 상한 캡 적용 + `"획이 아직 많이 짧아요"` 팁 반환.
  - `> 2.50f` → **`TOO_DENSE`** (낙서·과도한 덧칠 방어): 형태 유사도 상한 캡 적용 + `"획이 많아요. 한 번씩만 가볍게 써보세요"` 팁 반환.

### 6.3 기하 5대 지표 수식 & 가중치
사용자 획 좌표는 모두 정규화 칸 `[0, 1] × [0, 1]`에서 일정 간격(예: `0.015f`)으로 리샘플링한 포인트 집합 `U`로 변환해 계산한다. 모든 원시 오차 `e`는 초보자 친화 소프트 매핑 곡선(예: `100 * exp(-k * max(0, e - freeMargin)^p)`, 범위 `0..100`)으로 점수화한다.

| 지표 | 가중치 | 계산 방식 |
| :--- | :-: | :--- |
| **Alignment (중심·줄맞춤)** | `0.20` | 사용자 잉크 무게중심 `(ux, uy)` vs 기준 `centroid (rx, ry)` 유클리드 거리. 문장 모드에서는 행 베이스라인 대비 하단 편차를 `30%` 가중 합산 |
| **Size & Proportion (크기·비율)** | `0.15` | 정규화 바운딩 박스 폭·높이 차이 및 `abs(log(userAspect / refAspect))`. 문장 모드에서는 행 내 글자 높이 분산 페널티 가산 |
| **Shape Similarity (형태 유사도)** | `0.30` | 무게중심·스케일을 약보정(예: 0.8~1.2x 클램프)한 뒤 **양방향 Chamfer 거리** 계산: `0.5 * mean(d(u, R)) + 0.5 * mean(d(r, U))`. `d(u, R)`은 사전 계산된 `distanceField` 룩업으로 < 5ms 계산 |
| **Zone Balance (영역 균형)** | `0.25` | **Reference-Relative Zone Balance** — 아래 §6.4 구조별 영역에 대해 기준 잉크 비율 `R_z` vs 사용자 잉크 비율 `U_z`의 L1 편차 `sum(|U_z - R_z|) / 2`로 계산(임의 TTF 폰트 자동 적응) |
| **Tilt Stability (기울기 안정성)** | `0.10` | 주요 수평/수직 직선 세그먼트(길이가 일정 이상이고 기준축 ±25° 이내)의 기준축(0°, 90°) 대비 가중 평균 각도 편차 |

- **총점**: `scoreTotal = 0.20*Align + 0.15*Size + 0.30*Shape + 0.25*Zone + 0.10*Tilt` (무효 입력 캡 적용 후 `0..100` 클램프).
- **문장 모드 집계**: 개별 글자 총점 평균에 문장 전체 `LineAlignment`(베이스라인 편차)와 `SizeConsistency`(글자 크기 일관성)를 리포트 부가 지표로 함께 노출한다.

### 6.4 `S1~S6` Reference-Relative Zone Balance 영역 분할
기준 폰트 자체의 자형 특성(예: 민글자 vs 받침 글자, 장식적 손글씨)을 존중하기 위해 고정 비율 대신 **기준 폰트 스켈레톤의 실제 영역별 점유 비율 `R_z`**를 기준으로 삼는다.

| 구조 코드 | 영역 분할 (정규화 `[0,1]×[0,1]`) | 대표 체크 포인트 |
| :--- | :--- | :--- |
| `S1_V_NO` | 좌 / 우 (2분할, `x = 0.5`) | 초성(좌) ↔ 세로모음(우) 균형 |
| `S2_H_NO` | 상 / 하 (2분할, `y = 0.5`) | 초성(상) ↔ 가로모음(하) 균형 |
| `S3_C_NO` | 2×2 (4분할) | 좌상 초성 · 하단 가로모음 · 우측 세로모음 균형 |
| `S4_V_YES` | 좌상 / 우상 / 하 (3분할, 상단 `y<0.6`, 하단 `y>=0.6`) | 초성·세로모음 대비 받침 영역 크기/치우침 |
| `S5_H_YES` | 상 / 중 / 하 (3분할, `y=0.36`, `y=0.66`) | **`능` 등**: 초성·가로모음·받침 3단 수직 균형 |
| `S6_C_YES` | 좌상 / 우상 / 좌하 / 우하 (2×2) 또는 상2/중/하 | 복합모음 + 받침 과밀/치우침 |

*(분할 경계 비율은 2주 도그푸딩 캘리브레이션에서 미세 조정 가능한 상수 테이블로 관리한다.)*

### 6.5 3칸 점수 반영, 재도전 권유 & 최약 지표 하이라이트
- **EMA 반영 규칙**:
  - `HangulStat` EMA(`alpha = 0.25`, `newEma = 0.75 * old + 0.25 * score`)는 **`BLANK`(3칸 중 ③번 빈 칸)**, **`WORD_CELL`**, **`SENTENCE_CELL`**, **`DIAGNOSTIC`** 시도에만 반영한다.
  - `GUIDE`(①번 칸)와 `FADE`(②번 칸)는 `CharacterAttempt`에 기록하되 EMA에는 반영하지 않으며, 추후 *가이드 의존도 / 전이도* 참고 지표로 활용한다.
  - 갱신 키: `STRUCT:<structureType>`, `CHO:<자모>`, `JUNG:<자모>`, `JONG:<자모>`(받침 있을 때만).
- **피드백 & 오버레이 생성 (`WeakOverlayBuilder`)**:
  - `scoreTotal < 65f`일 때 `shouldSuggestRetry = true` → 부드러운 권유 배너(`"한 번 더 써볼까요?"`) 표시. `다음` 버튼은 항상 활성화(하드 블로킹 없음).
  - 가장 점수가 낮은 지표 1개(`weakMetric`)에 대해 `TipCode`와 한국어 1줄 팁, ③번 칸 위 시각적 오버레이를 생성한다:
    - `ZONE_BALANCE` → `|U_z - R_z|`가 가장 큰 영역 사각형을 연한 빨간색(`ScoreWarn` 알파 18%)으로 `ZoneHighlightRect` 표시
    - `ALIGNMENT` → 사용자 무게중심에서 기준 무게중심으로 향하는 점선 `CentroidArrow`
    - `SIZE` → 기준 바운딩 박스 vs 사용자 바운딩 박스 비교 점선 사각형
    - `SHAPE` → 기준 스켈레톤 중 사용자와 가장 먼 구간(상위 20% 오차 포인트)을 연한 앰버색 점으로 강조
    - `TILT` → 기준 수평/수직축 대비 기울어진 보조선(`TiltAxisLine`)

---

## 7. 커리큘럼, 할당량 환산, 온보딩 진단 & 콘텐츠 명세

### 7.1 온보딩 초기 6글자 진단 (`DIAGNOSTIC`)
- 순서: ① 목표 폰트 선택 → ② 하루 할당량(5/10/15분) 선택 → ③ 초기 진단.
- 진단 글자 6자(6대 구조 각 1자): **`가` (`S1`) · `고` (`S2`) · `과` (`S3`) · `달` (`S4`) · `능` (`S5`) · `관` (`S6`)**.
- UI: 본보기 글자는 필기 칸 **상단 외부**에만 보여주고, 필기 칸은 격자만 있는 **빈 칸 자력 쓰기**로 진행한다(~1분).
- 결과 저장: 6건 모두 `isBaseline = true`, `cellStage = "DIAGNOSTIC"`으로 영구 보존하며 초기 `HangulStat` 시드 및 초기 약점 Top 2를 즉시 도출한다.

### 7.2 숙련도 티어 & 하루 할당량 카드 세트 환산표
타이머 압박 없이 예상 분량 **카드 세트** 완료 시 당일 할당량 완료 및 스트릭 +1을 인정한다. (실제 소요 시간 `elapsedMillis`는 참고용 기록)

**숙련도 티어 판정 (자동)**:
- `BEGINNER` (초급): 기본 시작 티어
- `INTERMEDIATE` (중급): 완료 세션 `≥ 5` AND 최근 30글자 평균 `≥ 72점`
- `ADVANCED` (심화): 완료 세션 `≥ 15` AND 최근 50글자 평균 `≥ 82점`

**할당량 × 티어별 카드 구성**:

| 하루 할당량 | 티어 | 워밍업 (선) | 약점 글자 (3칸) | 약점 단어 (칸) | 짧은 문장 (줄노트) |
| :--- | :--- | :-: | :-: | :-: | :-: |
| **5분** | 초급 | 1카드 (2획) | 3자 | 1단어 | 1줄 |
| **5분** | 중급 | 1카드 (2획) | 2자 | 1단어 | 1줄 |
| **5분** | 심화 | 1카드 (2획) | 1자 | 1단어 | 2줄 |
| **10분** | 초급 | 1카드 (3획) | 6자 | 2단어 | 1줄 |
| **10분** | 중급 | 1카드 (3획) | 4자 | 2단어 | 2줄 |
| **10분** | 심화 | 1카드 (3획) | 2자 | 2단어 | 3줄 |
| **15분** | 초급 | 1카드 (3획) | 8자 | 3단어 | 2줄 |
| **15분** | 중급 | 1카드 (3획) | 6자 | 3단어 | 3줄 |
| **15분** | 심화 | 1카드 (3획) | 3자 | 3단어 | 4줄 |

### 7.3 약점 Top 2 처방 알고리즘 (`SessionPlanner`)
1. `attemptCount < 3`인 구조가 있다면 해당 미탐색 구조를 우선 배치해 데이터 공백을 메운다.
2. 모든 구조가 최소 시도 기준을 충족하면 `STRUCT:*` EMA 점수가 가장 낮은 **상위 2개 구조**를 약점 Top 2로 선정한다.
3. 세션 내 약점 글자·단어 풀의 **60~70%**를 약점 Top 2(및 취약 자모 Top 2 포함)에서 추출하고, **30~40%**는 나머지 구조에서 균형 유지 및 성취감 확인용으로 추출한다.
4. 직전 세션과 동일한 글자가 과도하게 반복되지 않도록 최근 2세션 내 출제 글자는 우선순위를 낮춘다.

### 7.4 번들 커리큘럼 JSON & 내 문장 직접 입력 토크나이저
- **번들 위치**: `app/src/main/assets/corpus/`
  - `chars_by_structure.json`: `S1_V_NO ~ S6_C_YES`별 대표 연습 글자 풀 (각 20~40자, 총 ~180자)
  - `words.json`: 일상 약점 단어 풀 (`word`, `structures[]`, `difficulty`)
  - `sentences.json`: 퍼블릭 도메인 속담·전통 시조·저작권 만료 고전 문장 **60~100줄** (`id`, `text`, `source`, `category`)
- **사용자 직접 입력 문장 (`CustomTextItem`) 줄바꿈 토크나이저**:
  1. 개행·연속 공백을 정규화한다.
  2. 한 줄 최대 `maxCols = 9`(설정 기본값, 허용 범위 `8..10`) 기준으로 어절 단위 줄바꿈(Word wrap)을 우선 시도한다.
  3. 한 어절이 `maxCols`를 초과하면 글자 단위로 강제 분할한다.
  4. 구두점(`,`, `.`, `!`, `?`)은 직전 글자 칸과 같은 행 끝에 배치하되 채점 대상에서 제외한다.

---

## 8. Room 로컬 데이터베이스 스키마

### 8.1 ERD 개요
```mermaid
erDiagram
    FontProfile ||--o{ PracticeSession : "uses"
    PracticeSession ||--o{ CharacterAttempt : "contains"
    CustomTextItem ||--o{ PracticeSession : "optional source"
```
*(`HangulStat`은 `key` 기반 집계 테이블, `DailyStreak`은 `dateEpochDay` PK 일별 기록 테이블로 독립 유지한다.)*

### 8.2 Entities & 주요 인덱스

| 테이블명 | PK | 주요 컬럼 | 인덱스 |
| :--- | :--- | :--- | :--- |
| `font_profiles` | `id: String` | `displayName`, `storagePath`, `licenseNote`, `isUserImported: Boolean`, `isSelected: Boolean`, `createdAt: Long` | `isSelected` |
| `practice_sessions` | `id: Long (auto)` | `sessionType`, `status` (`IN_PROGRESS`\|`COMPLETED`\|`ABANDONED`), `targetMinutes`, `currentCardIndex`, `totalCards`, `planJson`, `fontId`, `customTextId: Long?`, `startedAt`, `completedAt: Long?`, `elapsedMillis`, `averageScore: Float?` | `(status, startedAt)` (이어하기 조회용) |
| `character_attempts` | `id: Long (auto)` | `sessionId`, `cardIndex`, `slotIndex`, `targetChar`, `cellStage`, `isBaseline: Boolean`, `choIndex`, `jungIndex`, `jongIndex`, `structureType`, `strokesBlob: ByteArray`, `brushSizeRatio: Float`, `scoreTotal`, `scoreAlignment`, `scoreSize`, `scoreSimilarity`, `scoreZoneBalance`, `scoreTilt`, `inkLengthRatio`, `weakMetric: String?`, `tipCode: String?`, `createdAt` | `sessionId`, `(targetChar, isBaseline)`, `structureType`, `createdAt` |
| `hangul_stats` | `key: String` | `attemptCount: Int`, `emaScore: Float`, `lastUpdatedAt: Long` | `(attemptCount, emaScore)` |
| `daily_streaks` | `dateEpochDay: Long` | `completedMinutes: Int`, `actualElapsedMillis: Long`, `completedChars: Int`, `goalMet: Boolean` | - |
| `custom_texts` | `id: Long (auto)` | `title: String`, `content: String`, `lastPracticedAt: Long?`, `createdAt: Long` | `lastPracticedAt` |

- **경량 설정 (DataStore Preferences)**: `dailyTargetMinutes` (5/10/15), `selectedBrushSizeDp`, `stabilizationRatio` (0~1), `guideMode` (`SKELETON`/`ORIGINAL_FAINT`), `guideOpacity` (0.1~0.8), `gridType` (`QUAD`/`NINE`), `allowFingerTesting` (Boolean), `onboardingCompleted` (Boolean).
- **용량 예산**: `androidx.ink.storage` 압축 바이너리 `StrokeInputBatch`는 글자당 약 `1~3KB` 수준이다. 하루 50글자 연습 기준 1년(약 18,250글자) 누적해도 약 `20~50MB` 이내로 태블릿 로컬 저장소에 매우 여유롭다.
- **이어하기(Resume) 정책**: `currentCardIndex`와 완료된 카드의 `CharacterAttempt`를 즉시 DB에 기록한다. 앱 재실행 시 당일 `status == IN_PROGRESS` 세션이 있으면 홈 CTA가 `이어하기`로 표시된다. 날짜가 바뀐 이전 `IN_PROGRESS` 세션은 `ABANDONED`로 정리하거나 사용자가 명시적으로 닫을 수 있다.

---

## 9. 화면별 상태 · 네비게이션 · 무음 피드백 명세

### 9.1 Navigation Graph
```text
onboarding (미완료 시 시작)
   └─→ home
         ├─→ practice/{sessionId}         (DAILY_MIX / WEAK_FOCUS / FREE_PRACTICE)
         │      └─→ report/{sessionId}    (완료 시)
         ├─→ analytics
         │      └─→ practice/{sessionId}  (이 조합만 집중 연습)
         ├─→ custom_text_list             (자유 연습: 내 문장 직접 입력/관리)
         └─→ settings                     (SAF 폰트 불러오기, 손가락 토글, OFL 라이선스)
```

### 9.2 주요 화면 `UiState` 요약
- **`OnboardingUiState`**: `step` (`FONT`/`QUOTA`/`DIAGNOSTIC`), `fonts`, `selectedFontId`, `targetMinutes`, `diagnosticIndex` (0..5), `diagnosticChars`, `isSaving`.
- **`HomeUiState`**: `streakDays`, `todayGoalMet`, `resumableSession`, `dailyMinutes`, `tier`, `weakTop2`, `selectedFontName`, `todayPreviewSummary`.
- **`PracticeUiState`**: `sessionId`, `cardIndex`, `totalCards`, `currentCard` (`Warmup`/`SingleChar3Cell`/`Word`/`Sentence`), `slots`, `fontProfile`, `brushSettings`, `guideSettings`, `gradingResult` (점수, 1줄 팁, `shouldSuggestRetry`, `weakOverlay`), `comboCount`, `isErasing`.
- **`ReportUiState`**: `averageScore`, `structureDeltas`, `praiseMessages`, `beforeAfterPairs` (`Day 1 baseline` vs 오늘 `strokesBlob`), `streakUpdated`, `elapsedMillis`.
- **`AnalyticsUiState`**: `structureScores` (`S1..S6`), `weakChoList`, `weakJungList`, `weakJongList`, `recentSessions`, `selectedFontFilter`.

### 9.3 무음 리액션 · 미세 햅틱 트리거 표
*(MVP 사운드 전면 제외 — 모든 오디오 리소스 미포함)*

| 이벤트 | 시각 애니메이션 | 햅틱 피드백 |
| :--- | :--- | :--- |
| 채점 완료 (80점 이상) | 점수 카운트업(350ms) + 콤보 배지 팝 | `HapticFeedbackType.LongPress` 계열 맑은 확인 진동 (짧게) |
| 채점 완료 (65~79점) | 점수 카운트업(300ms) + 최약 지표 팁 슬라이드인 | 가벼운 단발 클릭 (`CLOCK_TICK`) |
| 채점 완료 (65점 미만) | 최약 지표 오버레이 부드러운 페이드인 + 재도전 권유 | 약한 더블 펄스 또는 최소 진동(과도한 실패감 금지) |
| S펜 지우개 획 삭제 | 해당 획 120ms 페이드아웃 | `TEXT_HANDLE_MOVE` 미세 진동 |
| 세션 할당량 완료 | 카드 체크 완료 + 스트릭 배지 스케일 바운스 | 짧은 성공 패턴 진동 (`VibrationEffect` 2단 미세 펄스) |

### 9.4 구체적 칭찬 메시지 템플릿 규칙 (`ReportPraiseBuilder`)
1. 직전 세션 대비 상승폭이 가장 큰 구조/글자가 있으면 최우선 출력:
   - `"지난 세션보다 '${char}'의 ${metricName}이 +${delta}점 올랐어요!"`
2. 최초로 80점을 돌파한 6대 구조가 있으면 출력:
   - `"오늘 '${structureLabel}' 조합에서 처음으로 80점을 넘겼어요."`
3. 문장 모드 `SizeConsistency` / `LineAlignment`가 양호(≥ 80)하면 출력:
   - `"줄맞춤과 글자 크기 균형이 아주 안정적이에요."`
4. 상승 지표가 없더라도 완료 자체를 긍정하는 폴백:
   - `"오늘 목표 분량 ${targetMinutes}분 코스를 꾸준히 완주했어요!"`

---

## 10. Phase 1~3 구현 체크리스트 & 검증 전략

### Phase 1: Android 스캐폴딩 · S펜 캔버스 · 스켈레톤 · 폰트
- [ ] `:app` 프로젝트 세팅 (`compileSdk/targetSdk 35`, `minSdk 29`, Compose, Hilt, Room, DataStore, `androidx.ink:1.1.0-alpha14`)
- [ ] 따뜻한 종이 톤 Material 3 테마 + `MainActivity` 세로(`portrait`) 고정
- [ ] `core/ink`: Wet/Dry 2단계 캔버스, `SlidingWindowModel` 획 보정, `BrushBehavior` 필압·기울기, 팜 리젝션, `BUTTON_STYLUS_PRIMARY` 획 단위 지우개, `ink-storage` 직렬화
- [ ] `core/font`: SIL OFL 4종 번들(`assets/fonts/`), OFL 라이선스 고지 화면, Android SAF 개인 TTF/OTF 가져오기, `Paint.hasGlyph()` 폴백
- [ ] `core/skeleton`: 256×256 오프스크린 렌더 → Zhang-Suen → Spur Pruning → Distance Transform → L1 LRU / L2 디스크 캐시 + 펜 두께 1:1 동기화 + 페이드 모드
- [ ] 가로 3칸(`GUIDE`/`FADE`/`BLANK`) 및 단어/문장 줄노트 고정 칸 레이아웃 프로토타입
- **검증**: JVM 단위 테스트(Zhang-Suen 수렴·잔가지 제거·폴리라인 정규화·`StrokeCodec` 왕복 직렬화) + 갤럭시탭 실기기 필기 지연·S펜 버튼 지우개·손가락 토글·폰트 전환 확인

### Phase 2: 채점 엔진 & 약점 분석 대시보드
- [ ] `core/hangul`: 유니코드 분해 및 `S1~S6` 매핑
- [ ] `core/scoring`: `InkLengthRatio` 방어, 기하 5대 지표(양방향 Chamfer 거리 via DT, Reference-Relative Zone Balance), `WeakOverlayBuilder`, `TipGenerator`
- [ ] `core/database`: Room 전체 엔티티·DAO·인덱스 구현, ③번 빈 칸 EMA(`alpha = 0.25`) 갱신 로직
- [ ] `ui/analytics`: 6대 구조 히트맵, 초/중/종성 취약 랭킹, `"이 조합만 바로 연습하기"` 연동
- **검증**: JVM 단위 테스트(한글 분해 전수/경계 케이스, 합성 획 입력으로 각 지표 단조성·`InkLengthRatio` 차단 검증, EMA 계산 검증, `CellSlot` 경계 걸침 매핑 검증)

### Phase 3: 커리큘럼 · 온보딩 진단 · 리포트 · 도그푸딩
- [ ] `assets/corpus/`: `chars_by_structure.json`, `words.json`, `sentences.json` (퍼블릭 도메인 60~100줄)
- [ ] `core/curriculum`: `SessionPlanner`(티어 × 할당량, 약점 Top 2 처방), `TextLineTokenizer`(내 문장 직접 입력 8~10칸)
- [ ] `ui/onboarding`: 폰트 → 할당량 → 6글자(`가·고·과·달·능·관`) 빈 칸 진단(`isBaseline = true`)
- [ ] `ui/home` & `ui/practice`: 당일 이어하기(Resume), 자유 연습(내 문장 직접 입력), 65점 미만 부드러운 재도전 권유 + 오버레이
- [ ] `ui/report`: 무음 시각 애니메이션 + 미세 햅틱, 구체적 칭찬 메시지, Day 1 원본 vs 오늘 벡터 리플레이 비교
- **검증**: **본인 2주 실사용 도그푸딩** → 채점 가중치·소프트 커브·스켈레톤 임계값(`alpha`, `spurLength`, `windowDurationMillis`) 실측 캘리브레이션 및 v0.2 백로그 도출
