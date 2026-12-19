# Memo agentic environment program

**Status:** Architecture direction adopted for planning. Phase 1 is the only implementation phase authorized by this program until its acceptance gate is met and the next phase is explicitly opened.  
**Date:** 18 December 2026  
**Base:** `main` at `4a3b3dcb7dc28c5e32cffac8bf6aff6d7fb1a93f`  
**Authority:** This document operationalizes the 11 December comparative research synthesis. It does not replace the Product Contract or AI Execution Invariants. If a conflict exists, the user's latest explicit direction and binding execution invariants govern.

## 0. Phase 0 — Architecture, preservation and feasibility lock

**Current evidence record:** [Phase 0 baseline, source map and reuse inventory](PHASE_0_BASELINE_2026-12-18.md). The assessed Android source baseline has now passed exact-head GitHub Actions source, unit-test, lint, APK identity and encrypted-store emulator upgrade gates on PR #55 (the application source is unchanged from main). The remaining formal P0 blocker is that the verified archive branch is not technically protected; see the report for the exact evidence and limitation.

**Purpose:** establish an evidence-backed baseline for the next Memo implementation without losing, prematurely replacing or blindly carrying forward existing work.

### Binding preservation principle

**Preserve before replacing. Inspect before rebuilding. Reuse before introducing duplication. Refactor only when justified. Never discard existing functionality without an explicit decision and evidence.**

The existing Memo implementation is a toolbox and a source of recoverable product work—not disposable scaffolding and not an architecture that every future component must inherit unchanged.

### Required treatment of existing work

1. Preserve the complete existing source history and establish a clearly identified, immutable recovery point before structural changes. Use Git history plus a named archive tag or equivalent protected reference; do not copy the whole codebase into a second active product.
2. Keep the existing implementation available as the reference toolbox. Do not delete, overwrite, mass-migrate or rewrite existing modules as part of the assessment.
3. Build an evidence-backed inventory of significant modules, capabilities, data stores, runtimes, tests, build configuration and user-facing behaviours.
4. Classify each relevant component:
   - **Reuse:** proven behaviour and architecture fit; integrate with minimal change.
   - **Adapt:** useful implementation that needs a bounded change to satisfy the new contract.
   - **Extract:** valuable logic can be separated from unsuitable coupling or lifecycle assumptions.
   - **Replace:** the capability is required, but the implementation cannot safely or reliably meet the contract.
   - **Retire:** no longer required, duplicated, unsafe or incompatible; retirement needs an explicit rationale and must preserve recoverability.
   - **Unverified:** insufficient source, test or runtime evidence; do not treat as reusable or broken until investigated.
5. For each decision, record the component/path, current behaviour, evidence, dependencies, data/security implications, target contract, decision rationale and follow-up work.
6. Reuse existing engines, stores, journals, policies, adapters and UI wherever they satisfy the accepted contracts. Do not create parallel engines or sources of truth.
7. Do not treat the archive as a second live branch for feature development. New implementation belongs to the active architecture branch; the archive is consulted for recovery, comparison and selective extraction.
8. A defect discovered during assessment remains a defect against the existing accepted behaviour. Fix it under the defect-fix rules; do not use it to smuggle in a redesign. A new capability remains outside scope until explicitly approved.
9. Preserve app identity, signing assumptions, encrypted data, keys, storage paths and user data. Any migration or retirement that could affect them requires a separate reviewed migration and rollback plan.

### Phase 0 deliverables

- **P0.1 — Recovery point:** exact source SHA, named archive reference, repository state and proof that the reference is retrievable.
- **P0.2 — Baseline:** current build/CI/test status, exact commands and results, known limitations and any unavailable device evidence.
- **P0.3 — Source map:** architecture/module map showing ownership, dependencies, data stores, runtime boundaries and entry points.
- **P0.4 — Capability inventory:** capability-by-capability classification (reuse/adapt/extract/replace/retire/unverified), with evidence and rationale.
- **P0.5 — Data and security map:** sensitive data, encryption/key ownership, permissions, network boundaries, external side effects and migration risks.
- **P0.6 — Gap and dependency register:** what the target architecture requires, what already exists, what is missing, what is defective and what blocks the Phase 1 vertical slice.
- **P0.7 — Phase 1 work package:** bounded implementation sequence, requirement links, regression coverage, acceptance evidence and rollback plan. No Phase 1 code is authorized merely by completing the inventory.

