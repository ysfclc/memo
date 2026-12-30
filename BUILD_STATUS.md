# D-010 — Release and device acceptance (physical-device acceptance pending)

The 30 December signed arm64 candidate is built, CI-verified and published. Physical-device acceptance remains open; CI emulator acceptance is not a substitute for Yusuf's phone verdict.

## Current signed candidate — 30 December 2026

- **Merged source commit:** `61d1258aa10d04b1365d4ed429c3b6c0763b341e` (PR #73: Talk public-site visits, exact approval, conversation-bound navigation evidence and page-level scrolling).
- **PR:** [#73](https://github.com/ysfclc/memo/pull/73), merged. Tested PR head: `7dffacbaf7398a6f2e56ba6690ba072c827bc421`.
- **Exact-head PR CI:** [Android build, lint, install-over-existing and APK identity](https://github.com/ysfclc/memo/actions/runs/52657325669), [D-005 emulator fixtures](https://github.com/ysfclc/memo/actions/runs/52657325650), and [Gradle wrapper bootstrap](https://github.com/ysfclc/memo/actions/runs/52657325673) all passed.
- **Mainline build:** [run 52659893302](https://github.com/ysfclc/memo/actions/runs/52659893302), success; [Gradle wrapper bootstrap 52659893258](https://github.com/ysfclc/memo/actions/runs/52659893258), success. The release-package install-over-existing test preserved both encrypted Memo stores.
- **Isolated signer and prerelease publication:** [mainline build/signing run 52659893302](https://github.com/ysfclc/memo/actions/runs/52659893302) and [publish run 52659893259](https://github.com/ysfclc/memo/actions/runs/52659893259), both success. The public asset was downloaded again and its size and SHA-256 matched the signed source APK.
- **Release:** [memo-android-prerelease-2026-12-30-arm64](https://github.com/ysfclc/memo/releases/tag/memo-android-prerelease-2026-12-30-arm64), prerelease, source commit `61d1258aa10d04b1365d4ed429c3b6c0763b341e`.
- **Direct APK:** [Memo-Android-release-arm64.apk](https://github.com/ysfclc/memo/releases/download/memo-android-prerelease-2026-12-30-arm64/Memo-Android-release-arm64.apk).
- **Package/version:** `app.memo.android`, versionName `4.0.0-memo`, versionCode `449649082` (greater than the supplied baseline `449626568`).
- **APK size:** `23736708` bytes. **SHA-256:** `eb19c1bbea7e7c3bf4ed6a6eedf126d81f6365b096f48f83dde0ef60519871f6`.
- **Native ABI:** `arm64-v8a` only, verified by the APK identity gate and isolated signer.
- **Pinned signing certificate SHA-256:** `a15b8b21e4d9ef43cbba01e8230491796c75c6ee41b3f5c674558aced5fb134a`.
- **Physical phone:** not tested by the implementation agent. Yusuf's existing package identity, in-place update and application behavior on the phone remain unverified. Do not treat emulator preservation as device acceptance.


## Previous signed candidate — 25 December 2026

- **Merged source commit:** `ee54a9babd7a3d739a8a0383a5efdc63198380f5` (PR #64, Talk truthful capability failure/recovery and first-use dispatch).
- **Mainline continuity:** the merge commit `ee54a9babd7a3d739a8a0383a5efdc63198380f5` was followed by CI-generated metadata commit `1ff7a656f1d40bc0c2d6b562a497116a68b90051` (`SOURCE_SHA256SUMS.txt`, `docs/imports/ee54a9babd7a3d739a8a0383a5efdc63198380f5.md`, `notes/README.md`) and this evidence-only `BUILD_STATUS.md` update. No app/core source paths changed after the tested merge commit. Main build CI ran on that exact merged source commit.
- **PR:** [#64](https://github.com/ysfclc/memo/pull/64), merged.
- **Main build/signing workflow:** [run 51840511346](https://github.com/ysfclc/memo/actions/runs/51840511346), success. Main Gradle bootstrap: [run 51840511333](https://github.com/ysfclc/memo/actions/runs/51840511333), success.
- **PR Android build and install-over-existing:** [run 51838748328](https://github.com/ysfclc/memo/actions/runs/51838748328), success. **D-005 emulator instrumentation:** [run 51838748329](https://github.com/ysfclc/memo/actions/runs/51838748329), success.
- **Signed artifact:** `Memo-Android-APKs`, artifact ID `17870341261`, from main run `51840511346`. [Open workflow/artifact](https://github.com/ysfclc/memo/actions/runs/51840511346).
- **Artifact ZIP SHA-256:** `bf25cae484435dc4104f1267dbd0c423c3981ed80d82aeef1c6bb120a8ef3d12`.
- **Pinned signing certificate SHA-256:** `a15b8b21e4d9ef43cbba01e8230491796c75c6ee41b3f5c674558aced5fb134a`. Isolated signing job verified APK signature scheme v3 for both variants.

### Release package

- APK: `Memo-Android-release.apk`
- Package: `app.memo.android`
- Version: `4.0.0-memo`
- versionCode: `449557237`
- APK SHA-256: `7abb23bf723550a6c4fbf0bd11f7e186c48d41eac85aac194f4edf9a5a8e27ce`

### Debug package (separate Android installation)

- APK: `Memo-Android-debug.apk`
- Package: `app.memo.android.debug`
- Version: `4.0.0-memo-debug`
- versionCode: `449557237`
- APK SHA-256: `ba33dfcb24efaac628770b5e3bcbb31e76d4c78cb670fd2ff7a6b2c302213f44`

- **Source fingerprint:** `a4c6ca2d244638bf064800f1b203f667a463d63087bbcb761aac0ef2d980213c` (`SOURCE_SHA256SUMS.txt`).
- **Vercel preview:** PR preview status was rate-limited by the Vercel build quota; Android source/build/signing checks passed independently.
- **Physical phone:** Yusuf's installed package ID, installed signer and actual in-place update/data verification remain **unverified**. Install only the APK whose package ID matches the currently installed app. `app.memo.android` and `app.memo.android.debug` cannot update each other. Do not uninstall, clear app data or change signing keys to force an install.
- **Device acceptance:** emulator install-over-existing/data-preservation passed; this is not physical-device acceptance. Do not label this build production/device accepted until the phone's existing package, signer, upgrade, encrypted workspace unlock, existing records, Talk/Work and restart persistence are checked using [DEVICE_ACCEPTANCE_CHECKLIST.md](DEVICE_ACCEPTANCE_CHECKLIST.md).
- **Release procedure:** [D-010 release discipline](docs/checkpoints/D-010-release-discipline.md). No tag or GitHub Release is authorized by this record.


---

# Current PR candidate — 27 November 2026

## M3.A4-S11 — Unify Work local-model execution with the shared Talk engine

- PR #32: `https://github.com/ysfclc/memo/pull/32`; branch `feature/unified-work-step-execution-2026-11-27`, based on main `1602e50f2e2d23b5265362a7641f649aaf06e3c4`.
- Exact executable node allowlist: participant `LOCAL_MODEL`, runtime `app.models`, and only `model.generate`. Remote model generation and approval-gated nodes remain review-only.
- Work uses the same `AgentExecutionEngine` as Talk, bound to the exact source USER message and an installed on-device model. It exposes only the registered private `workspace.save_artifact` adapter with a one-tool-call budget; a final text response without a saved artifact does not complete the checkpoint.
- Every run event is durably appended to the source conversation. The artifact is tied to exact run/source IDs and read back before the Work checkpoint becomes `NEEDS_REVIEW`. Startup recovery links an artifact only when its run and source provenance match; otherwise it preserves the run reference for inspection. No interrupted step is replayed automatically.
- No general DAG scheduler, new executable node types, remote/browser/Android/external-write actions, workspace schema changes, package identity changes or signing changes are included.
- **CI:** exact code commit `e51f29dcf9a492d812d655dc3f490f37aa0505da` passed [Actions run #1306](https://github.com/ysfclc/memo/actions/runs/46049068094): source verification, remote-runner tests, Android unit tests (including recovery tests), lint, debug/release assembly, APK identity/signature checks and emulator install-over-existing/data-preservation.
- **Artifact:** PR validation skips isolated pinned release signing and APK publication; only build reports were uploaded. No installable APK is available from this draft PR.
- **Device:** physical-device acceptance remains open.

---

# Current PR candidate — 21 November 2026

## M3.A4-S7 — Shared capability postcondition verification (CI passed; device acceptance pending)

- PR #17: `https://github.com/ysfclc/memo/pull/17`; branch `agent/postcondition-verification-20261121`; baseline main `a6c893c7808c5f042f9fe3cb8254b5ac5b90a2c4`.
- The shared Talk engine requires explicit adapter postcondition verification before counting a capability as successful. Read-only verification failure is a failed observation and can be re-planned; local/external/destructive uncertainty stops for review. Writes require matching invocation/result/verifier evidence IDs.
- The six current workspace/browser adapters verify deterministic search output, encrypted note/record read-back, settled browser navigation and capture digests. Six engine regressions cover missing/mismatched postconditions, cancellation during write invocation/verification, and write adapter failure without re-planning. Source verifier guards the protocol
- Baseline source commit `adf58109af909358940e7361251669377e2a84d5` was validated by Actions run `44901392061`; observed jobs passed source/runner tests, Android unit tests, lint, debug/instrumentation assembly, APK identity/signature and install-over-existing preservation. This is baseline evidence only, not S7 validation.
- Exact-head CI run `44907881554` passed on `bfe40a182b1e283699a8c4c36bf9c612f83981c7`: source verifier, runner tests, core/app unit tests, lint, debug/instrumentation assembly, identity/signature and install-over-existing preservation. Write-interruption review hardening is included
- **Local:** no Gradle/Android SDK or checked-out project tree, so no local test/lint/build was run.
- **Release:** no canonical release APK produced. Available CI debug identity `app.memo.android.debug` is not an update for `app.memo.android`; physical-device acceptance remains open.

---
# Verified APK evidence — 8 November 2026

- **Workflow:** [Memo Android build #223](https://github.com/ysfclc/memo/actions/runs/42530596381), run ID `42530596381`, completed successfully.
- **Built commit:** `c4cfba812362fd5f69cc72026a935fe77a4d6dfc`.
- **Artifact:** `Memo-Android-debug-APK`, artifact ID `13637183644`.
- **APK:** `Memo-Android-debug.apk`, package `app.memo.android.debug`, version code `223`, version name `4.0.0-memo-debug`.
- **APK SHA-256:** `670acd9192f4b02e7aea1c23e456036b2ad3a98f5d48d57ef7c895a72e8d22b2`.
- **Pinned signing certificate SHA-256:** `a15b8b21e4d9ef43cbba01e8230491796c75c6ee41b3f5c674558aced5fb134a`.
- **Source continuity:** the 9 November baseline `9edf9876010371a6619d0f7a43fd5024a90c904b` is one commit after the built source. Its only changed paths were `BUILD_STATUS.md`, `SOURCE_SHA256SUMS.txt`, `notes/README.md` and one import-history note; Android source paths were unchanged.
- **Not established by this record:** the newer UX/navigation branch, the current mainline integration candidate, and physical-device install-over-existing acceptance. A fresh CI build is still required for any newer integration commit.

This dated evidence supersedes older historical statements below that say no APK had ever been built. Those statements remain as records of earlier checkpoints; do not rewrite their historical context.

---

# Build and verification status — 8 November 2026

## Current source increment — typed TaskSpec DAG proposal boundary (CI verified; execution integration pending)

- Added the canonical typed TaskSpec contract, dynamic fan-out/join DAG compiler and exact-runtime capability assembly.
- Added a strict parser for untrusted model task proposals. Runtime/capability mismatches, malformed contracts, cycles, invalid budgets and unapproved external writes fail closed. Memo generates idempotency keys itself.
- Added core JVM regression tests and static source-verifier checks. Existing schema-v1 graph serialization is preserved.
- Exact-head integration CI run #1149 (`45002690812`) passed on `060853bd8e2ff07cb1445980430461e048067e7f`, including core/app tests, lint, APK assembly and emulator install-over-existing data preservation. This is not yet connected to Talk's model planner and does not execute tasks. Durable node state, runtime dispatch, policy integration, pause/resume and postcondition evidence remain future P2 work.

### Previous source increment — encrypted storage isolation (acceptance pending)

- Working branch: `ysfclc-patch-1`; latest inspected source/workflow/acceptance branch snapshot before this status-only update: `1a9a8f4ca84b8dfe7257ebfa270e68c586885d89`.
- `EncryptedVault` and `SynthStore` now use separate canonical files while preserving their original Android Keystore aliases, encryption envelopes and schema. The old `synthos-vault.bin` remains untouched as a migration source.
- Legacy ciphertext must authenticate with the corresponding existing key before it is copied. Corrupt, unknown or damaged-header payloads fail closed. AtomicFile workspace backup recovery is handled.
- Added Android instrumentation coverage for real encrypted workspace and native workflow records, version-increasing signed install-over-existing, both legacy migration paths, independent writes, corruption, damaged headers and unknown formats. The test uses isolated private storage to avoid touching user data.
- CI has been updated to build the instrumentation APK and run seed / verify around `adb install -r` on an API 35 emulator. Direct source changes use the checked-out branch source; the historical ZIP is not re-extracted over newer source.
- The workflow was restored to one preflight/build path after a duplicated tail was caught in review. Direct-source mode is now a single checked-out-source path. `BUILD_STATUS.md` is excluded from triggers because CI itself writes that file; the source verifier enforces this to prevent recursive builds.
- The vault-error screen now exposes both plain JSON and passphrase-encrypted backup restore; share-sheet capture waits until vault recovery succeeds. The instrumentation fixture lives in its own persistent private-files subdirectory, separate from Memo's root vault files.
- Instrumentation also simulates an interrupted AtomicFile write by restoring a valid encrypted workspace from the .bak file, and verifies that the backup is consumed into the canonical file.

### Verification not yet confirmed

- **GitHub Actions:** the connected repository status/run lookup returned no checks or workflow-run records for the inspected source commit. This is not a passing result and does not establish whether Actions started. Inspect the workflow run and its artifacts before treating the increment as verified.
- **Android build:** Kotlin/Java compilation, `:core:test`, `:app:testDebugUnitTest`, lint, APK assembly, instrumentation execution and emulator upgrade acceptance have not been observed for this increment.
- **Local environment:** no usable Gradle installation or Android SDK is available to execute the Android build here.
- **Physical device:** no install-over-existing test has been performed on the user's phone. Emulator success, when obtained, is not a substitute for this gate.
- The 5 November run #99 and its APK remain historical evidence for the then-current source; they do not prove this 8 November change.

**Status: source implementation committed; CI/device acceptance open. Do not distribute a new APK or mark M0.C1/M0.C2 complete until the exact branch revision passes the full workflow and the physical-device checklist is recorded.**

# Build and verification status — 28 October 2026

## Verified in the current source workspace

- `python3 tools/verify_source.py`: passed. Checks required integration files, confirms the `:core` module contains no Android framework imports, parses Android XML, checks microphone/notification/boot permissions and receivers, verifies language/notification catalog markers, and confirms CI accepts only the canonical ZIP, verifies its per-file SHA-256 manifest, checks the Memo-only launcher boundary, and includes core/app test, lint, and APK tasks.
- `python3 -m unittest discover -s tests -v` from `remote-runner/`: **12/12 tests passed**. Tests cover bearer-token authentication, explicit approval, workflow bounds, sensitive-text rejection, durable interrupted-job status, and final postcondition verification.
- All **10 Android XML files** parse successfully.
- The current source tree contains the persisted English/Polish/Turkish language preference, exact-string translation catalog/tests, tap-to-talk input, local notification center, daily reminder scheduling, workflow status notifications, and their manifest permissions/receivers.
- Cross-build feature inventory exists in `FEATURE_AUDIT.md`; priorities and acceptance criteria exist in `PRODUCT_GAP_REGISTRY.md`.

## Not verified — do not claim as passed

- Android/Kotlin compilation, Gradle JVM tests, Android lint, APK assembly, emulator tests, Accessibility behavior, real-device voice recognition, notifications, app automation, and remote paired-device behavior.
- I attempted `./gradlew --version`; its pinned Gradle download failed because this environment could not resolve `services.gradle.org`. No Android SDK/Gradle installation is available to finish the build locally.
- No APK is included or claimed to have been built. Use `.github/workflows/build-apk.yml` in GitHub Actions as the build gate, then install the resulting APK and complete `DEVICE_ACCEPTANCE_CHECKLIST.md`.

## Current release status

**Development source package; not release-certified.** Do not distribute as production-ready until Android CI is green, real-device acceptance is complete, the remaining product gaps are reviewed, and release signing/security checks have been completed.


## Director's Cut source reset — 28 October 2026

- Replaced the old duplicate Activity UI with `app.memo.android.runtime.MemoRuntimeBridge`; the accessibility service now reports status through Memo's listener boundary.
- Recentered the home experience on unsent conversational capture, linked records/sources, review attention and work continuity.
- Renamed active Compose app, viewmodel and design-token entry points to Memo-specific names. Extracted platform-independent domain contracts and deterministic rules into a new `:core` JVM module. Existing encrypted-vault aliases and filenames are intentionally unchanged.
- Updated `tools/verify_source.py` to cover the new product boundary and prompt handoff.
- Local Gradle compilation remains unavailable in this environment because the wrapper distribution cannot be downloaded. Run the delivered GitHub Actions workflow before treating this archive as build-verified.


## 28 October 2026 — exact-content approval slice

### Verified in this workspace

- `python3 tools/verify_source.py`: passed after adding the exact approval dialog's Polish/Turkish strings. Static translation scan: 283/283 eligible literal `Text()` labels across six scanned Compose UI source files have catalog entries.
- `PYTHONPATH=. python3 -m unittest discover -s tests -v` from `remote-runner/`: 12/12 passed. (Running the same discovery command from the project root fails because `server` is imported relative to `remote-runner/`; use the command above.)
- The actual `ActionApprovalLedger.kt` compiled with `kotlinc` in an isolated harness using minimal snapshot/evidence stubs. That harness passed proposal → approval → begin execution → evidence-backed completion, missing-evidence review, changed-payload invalidation, and audit-tamper detection. This validates the ledger logic's tested branches, not the Android/core integration or JSON codec.
- Added `ActionApprovalLedgerTest.kt` and schema v4 round-trip/tamper test. These tests have **not** been run through Gradle yet. Added `ActionApprovalInboxScreen.kt` under More with queue/review/history filters, exact-payload/audit inspection, rejection, guarded routing to a matching live browser approval, and explicit review for uncertain outcomes. The inbox cannot approve saved history.

### Blocking verification

- `./gradlew :core:test --offline --no-daemon` could not run because the Gradle wrapper attempted to download Gradle 8.14.6 and DNS resolution for `services.gradle.org` failed. Kotlin compilation of the full project, core JSON tests, Android unit tests, lint and APK build remain unverified.
- Browser WebView behavior and exact prompt approval must be tested on a real device after CI compilation passes. Global pause/stop and adoption of the shared ledger by native/guest/publication runtimes remain open product tasks. The new central inbox still needs Android compile and device acceptance.


## 2026-10-28 source increment

The action inbox and first top-level stop control are present in source. Static/source verification and guest runner tests are not substitutes for Kotlin/Compose compilation. Full Gradle testing remains blocked locally by the unavailable Gradle distribution download; no APK or device acceptance is claimed.


## 5 November 2026 — CI run #71 regression and correction prepared

- The single `incoming/memo.zip` contract now passed preflight; the duplicate archive from run #70 was no longer present.
- Run #71 passed safe ZIP validation/extraction, full source-tree synchronization, checksum refresh, `tools/verify_source.py`, and all 12 remote-runner tests.
- Kotlin compilation also passed. `:core:test` ran 52 tests and found one failure: `CapabilityCompilerTest.optionalRuntimeIsSelectedButNeverPretendedToBeEnabled`.
- Root cause: the generic `app` BUILD keyword was checked before the explicit `automate` AUTOMATION keyword. The request “Automate a sequence in my Android app” was therefore routed to BUILD.
- This snapshot corrects classifier precedence and strengthens the regression tests. An isolated Kotlin/JVM harness passed the explicit automation route, the optional-permission runtime contract, and a negative BUILD classification for a workflow-editor implementation request.
- Full Gradle tests, Android app unit tests, lint and APK assembly remain pending CI confirmation after this correction. Do not mark the fix integrated or build-green until a later Actions run passes.
- Detailed evidence: `docs/handoff/ci-history/run71-failure-2026-11-05/README.md` and the retained Gradle XML/HTML test reports.

## 5 November 2026 — CI run #72 ZIP metadata failure and repair

- Run #72 (`41965700176`) reached the new canonical `incoming/memo.zip` workflow and passed preflight.
- Safe extraction stopped before source integration with: `ZIP validation failed: symlink or special file is forbidden: 'Memo-Android/.github/workflows/build-apk.yml'`.
- The project files were ordinary files. The archive producer had written Unix permission bits (for example `0644`) without the required Unix file-type bits (`S_IFREG`). The ZIP validator correctly rejects ambiguous/special-file metadata, so it rejected those entries.
- Rebuilt the same source archive with Unix ZIP metadata explicitly set to regular files/directories. Source contents are unchanged by the metadata normalization; the archive SHA-256 changed.
- Revalidated CRCs and archive entry modes; no symlinks or special files remain. `tools/verify_source.py` passes and the remote-runner suite passes 12/12.
- The next CI run must still confirm ZIP validation, the full 52+ Kotlin core test suite, Android unit tests, lint and APK assembly. Do not mark CI green based on local archive checks alone.

## 5 November 2026 — CI run #73 Android Kotlin compile failure and repair prepared

- Run #73 (`41966362723`) passed single-ZIP preflight, ZIP validation, exact source synchronization, all 182 source checksums, `tools/verify_source.py`, the remote runner suite (12/12), and `:core:test`.
- Android compilation then failed in `:app:compileDebugKotlin` with eight diagnostics across four files: cross-module smart-cast of `transition.action`, a missing `heightIn` import, two references to `browser` declared later in the composable, a missing rounded `Edit` icon import, unsafe access to nullable `selectedConversation`, a missing rounded `Bookmark` icon import, and an unresolved `Divider` in `WorkspaceScreens.kt`.
- Corrected the underlying seven source defects: capture the action in a local immutable value; add the missing Compose layout/icon imports; move the stop helper below browser-session initialization; use a nullable-safe conversation lookup; and use Material 3 `HorizontalDivider`.
- The source verifier and runner suite are to be rerun on this repaired archive. This environment has no Gradle installation or Android SDK, so the corrected app has not been compiled here.
- Android Kotlin compilation, app unit tests, lint and APK assembly remain pending the next Actions run. No APK or green-build claim is made.
- Detailed diagnostics and edits: `docs/handoff/ci-history/run73-kotlin-compile-2026-11-05/README.md` and `Memo-Build-Validation.txt`.


## 5 November 2026 — CI run #74 lint diagnosis and repair prepared

- Run #74 (`41967437305`) passed ZIP preflight/validation, source synchronization and checksum verification, `tools/verify_source.py`, the remote runner suite, Kotlin compilation, all 53 core tests, and all 14 Android app unit tests.
- The build stopped at `:app:lintDebug`: one blocking `MissingPermission` error at `MemoNotificationCenter.kt:119`, plus 54 non-blocking warnings and 5 hints. APK assembly and signature verification were not reached.
- The cause was the notification call lacking an explicit Android 13+ `POST_NOTIFICATIONS` runtime-permission check. The manifest declaration and UI permission-request flow were already present.
- The current source snapshot now checks `ContextCompat.checkSelfPermission` before posting and catches `SecurityException` if permission is revoked between check and notify. No lint suppression or baseline was added.
- The warning backlog remains open and is not claimed as resolved. Full Gradle/lint/APK validation is pending the next Actions run; the local environment lacks the pinned Gradle distribution and Android SDK.
- Detailed evidence and repair notes: `docs/handoff/ci-history/run74-lint-notification-permission-2026-11-05/README.md`.

## Automated import — 2026-11-05 05:35:41 UTC

- Source upload commit: `27fa8c6c69ce760699c5bd4969e047921da91d4a`
- Archive SHA-256: `27ffccf2e162fb40ac002547bcc16cb3c568f9606ef72806a571a1dac0668d02`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/41974521703

## Automated import — 2026-11-05 13:14:24 UTC

- Source upload commit: `d173d5fa59c29fba66b6af95ad32360932698a14`
- Archive SHA-256: `de8084c2e7375eae9eb2b01ac0e12bb926ce3fc71678cbda6be9d2c47fc9ab48`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/42033097252

## Automated import — 2026-11-05 13:34:04 UTC

- Source upload commit: `ddc1496d62c8105b513c710cb026a2fb8b38a2c4`
- Archive SHA-256: `25e45ddb043dbbdacf7e10e8a0463d5d4454331c43f7a440b7adec3c17524840`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/42036053682

## Automated import — 2026-11-05 14:01:19 UTC

- Source upload commit: `9445f36c82121ced367549313c95d247296b5465`
- Archive SHA-256: `bb70a6874e16f5d0787c319d82fa28c7dfd8ea84087dd6771eaacf93bc69eae0`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/42040141893

## Automated import — 2026-11-05 14:52:49 UTC

- Source upload commit: `382c65c1bf6dbc37d87fd766bf4796a2e76a400d`
- Archive SHA-256: `5d63a35d2ec33c52059870291badd4d6d4688f438f7fb6ae3acbd91dca857022`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: pinned persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/42048273575

## Automated import — 2026-11-05 18:15:11 UTC

- Source upload commit: `d11b83ad13e731e851d6e169662d0a3c91ddb2a6`
- Archive SHA-256: `36d53269900d3b92a0eb8d77ad7a271be1f3d0bbe08666ae450b8019c7ff941a`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: pinned persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/42081787582

## Automated import — 2026-11-05 18:24:30 UTC

- Source upload commit: `2ffb812c689bea3e5b91be803cce022aad47be29`
- Archive SHA-256: `aa74c88ba1563cb5bd176a07f5c93307c29260263d2104cdffe65f827976cbe1`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: pinned persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/42083077434

## Automated import — 2026-11-08 22:38:19 UTC

- Source upload commit: `c4cfba812362fd5f69cc72026a935fe77a4d6dfc`
- Archive SHA-256: `71d0a807785119da052b5b7ac7647f8d3463b9bc764a2448022cbf801903bac7`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Signing mode: pinned persistent upload keystore
- Workflow run: https://github.com/ysfclc/memo/actions/runs/42530596381

## Automated import — 2026-11-21 11:59:23 UTC

- Source revision: `adf58109af909358940e7361251669377e2a84d5`
- Archive SHA-256: `cf4058bd600219ee1e3c0b84430007a3256ea3cbef2ba6e4a8a2618912d0fded`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Build/test signature: ephemeral CI debug key; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/44901392061

## Automated import — 2026-11-21 17:01:35 UTC

- Source revision: `d189a732416c241d1e5d94d6a20d6a7e11345034`
- Archive SHA-256: `bb6e6447790aac0d4390a0cc36b4f7dfb770c823c0ad134064569ee2e6689d58`
- Required source, runner, JVM, lint and APK identity gates: PASS
- Build/test signature: ephemeral CI debug key; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/44927379252

## Product integration candidate — 21 November 2026

- Integration branch: `build/product-core-integration-2026-11-21`, based on current main `d80f19ae6ff956392cbe11c2b1aaead1758a7d19`.
- Integrated M3.A4-S7 shared capability postcondition verification from PR #17. Exact source head `bfe40a182b1e283699a8c4c36bf9c612f83981c7` passed Actions run `44907881554` (source verifier, remote runner, core/app unit tests, lint, debug/instrumentation APK assembly, package/signature and emulator install-over-existing data preservation).
- Preserved the current main Talk/Work scrolling repair and added the binding UI regression/device acceptance gate from PR #18.
- Exact-head integration CI run #1149 (`45002690812`) passed on source head `060853bd8e2ff07cb1445980430461e048067e7f`; documentation-updated head `a7eb5e5787b70f7517dbbe5acf490e71da52ac52` passed run #1150 (`45003595826`). No canonical release APK or physical-device acceptance is claimed.

## M3.B1-S1 — Talk-created private Markdown artifacts (integration branch)

- Added `workspace.save_artifact` as a registered local-write capability in the shared Talk dispatcher.
- Saves encrypted `STUDIO_ARTIFACT` records with source conversation/message provenance, source excerpt digest, content digest, version and DRAFT status. The shared engine requires exact read-back verification before reporting success.
- Studio lists Talk-created drafts. The existing Evidence dialog supports edit/revision history, copy and Markdown export; user edits refresh the content digest and increment the version.
- Added core policy tests and source-verifier/runtime-registration guards.
- Exact-head Android CI run #1149 (`45002690812`) passed on `060853bd8e2ff07cb1445980430461e048067e7f`; documentation-updated head also passed run #1150. No phone acceptance or release APK claimed. Supported output is Markdown text only; file/code, PDF/media and publishing remain open.

## M3.A4-S8 — Approved browser prompt submission (updated integration head)

- `browser.submit_prompt` is wired into Talk as an `EXTERNAL_WRITE` capability with exact destination/prompt approval, one-use action-ledger consumption, visible composer submission verification and encrypted evidence read-back.
- Action-ledger completion occurs only in the adapter postcondition after evidence verification. Changed page, hash mismatch, cancellation or uncertain outcome stops at `NEEDS_REVIEW` without replay.
- Exact-head integration CI run #1149 (`45002690812`) passed on `060853bd8e2ff07cb1445980430461e048067e7f`, including source verification, remote runner, Android unit tests, lint, APK assembly, identity/signature and emulator install-over-existing data preservation. Physical-device approval/rejection/stale-page/uncertain-send acceptance remains pending.
- Physical-device approval/rejection/stale-page/uncertain-send acceptance remains pending. No release APK is claimed.

## M3.A4-S9 — Consent-gated stable browser response capture (updated integration head)

- Added `browser.capture_response`, available only when browser-page sharing consent is enabled and a completed approved prompt submission is present.
- It verifies the original prompt baseline, waits for a new stable response, saves encrypted response evidence and returns the response as explicitly untrusted source material. It never resends a prompt; baseline loss/timeout becomes NEEDS_REVIEW.
- Studio exposes both submission and response records in a dedicated Browser research evidence section. Runtime policy and source-verifier regression guards added. Exact-head integration CI run #1149 passed on `060853bd8e2ff07cb1445980430461e048067e7f`; physical-device response/consent acceptance remains pending. No release APK is claimed.

## M3.B1-S1 artifact slice — exact-head CI PASS

- Run: `44953421742` — commit `ae6ef31976d7f35339715a16933ec73e21210af5`.
- Passed: source checksum/invariant verification, remote-runner tests, core/app unit tests, lint, debug APK assembly, package/version identity, APK signature verification, and emulator install-over-existing with app-private data preservation.
- Release-signing job was skipped; this was not a canonical release APK. Physical-device acceptance remains pending.
- This run predates the subsequent approved browser prompt/response additions. Those changes require the newer exact-head CI run.

## M3.A4-S8 — approved browser prompt submission CI PASS

- Run: 44954196829 — commit 23073011b9c411945c12531ce8483ac0a6d2b4b5.
- Passed: source checksum/invariant verification, remote runner, core/app unit tests, lint, debug APK assembly, package/version identity, signature verification and emulator install-over-existing data preservation.
- Release-signing job was skipped. This run predates M3.A4-S9 response capture and the latest Studio browser-evidence visibility changes. The newer response-capable head needs its own exact-head CI. Physical-device external-action acceptance remains pending.

## M3.A4-S9 — integrated browser prompt/response CI PASS

- Run: 44954878877 — commit bac787645ee85958132d56e8524c53325b536c06.
- Passed: source verification, remote runner, Android unit tests, lint, debug APK assembly, package/version identity, APK signature verification and emulator install-over-existing app-private data preservation.
- Release artifact preparation and isolated signing were skipped. Physical-device browser consent, provider DOM, approve/reject and uncertain-send acceptance remain pending.


## M3.B1-S2 — Verified user-directed Studio Markdown export

- Added a core export policy for bounded UTF-8 text payloads, safe filenames, supported text MIME types and SHA-256 digests.
- Studio export writes only to the user-selected Android document URI, then reopens that same URI and verifies the exact bytes before reporting success.
- A write error, unreadable destination, truncated file or digest mismatch is reported as unverified. No arbitrary filesystem access, new plaintext storage, PDF/binary generation or background export is claimed.
- Core tests cover filename sanitization, MIME/size limits, UTF-8, exact digest read-back and failure cases.
- Exact-head GitHub Actions run #1149 (`45002690812`) passed on source commit `060853bd8e2ff07cb1445980430461e048067e7f`; the documentation-updated PR head `a7eb5e5787b70f7517dbbe5acf490e71da52ac52` also passed run #1150 (`45003595826`). Both passed source invariants, remote-runner tests, Android unit tests, lint, debug APK assembly, APK identity/signature checks and emulator install-over-existing data preservation. Isolated final signing and release artifact publication were skipped. Physical-device export acceptance remains pending; no production-signed APK is claimed.

## Automated import — 2026-11-23 22:56:29 UTC

- Source revision: `aebc7d9a1e1631bba7b4985e5853d2d603efe2cd`
- Archive SHA-256: `c5693f9d601f5498cede032432c107884bc263e74cbf233f9d3cdca4d4b10732`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/45283218487

## Automated import — 2026-11-25 09:23:11 UTC

- Source revision: `804c6e3da5abff8081816509e8f67cbef45efde3`
- Archive SHA-256: `ba632879e884c460ea16308a1972a3f58ac73eecf007eed1bb2dc34c0dbebbd3`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/45583930081

# Build and verification status — 26 November 2026

## WF-13 — APK version monotonicity (exact-head CI passed; device acceptance pending)

- New branch: `fix/apk-version-monotonicity-mainline-2026-11-26`, based directly on current main.
- Gradle now derives the default versionCode as `floor(sourceCommitUnixSeconds / 4)`. It rejects missing Git history, malformed timestamps, a scaled value not strictly greater than the parent's, and values above 2,100,000,000. Four-second source timestamp resolution leaves a multi-century version-code range rather than consuming the limit in roughly a decade. The explicit `MEMO_VERSION_CODE` override is retained for controlled CI baseline construction and is range-validated.
- GitHub Actions reads and validates the same two-commit timestamp sequence and scaled values before comparing the built APK identity; its install-over-existing test uses the same scaled source value. CircleCI validates the same scaled parent/current ordering before setting the explicit Gradle value.
- `tools/verify_source.py` now guards against runner-specific counters and requires the shared source-derived policy in all three build paths.
- No application ID, versionName, signing key/certificate, encryption key alias, storage schema, backup format, or application data behavior was changed.
- This is a mainline transplant of the useful PR #9 versioning change, not a merge of its diverged branch. Its unrelated Talk source-verifier change was excluded.
- **CI iterations:** run #1270 caught Groovy's `/` operator producing a decimal; no APK was produced. Replaced it with `Math.floorDiv` so Gradle emits an integer versionCode. Run #1272 passed on the preceding code head `fff5b1b954090d5a17a30956083e02e22d2fbecb`; exact latest PR head validation is recorded below.
- **Exact-head CI evidence:** Actions run #1273 (`45841609952`) passed on exact PR head `b20677e4e3e3353ea53f97a3443bd7814b953f0d`: source verification, remote-runner tests, core/app unit tests, debug/release lint, debug/release APK assembly, APK identity/version/signature inspection, and release-package emulator install-over-existing. Both encrypted-store instrumentation phases reported `OK (1 test)`; both encrypted stores and the private-data sentinel survived the in-place update.
- **Version evidence:** CI merge-ref versionCode `448926027`; previously verified mainline release versionCode `1190`; package remains `app.memo.android`. The scaled timestamp formula is `floor(sourceCommitUnixSeconds / 4)`, with current scaled code strictly greater than the parent's and bounded by `2,100,000,000`.
- **Artifact boundary:** PR validation uploaded only `Memo-Android-Build-Reports` diagnostics. It skipped persistent signing and final APK publication; no installable release APK is claimed.
- **Still outstanding for the overall APK gate:** physical-device update using the pinned certificate, dependency vulnerability assessment, and coverage comparison. No uninstall/reinstall workaround is permitted.
- **Release blocker remains:** the user-installed package and certificate must be confirmed before installing any candidate. The existing known release artifact is package `app.memo.android`, version code `1190`, pinned certificate SHA-256 `a15b8b21e4d9ef43cbba01e8230491796c75c6ee41b3f5c674558aced5fb134a`.
- **Four-second bucket edge case:** the documentation-only branch head `fd7fb3e771d4294a7a539ccacdde4b6782ba7627` was committed at `15:48:31Z`, only three seconds after its parent (`15:48:28Z`); both direct-branch timestamps floor to versionCode `448927027`. A direct build of that branch head must fail closed rather than reuse a versionCode. GitHub pull-request validation checks out the synthetic PR merge ref, so its timestamp/parent pair is distinct; do not infer direct-branch behavior from the PR run. Mainline push and CircleCI behavior must still be verified on the actual merge commit.


## Automated import — 2026-11-26 16:22:58 UTC

- Source revision: `cce4cfd8c5f951697408004ab105a56cfd2c60ad`
- Archive SHA-256: `e643afa5684f71d29e9d7fb40ac0157d0bad1f374ca4ba137ffe950105c0354c`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/45857259677


# Product build status — 27 November 2026

## Talk → Work dynamic plan creation (source implementation; exact-head CI pending)

- Branch: `feature/talk-dynamic-work-plans-2026-11-27`, based on main `00f32176e2e996a4b53715190270e76438716008`.
- All new home intents now enter Talk's canonical execution path; the keyword-based deterministic template shortcut was removed.
- Added the registered `workspace.create_work_plan` capability to Talk. The model proposes a typed dependency graph; `WorkflowTaskProposalParser` validates exact runtime/capability ownership, graph structure, budgets and approval gates.
- A validated graph becomes an encrypted Work draft with ordered pending checkpoints, contracts and exact Talk source-message provenance. The adapter verifies the saved graph and DRAFT state by reading it back from the workspace.
- Added pure-core policy tests and source-verifier checks. No schema, encryption, backup, package, signing or external-action behavior changed.
- **Important boundary:** this creates a real, editable plan only. It does not execute graph nodes. The existing iterative Talk engine still executes only its registered callable adapters; full durable DAG execution remains future product work.
- Exact-head GitHub Actions validation: pending. No local Gradle/Android build, release APK or physical-device acceptance is claimed.
- Checkpoint: `docs/checkpoints/2026-11-27-talk-dynamic-work-plans.md`.

## Automated import — 2026-11-27 04:45:16 UTC

- Source revision: `f1f865ac1bcea73f68eab89c28fea77544f88561`
- Archive SHA-256: `92d3f73c60e6372a2fc060ba733d58072b5f95eb7ea809671b78b3a0f316a1f3`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/45941121247

## Automated import — 2026-11-27 15:21:39 UTC

- Source revision: `8aa7e54dd02e91831ce9650bd3fe62c9355479b8`
- Archive SHA-256: `bb7aed178d399e4444f1aad046b3f0ac3de5ee3a2231bdacee91c792d2051708`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/46023201077

## Automated import — 2026-11-29 08:10:19 UTC

- Source revision: `b3ef0a2d60266dbd13585fd8b11c480c2e1cba23`
- Archive SHA-256: `27f68d24f2e390439d2b87cc5c6e55a24f8dcf0d0a2f7a7ddec46e1670a160e1`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/46240689757

## Automated import — 2026-12-03 22:56:43 UTC

- Source revision: `84c962c02acbeab5e7b8ebe200b94da7aef5bcac`
- Archive SHA-256: `a23166e317c30b992e4f3b28f48501d8a84efa6e00369e42275e50b193c41702`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47221477160

## Automated import — 2026-12-04 12:18:36 UTC

- Source revision: `d3572e83988b96a540b11dfde1e84a7f118cfe26`
- Archive SHA-256: `1b287994afcbdc5625bfb0f2f51a72c6b8f04a677716fef1a243e70c276d5a81`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47331087889

## Automated import — 2026-12-05 18:32:41 UTC

- Source revision: `c188f822d5f74cb9c388a3eb1f2e6c9480653a52`
- Archive SHA-256: `be1b445b86b9d2e833bdf997c2ccd2bac66bf815af78ce96aa1bd1960b1a8b4c`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47553701619

## Automated import — 2026-12-05 19:14:00 UTC

- Source revision: `70a6e3af2866c39da034c9fcdf7fd5b1c6a3e59b`
- Archive SHA-256: `ab0cfd30bb608a30fa28f0c02d0e1f5b26b95eeac5980fc2e701fbd8385e39b8`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47557699164

## Automated import — 2026-12-06 15:55:41 UTC

- Source revision: `de97ef581ecd814cc76c42d709f91d3cfbebe76d`
- Archive SHA-256: `7046843c411abcb804a6c6b09eb776023f699aa0110715537e6fe7f8160d6447`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47668536906

## Automated import — 2026-12-06 16:10:41 UTC

- Source revision: `745919f87422a1fa3151c625c34affff1e6f06f4`
- Archive SHA-256: `0eef89092c22fd165401194e9607723c9142da911f899ff4aeb1d9ddd219220f`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47670791391

## Automated import — 2026-12-06 16:45:24 UTC

- Source revision: `fdcf8ccd09483afd419e57fd26554e9b5b21f1c4`
- Archive SHA-256: `107f0be53232ca2dbf5e9f6e88278d270df41b78d696f019ccbb0a7e129b2ec9`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47674176478

## Automated import — 2026-12-06 17:44:22 UTC

- Source revision: `3a10513922388fd8c46f0fd9fe0c6256baacadc0`
- Archive SHA-256: `989e3e764ea404709a1a1e045c136732e14f5bfac4aa7209b596cd4598c42eda`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47680446223

## Automated import — 2026-12-06 18:12:04 UTC

- Source revision: `113ad9117d9cef3117a95bd58456cf830f4e23c5`
- Archive SHA-256: `f51b78bd7d82b9d8924d2959e1e15479c1fdce3004c03b4adbd5b97200d14eba`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47683163167

## Automated import — 2026-12-06 18:54:58 UTC

- Source revision: `c62502dc423432e588f2db3d2a828c325aa84669`
- Archive SHA-256: `499034cb4552a6e753f4721bb3e2b025a16eb0a6daa63dad670dbd183e6f5bc8`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/47687530162

## Automated import — 2026-12-25 12:04:02 UTC

- Source revision: `0aa4ba3502d7854415e92cb563083df039094fca`
- Archive SHA-256: `397db918488a818ce31a67ad7eda75f7c008b302b8dbc577a81b82553b2fa766`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51781216116

## Automated import — 2026-12-25 12:23:11 UTC

- Source revision: `3422af5664ca162c9ebdd7d565a390c7be078f5f`
- Archive SHA-256: `e9febf7b799ae0219488a688bfa12dc85f234bb2b7f5d05e240b42bcf4daae6f`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51783379936

## Automated import — 2026-12-25 13:39:47 UTC

- Source revision: `55cf2ae578e743ed71bcfec3fe46ad1afd02e88c`
- Archive SHA-256: `25424cfc9e2e26ddb7eae1f50f14c23f21f2017918c7ff1ab754b2570317f3bb`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51793024989

## Automated import — 2026-12-25 15:07:26 UTC

- Source revision: `aecb84cf39b2384556c5223fe7fd53b7df60a0d8`
- Archive SHA-256: `e19e2c99363b549322b8dafc725b7c5a0df563161c3d11019f239e2c882c91f1`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51803391559

## Automated import — 2026-12-25 16:16:00 UTC

- Source revision: `4d5ca26f010d1235161453d3a0533cd8926927b1`
- Archive SHA-256: `9a96d5635afd465ec527f860cec4d1cde9da99cc7c751a139c3dea0a98e3b7eb`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51812183390

## Automated import — 2026-12-25 16:35:40 UTC

- Source revision: `3e4ab03c37bb2b135a6e5a54976155efdd3cc44c`
- Archive SHA-256: `910af67ed6655c15bff518a9dc97b4f4f61bf44a72988ab20d50edfdf9d360d0`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51814663864

## Automated import — 2026-12-25 16:48:40 UTC

- Source revision: `d4a15f4081e9104bc17f79e42cb0f52c2d45e363`
- Archive SHA-256: `f5f157d129b07c23f3a6b82f1567243dc6808f89be49dd00669b34ef6ec125aa`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51816412441

## Automated import — 2026-12-25 17:11:23 UTC

- Source revision: `2f42dca0295d2fc816565c3b4afe082e675280ed`
- Archive SHA-256: `60636b7694c00e9a74ab9ef1ffa9efb9d0abe8038dda6e2afd352ca94bff519c`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51818937953

## Automated import — 2026-12-25 20:11:40 UTC

- Source revision: `ee54a9babd7a3d739a8a0383a5efdc63198380f5`
- Archive SHA-256: `a4c6ca2d244638bf064800f1b203f667a463d63087bbcb761aac0ef2d980213c`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51840511346

## Automated import — 2026-12-25 20:57:33 UTC

- Source revision: `f6a5f5311ab11795fb8b2739676abe7ec36f2855`
- Archive SHA-256: `d271bb49a69344a501dee5a62d077625883947682c62c3482f6c6b3a3954f0a2`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51846079716

## Automated import — 2026-12-25 21:52:57 UTC

- Source revision: `25fe615833680d41eec1289ff65f2c639973c1bc`
- Archive SHA-256: `fb79b93e4c73b70e0945b1b988f16628ca39f16035d1f0988e544ddfaaef35aa`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51852571234

## Automated import — 2026-12-25 23:44:22 UTC

- Source revision: `63cf1968f42c24aefd3a7ed644821ce10c1f72aa`
- Archive SHA-256: `b2eae2ab81c4c543165690e298db3809e9fe0ac57315c137c730172c35a956a9`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/51865052386

## Automated import — 2026-12-29 00:53:29 UTC

- Source revision: `e1494a2522231ce471331b43ed21becb8baabc37`
- Archive SHA-256: `aaaea34a966a484b7b90ac1978ffa310140031534ea2940e2bd582dc89732b59`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/52419568889

## Automated import — 2026-12-29 01:11:10 UTC

- Source revision: `fe84e0e0026da7d0080bdb3aaddfde3cbc967ab4`
- Archive SHA-256: `365e04d107ab9a03b2c5ee3a52a8041033a58a970cb368694a6ae6e25eaf2e98`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/52422099895

## Automated import — 2026-12-30 02:14:13 UTC

- Source revision: `61d1258aa10d04b1365d4ed429c3b6c0763b341e`
- Archive SHA-256: `3a8848c47a514a636931c21e29c5038dd61a6a3292b5216f8f3fd50232d0d6be`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: `Memo-Android-release-arm64.apk`; versionName `4.0.0-memo`, versionCode `449649082`; 23,736,708 bytes; SHA-256 `eb19c1bbea7e7c3bf4ed6a6eedf126d81f6365b096f48f83dde0ef60519871f6`.
- Pinned signing certificate SHA-256: `a15b8b21e4d9ef43cbba01e8230491796c75c6ee41b3f5c674558aced5fb134a`.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/52659893302
- Prerelease publish/asset re-download verification: https://github.com/ysfclc/memo/actions/runs/52659893259

## Automated import — 2026-12-30 02:27:15 UTC

- Source revision: `921c22c49ce7512bf49513bde01f7214951f39e8`
- Archive SHA-256: `dc53e17c6d5bdb181cc90e534d610407df8dddc6cae0897872e987c095ae8f67`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/52662150171

## Automated import — 2026-12-30 04:21:49 UTC

- Source revision: `daa47f183e6b77898a94a463ec525373d8b67520`
- Archive SHA-256: `c99a41dc8107c5bdac1bcc77c0f1e17ac9418c4d7a8658df15d65caf9ad525bb`
- Required source, runner, JVM, debug/release lint, release instrumentation and APK identity gates: PASS
- Release package: ; final pinned signing is isolated.
- Workflow run: https://github.com/ysfclc/memo/actions/runs/52676968884
