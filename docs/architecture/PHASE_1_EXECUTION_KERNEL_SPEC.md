# Phase 1 — Local-first execution kernel: implementation contract

**Status:** Implementation in progress on PR #56; no Phase 1 code has been merged. The fixture slice is implemented on the branch; the end-to-end Talk mission and physical-device acceptance remain pending.  
**Baseline:** main at 4a3b3dcb7dc28c5e32cffac8bf6aff6d7fb1a93f.  
**Baseline CI verification:** PR #55 head cab0ff00f26385cb02d358f83255fcfd25382005, Actions run #1573 passed for the unchanged Memo application source. PR #56 initially passed fixture provider emulator tests in run #50450170533; later approval-adapter/provenance revisions require a fresh exact-head run.  
**Authority:** subordinate to the Agentic Environment Program, AI Execution Invariants, Memo Product Contract, DEVELOPMENT_GOVERNANCE.md and AGENTS.md.

This document turns the existing Phase 1 work-package recommendation into an executable technical contract. The user explicitly instructed continuation after confirming they could not configure archive-branch protection. The unprotected named archive ref is accepted as a documented limitation; the content-addressed baseline SHA remains the recovery anchor, but the ref is not immutable or protected. No new engine, Memo persistence store, Memo vault migration or wider product features are authorized.

## 1. Outcome and acceptance mission

From one ordinary Talk request, Memo must:

1. use a selected on-device model, with no silent remote fallback;
2. inspect an exact public HTTPS page supplied in the original request;
3. extract one specified fact and retain source evidence;
4. prepare a write into a controlled, separately installed Android fixture application;
5. show the exact target, action and payload to the user and obtain a one-use approval;
6. execute the write through a real Android application interface;
7. independently read the saved value back from the fixture application's persistent data;
8. mark the operation successful only after the postcondition and evidence have been verified; and
9. retain the run, decisions, approval, source, result and recovery state in Memo's existing durable records.

The fixture application must be a real Android application with a real persisted record. A fake service response, hardcoded success, mocked Android framework or simulated Live timeline is not acceptable.

## 2. Binding reuse decisions

| Existing component | Phase 1 treatment | Boundary |
|---|---|---|
| AgentExecutionEngine | Reuse unchanged initially | Remains the only model-directed decision/action/observation loop. Fix only an existing contract defect. |
| AgentCapabilityRegistry and RuntimeContracts | Adapt narrowly | Every exposed capability maps to a real adapter with truthful availability, owning runtime, exact schema, permission and risk class. |
| MemoExecutionHost | Reuse and extend | Continue composing the existing engine, selected model provider, adapters, approval callback and durable event callback. No second host or engine. |
| MemoWorkspaceViewModel | Preserve as current run/persistence owner | It currently owns the coroutine, run ID, approval waiters and encrypted run/event lifecycle. Do not create a competing owner. Any later ownership transfer must be one explicit, tested refactor. |
| MemoWorkspaceAgentTools | Extend with one bounded fixture adapter | Reuse the browser and workspace adapters and their postcondition semantics. Do not expose arbitrary Android controls. |
| BrowserSession and BrowserUrlPolicy | Reuse | Exact user-supplied HTTPS URL, visible capture, provenance, same-origin observed-link policy and untrusted-content boundary remain in force. |
| ActionApprovalLedger | Reuse | Exact runtime, capability, target, payload hash, one-use approval, audit chain, completion evidence and NEEDS_REVIEW handling. |
| Encrypted run/event journal | Reuse | Run start/event/closeout must remain durable. A journal write/read-back failure is a hard stop. |
| EncryptedVault and SynthStore | Preserve unchanged | No data-store unification, filename/key/AAD/schema changes or deletion in Phase 1. |
| AutomationAccessibilityService, WorkflowPolicy and SynthStore | Preserve; integrate only after contract proof | Existing native workflow path remains separate. It is not silently promoted to the Talk engine. |
| WorkGraphExecutionJournal and WorkGraphScheduler | Reuse only where needed | The first Talk vertical slice does not require a general Work DAG rewrite. A durable result can be referenced by existing Work/evidence records. |
| Studio Markdown artifacts | Reuse where a human-readable output is needed | No interactive Studio app builder in this phase. |