### Phase 0 exit gate

Phase 0 is accepted only when the recovery point is verified; the baseline is reproducible or its blockers are explicitly recorded; relevant source and capability inventories are evidence-backed; every major reuse/replacement decision has a rationale; data/security and migration risks are visible; and the Phase 1 work package is ready for explicit authorization.

**Phase 0 does not require rewriting, deleting or integrating code.** Its success is knowing what we already have, what can be trusted, what should be reused, and what genuinely needs to be built. No Phase 1 implementation begins before this gate is accepted.

## 1. Mission

**Memo is a machine that enables local AI to perform useful, verifiable work across the web and Android applications, and to create and operate its own small applications.**

The model is the intelligence. Memo supplies the context, tools, working environment, orchestration, permissions, runtime supervision and verification that turn model output into action.

The product remains Android-first. Talk, Live, Work and Studio remain the four connected user-facing surfaces. No new primary navigation surface is created for a model, runtime, tool or example use case.

### 1.1 Three first-class execution targets

Memo must support three related but distinct targets:

1. **Web:** inspect and operate websites through a visible, supervised browser runtime.
2. **Existing Android applications:** discover and operate installed apps through supported app interfaces, intents/deep links and carefully scoped UI automation.
3. **Memo-built applications:** create, test, run, revise and maintain interactive mini-apps inside Studio.

These targets share the same capability, policy, run, evidence and lifecycle contracts. They do not share one undifferentiated runtime implementation.

## 2. Binding architecture

### 2.1 Four planes

**Intelligence plane**
- On-device local inference is the default when supported.
- A model manager discovers models/runtimes and reports actual capability, readiness, resource requirements, modality, context, tool-use reliability, streaming and cancellation support.
- A user-owned local inference host may later provide larger models.
- Remote inference and frontier websites/apps are optional, explicitly disclosed and permissioned. There is no silent remote fallback.

**Orchestration plane**
- Retain the existing `AgentExecutionEngine` as the canonical model-directed decision/action/observation loop.
- Add one application-owned execution host as the composition and lifecycle boundary. Do not add a second orchestrator, scheduler, run journal, approval ledger or workspace store.
- Own run IDs, context manifests, plans, budgets, capability resolution, state transitions, approvals, cancellation, pause/takeover, idempotency, recovery and final verification.
- Task graphs are proposals until the canonical dispatcher executes their nodes and verifies their postconditions.

**Execution plane**
- Replaceable adapters for local model inference, browser, Android apps, workspace/files/code, generated Studio apps and (when justified) isolated computer runtimes.
- Each runtime reports its real identity, health, authentication state, permissions, resource limits and currently available capabilities.
- Runtime availability is discovered from callable implementations and current readiness, never inferred from a label or model response.

**Trust and policy plane**
- Deterministic policy—not the model—owns authorization, credential access, network egress, risk classification, budgets and approvals.
- Secrets never enter model prompts or generated-app code. Use scoped handles/brokers where a privileged adapter must use credentials.
- Consequential actions require exact action/target/payload/scope approval. Material changes invalidate approval.
- Untrusted web, app, file and model content cannot change policy or authorize actions.
- Uncertain side effects stop for review; they are never blindly replayed.
- A successful action requires independently observed postcondition evidence.

### 2.2 One capability contract

Every executable capability must declare:
- stable ID and version;
- owning runtime and actual implementation;
- typed input/output schema;
- current readiness and preconditions;
- read/write/destructive classification;
- required permission and resource scope;
- approval requirements;
- timeout, cancellation and idempotency semantics;
- observable postcondition and evidence format;
- compatibility/test fixture and provenance.

The registry must expose only capabilities whose adapters are installed, callable and ready. Missing capabilities fail closed with a truthful explanation.

### 2.3 Web and Android interaction hierarchy

**Web**
1. Semantic DOM/accessibility inspection and observed controls.
2. Typed, versioned page/surface adapters where stable.
3. Visible interaction with exact target and payload previews.
4. Screenshot/OCR/visual interaction only as a bounded fallback when semantic access is insufficient.

**Android applications**
1. Supported app-native interfaces and structured APIs where available.
2. Android intents, deep links and explicit exported app actions where appropriate.
3. Accessibility node inspection/actions through an explicitly enabled service, with foreground, unlocked-device, package and action restrictions.
4. Screenshot/OCR/gesture fallback only when semantic methods cannot safely satisfy the task, with visible supervision and bounded actions.

