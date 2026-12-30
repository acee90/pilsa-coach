# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users
- Primary users: Korean adults who own a Galaxy Tab with an S Pen and want to refine their everyday Hangul handwriting or build a steady transcription (필사) habit—especially beginners who tried paper tracing workbooks or digital note templates (such as GoodNotes PDFs) but felt like they were "coloring over print" without clear feedback or motivation to continue.
- Initial validation cohort: Personal dogfooding by the product creator on a Galaxy Tab + S Pen before broader public release (public Play Store distribution and monetization remain undecided).

## Product Purpose
- Help users build neater, more consistent Hangul handwriting and sustain a daily transcription habit without the friction of paper books or unguided note-taking apps.
- Success means a user can complete a pressure-free daily quota (5, 10, or 15 minutes expressed as card sets), immediately see which Hangul syllable structures and geometric metrics need attention, and observe measurable improvement compared against their Day 1 baseline strokes.

## Positioning
- Unlike static tracing PDFs, digital notebooks, or passive quote-delivery apps, 필사코치 (Pilsa Coach) combines four tightly coupled on-device mechanisms:
  1. **1:1 stroke-width synchronized centerline (skeleton) guides** generated on-device from any bundled SIL OFL font or user-imported TTF/OTF file, so users write naturally instead of painting over thick printed glyphs.
  2. **Deterministic Hangul Unicode 6-structure decomposition** (`S1`–`S6`) paired with **non-stroke-order-enforcing 5-metric geometric scoring** (alignment, size, shape similarity, structure-aware zone balance, and tilt) plus ink-length sanity guards.
  3. **Automated weakness prescription** using EMA tracking on independent writing stages (`BLANK`, `WORD_CELL`, `SENTENCE_CELL`, `DIAGNOSTIC`) to prioritize the user's weakest Top 2 Hangul structures and jamo in each daily mixed session.
  4. **Silent, encouraging progress loops** featuring specific metric-based praise, streaks, and side-by-side vector replay of Day 1 baseline strokes versus today's writing.

## Operating Context
- Device & input: Android 10+ (`minSdk 29`, `targetSdk 35`) tablet in portrait orientation (`~800×1280dp` 11-inch Galaxy Tab reference), resting on a desk or lap with S Pen as the primary input device and palm resting near the bottom of the screen.
- Session ritual:
  1. **Onboarding (3 steps)**: choose target handwriting font, choose daily quota (5/10/15 minutes), and write 6 unguided baseline characters (`가·고·과·달·능·관`, stored as permanent `isBaseline = true` Day 1 records).
  2. **Home**: single primary action to start or resume today's mixed course, streak indicator, skill tier (`초급` / `중급` / `심화`), and Top 2 weak structures, plus secondary entry points for focused weak-structure drills, private custom text transcription, free sandbox practice, analytics, and settings.
  3. **Practice canvas**: warm-up lines/circles → single characters → words → lined-notebook-feel sentences, each written repeatedly at everyday handwriting size with support fading from guide to independent writing (`GUIDE` → `FADE` → `BLANK`). A character is scored once it is finished (moving to the next cell or a short pause), never mid-character. Users get a score and a short tip; the amber weakest-metric mark appears only on the enlarged comparison, with its meaning in words, and never on the writing cells. Below 65 points a gentle retry is suggested (never hard-blocking progression).
  4. **Session report & Analytics**: score summary, structure deltas, specific praise messages, Day 1 before/after stroke replay, 6-structure mastery overview, jamo rankings, and one-tap weak-structure practice.