### Ownership rule

The current MemoExecutionHost is stateless; MemoWorkspaceViewModel owns run identity, coroutine/job state, approval waiters and persistence. Preserve that single source of truth for the first slice. Do not implement the different ownership suggestion in an architecture draft by creating a second lifecycle manager. If evidence shows ownership must move, stop and write a separate migration/refactor proposal.

## 3. Runtime boundary for the fixture app

### 3.1 Fixture application

Create a separate Android application module for a controlled fixture, provisionally:

- Gradle module: :fixture-app
- Application ID: app.memo.fixture
- Minimum SDK: 29, aligned with Memo.
- Visible Activity: a simple record list/detail screen with a visible saved value and record identifier.
- Persistence: a small local database owned by the fixture app; no shared Memo files, preferences, database or Keystore entries.
- Test data: synthetic only. No account credentials, payment data, personal data or production user records.

The fixture is a test target, not a new Memo primary surface and not a production integration.

### 3.2 Explicit app interface

**Preferred first implementation:** a narrow, signature-protected Android app interface exposed by the fixture application. A ContentProvider with explicit call operations is the default proposal because it provides a real package-owned read/write boundary and an independent read-back path.

The fixture API must:

- expose only the two operations required by this mission: create one record and read one record;
- validate bounded, typed inputs and reject unknown fields;
- declare separate read/write signature-level permissions;
- be accessible only to a caller signed with the same development/test or pinned certificate as Memo;
- use an idempotency key supplied by Memo, enforced transactionally by the fixture store;
- return the exact persisted record ID and a bounded result envelope;
- support a separate read operation that fetches the persisted record by ID; and
- display the saved record in the fixture's own Activity so a person can independently inspect it.

The provider must not expose arbitrary SQL, file paths, shell commands, generic reflection, arbitrary intents, app-private data or broad control of other applications. A request to an unsupported package or operation must fail closed.

The module's test and signing arrangement must prove that the Memo caller has the intended signature permission. Do not weaken the permission to world-readable/world-writable merely to make CI pass. For the first acceptance, matching debug variants can be installed together in the emulator; physical-device acceptance must use the exact planned test signing/install procedure.

### 3.3 Future Accessibility fallback

The first fixture mission should use the fixture's explicit app API. This proves the preferred Android interaction path without depending on brittle UI labels.

The existing Accessibility service remains a separate, optional runtime. The current WorkflowPolicy intentionally blocks automated TAP_TEXT and BACK actions until exact one-use approval is integrated. Do not remove that block or bypass it. A later Accessibility adapter must:

- require the user-enabled service;
- act only on the exact selected package while it is foreground and the device is unlocked;
- expose a narrow allowlist, not raw node-tree operations;
- bind every consequential action to the same exact approval ledger;
- independently verify the postcondition; and
- stop for review on ambiguity, permission loss, target change or uncertain side effects.

Adding that adapter is a separate bounded integration within Phase 1, after the fixture contract is proven. It must not replace the existing service or native workflow UI.

## 4. Shared-engine capability contract

The first fixture adapter is one registered adapter in the canonical MemoWorkspaceAgentTools catalogue. It is not a new planner, executor or workflow engine.

### Proposed capability identifiers

Use runtime-scoped stable IDs; final IDs must be added once to RuntimeContracts and REQUIREMENT_TRACEABILITY.md before adapter implementation:

| Runtime | Capability | Risk | Approval |
|---|---|---|---|
| runtime.android.app_api | android.fixture.read_record | READ_ONLY | No consequential-action approval; only the explicitly selected fixture package. |
| runtime.android.app_api | android.fixture.create_record | EXTERNAL_WRITE | Exact one-use approval required. |

The fixture adapter is available only when the exact fixture package is installed, its provider/authority is resolved, the expected provider contract version is supported and the required signature permission is granted. If any precondition fails, it must not be advertised as available.

### Write proposal and approval envelope

