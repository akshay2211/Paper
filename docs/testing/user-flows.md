# Paper — user flow index & test map

Everything a user can do in the app, and how each flow is (or will be) tested.
Three test layers:

- **unit** — JVM tests against ViewModels/repositories with in-memory fakes.
  Live in each module's `commonTest` (multiplatform), run via `desktopTest` /
  `testDebugUnitTest`.
- **compose** — Robolectric-hosted Compose UI tests driving the real
  `MainActivity` (real Koin graph, real Room on the sandbox filesystem),
  asserting semantics and navigation. Live in `app/src/test`.
- **screenshot** — Roborazzi captures of stable screen states, recorded as
  golden PNGs and verified in CI. Same host as the compose layer.

Run with:

```
./gradlew :app:testDebugUnitTest                  # compose + screenshot verify
./gradlew :app:recordRoborazziDebug               # (re)record golden screenshots
./gradlew :feature:home:desktopTest :feature:search:desktopTest \
          :feature:note:testDebugUnitTest :domain:desktopTest   # unit layers
```

## 1. Launch & home

| # | Flow | Layers |
|---|------|--------|
| 1.1 | Cold start → home screen shows app title, search/settings actions, FAB | compose, screenshot |
| 1.2 | Home with no notes → "not found" placeholder artwork | compose, screenshot |
| 1.3 | Home with notes → cards show trimmed text + relative timestamp, newest first | unit (HomeViewModel), compose |
| 1.4 | Notes with media → up to 3 thumbnails in the card grid | unit (getUriList ordering/cap) |

## 2. Note creation

| # | Flow | Layers |
|---|------|--------|
| 2.1 | FAB → editor opens with empty auto-focused editor | compose |
| 2.2 | Type text → check (save) → back home, note visible | compose |
| 2.3 | Save with unchanged/blank text → nothing persisted, empty note discarded | unit (NoteViewModel), compose |
| 2.4 | Rich text toolbar: bold/italic/underline/strike/H1/H2/lists/code roundtrip to markdown | compose (toolbar visible), manual |

## 3. Note editing & deletion

| # | Flow | Layers |
|---|------|--------|
| 3.1 | Tap note card → editor loads persisted markdown | compose |
| 3.2 | Edit text → save → home shows updated text, bumped timestamp | unit, compose |
| 3.3 | Trash icon → confirmation dialog → OK → note deleted, toast shown | compose |
| 3.4 | Dialog → Cancel → note untouched | compose |
| 3.5 | Back press saves silently (same as check) | compose |

## 4. Search

| # | Flow | Layers |
|---|------|--------|
| 4.1 | Home → search icon → search screen, field focused, keyboard up | compose |
| 4.2 | Type query → live-filtered results | unit (SearchViewModel), compose |
| 4.3 | Clear (x) button resets query | compose |
| 4.4 | Tap result → note editor for that note | compose |
| 4.5 | Back arrow returns home | compose |

## 5. Settings & theming

| # | Flow | Layers |
|---|------|--------|
| 5.1 | Home → more icon → settings screen | compose, screenshot |
| 5.2 | Theme switch off→on: "Default theme" → "Light mode is Selected", dark-mode row appears | compose |
| 5.3 | Dark-mode switch → "Dark mode is Selected", app recomposes dark | compose, screenshot |
| 5.4 | Preference persists across restart (DataStore) | unit (PreferencesRepository via koin graph) |
| 5.5 | GitHub / star / issue buttons open browser | compose (click doesn't crash; URL handler is platform) |

## 6. Media options sheet

| # | Flow | Layers |
|---|------|--------|
| 6.1 | Editor bottom bar "more" → modal sheet with Add Image / Add Doodle (+ Take Photo with camera hw) | compose |
| 6.2 | Add Doodle → doodle screen | compose |
| 6.3 | Add Image → system gallery picker | device-only (manual) — system picker can't run under Robolectric |
| 6.4 | Take Photo → camera permission → camera | device-only (manual) |

## 7. Doodle

| # | Flow | Layers |
|---|------|--------|
| 7.1 | Doodle screen shows canvas, undo/redo disabled initially | compose, screenshot |
| 7.2 | Draw stroke → undo enabled; undo/redo roundtrip | compose |
| 7.3 | Color pickers (background/stroke) toggle the preset swatch row | compose |
| 7.4 | Save (check) exports bitmap + JSON and attaches to note | device-only (manual) — bitmap capture needs real rendering pipeline |
| 7.5 | Trash on an existing doodle → confirm dialog → deleted + toast | compose |

## 8. Media preview

| # | Flow | Layers |
|---|------|--------|
| 8.1 | Tap media thumbnail in editor → full-screen pager at tapped index | compose |
| 8.2 | Doodle page shows edit action; image page doesn't | compose |
| 8.3 | Delete media → toast; deleting last media returns to editor | compose |

## Infrastructure notes

- **Finding nodes**: interactive icons get `contentDescription`s (also an
  accessibility win); text content is matched by string. No test tags needed so far.
- **Isolation**: Robolectric gives each test method a fresh sandbox dir, so the
  real Room file DB and DataStore file never collide between tests. Koin is
  stopped after each test (`KoinScreenTestRule`) because the static Koin context
  survives within a Robolectric sandbox classloader.
- **Determinism for screenshots**: the home header color comes from an injected
  random Int — tests override it with a fixed value via a Koin override module.
  Relative timestamps render "just now" for freshly seeded data.
- **Seeding**: compose tests seed notes by resolving `NotesRepository` from Koin
  and inserting before driving the UI.
- **Graphics**: Roborazzi runs with `@GraphicsMode(NATIVE)` for real Skia
  rendering of Compose content.
