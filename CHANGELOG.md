# Changelog

## 5 December 2026 — Review decision affordances

- Added an explicit approval action to proposed entity detail; the list and detail views now offer the same decision path.
- Added durable acceptance for generated artifacts, with encrypted read-back verification, visible accepted/review-required state, and automatic return to Draft when edited.
- Added Talk-created Studio artifacts to the editable artifact detail flow and localized new decision labels in Polish and Turkish.
- Acceptance remains local/private; publishing or external submission still requires its separate destination-specific approval.
- Full product-wide review-state audit and physical-device UX acceptance remain open.

## 8 November 2026 — Typed workflow proposal foundation

- Added canonical TaskSpec records and dynamic DAG compilation while preserving schema-v1 graph serialization compatibility.
- Added exact-runtime capability assembly and a strict parser for untrusted model task proposals; model output cannot supply idempotency keys or bypass runtime capability/approval checks.
- Added bounded graph validation for dependencies, model calls, aggregate timeouts and external-write checkpoints, with JVM regression tests and source-verifier coverage.
- Talk is not yet wired to generate these proposals and the DAG is not yet executed. This is the proposal/compiler foundation, not completion of the orchestrator.


## 8 November 2026 — Encrypted storage isolation and upgrade acceptance

- Separated the primary AES-GCM workspace vault and the native workflow/run store into `memo-workspace-vault.bin` and `memo-native-workflows.bin`; preserved the legacy `synthos-vault.bin` as a read-only migration source.
- Legacy payloads are identified by their existing format, decrypted with the existing Android Keystore alias and validated before atomic copy. Unknown/corrupt data is not overwritten; read paths no longer generate replacement keys.
- Added an Android instrumentation test that seeds both encrypted stores, verifies them after a signed/version-increasing in-place update, exercises both legacy migration directions and checks tamper/unknown-format preservation in isolated app-private storage.
- Wired instrumentation APK assembly and pre-/post-upgrade test phases into the API 35 emulator workflow. CI, APK build, lint and device results remain unverified until the run is observed; the separate-store architecture is transitional, not the final single-store boundary.
- Hardened the recovery screen so users can restore either plain JSON or passphrase-encrypted backups after a vault error; deferred pending share-sheet imports until the vault is healthy. The instrumented upgrade fixture uses a persistent isolated app-private directory. The same test also verifies that AtomicFile restores a valid encrypted workspace from its .bak after an interrupted write.
## 28 October 2026 — exact-content external prompt approval

- Added pure-core `ActionApprovalLedger` with runtime/capability/destination/payload hash binding, expiring one-use approval, mismatch invalidation, audit-chain verification, process-death recovery and evidence-backed completion.
- Wired visible frontier website submissions to a full prompt/destination approval dialog before each send. The browser rechecks the live destination and exact prompt immediately before submission; uncertain outcomes are sent to review instead of automatically retried.
- Added workspace schema v4 fields with v1-v3 import support, plus JVM tests for approval transitions, restart/import behavior, hash mismatch, audit tampering and evidence requirements.
- Updated Polish/Turkish strings, feature audit and product-gap status. Structural checks pass; remote runner tests pass 12/12; targeted ledger behavior passes a standalone Kotlin harness. Gradle tests, Android compilation/lint, APK and real-device acceptance remain unverified because the pinned Gradle distribution could not be downloaded in this environment.

## 28 October 2026 — Memo Director's Cut reset

- Restored Memo's identity as a local-first personal execution environment rather than a model/browser-centric shell.
- Rebuilt the home around quick capture into an unsent conversation draft, connected records, source evidence, review attention, and resumed work.
- Renamed the active Compose application/viewmodel/theme design-system entry points to Memo-specific names.
- Added a JVM `:core` module for durable record schemas, deterministic task/outcome policy and runtime capability contracts, moving their pure tests alongside the domain code.
- Removed the duplicate, unlaunched legacy SynthOS Activity UI and introduced `MemoRuntimeBridge` for runtime-change and service-message delivery.
- Added runtime-listener hookup in Apps & automation. Preserved encrypted vault filenames and aliases for existing user data.
- Added the consolidated product contract/backlog in `TASKS.md` and updated static source checks.
- This increment has not been Gradle/device verified in the editing environment; CI remains the Android build gate.

# Changelog

## 2026-10-26 — Voice entry, local reminders, and whole-product audit