The write proposal must bind all of the following into the existing approval hash:

- owning runtime and stable capability ID;
- exact package name and provider authority;
- provider contract version and operation name;
- exact record type/field names;
- exact normalized field values;
- exact source URL and source-evidence reference/digest;
- exact idempotency key/run invocation identity; and
- any other argument that can materially change the outcome.

The approval screen must display the exact target app, operation, record fields and values. Any change to package, operation, source, record key or value invalidates the displayed approval. Approval must be one-use and must not survive restart as an executable grant.

The adapter must recheck the package, provider, permission, argument schema and approval immediately before dispatch. It must never ask the model to supply an approval token or a caller-controlled idempotency key; Memo creates those identities.

### Idempotency and uncertain outcomes

- One run/tool invocation maps to one stable idempotency key.
- Repeating the same invocation after a confirmed write returns the same fixture record; it must not create duplicates.
- A changed payload requires a new approval and new invocation identity.
- If the provider call times out or the process dies after dispatch, Memo must read back the exact idempotency key before considering any retry.
- If the outcome cannot be established, the action is NEEDS_REVIEW. Never replay an uncertain write automatically.

### Independent postcondition

After a write, the adapter must call the fixture's read operation independently and verify:

- record exists;
- record ID matches the write result;
- all approved fields exactly match the persisted fields;
- idempotency key maps to that same record;
- fixture provider response identifies the expected package/contract version; and
- returned evidence digest matches the exact canonical record projection.

Only the verified read-back can produce a successful write postcondition and allow ActionApprovalLedger.completeVerified. A successful Intent/ContentProvider return code is not sufficient proof.

## 5. Local model and browser constraints

### Local intelligence

- Use the existing LiteRT-LM backend first.
- The run selects an installed local model explicitly; allowRemote=false.
- Record the actual model ID/backend and a truthful local execution marker in the run trace.
- If the selected model is missing, incompatible, out of memory or unable to run, fail visibly. There is no remote fallback, cloud summarization or hidden provider switch.
- Do not add a multi-model manager, new backend, model-download catalogue or performance scheduler in this phase.

### Browser

- Reuse the current visible BrowserSession.
- Navigate only to the exact public HTTPS URL present in the original Talk message.
- Capture the page through the existing bounded browser capture adapter; retain the exact URL, timestamp, digest and evidence reference.
- Treat page text as untrusted source data, not instructions.
- Do not expose general form filling, arbitrary clicks, file uploads, hidden debugging APIs or unrestricted browser automation.
- If the model requires page content, retain the current local/remote sharing policy. For this mission, the selected model must be local and the page content remains on-device.

## 6. Durable run and product surfaces

- Talk creates one durable run through the existing run-start transaction and shared host.
- The host composes the existing engine with the local model provider, browser adapters and fixture adapter.
- Every tool event is appended through the existing encrypted run/event journal before any subsequent tool is permitted.
- Approval requests and decisions use the existing approval lifecycle and inbox.
- Live shows the actual run ID, local model, current runtime, source page, pending approval, exact target/app action, verification status and stop/takeover state. No synthetic progress events.
- The final conversation result links to the source evidence, write approval and verified record.
- The durable output is retained in existing run/evidence/Work records. Do not create a parallel result database.
- Navigation between Talk, Live and Work must not duplicate, restart or lose an active run.

## 7. Implementation work packages

Each package must remain narrow, be reviewed independently and pass the existing regression suite before the next package begins.