AppFunctions may be used when the OS version, app and permission actually support it, but it is not a baseline dependency: the current target device is Android 14 and AppFunctions is documented as Android 16+ and experimental. Accessibility is a specialized, user-enabled service and must not be treated as unrestricted background control.

Login, passwords, OTP, CAPTCHA/security challenges, payment confirmation and other sensitive flows pause for the user. No bypass.

### 2.4 Studio application contract

A generated Studio app is a versioned artifact plus a separately managed runtime instance—not a new workflow engine.

Required lifecycle:
1. Describe the desired app in Talk.
2. Produce a typed app specification: purpose, screens, data model, interactions, done conditions and permissions.
3. Generate source/project files in an isolated builder workspace.
4. Build, validate and test the app.
5. Launch a live interactive preview/runtime inside Studio.
6. Let the user test and request revisions through Talk.
7. Preserve app version, source snapshot, data/schema version, test results and provenance.
8. Persist app-owned data with clear export, retention and deletion behavior.
9. Route privileged functions through Memo's typed capability broker and permission policy.
10. Require separate approval for external deployment, sharing, account access or consequential network actions.

Generated code must not run inside Memo's privileged process or read the Memo vault, provider credentials, unrelated project files or other apps' data by default. Network access is denied by default. A code listing, screenshot or generated HTML file is not an interactive app and does not satisfy this requirement.

The initial Studio runtime technology remains an implementation choice to be proven with a security and lifecycle spike. The architecture must allow a web-based sandboxed mini-app runtime first without locking the entire product to that implementation.

## 3. Product and platform constraints

- Android remains the primary product and control surface.
- The current Android 14 / 8 GB device is a constrained local inference target, not a workstation. Start with the existing supported LiteRT path and truthful model/resource profiles.
- Do not assume a large model can run acceptably on the phone. A user-owned local host for larger models is a later optional adapter, not a prerequisite for the first local execution proof.
- Do not silently use cloud inference when local inference is weak or unavailable.
- Do not assume AppFunctions support on Android 14.
- Accessibility must be user-enabled and narrowly scoped; device-lock, foreground loss, sensitive windows and unsupported UI states must stop or pause execution.
- Preserve current app ID, signing identity, Keystore aliases, encrypted data and storage paths. Any migration requires a separately reviewed migration and rollback plan.
- Reuse the current engine, run/event journal, action ledger, encrypted workspace and Work graph where they already satisfy the contract. Do not create parallel sources of truth.
- Do not modify other project repositories or merge to main without explicit approval.

## 4. Delivery phases

Only Phase 1 is detailed and open for implementation. Later phases are directional sequencing; each must receive its own detailed design, scope and acceptance lock before work begins.

| Phase | Outcome | Exit proof |
|---|---|---|
| 0 — Architecture, preservation and feasibility lock | Preserve the existing implementation as a recoverable toolbox; establish source/test baseline, map capabilities and dependencies, assess risks, and prepare the Phase 1 work package | Verified recovery point, reproducible/recorded baseline, evidence-backed source and capability inventories, data/security map, reuse decisions and approved Phase 1 work package |
| 1 — Local-first execution kernel | One app-owned host connects the current local model, shared engine, browser and a bounded Android app runtime | One Talk request completes a real local-only web-to-app task with verified state, evidence, approval and Live visibility |
| 2 — Studio mini-app builder | Local AI creates, tests, launches and revises interactive apps in Studio | A user-described app runs interactively, persists data, survives app restart and has a version/test/permission record |
| 3 — Model Manager expansion | Add truthful model discovery, capability profiling, resource-aware routing and optional user-owned local host | At least two local inference backends can be inspected/selected by real capability and resource readiness; no silent remote fallback |
| 4 — Runtime Supervisor and stronger isolation | Provide persistent, scoped browser/workspace/app computers and stronger isolation for untrusted code | Runtime lifecycle, task workspace isolation, credential/network boundaries, takeover and resource limits pass adversarial tests |
| 5 — Durable responsibilities and proactivity | Support persistent goals, schedules, event observation and user-governed background work | Read-only watcher and approved routine create traceable runs; pause, quiet hours, deduplication and global stop work |
| 6 — Capability and domain expansion | Add broader app/site adapters, reusable skills, social platform and other user domains through shared contracts | Real-account/provider acceptance, source-linked outcomes and policy/recovery tests per adapter |
| 7 — Release and operational hardening | Physical-device, privacy, security, accessibility, performance and release evidence | Exact signed build, device acceptance, recovery drills and complete requirement-to-evidence ledger |