- Added permission-gated tap-to-talk input in chat. Speech transcripts enter the editable message draft; the feature does not send automatically or claim always-on listening.
- Added opt-in local daily reminder scheduling, workflow terminal-status notifications, generic/private lock-screen text, notification permission/settings handling, and reboot/time-change rescheduling.
- Added Polish/Turkish strings for voice and notification controls and tests for the language catalog.
- Added `FEATURE_AUDIT.md` and `PRODUCT_GAP_REGISTRY.md` to distinguish current source features from source-branch-only ideas, planned work, and unverified Android behavior.
- Release status remains unchanged: Android build/lint/device acceptance are not claimed until they pass.


## 2026-10-26 — Interface language settings

- Added a persisted interface-language preference with English, Polish, and Turkish options in Settings.
- Routed workspace UI text through the translation catalog while preserving unrecognized/user-entered text.
- Localized navigation, core settings, workspace entry points, workflow controls and lock-screen copy where catalog entries exist.
- Added tests for English fallback, Polish/Turkish core labels, and preserving unknown/user text.

## 4.0.0-memo — Integration build (2026-10-26)

- Consolidated the richer Compose workspace, browser-based frontier-AI workflows, encrypted typed work graph, model/Council capabilities and source-grounded outcome review into the Memo Android application ID and branding.
- Added **Apps & automation**: installed app inventory/launcher, revisioned workflow editor, run/history details, exact-text actions, final visible-text postconditions, explicit stop handling, Accessibility permission onboarding and manual floating capture entry points.
- Registered External Android as a separate runtime; its action capabilities are distinct from browser and in-app capabilities, and label taps explicitly require user initiation/approval.
- Added optional HTTPS guest runner configuration, encrypted bearer-token storage, connection checks, explicit per-workflow approval, guest status/cancel controls and companion Python tests.
- Updated build tooling to Gradle 8.14.6 and Kotlin 2.4.21, added native workflow policy tests, and embedded the GitHub workflow at `.github/workflows/build-apk.yml`.
- Corrected stale documentation that described native app inventory/automation as absent.

### Verification boundary

- XML resources/manifest parse successfully.
- Guest runner tests: 12/12 passed.
- Android Gradle build, Kotlin compilation, lint, emulator and device tests could not be run in the editing environment because no Android SDK/Gradle distribution is installed and network DNS resolution for `services.gradle.org` failed. They remain unverified; do not treat this integration source as a release-signed or device-validated APK.

### Known integration debt

- The primary Compose workspace vault and legacy native workflow vault remain separate encrypted stores.
- Browser workflow surfaces are not yet a generic versioned DOM schema executor.
- Cross-runtime dependency DAG execution, full app/web schema editing, file/media pipeline completion, channel publishing/engagement analytics and broad device model discovery still need implementation.

## 3.1.0 — Frontier browser workflows and source-grounded outcomes

Retained from the integrated source branch: visible browser-based frontier consultations, sequential multi-provider comparison, critique chains, provider-response entities, local output mapping and source-checked entity proposals.


## 28 October 2026 — central approval inbox slice

- Added a first-class Action approval inbox under More, with Action queue, Needs review and History filters, waiting/active/review counts, exact payload inspection, destination and content fingerprint, evidence reference and chained audit-event details.
- Pending proposals can be rejected from the inbox. Approvals are not granted from history: a proposal can only route back to the browser confirmation when its hash, destination and live prompt match exactly.
- Active/approved outcomes can be flagged for review. The UI explicitly warns that a review flag does not undo a submission already started; uncertain side effects are never automatically replayed.
- Tightened ledger import verification to reject orphaned audit events as well as broken chains/status mismatches; included audit event status and timestamp in the workspace size estimate.
- Structural checks and remote runner tests pass; targeted ledger logic passes an isolated `kotlinc` harness. Gradle, Android compile/lint/APK and device behavior are still unverified.


## 28 October 2026 — action inbox and global stop increment

- Added central Action approval inbox with queue, needs-review and history; exact payload/hash/destination inspection; safe routing only to matching live browser approvals; reject and mark-review actions.
- Added a top-level Stop active work control to request cancellation of local inference, browser work and current native accessibility automation. In-flight external actions are marked for review; optional guest-runner cancellation is reported as best-effort.
- Added structural verification for stop wiring and honest remote cancellation messaging.
- The product remains an in-progress source build: Gradle tests, Android compilation/lint, APK and device behavior remain unverified.