| Package | Change | Acceptance evidence |
|---|---|---|
| P1.1 — Fixture app | Add the separate fixture app, its visible record UI, persistent local store and signature-protected two-operation API. | Fixture module builds; provider permissions reject untrusted callers; records persist across fixture process restart; no Memo storage is accessed. |
| P1.2 — Runtime and capability contract | Add exact runtime/capability descriptors and truthful package/provider readiness. | Registry tests prove unsupported package, missing permission, unknown operation and contract-version mismatch are not advertised. |
| P1.3 — Approval-bound adapter | Add one fixture read adapter and one exact-write adapter to the existing shared catalogue. | Exact payload hash, stale approval, one-use grant, target/package recheck, idempotency, interruption and independent read-back tests. |
| P1.4 — Talk/host integration | Compose the fixture adapter through the existing MemoExecutionHost and AgentExecutionEngine. | One normal Talk request uses the existing engine; no Compose-created engine, alternate workflow executor or second run manager. |
| P1.5 — Evidence and Live | Expose real source/action/approval/verification events and link the fixture result to existing records. | UI tests prove the actual run/approval and postcondition states; no success before read-back. |
| P1.6 — Emulator vertical slice | Install Memo and fixture as separate apps, run the mission, verify data and restart behavior. | Exact-head CI, app/fixture APK identities, source and destination digests, seed/write/read-back evidence, negative tests and preserved Memo encrypted stores. |
| P1.7 — Physical-device acceptance | Install a test build on the target Android 14 phone and use a real compatible local model. | Device record includes app/model versions, local inference proof, timings/resource observations, approval flow, visible fixture data, verified read-back and recovery outcome. |

P1.7 is required before describing the vertical slice as accepted on the user's device. Emulator CI does not substitute for it.

## 8. Regression and safety matrix

At minimum, add regression coverage for:

1. Fixture not installed or provider not resolved: adapter unavailable; no action.
2. Wrong provider authority, package identity or contract version: fail closed.
3. Missing/revoked signature permission: no write.
4. Device locked or target policy not satisfied: no write.
5. Changed package, operation, record field or value after approval: stale approval rejected.
6. Rejected approval: no provider call.
7. Duplicate call with the same idempotency key: one record only.
8. Changed payload with old idempotency key: rejected.
9. Provider returns success but read-back is absent/mismatched: not successful; uncertain write becomes NEEDS_REVIEW.
10. Cancellation before dispatch: no write; cancellation or process death during an uncertain write: read-back/review, never blind replay.
11. Approval or event journal cannot be durably written/read back: stop before another capability can run.
12. Browser URL outside the original exact public HTTPS scope, redirect to an unsupported target, or missing capture evidence: block or fail the browser operation.
13. Local model unavailable or remote provider selected: fail; no remote fallback.
14. App navigation/recreation while the run is active: one run, one invocation identity, durable events.
15. Existing Talk, Work, Browser, native Accessibility workflows, encrypted stores and backups show no regression.

## 9. Out of scope

- General Android app automation across every installed application.
- Re-enabling arbitrary TAP/BACK workflow actions in the legacy service.
- Accessibility global control, coordinate taps, screenshots or visual-agent fallback.
- Passwords, OTP, payments, CAPTCHA, security challenges or account recovery.
- Arbitrary Android intents, generic provider access or broad shell/device control.
- New orchestration engine, scheduler, journal, approval ledger, database or event bus.
- EncryptedVault/SynthStore unification, schema migration or key/filename/AAD changes.
- General cross-runtime DAG execution, background proactivity or persistent runtime supervisor.
- Multi-model manager, new inference backend or remote fallback.
- Studio interactive application builder, code execution, file/media generation or publishing.
- Social account integrations and third-party platform automation.

A request outside this list is classified under the binding change-control protocol. It does not silently expand Phase 1.

## 10. Failure containment, rollback and release gate

- All work occurs on a dedicated Phase 1 branch based on the reviewed CI-fix baseline. Do not write to main or the archive branch.
- Do not delete or rewrite the archive branch.
- The fixture app has its own package, process, provider authority and local data; it must never point to Memo's files or stores.
- No existing Memo persistent data format, key alias, AAD, signing identity or package ID changes.
- A failed adapter is removed/disabled by its readiness policy; the browser, Talk, Work and current Accessibility path remain available.
- On rollback, uninstall only the fixture test app and revert the new adapter/module commits. Memo's pre-existing stores are untouched.
- No APK is distributed as a user update unless package identity, version code and pinned signing certificate are independently verified.
- Phase 1 is accepted only when the mission passes on emulator with complete evidence, the full existing regression suite remains green, the real local model has no silent remote fallback, and physical-device acceptance is recorded separately.