## Capabilities and Constraints
- **MVP scope & layout**: Portrait-only tablet layout (`android:screenOrientation="portrait"`); landscape support and dark mode are deferred to post-MVP (`v0.2+`).
- **Offline-first & local privacy**: All scoring, skeleton extraction, Room database persistence (`strokes_blob`, session state, stats, streaks, custom texts), DataStore preferences, and SAF-imported user fonts stay strictly on-device with no user accounts, cloud sync, or external API calls. **Debug-build exception**: debug builds only send scoring attempts (practiced target characters including those from custom texts, normalized stroke coordinates, scores, device model) to a debug telemetry server for testing; release builds send nothing.
- **Silent UX**: Feedback uses visual animations and subtle haptics only; no audio or sound assets.
- **Language**: Korean-only user-facing UI copy and Hangul practice curriculum.
- **User-adjustable practice canvas**: settings are available during practice and in Settings.
  - **Cell size**: 작게 10mm, 보통 13mm (default), 크게 16mm, converted from device dpi.
  - **Pen width**: 0.3, 0.38, 0.5 (default), 0.7, 1.0mm, the units used for real pens; independent of cell size.
  - **Practice style**, decided as two separate categories the user can combine:
    - *Page layout*: 연습장 (several characters on one sheet), 크게 비교 (enlarged comparison above, writing below), 줄노트 (continuous notebook lines).
    - *Tool position*: top, or left (왼쪽 도구).
  - **Current gap**: the app still offers these as four mutually exclusive styles, so 왼쪽 도구 cannot yet be combined with a page layout. Undecided: whether 왼쪽 도구's own page (one character in labelled guide, fade and blank rows) stays as a page layout once the categories are split.
- **Stylus ergonomics**: S Pen-only input (`TOOL_TYPE_STYLUS`) with palm rejection by default, S Pen primary side-button (`BUTTON_STYLUS_PRIMARY`) stroke eraser (no Air Actions), no controls at the bottom of the writing screen where the palm rests (actions such as `다음` sit at the top or left, at a generous size), and an opt-in `"손가락 필기 허용 (개발/테스트용)"` toggle in Settings for emulator or non-stylus testing.
- **No stroke-order enforcement**: Scoring evaluates final geometric quality rather than penalizing valid personal stroke orders.
- **Quota without timer pressure**: 5/10/15-minute targets map to fixed card counts that save progress per card for same-day resume.
- **Licensing constraint**: Bundled fonts must be commercially redistributable (SIL OFL 1.1 only; proprietary fonts such as Kyobo Handwriting are excluded from bundling and only supported if the user imports their own local file via Android SAF).
- **Open / undecided decisions**: Final public app name (`필사코치` is provisional), Play Store release timeline, monetization model, landscape layout, and dark mode.

## Brand Commitments
- Provisional name: **필사코치 (Pilsa Coach)**.
- Voice and tone: Calm, encouraging, specific, and non-punitive Korean coaching copy—celebrate concrete metric improvements, gently invite a retry below 65 without blocking progress, and avoid noisy gamification or timer anxiety.
- Identity constraint: Warm paper-notebook mental model (light, calm, distraction-free) as the single MVP mode; keep bundled OFL font attribution accessible in Settings.

## Evidence on Hand
- Product direction & competitor notes: `docs/01-product-direction.md` (historical planning record; keep untouched).
- MVP PRD v0.2: `docs/02-prd.md` and Technical Specification v1.0: `docs/03-tech-spec.md`. Both predate the practice-screen redesign; where they describe three 3.5–4cm cells or buttons below the canvas, this file is current.
- Overview: `README.md`.
- Implemented Android MVP app (Phases 1–3, 66 passing JVM unit tests): `app/src/main/java/com/pilsacoach/app/` (Onboarding, Home, Practice Session, Practice Sandbox, Session Report, Analytics, Custom Text, Settings).
- Bundled SIL OFL 1.1 fonts & license notice: `app/src/main/assets/fonts/` (`MaruBuri-Regular.ttf`, `NanumBarunpenR.ttf`, `NanumPenScript-Regular.ttf`, `GowunDodum-Regular.ttf`, `OFL-LICENSES.txt`).
- Bundled Korean practice corpus: `app/src/main/assets/corpus/` (`chars_by_structure.json`, `words.json`, `sentences.json`).
- Absences not to fabricate: No user testimonials, Play Store ratings, clinical studies, external benchmark claims, or real-device telemetry yet (dogfooding pending).

## Product Principles
1. **Write, never color in**: Always align guidance to the user's real stroke width and gradually fade support toward independent writing.
2. **Diagnose structure, prescribe precision**: Break Hangul into its 6 structural forms and 5 concrete geometric metrics so feedback explains *what* to adjust next.
3. **Calm, silent consistency over pressure**: Replace countdown timers and harsh gates with card-based daily quotas, same-day resume, and gentle encouragement.
4. **Private and instant on-device**: Keep personal texts, imported fonts, and handwriting strokes local with zero network dependency in release builds (debug builds send test telemetry only).
5. **Respect real tablet ergonomics**: Protect S Pen input, keep controls away from the resting palm, and hold a readable Korean hierarchy on portrait tablets first.