## 28 October 2026 — context execution, capability compilation, and encrypted backup

- Added bounded workspace retrieval for local task execution: conversations, approved records, prior jobs and evidence are ranked deterministically and passed with source identifiers and excerpts; remote prompts receive this context only after the explicit per-run opt-in.
- Added editable untouched draft plans, with regenerated checkpoints and an explicit external-action approval gate.
- Added a pure-core capability compiler that selects only registered capabilities and emits a deterministic SHA-256 manifest while preserving optional-runtime status and approval flags.
- Added Self Model numeric/date claim review prompts and retained human-review/versioning behavior for generated personal artifacts. The heuristic is intentionally narrow and is not represented as a general fact checker.
- Added an authenticated, passphrase-protected AES-256-GCM portable backup/restore flow with bounded parsing and wrong-passphrase/tamper rejection; plaintext JSON remains visibly separate.
- Added incremental remote response streaming and a connection-level cancellation path that keeps partial output visible.
- Verification: pure Kotlin helper compilation and targeted smoke harnesses pass for capability compilation, context selection/provenance, external-action safety, factuality warnings, and encrypted backup round-trip/tamper rejection. Android compile/runtime/device validation remains open; no M0–M6 milestone is marked complete.


## 2026-11-05 — Automation intent classification regression fix

- Corrected priority so explicit automation verbs are not swallowed by the generic `app`/BUILD keyword.
- Preserved BUILD classification for implementation requests such as building an Android workflow editor.
- Strengthened capability compiler regression tests to verify the selected Android runtime remains marked `OPTIONAL_PERMISSION` rather than enabled by classification alone.
- Isolated Kotlin/JVM behavior checks pass; full Gradle, lint and APK CI confirmation remains pending.

## 5 November 2026 — Android app Kotlin compile repair

- Resolved the eight compiler diagnostics from CI run #73: cross-module action smart-cast, missing Compose layout/icon imports, browser-session local declaration order, nullable conversation access and the Material 3 divider symbol.
- No workflow changes were required. Android compile, app tests, lint and APK assembly remain pending the next CI run.


## 5 November 2026 — Android notification permission safety

- Notification delivery now checks Android 13+ `POST_NOTIFICATIONS` runtime permission immediately before posting and safely ignores a permission-revocation race. The existing user-initiated permission request flow remains unchanged.
- This repairs the sole blocking lint error reported by CI run #74; the non-blocking warning/hint backlog remains open pending separate review.


## 6 December 2026 — Talk state and retry recovery

- Persist the top-level destination, selected conversation, pending prompt, tool/work section and Talk draft across Activity recreation.
- Reuse the existing USER message only after a recorded pre-response failure; cancellation, review pauses and partial execution remain distinct turns.
- Keep the composer text until the final assistant response is durably persisted.


## 6 December 2026 — JSON-java dependency security update

- Updated the core runtime and app test `org.json:json` dependencies to upstream fixed release 20260814 for CVE-2026-59171.
- Added a dedicated dependency-validation workflow and documented the core-to-app runtime dependency path with resolved-version checks across runtime and test classpaths.


## 6 December 2026 — Explicit accessibility source capture

- Completed the user-tapped cross-app capture handoff into Memo's evidence ledger. Captures preserve source app/package/time, digest and unclassified status; editable/password values remain excluded.
- Added encrypted read-back verification, retry/discard handling and tests for stable capture identity and bounded content.


## 7 December 2026 — Safe Talk continuation

- Added explicit continuation for eligible interrupted Talk runs. Memo preserves the original conversation and editable draft, records parent-run lineage, atomically persists the new user turn, and verifies encrypted read-back before starting a fresh run.
- Continuation eligibility fails closed when an earlier approval is unresolved or an external side effect is uncertain. New continuations use fresh capability discovery and approvals; prior actions are never replayed.
- Added regression coverage for continuation policy, atomic run starts, localization, Live handoff and real WebView submission safety.
- Corrected the encrypted-store CI assertion to accept the AndroidJUnitRunner's non-zero aggregate test count (the suite now reports eight tests per phase). Exact-head Android unit tests, lint, APK assembly and APK identity/signature checks passed. The emulator seed phase reported OK (8 tests), but an obsolete one-test CI assertion stopped the run before the verify phase. The assertion has since been repaired with an awk count check; a fresh successful mainline run is still pending.
