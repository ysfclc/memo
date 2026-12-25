# D-005 performance baseline

Status: PROPOSED budgets; no physical-device results yet. No production UI changes.

## Targets (target / failure)
- Cold first frame: 1.5 s / >2.5 s; usable workspace: 2.5 s / >4 s.
- Warm start: 800 ms / >1.5 s.
- Tap and tab feedback: 100 ms / >200 ms.
- Typing feedback: 50 ms / >100 ms; search settled: 200 ms / >400 ms.
- Scroll jank: <2% / >5%; frozen frames (>700 ms): zero / any.
- Steady-state PSS: 250 MB / >400 MB, excluding separately reported loaded models and WebView processes; report total too.
- Frame deadlines: actual refresh rate (60 Hz 16.67 ms, 90 Hz 11.11 ms, 120 Hz 8.33 ms).

## Fixtures
PerformanceFixtures in app/src/androidTest is test-only and deterministic. Small: 20 conversations / 200 messages / 50 entities / 100 relationships / 10 jobs / 20 evidence. Normal: 100 / 2000 / 500 / 1000 / 60 / 75. Large: 160 / 20000 / 1200 / 4000 / 240 / 150. Sizes respect model limits in core/src/main/kotlin/app/memo/android/data/Models.kt. No user data. Fixture integrity test is not a UI benchmark; it does not seed the live vault or measure performance.

## Acceptance protocol (pending)
Use release-like profileable, non-debuggable builds and AndroidX Macrobenchmark/Perfetto on the Redmi Note 12 Pro 5G (Android 14, 8 GB). Record SHA, build, refresh rate, fixture, thermal state and background load. Run 20 cold launches and at least 10 repetitions per journey: Talk search and typing, Work opening and sustained scrolling, Studio opening, tab switching and typing during updates. Capture startup, frame timing, input-to-visible feedback and memory (PSS, model and WebView separately); report median, p95 and worst, raw JSON and traces. Use a disposable test workspace; never overwrite user data. Verify usable-state markers and UI selectors before interpreting results.

Hosted emulator results are regression evidence only, not phone proof. A successful fixture test or APK build is not a performance pass. Macrobenchmark journeys, safe fixture injection, trace coverage for transforms, and physical-device acceptance remain open. No baseline numbers have been measured by this document.
