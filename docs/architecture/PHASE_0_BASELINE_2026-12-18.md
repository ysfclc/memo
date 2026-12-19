# Phase 0 evidence-backed baseline — 18 December 2026

**Status:** In progress; not accepted. This is a repository/source assessment, not an implementation-completion claim.  
**Assessed source:** main at **4a3b3dcb7dc28c5e32cffac8bf6aff6d7fb1a93f**  
**Git tree:** **9aad2029c32227f173c364d2bb8e4d225117cb97**  
**Recovery reference:** **archive/phase-0-baseline-2026-12-18-4a3b3dcb**  
**Assessment branch:** **architecture/agentic-environment-program-2026-12-18**

## 1. Executive finding

Memo already contains substantial, valuable implementation. It is not a project that needs to be restarted.

The current mainline has a real, bounded model-directed Talk execution loop; a shared Talk/Work composition host; encrypted run, approval and Work-graph state; a local LiteRT-LM inference adapter; a visible WebView browser with bounded, approval-aware capabilities; a native Accessibility workflow runtime; and a private Markdown artifact path in Studio.

The product is nevertheless incomplete against the intended agentic environment. Most importantly, the Talk/Work tool catalogue explicitly excludes Android app actions, code execution and media generation. The native Accessibility workflow operates through a separate workflow/store path rather than as a callable adapter in the canonical Talk engine. Work graph dispatch is intentionally narrow. Studio saves and edits Markdown artifacts; it does not yet build and run interactive mini-applications.

**Phase 0 conclusion:** preserve the existing implementation and its history; selectively reuse the components listed below. Do not start a rewrite, unify data stores, or build a second engine. The next implementation phase should connect real existing components through the approved contracts and build only the missing adapter/integration pieces.

## 2. Repository and recovery baseline

### 2.1 Exact source snapshot

| Item | Observed value |
|---|---|
| Repository | ysfclc/memo |
| Default branch | main |
| Main SHA | 4a3b3dcb7dc28c5e32cffac8bf6aff6d7fb1a93f |
| Main commit date | 7 December 2026 |
| Git tree entries | 449 |
| Kotlin/Java files | 118 (99 Kotlin, 19 Java) |
| App production sources | 45 |
| Core production sources | 29 |
| App JVM test sources | 8 |
| Core JVM test sources | 33 |
| Android instrumentation test sources | 3 |
| Remote runner files | 3 |
| Tools files | 3 |
| Documentation files | 176 |
| Existing branches at assessment | 71 |

The recursive tree response was complete (not truncated). This is a repository structure count, not a claim that every file or feature has been manually reviewed.

### 2.2 Recovery reference

A new branch was created from the exact assessed main SHA:

- Branch: **archive/phase-0-baseline-2026-12-18-4a3b3dcb**
- Commit: **4a3b3dcb7dc28c5e32cffac8bf6aff6d7fb1a93f**
- GitHub confirmed that the branch ref resolves to that exact commit object.

**Limitation:** GitHub reports the reference as unprotected. The connected GitHub integration available during this assessment could create a branch but could not create a tag or configure branch protection; the branch-protection read endpoint was not accessible to the integration. Therefore this is a verified, recoverable Git reference that is frozen by project convention, not a technically immutable/protected archive. Do not delete, move or develop on it. The repository's other 70 branch references were left untouched.

A separate offline clone/export was not created. The testbed directory and a local repository checkout were unavailable in this execution environment.

### 2.3 Repository state that must be preserved

There are 71 branch references and several still-open draft PRs. Some contain genuine source work not represented by main; others are superseded duplicates or historical iterations. They are all part of the toolbox lineage.

Selected examples:

| Work lineage | Observed state | Treatment |
|---|---|---|
| PR #32 — durable Work graph execution | Merged 29 November 2026 | Already represented in main; preserve as history and reuse current implementation. |
| PR #37 — shared Talk/Work host and required-tool evidence | Merged 3 December 2026 | Main contains this work; PR records exact-head CI run #1461 success. |
| PR #51 — safe Talk continuation and atomic run starts | Merged 7 December 2026 | Mainline behavior; preserve its recovery/lineage invariants. |
| PR #49 — explicit Accessibility capture as evidence | Merged 6 December 2026 | Mainline evidence handoff; preserve user-triggered capture semantics. |
| PR #48 — strict persisted Work graph decoding | Merged 6 December 2026 | Mainline decoder safeguards; preserve fail-closed behavior. |
| PR #36 / #35 — execution host integration | Closed without merge; explicitly superseded by PR #37 | Do not merge old duplicates. PR #37 states the work was carried forward. |
| PR #34 — Work browser tool composition | Closed without merge; superseded by PR #36 and then #37 | Inspect history only; do not merge. |
| PR #17 — postcondition verification | Closed without merge | Related verifier work exists in main; compare exact file history before extracting anything from this branch. |
| PR #20 — broad product integration | Closed without merge; 42 changed files and 3,205 additions at its recorded head | Preserve as a source of candidate work; it is divergent and must not be merged wholesale. |
| PR #52 — 11 December source/CI audit | Open draft; documentation only | Useful prior audit evidence, but refresh against this assessment. |
| PR #53 — architecture research synthesis | Open draft; documentation only | Research record; do not treat as application implementation. |
| PR #54 — Phase 0 architecture and preservation lock | Open draft; this assessment is being added to it | Planning and evidence record only. |

Important source branches also retain Work DAG scheduling/budget work, dynamic Talk-to-Work plans, local-model Work nodes, postcondition tests, Studio file export, browser reliability, UI recovery and Accessibility evidence. Several are materially diverged from main. Do not bulk-merge or delete them. The work package should extract only a file-level or commit-level change after comparing it with the current main implementation and its tests.

All branches inspected were reported as unprotected. No branch cleanup or branch deletion is part of Phase 0.

## 3. Build, test and device baseline

### 3.1 Current-main CI status

The current-main commit has recent Android workflow runs, but the available job evidence is incomplete:

| Workflow run | Run number | Head SHA | Result | Job details |
|---|---:|---|---|---|
| [Run #1567](https://github.com/ysfclc/memo/actions/runs/50402625345) | 1567 | 4a3b3dcb… | failure | GitHub job-list response returned zero jobs |
| [Run #1559](https://github.com/ysfclc/memo/actions/runs/50309377698) | 1559 | 4a3b3dcb… | failure | GitHub job-list response returned zero jobs |

The combined commit status exposed a Vercel success context, not a successful Android build. GitHub's check-run lookup also returned zero check runs. Both runs expose zero retained workflow artifacts; the workflow-log endpoint returned 404 and the attempt job-list endpoint returned zero jobs. The failing job/step and root cause are therefore **UNVERIFIED**. Do not infer the cause or treat these runs as passing.

A useful historical reference is merged PR #37: its recorded exact-head Actions run #1461 on **010c14f4629709fce5a75a3a21cdd738466ba885** passed source invariants, remote-runner tests, Android unit tests, lint, debug/release assembly, APK identity/signature checks and emulator install-over-existing encrypted-store preservation. This is evidence for that earlier commit, not for current main.

### 3.2 Local build and verification

- No local repository checkout or testbed directory was available in this assessment environment.
- No Gradle build, Kotlin compilation, unit-test execution, lint, APK assembly, signing or emulator test was run here.
- **tools/verify_source.py** is a substantial static source-contract verifier (1,147 lines in main). It checks required files, module boundaries, approval/stop wiring, run journaling, host/Work contracts, manifest declarations and regression-test presence. It is not an Android compiler, runtime test or substitute for device acceptance. It was inspected but not executed here.
- The repository contains 44 Kotlin/Java test source files across app JVM, core JVM and Android instrumentation test directories. File counts do not establish that the tests pass.
- The Android workflow is defined in **.github/workflows/build-apk.yml**; it includes source checks, remote-runner tests, Android tests, lint, APK assembly, emulator install/upgrade verification and a separate isolated signing stage. Its current-main run result still needs a successful exact-head rerun and inspectable job evidence.

### 3.3 Physical-device acceptance

No physical-device result is established by this assessment. The release/device checklist requires the exact source SHA, APK hash, package identity, install-over-existing/data-preservation result and observed UI/runtime behavior on the target phone. Emulator evidence is not a substitute.

**Baseline status:** current main is a source baseline; current exact-head Android CI and physical-device acceptance are not verified.

## 4. Source and capability map

### 4.1 Product and Android shell

- Android application module: **:app**.
- Platform-independent Kotlin/JVM module: **:core**; the static verifier checks that core source has no Android framework imports.
- Main product surfaces: Talk, Live, Work and Studio. Browser, Apps/automation, approvals, Council, models and settings remain supporting routes.
- Root UI and navigation are composed in **MemoWorkspaceApp.kt**; the persisted workspace and active run lifecycle are principally owned by **MemoWorkspaceViewModel**.

### 4.2 Orchestration and shared execution

| Component | Current responsibility | Assessment |
|---|---|---|
| **core/.../orchestration/AgentExecutionEngine.kt** | Bounded model-directed decision → capability invocation → observation loop; schema validation, approval hooks, event callbacks and adapter postcondition verification. | Strong reusable canonical engine; do not replace or fork. |
| **core/.../orchestration/AgentCapabilityRegistry.kt** | Resolves adapters against runtime descriptors, checks identity/uniqueness and exposes currently available adapters. | Reuse and extend only through the same contract. |
| **core/.../runtime/RuntimeContracts.kt** | Declares app, browser and external-Android runtime descriptors and capability metadata. | Adapt: descriptors must continue to represent real, callable implementations and current readiness. |
| **app/.../ai/MemoExecutionHost.kt** | Shared Talk/Work composition boundary; constructs the engine and selected adapters, routes model inference and approval, journals execution events through the existing ViewModel. | Reuse. Preserve its one-engine design; assess lifecycle ownership only against explicit requirements. |
| **app/.../data/MemoWorkspaceViewModel.kt** | Owns active run job/ID, approval waiters, encrypted snapshot persistence, durable run start/closeout, graph journal transitions and recovery-facing state. | Reuse existing ownership; avoid a competing lifecycle or persistence store. |
| **app/.../ai/MemoWorkspaceAgentTools.kt** | Builds the current callable Talk/Work adapter catalog and explicitly gates supported Work tools. | Reuse adapters individually; do not infer support from runtime descriptors alone. |

The current host is deliberately stateless: its source comment says the ViewModel owns the coroutine, run ID, scheduler and persistence store. The app root retains a shared host instance and Talk/Work use the same AgentExecutionEngine. The Phase 1 design must refine this established ownership contract, not create a second orchestrator or duplicate the journal.

### 4.3 Local intelligence

- **LocalModelRunner.kt** uses LiteRT-LM Android dependency **com.google.ai.edge.litertlm:litertlm-android:0.18.0**.
- It serializes generation through a single-thread executor and mutex.
- **AiRuntimeViewModel.kt**, **ModelCatalog.kt**, **ProviderSettingsStore.kt** own model discovery/download/configuration and provider selection.
- Remote-compatible inference is separately configured and per-request consent is represented in the existing design.
- The target phone's real model compatibility, memory pressure, latency, thermal behavior, cancellation and strict no-remote-fallback behavior were not physically tested in Phase 0.

### 4.4 Browser runtime

- **BrowserSession.kt** is a visible Android WebView session.
- The current Talk adapter catalogue exposes bounded HTTPS navigation from user-supplied URLs, visible-page evidence capture, observed same-origin navigation, exact approved prompt submission and consent-gated response capture.
- Browser approval and result verification are linked to the shared engine and encrypted evidence/action ledger.
- WebView JavaScript and DOM access are enabled for supported sites. File/content access, file-URL access, universal file-URL access, mixed content and automatic/multiple windows are restricted in the inspected configuration.
- Reuse the visible browser. Before expanding its scripting or exposing any new bridge/API, separately review the JS trust boundary, untrusted page content, origin checks, navigation races, session cookies and credential isolation.

### 4.5 Existing Android application automation

- **AutomationAccessibilityService.java** is a real Android AccessibilityService with visible target/foreground tracking, device-lock checks, workflow execution, cancellation, a floating inspection UI and a user-triggered capture path.
- Its service declaration uses Android's **BIND_ACCESSIBILITY_SERVICE** permission. The service configuration requests window-content retrieval and interactive-window/view-ID reporting. The user must enable it in Android Settings.
- The current bounded workflow actions include launch app, tap a unique exact visible label, wait for visible text, Back and delay; the workflow's visible-text success condition and target foreground/unlocked state are important safety boundaries.
- Mainline **MemoWorkspaceAgentTools** explicitly says Android actions are not exposed through the Talk/Work adapter catalogue. The Accessibility service still executes its own Workflow/SynthStore path; this is not yet a general Android adapter dispatched by Talk's canonical agent engine.
- User-triggered captures are now preserved as source evidence through the mainline handoff; they are not silently classified or turned into entities/tasks.

**Decision:** preserve the existing Accessibility implementation and its policy/tests. The missing work is a narrow, user-enabled, package/action-scoped adapter and verified fixture integration—not a new unrestricted automation service and not a replacement of the current service.

### 4.6 Work and Studio

- Work has typed task graph/specification models, strict proposal/persisted-graph validation, per-node invocation identities, encrypted execution journal, dependency-aware scheduler, run budgets and required-tool evidence contracts.
- The current executable graph path is deliberately narrow: local-model artifact nodes through **app.models:model.generate** plus the required private **app.workspace:workspace.save_artifact** operation; Work can also use only the specifically allowlisted read-only browser tools. Unsupported node kinds/runtimes stop or remain manual.
- **WorkGraphScheduler** selects dependency-ready nodes; its own source comment says it does not dispatch tools or mutate the journal. Dispatch remains in the existing application path.
- Studio currently stores private Markdown artifacts with source-message/content digests, encrypted evidence, editing/revision history and user-directed Markdown export with read-back verification.
- **StudioArtifactPolicy** validates textual artifacts. No interactive generated-app builder, isolated build runtime or mini-app execution environment is present in the inspected source tree.

**Decision:** preserve the Work journal/scheduler and Markdown artifact workflow. They are useful foundations, not proof of a general cross-runtime task executor or Studio application builder.

### 4.7 Supplementary runtime and tools

- **remote-runner/server.py** and **RemoteRunnerClient.java** implement an optional, separately provisioned HTTPS guest runner. This is not on-device local inference and is not required for Phase 1's local-only acceptance mission.
- **tools/verify_source.py** provides static repository contract checks.
- **incoming/memo.zip** remains in the repository as a legacy validated import input. The root Gradle project and checked-out source are declared canonical in README. Do not make the ZIP the development source of truth.

## 5. Reuse decision register

These are Phase 0 recommendations based on source inspection and recorded repository evidence. They are not blanket acceptance of every implementation detail.

| Component | Decision | Rationale / condition |
|---|---|---|
| AgentExecutionEngine | **Reuse** | It is already the canonical model-directed loop with schemas, approval, event and postcondition contracts. Preserve its tests and semantics. |
| AgentCapabilityRegistry + RuntimeContracts | **Adapt** | Keep the shared registry; ensure advertised capabilities map to real adapters with accurate readiness, owner runtime, permissions and evidence. |
| MemoExecutionHost | **Reuse / adapt** | It already unifies Talk and Work engine composition. Preserve single-host composition. Clarify lifecycle ownership without creating a competing run manager. |
| MemoWorkspaceAgentTools | **Reuse** | Keep real workspace/browser adapters and their narrow schemas. Add new adapters only after their runtimes, policy and postconditions exist. |
| LocalModelRunner + ModelCatalog | **Reuse** | Existing LiteRT backend is the initial local path. Device/resource profiles and local-only enforcement still need real acceptance. |
| BrowserSession + BrowserUrlPolicy | **Reuse / security review** | Visible, bounded browser operations are already implemented. Review JS/origin/session boundaries before extending. |
| ActionApprovalLedger | **Reuse** | Exact target/payload binding, one-use decisions, hash-chained audit and needs-review recovery are valuable safety infrastructure. |
| Agent run/event persistence | **Reuse** | Preserve run IDs, durable event transcript, atomic starts, interruption handling and restart-safe continuation. |
| WorkGraphExecutionJournal + WorkGraphScheduler | **Reuse / adapt** | Preserve graph identity, dependencies, PREPARED/RUNNING persistence, evidence verification and no-blind-replay behavior. Extend only through the shared dispatcher. |
| EncryptedVault | **Reuse unchanged initially** | Primary user workspace store. No filename, key alias, AAD or schema change in Phase 1 without a separately reviewed migration. |
| SynthStore + AccessibilityService | **Preserve / extract carefully** | Existing native workflow definitions/history and UI automation are real work. Keep their data and behavior; integrate through a scoped adapter only after migration/policy design. |
| StudioArtifactPolicy and Markdown artifact flow | **Reuse** | Existing private text artifact lifecycle, source provenance and export verification are useful. It is not the interactive app builder. |
| RemoteRunnerClient / remote-runner | **Retain as optional separate capability** | Do not conflate remote guest execution with local phone execution or make it a Phase 1 dependency. |
| Legacy IntentPlanner / CapabilityCompiler | **Contain as transitional** | Do not promote keyword/template planning into the canonical Talk executor. Inspect exact callers before any replacement. |
| Old branches and draft PRs | **Preserve for selective extraction** | Compare file-by-file against main; no wholesale branch merges or cleanup in Phase 0. |

No component is classified as “replace” solely because it is old, large, or written in Java. Replacement requires an identified contract failure and evidence.

## 6. Data, persistence and security map

### 6.1 Encrypted stores and keys

| Store | File / location | Key / protection | Ownership and migration note |
|---|---|---|---|
| Primary Memo workspace | **memo-workspace-vault.bin** in app-private files; uses Android AtomicFile | AES-256-GCM; Android Keystore alias **synthos_fieldwork_vault_v1**; AAD **Memo-Android:v1**; SYV1 envelope | **EncryptedVault** stores conversations, records, evidence, jobs, run state and Work graph state. Existing **synthos-vault.bin** is recognized/authenticated and copied without deleting the legacy source. |
| Native workflows / Accessibility store | **memo-native-workflows.bin** in app-private files | AES-GCM; separate Android Keystore alias **synthos.runtime.store.v1**; own IV-length envelope and schemaVersion 1 | **SynthStore** stores workflows, workflow versions, runs, jobs, tasks, captures, records and surface schemas. It independently authenticates its legacy payload before copying. Its cryptographic envelope differs from the primary vault; inspect AAD/integrity and file-write semantics before any consolidation. |
| Provider settings | **synthos-provider.bin** in app noBackupFilesDir | AES-GCM; Keystore alias **synthos_provider_settings_v1**; AAD **synthos-provider-settings:v1** | Holds provider endpoint/model/API key separately from workspace backup/export. |
| Remote guest-runner token | Android app-private preferences | Client uses a dedicated Keystore-backed AES-GCM token path | Optional remote credential; keep separate from model prompts and generated artifacts. |

The two data stores remain separate. Existing migration code distinguishes old formats by header/envelope and authenticates with the corresponding pre-existing key before adoption. The legacy shared path is retained as a recovery source. The two stores must not be unified or deleted as part of routine Phase 1 integration. A consolidation requires a separately approved, versioned, authenticated migration with seed/upgrade/read-back/corruption/rollback evidence and physical-device acceptance.

### 6.2 Approval, execution and evidence

- **ActionApprovalLedger** binds runtime, capability, destination and exact payload hash; it records approval/rejection/execution/verified completion/needs-review transitions and supports audit-chain verification.
- Agent run records and events are persisted through the encrypted workspace path, with source conversation/message identity and selected model recorded.
- Work graph journals bind the graph/job/source and node invocation identity, persist transitions and input hashes, and require a verified output reference before marking a node successful.
- Uncertain side effects are represented for review; existing code explicitly avoids blind replay on restart.
- Remote provider page-content sharing is separate from permission to submit a prompt. Imported web/app/model content remains untrusted source material.

### 6.3 Android permissions and platform settings

Observed manifest/settings:
- Application ID **app.memo.android**; min SDK 29; target and compile SDK 35.
- **android:allowBackup="false"**, **fullBackupContent="false"**, and data-extraction rules exclude root, files and shared preferences from cloud backup and device transfer.
- Cleartext network traffic is disabled; INTERNET is declared.
- Declared permissions include biometric, microphone, notifications, boot completed and system alert window.
- Accessibility service is exported as required for the system binding but protected by **BIND_ACCESSIBILITY_SERVICE**; it requests window-content retrieval and interactive-window/view-ID reporting. Actual enablement is user-controlled in Android Settings.
- The launcher activity is exported and accepts explicit text share intents; notification receivers are not exported.

These settings are evidence of the current declared boundaries, not a completed security audit. Key lifecycle, WebView session/cookie isolation, Accessibility abuse cases, overlay behavior, logs/diagnostics, data deletion and full threat-model review remain open.

### 6.4 Signing and app identity

- Package identity is **app.memo.android**; debug builds use a suffix.
- The build requires a monotonic Git-derived or explicitly supplied version code.
- The Gradle release build falls back to debug signing when persistent upload signing material is not supplied. The CI workflow has a separate isolated pinned-signing job.
- Never treat an arbitrary CI-built release APK as a user update. Exact source SHA, APK SHA-256, package identity and signing certificate must be verified for the candidate.

## 7. Requirement and gap alignment

Relevant stable requirements in the current traceability register:

| Requirement | Current source position | Phase 1 relevance |
|---|---|---|
| MEMO-AGENT-001 | In progress: Talk uses the shared engine and bounded callable adapters; device/expanded cross-runtime execution remains open. | Central intent-to-outcome path. |
| MEMO-CAP-001 | In progress: current adapters are real and postcondition-checked; Android, code/file and media adapters remain absent. | Capability readiness and adapter contract. |
| MEMO-ANDROID-001 | Implemented as bounded Accessibility workflow, but unverified end-to-end through Talk. | Main integration gap for native app interaction. |
| MEMO-BROWSER-001 | Source implemented with visible browser, exact prompt approval and response consent; physical-device acceptance pending. | Reuse the browser adapter. |
| MEMO-SECURITY-001 | Partial; separate stores, key lifecycle/device review and full data boundary remain open. | Preserve data, avoid migration, test local-only boundaries. |
| MEMO-ARTIFACT-001 | Partial: private Markdown artifact and verified export exist; general code/PDF/image/video outputs do not. | Preserve current Work artifact verifier; Studio builder is later phase. |
| MEMO-RELEASE-001 | Unknown on the latest exact main SHA because CI job details are unavailable and physical-device acceptance is outstanding. | Exact candidate evidence required. |
| MEMO-STUDIO-002 | Specified, not implemented as an interactive app builder/runtime. | Phase 2, not Phase 1. |

Other major product gaps—social provider adapters, broad file/code/media capabilities, general Work runtime dispatch, background proactivity and persistent runtime supervision—remain outside this Phase 1 acceptance slice.

## 8. Phase 1 work-package recommendation (not yet authorized)

The Phase 1 mission remains: from a normal Talk request, use the on-device model to find a specified fact on a public HTTPS page, propose a write into a controlled Android fixture app, obtain exact approval, perform the write through a real Android runtime adapter, independently read back the saved value, and preserve the source/result evidence and run history.

The Phase 1 work package should therefore begin with:

1. **Contract and lifecycle reconciliation:** inspect the existing host, ViewModel run owner, engine, runtime registry, event journal and approval ledger. Specify exact ownership and failure transitions before changing code.
2. **Controlled fixture app:** add a minimal real Android fixture application with a local record field and independent read-back surface. It must not be a mock of the Android framework or a hardcoded success response.
3. **Native Android adapter:** expose only narrow package-scoped operations supported by the fixture app, prefer an explicit native interface/intent where possible, and use user-enabled Accessibility only for the verified fallback. Bind action, package, payload, approval and postcondition.
4. **Local model proof:** identify the actual installed model/runtime on the target phone; record local execution identity, readiness, resource envelope and no-cloud behavior. Unsupported or under-resourced states must fail honestly.
5. **Browser composition:** reuse BrowserSession and existing HTTPS URL/evidence restrictions; no general forms, arbitrary uploads or unrestricted browser control.
6. **Run evidence and Live/Work presentation:** retain the current durable run/approval/event stores; show actual adapter invocations, approvals, observations and verified result.
7. **Regression and recovery:** tests for target mismatch, permission denial/revocation, device lock, foreground change, cancellation, journal write/read-back failure, uncertain write, restart and no-blind-replay.

The controlled fixture must be the first native-app acceptance target. Adding a live third-party app is a separate follow-up after the fixture contract is proven. This is a recommendation for the package, not authorization to begin Phase 1 code.

## 9. Unresolved Phase 0 items and risks

| Item | Status | Required closure |
|---|---|---|
| Archive tag or protected reference | **Partial** — exact commit branch exists, but reference is unprotected. | Owner-side GitHub protection or tag operation; verify immutable reference. |
| Current-main Android CI | **Root cause structurally identified; current-source CI passed** — a malformed appended tail in `build-apk.yml` prevented GitHub from creating jobs. PR #55's corrected workflow completed run #1573 successfully against unchanged app sources. The old run's exact parser message remains unavailable. | Review and approve the minimal workflow repair in PR #55; do not merge without explicit authorization. |
| Local build/test baseline | **CI verified; local environment unavailable** — no `/testbed` checkout, Gradle executable or Android SDK was available here. The exact app source from main passed the configured GitHub Actions build/test path in run #1573. | Preserve the run log and `Memo-Android-Build-Reports` artifact; local reproduction can follow when a checkout/SDK is available. |
| Physical-device behavior | **Not tested here; separate device-acceptance gate** | Complete the target Android 14 phone acceptance checklist during Phase 1 acceptance. Emulator evidence is not physical-phone evidence. |
| Full source/reuse map | **Partial** — key runtime, data and orchestration files inspected; not every one of 449 tree entries manually audited. | Extend only where the Phase 1 package touches code. |
| Security/threat model | **Partial** — stores, keys, manifest permissions and main action paths mapped. | Review WebView JS boundary, Accessibility, credential lifecycle, logging, deletion and remote boundaries. |
| Interactive Studio app runtime | **Missing in inspected source** | Phase 2 design/spike; not a Phase 1 blocker. |
| General cross-runtime DAG executor | **Not implemented** — current Work execution is intentionally restricted. | Defer expansion; Phase 1 needs only the bounded web-to-fixture vertical slice. |

## 10. Phase 0 status and acceptance

**Completed with evidence**
- Current main source SHA and complete 449-entry Git tree identified.
- Recoverable archive branch created and verified against the exact main commit.
- Repository/module/test-file counts recorded.
- Major execution, browser, Android automation, persistence, approval, Work and Studio components mapped.
- Existing code reuse decisions and major integration gaps documented.
- Detailed Phase 1 technical contract prepared in [PHASE_1_EXECUTION_KERNEL_SPEC.md](PHASE_1_EXECUTION_KERNEL_SPEC.md), including the fixture-app API, exact approval/idempotency/read-back contract, local-only model and browser boundaries, regression matrix, rollback and out-of-scope list. No Phase 1 app code was changed.
- Relevant merged, superseded and open branch/PR lineage identified without deleting or merging anything.
- Current app source from main passed GitHub Actions run #1573: source invariants, checksum validation, remote-runner tests, core/app unit tests, debug/release lint, debug/release APK assembly, APK identity/signature checks, and both encrypted-store emulator seed/verify phases (8 tests each).
- The malformed workflow tail was isolated to `build-apk.yml`, traced to commit `f3edd733...`, removed in the isolated PR branch and validated by a successful real PR workflow run.

**Still open**
- A technically protected archive tag/reference. The exact SHA and archive branch are verified, but the branch remains unprotected because the connected GitHub integration cannot administer branch rules or create tags.
- Physical-device acceptance. This is a Phase 1/device release gate, not evidence supplied by emulator CI.
- Deeper threat-model review for the newly integrated Android adapter before adding any mutating native-app capability.
- Local Gradle reproduction is unavailable in this execution environment; the configured CI path successfully built and tested the unchanged app source.

**Phase 0 is nearly closed, but not formally accepted.** The only remaining Phase 0 exit-gate blocker is the protected recovery reference. The current CI baseline is now reproducible in GitHub Actions. No application source code was modified by the CI repair, no branch was deleted, no PR was merged and no Phase 1 implementation was started in this assessment.


## 11. CI workflow defect found during Phase 0 closeout — 19 December 2026

### Finding

A direct source comparison identified a malformed tail in the current-main `.github/workflows/build-apk.yml`:

- The valid workflow ended after the original `preflight`, `build`, `sign` and `commit` jobs.
- A trailing fragment of the encrypted-store instrumentation shell script was appended after the final workflow comments.
- Duplicate `sign` and `commit` job definitions followed the original jobs.
- Main's copy contained 1,651 lines; removing only the appended malformed duplicate tail produced a 1,200-line file with exactly one declaration for each existing job.
- The corrected non-zero AndroidJUnitRunner test-count assertion was retained.

### Defect lineage

- Introducing commit: `f3edd733e476892950cb80860a74656830b752e0`, message **Accept multi-case encrypted-store instrumentation results**. The commit changed only the Actions workflow, and the malformed appended tail was already present at that revision.
- Follow-up commit: `5a7d630b8d71b94817c119f39486dbb43dbb6933`, message **Repair encrypted-store instrumentation shell assertion**. This changed the assertion to accept a non-zero test count but retained the malformed tail.
- The latest main commit `4a3b3dcb...` therefore continued to carry the malformed workflow, which is consistent with the series of failed GitHub Actions check suites that exposed zero jobs.

The malformed workflow structure is directly confirmed by the committed file comparison. The exact parser error from the old Actions run remains unverified because GitHub returned no jobs, logs or retained artifacts for those failed runs. Do not claim to have read a parser error log that was not available.

### Isolated repair and verification in progress

- Diagnostic PR: [#55 — CI: verify unchanged Phase 0 Android baseline](https://github.com/ysfclc/memo/pull/55).
- Repair commit: `cab0ff00f26385cb02d358f83255fcfd25382005`.
- Only two files differ from assessed main: `.github/workflows/build-apk.yml` and the diagnostic note `docs/checkpoints/2026-12-19-phase0-ci-verification.md`.
- The workflow diff removes 451 appended lines and makes no Kotlin, Java, Gradle, manifest, resource, encrypted-store, package, signing or runtime changes.
- Static inspection of the corrected file confirms one each of `preflight`, `build`, `sign` and `commit`, with the updated multi-test instrumentation assertion retained.
- Pull-request Actions run **#1573**, ID `50427540831`, completed with **success** on corrected head `cab0ff00f26385cb02d358f83255fcfd25382005` at `2026-12-19T01:54:35Z`. The only differences from assessed main were the workflow repair and a diagnostic note; all Kotlin/Java, Gradle, manifest, resource and app/runtime source remained unchanged.
- Passed: checkout/toolchain setup, source checksum validation, `tools/verify_source.py`, remote-runner tests, `:core:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:lintRelease`, `:app:assembleDebug`, `:app:assembleRelease`, and `:app:assembleReleaseAndroidTest`. Gradle reported `BUILD SUCCESSFUL in 2m 42s` for the combined build/test command.
- APK identity/signature step passed: debug package `app.memo.android.debug`, release package `app.memo.android`, version code `449411216`. This was the ephemeral CI build signature, not the pinned distribution certificate.
- Emulator step passed. The baseline release APK was installed, the `seed` instrumentation phase reported `OK (8 tests)`, the newer release APK was installed with `adb install -r`, and the `verify` phase also reported `OK (8 tests)`. Final log: `PASS: normal release-package in-place upgrade preserved both encrypted Memo stores; legacy recovery and corruption tests passed.`
- Diagnostic artifact **Memo-Android-Build-Reports**, ID `17284633244`, size 224,253 bytes, expires 2 January 2027: [download through Actions run #1573](https://github.com/ysfclc/memo/actions/runs/50427540831/artifacts/17284633244). It includes source/build diagnostics and test reports.
- Because this was a pull-request run, isolated pinned signing and the repository-write handoff jobs were intentionally skipped. No pinned-signed APK was published, and no physical-phone installation is claimed.
- PR #55 contains only the workflow repair and the diagnostic note. It remains open and unmerged pending review; do not merge without explicit authorization.

### P0 impact

The malformed CI workflow was a defect in the repository's verification infrastructure, not an Android application feature. It was corrected as a minimal defect fix, preserving the original four jobs, the repaired multi-test assertion and all application behavior. The successful run #1573 provides current-source CI evidence. Phase 0 remains open only because the verified archive branch is not technically protected; that remaining administrative limitation must be resolved or explicitly accepted before formal P0 acceptance.