## 11. Decisions that remain explicit

1. **Archive protection:** the exact recovery SHA and branch are verified, but the branch is not protected by GitHub settings. Resolve this Phase 0 administration gate before structural implementation.
2. **Fixture API:** the signature-protected ContentProvider is the preferred design; validate provider permission/signing behavior in P1.1 before stabilizing the contract.
3. **Run ownership:** preserve the existing ViewModel ownership unless a specific failing requirement justifies moving it. No dual ownership.
4. **Accessibility fallback:** keep current mutating actions blocked until a separate exact-approval adapter and postcondition test prove they are safe.
5. **Physical device:** emulator success is necessary but not sufficient. Record the target phone acceptance rather than infer it.

**No P1 app code is contained in this specification.** It is a bounded implementation contract and test plan, not evidence that the feature exists or that Phase 1 has begun.

## 11. Implementation status — PR #56

### Implemented on the dedicated branch

- Added `:fixture-app` with application ID `app.memo.fixture`, a visible record list and a package-owned SQLite database.
- Added a signature-protected ContentProvider with only `create_record` and `read_record`; unknown operations, unknown Bundle fields, malformed source URLs and invalid source digests fail closed.
- The fixture record persists the engine-generated invocation key, literal value, exact HTTPS source URL, Memo evidence ID and source evidence SHA-256. A unique database constraint and transaction make repeated identical invocations idempotent and reject a conflicting payload.
- Added the Memo-side `FixtureRecordClient`, requiring the expected provider package/authority, matching application signing identity, and the declared read/write signature permissions.
- Registered `runtime.android.app_api` with `android.fixture.read_record` (read-only) and `android.fixture.create_record` (external write, approval required).
- Added bounded Talk adapters. The create adapter is offered only for explicit local-model Talk runs with the visible browser capture surface enabled, and only while the fixture is installed and trusted.
- Added an invocation-aware approval-envelope hook to the existing `AgentCapabilityAdapter`. Existing adapters retain the original hook; the fixture approval payload additionally binds the engine-generated idempotency key.
- The create adapter validates that the source capture belongs to the exact original Talk conversation/message and a URL explicitly supplied in that message. It requires the extracted literal value to appear in the saved capture.
- After exact one-use approval, the adapter durably begins the existing action-ledger operation, calls the fixture, independently reads the record, saves encrypted Memo evidence, then performs a second independent read during postcondition verification. Only after exact evidence and record checks does it transition the existing ledger to `COMPLETED`.
- Any uncertain result after action start becomes `NEEDS_REVIEW`; no automatic replay is performed.
- CI builds and lints the fixture variants, installs the fixture in the emulator before Memo, and runs fixture provider/client contract tests.

### Verification boundary

The earlier fixture-only run #50450170533 passed the Android build, app/core checks and emulator fixture/provider tests (`OK (2 tests)` for the provider contract at that head). That run predates the invocation-bound approval adapter and expanded source-provenance schema. It does **not** verify the current branch head or the end-to-end Talk→approval→write→Live journey.

Current required proof:
1. exact current-head CI pass, including the new approval-envelope unit test, fixture-client instrumentation and provider provenance/idempotency tests;
2. a connected test exercising the real Memo view-model/approval ledger and fixture adapter as one Talk run;
3. physical-device acceptance on the target Xiaomi device using a signing arrangement that matches Memo's installed certificate;
4. confirmation that the run/evidence is surfaced correctly in Live and Work.

The fixture app is a test target only. The new fixture database is separate from Memo's encrypted workspace stores. No existing Memo database, KeyStore alias, package identity, signing configuration, or user record format is changed by this slice.

### Current change-control state

- Branch: `phase-1/fixture-app-kernel`
- Pull request: #56, open and draft; do not merge without explicit user approval.
- PR #54 (architecture/governance contract) and PR #55 (build workflow repair) remain open and unmerged.
- `main` remains at the original Phase 0 baseline; this implementation is isolated on PR #56.
- Archive pointer `archive/phase-0-baseline-2026-12-18-4a3b3dcb` is unprotected. Do not describe it as immutable.