## 5. Phase 1 — Local-first execution kernel

**Detailed implementation contract:** [Phase 1 execution kernel specification](PHASE_1_EXECUTION_KERNEL_SPEC.md). This document defines the first fixture-app vertical slice, native app API boundary, exact approval/idempotency/postcondition contract, local-only model behavior, regression matrix and out-of-scope work. It is pre-implementation design; no Phase 1 code is authorized while the Phase 0 recovery-reference gate remains unresolved.

### 5.1 Outcome

From one ordinary Talk request, Memo uses a local model on the Android device to understand an outcome, inspect a real public website, operate a bounded Android app target, verify the resulting state, and preserve the run and evidence. Live exposes what happened and allows stop/takeover. Work retains the durable result.

This is a vertical slice of the actual product—not a mock dashboard, static demo, prompt-only simulation or special-case workflow.

### 5.2 Scope

**A. Application-owned execution host**
- Move model/engine/adapter composition out of Compose screens and into one application-owned host invoked by the existing ViewModel.
- Preserve the existing `AgentExecutionEngine`, registry, encrypted run/event journal, approval ledger and Work records.
- The host owns run identity, capability snapshot, selected model/runtime, budgets, cancellation, lifecycle events, postcondition checks and terminal state.
- Navigation between Talk, Live, Work and Studio must not cancel or duplicate a run.
- Journal write/read-back failure is a hard stop.

**B. Local model minimum manager**
- Retain the existing LiteRT-LM implementation as the first backend.
- Record exact model/runtime identity and actual local execution location on every run.
- Check model availability, load state, supported context/input/output, tool-protocol mode, memory/resource constraints, latency, cancellation and readiness before use.
- Serialize inference according to actual backend constraints.
- Fail clearly when unsupported or under-resourced. Do not silently route to a remote model.
- Multi-model routing, model downloads/catalogue and remote inference are not Phase 1 scope.

**C. Browser adapter**
- Reuse the existing visible `BrowserSession` and browser policy.
- Expose only real, bounded operations: navigate to an explicitly supplied public HTTPS URL, capture visible-page evidence, follow a verified observed link, and (only where the current exact approval/postcondition path supports it) submit an exact approved prompt.
- Page content is untrusted. Remote disclosure requires separate per-request consent.
- No arbitrary browser debugging access, hidden control, unrestricted forms or general-purpose uploads in this phase.

**D. Android app adapter**
- Define one runtime contract that can host multiple interaction mechanisms without exposing raw device control to the model.
- First acceptance target is a controlled fixture app with a small, real data-entry/read-back workflow. It proves the adapter contract without risking a user's live account.
- After fixture acceptance, add one user-selected real app through the safest available interface and explicit package/action scope.
- Prefer structured app APIs/intents; use Accessibility only for supported foreground UI actions. Visual fallback is not part of the first acceptance unless a documented blocker justifies a separate scope decision.
- The service must expose current foreground package, device unlocked state, supported actions and stop/takeover status.
- Passwords, OTP, payment, CAPTCHA, security challenges, hidden windows and unsupported states are hard stops.

**E. Policy and evidence**
- Every adapter is registered against its owning runtime and versioned capability definition.
- Validate schema, target package/domain, payload, risk class, permission and current readiness before invocation.
- Reads may proceed under explicit read scope; consequential writes require exact one-use approval bound to target, action and payload.
- Persist invocation, approval, observation, postcondition and evidence references in the existing durable lifecycle.
- A write with an uncertain result becomes `NEEDS_REVIEW`; no automatic replay.
- Credentials and cookies never enter model context or event logs.

**F. Live and Work**
- Live shows the real run ID, selected local model, current runtime, action, target, status, timestamps, approval state, evidence and verified postcondition.
- Stop is available during execution. Takeover first relinquishes automation control of the same runtime.
- Work stores the resulting evidence and durable outcome with provenance; no duplicate run or result database.

### 5.3 Phase 1 acceptance mission

The test mission will be phrased as a natural outcome in Talk, not as a preselected workflow mode:

> Find a specified fact on a public website, then create that fact in the designated record inside the controlled Android fixture app. Show me the source and verify the saved record.

The model must choose the available capabilities dynamically. The fixture app is a real Android application and the website is a real page; neither may be replaced by hardcoded responses.

**Required evidence**
1. The selected model is the installed on-device local model; network inspection/test proves no inference request left the device.
2. The exact user intent and source URL are recorded.
3. Browser navigation and captured source evidence are persisted.
4. The proposed app action is typed, scoped and previewed.
5. The user approves the exact write before it occurs.
6. The fixture app visibly receives the data through its registered Android runtime.
7. Memo reads the app state back independently and compares it with the requested value.
8. The event journal, approval record, source evidence and result survive process termination/reopen.
9. Live shows the actual event sequence and verified result.
10. If the device locks, target app changes, permission is revoked, journal write fails, or the outcome becomes uncertain, Memo stops safely and does not claim success.

**Explicitly not accepted**
- A model-generated explanation instead of a real app interaction.
- A mock app, mocked browser response or hardcoded extraction.
- A button that claims an action without a callable adapter.
- A model's assertion as proof of completion.
- A silent remote-model fallback.
- A blind retry after an uncertain write.
- A second execution engine or duplicate event/approval store.

### 5.4 Phase 1 implementation order

1. Reconcile current mainline and CI status; establish exact source SHA and known-good test baseline.
2. Inspect and reuse the existing unified-execution-host work rather than duplicating it.
3. Finalize host, runtime, capability, invocation and evidence contracts in `:core`.
4. Integrate the existing LiteRT runner behind the model-runtime contract with truthful readiness and local-only enforcement.
5. Adapt the existing BrowserSession through the shared host.
6. Build the controlled Android fixture app and its narrow adapter.
7. Integrate exact approval, durable event journaling, independent read-back and Live timeline.
8. Run unit, contract, adversarial, emulator and install-over-existing tests.
9. Perform physical-device acceptance on the target Android 14 phone before claiming the phase complete.
10. Record the exact commit, APK hash, test results, device details, limitations and remaining gaps.

### 5.5 Phase 1 exit gate

Phase 1 is complete only when all acceptance mission evidence exists, automated CI passes on the exact candidate, encrypted user data survives upgrade/restart, and the controlled Android app interaction is verified on the physical target device. A green build alone is insufficient.

No Phase 2 implementation begins until Phase 1 is accepted or the user explicitly changes the sequence.

## 6. Later phase boundaries

### Phase 2 — Studio mini-app builder

This is a first-class product milestone, not optional polish. It must prove the full create → build → test → run → interact → revise → persist → recover lifecycle. The first mini-app should solve a small real user problem and run inside Studio. It must use the same capability broker and policy boundary as the rest of Memo.

### Phase 3 — Model Manager expansion

Expand beyond the first LiteRT backend. Discover and profile supported on-device and user-owned local runtimes, match model capability to task requirements and actual resources, track model versions and performance, and keep remote inference explicit. A desktop companion/local host is an optional extension requiring a separate hardware and platform decision.

### Phase 4 — Runtime Supervisor and stronger isolation

Introduce persistent task/project workspaces, lifecycle management, resource limits, browser/app session supervision, stronger isolation for generated/untrusted code, credential brokering and controlled network egress. Choose concrete VM/container/process technology only after host OS and threat-model evidence.

### Phase 5 — Durable responsibilities and proactivity

Separate read-only monitoring from action-taking routines. Each responsibility has source scope, trigger/schedule, cooldown, resource budget, quiet hours, retention, notification and revocation policy. Every trigger creates a traceable run through the canonical engine. The Android UI need not remain open for durable scheduled work, but Android background restrictions must be respected.

### Phase 6 — Capability and domain expansion

Broaden browser and Android adapters, add tested reusable skills, and implement the full social platform and other product domains through shared contracts. No domain gets its own orchestrator or fake integration. Real provider/account permissions, API/terms/cost evidence and ambiguous-action recovery are mandatory.

### Phase 7 — Release hardening

Complete physical-device coverage, security/privacy review, accessibility, performance/battery/resource budgets, backup/restore and recovery drills, signed release provenance and requirement-to-evidence traceability.

## 7. Decisions intentionally deferred

Do not silently decide:
- primary desktop host OS or whether a desktop companion is required;
- exact local model families, quantizations or model download source;
- concrete VM/container/isolation technology;
- Studio mini-app runtime implementation;
- broad remote-inference provider policy;
- which real third-party Android app becomes the first post-fixture target.

These choices require evidence from the phase that needs them. Android remains the product/control surface while these choices are evaluated.

## 8. Change control

Before any implementation, verify:
- one intent-to-outcome path and one canonical execution lifecycle;
- no competing orchestrator, scheduler, journal, approval ledger or workspace;
- local inference is actually local and remote disclosure is explicit;
- capability adapters are callable, versioned and truthfully ready;
- policy and credentials are outside model control;
- web/app content is treated as untrusted;
- external/destructive actions are exact-scope approved;
- all writes have independently verified postconditions;
- runs are durable, cancellable, inspectable and safe under interruption;
- Studio apps are sandboxed and cannot access privileged Memo data by default;
- the change produces real user value and has named acceptance evidence.

If any condition fails, stop and redesign the slice before coding.

### 8.1 Binding change-control protocol

This programme is governed by `DEVELOPMENT_GOVERNANCE.md` and `AGENTS.md`. The following rules apply to every future Memo session, contributor and implementation phase.

**Classify every input before creating work.** A user observation, complaint, correction, request or idea is not automatically a feature request. Classify it as one of:
- **Defect/regression:** accepted behaviour is broken. Restore that behaviour with the smallest safe fix and a regression test; do not add scope.
- **Accepted requirement not yet implemented:** track and implement the existing requirement within its authorized phase.
- **New enhancement/capability:** keep it as a candidate until mission/phase fit, trade-offs, stable requirement ID, acceptance evidence and explicit user approval are recorded.
- **Idea/observation/question:** discuss and clarify; create no implementation task by assumption.
- **Architecture conflict/systemic blocker:** stop, provide evidence and propose a separate decision; never bypass an invariant.

**Bug-fix boundary**
1. Reproduce the issue against the current branch and identify the existing requirement, accepted behaviour or invariant being violated.
2. Make the smallest change that restores that behaviour.
3. Preserve all unrelated product behaviour, data, permissions, navigation, architecture and phase commitments.
4. Add a regression test that demonstrates the defect and proves the correction; run relevant neighbouring tests.
5. Never resolve a bug by deleting or weakening requirements, suppressing tests, replacing real behaviour with a mock, or silently changing the expected product.
6. If the correct repair needs a wider refactor or changes an accepted contract, stop and submit that as a separate proposal. Do not bundle a feature or redesign into the defect fix.

**Feature-admission boundary**
1. New ideas stay outside the active phase and implementation queue by default.
2. Before admission, document the user outcome, why current capabilities are insufficient, mission alignment, phase fit, non-goals, dependencies, risks, cost, displaced work and measurable acceptance evidence.
3. Obtain explicit user approval for every new material requirement, phase change, acceptance-criteria change or modification to a non-negotiable.
4. Record the decision and stable requirement ID before implementation. Unapproved ideas remain candidates, not commitments.
5. User feedback may correct our understanding of the existing product without changing scope. Do not interpret every sentence as an instruction to build.

**Phase stability**
- The current phase and its exit gate remain binding. Do not skip ahead or mix later-phase capabilities into the current implementation to make a demonstration look more impressive.
- Fixing a defect in existing accepted functionality is not permission to reopen the roadmap.
- If a defect blocks the current phase, fix the blocker narrowly. If it reveals an architectural contradiction, stop for a decision rather than improvising a new architecture.
- Every work package states its classification, requirement IDs, scope, non-goals and regression obligations before code changes.

**Default operating rule:** preserve what is already accepted; fix what is broken without expanding scope; admit new capabilities only through explicit change control. This is binding, not advisory.

## 9. Source alignment

This program operationalizes:
- `docs/research/2026-12-11-agentic-environment-comparative-synthesis.md`
- `docs/MEMO_PRODUCT_CONTRACT.md`
- `docs/AI_EXECUTION_INVARIANTS.md`
- `docs/architecture/MEMO_SYSTEM_ARCHITECTURE.md`
- `docs/REQUIREMENT_TRACEABILITY.md`
- `TASKS.md`
- `DEVELOPMENT_GOVERNANCE.md`
- `AGENTS.md`

The 11 December research remains the architectural source of direction. This document turns it into a staged delivery programme; it does not claim any new runtime or Studio capability has been implemented.
