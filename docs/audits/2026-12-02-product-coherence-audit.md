# Memo product-coherence audit — 2 December 2026

**Repository:** `ysfclc/memo`  
**Audit branch:** `audit/product-coherence-2026-12-02`  
**Baseline main commit:** `da575a741caf30922e861334606921672ca896b8`  
**Source commit exercised by latest successful mainline CI:** `b3ef0a2d60266dbd13585fd8b11c480c2e1cba23`  
**Latest successful run observed:** [Actions #1420 / 46240689757](https://github.com/ysfclc/memo/actions/runs/46240689757)  
**Audit status:** source/document/PR audit in progress; no local Gradle build or device test was possible in this environment.

This is an evidence-based baseline, not a declaration that the audit is complete or that any capability is accepted.

## 1. Product contract — what the code must serve

Memo's binding product statement is a personal AI operating agent on Android. The user expresses an outcome; Memo discovers the context, intelligence provider and real capabilities needed; it executes through one bounded lifecycle; observes and verifies actual outcomes; and retains the work with the user in control.

The binding constraints are:

- One outcome-first Talk entry point, not user-selected feature categories.
- One shared execution control plane and lifecycle for every tool-using request.
- Models are intelligence providers; browser, Android, workspace, code, files and media are separate callable capabilities.
- A capability is available only when a real adapter, schema, readiness, policy, permissions and observable postcondition exist.
- Plans and graphs are proposals, not execution.
- Deterministic code owns permissions, approvals, budgets, cancellation, idempotency, recovery and verification.
- Existing specialist implementations should become adapters; they must not become competing products or engines.

Authoritative documents:
- [Product contract](../MEMO_PRODUCT_CONTRACT.md)
- [Execution invariants](../AI_EXECUTION_INVARIANTS.md)
- [Repository constraints](../../AGENTS.md)
- [Development governance](../../DEVELOPMENT_GOVERNANCE.md)

The older [26 October architecture blueprint](../handoff/Memo_Architecture_Design_Blueprint.md) is explicitly a review draft and proposes a React Native/iOS direction. The later Product Contract identifies Memo for Android and explicitly makes older drafts subordinate. Its durable principles (conversation as interface, one record graph, explicit replaceable capabilities, deterministic policy, provenance and verified work) remain useful; its proposed stack and screen map are not binding. Do not restart a cross-platform rewrite or replace the current Android stack on the basis of that draft.

## 2. What is genuinely present in source

### 2.1 A real Talk execution foundation exists

`WorkspaceScreens.kt` currently starts a `MemoWorkspaceViewModel.launchAgentExecution` run, constructs an `AgentExecutionEngine`, selects a model provider through `AiRuntimeViewModel`, supplies adapters from `MemoWorkspaceAgentTools`, persists execution events and waits for adapter postcondition verification before a successful terminal response.

`AgentExecutionEngine.kt` is a genuine bounded model-directed decision/action/observation loop. It refreshes adapter readiness before model decisions, validates tool arguments, applies approval callbacks and requires a verified postcondition. This is valuable core work and should be retained, not rewritten merely for aesthetic cleanliness.

Relevant source:
- [Talk wiring](../../app/src/main/java/app/memo/android/ui/WorkspaceScreens.kt)
- [Shared engine](../../core/src/main/kotlin/app/memo/android/orchestration/AgentExecutionEngine.kt)
- [Talk adapters](../../app/src/main/java/app/memo/android/ai/MemoWorkspaceAgentTools.kt)

### 2.2 The callable Talk surface is still narrow

The current Talk adapter builder supplies Memo workspace operations (search, save note, save artifact, propose record, create Work plan) and a bounded browser subset (user-supplied HTTPS navigation, approved provider prompt submission, consent-gated response capture and observed same-origin link navigation).

The current Talk adapter builder does not provide a general Android-app action adapter, general file/code execution, image/media/document generation, general browser interaction, or social-provider integrations. Those are product requirements, not implemented Talk capabilities. A runtime descriptor or a screen must not be counted as an executable adapter.

### 2.3 Work planning and execution are not yet one general mechanism

`IntentPlanner` still classifies text into fixed domains and emits template checkpoints. `MemoWorkspaceViewModel` calls it when creating/revising these Work plans. `CapabilityCompiler` maps those domains to static capability sets. This is not the final model-directed, capability-driven planner.

Separately, model-proposed TaskSpec graphs can be validated and persisted as source-linked Work drafts. A durable per-node journal and scheduler foundation now exists. The current Work UI dispatches only a tightly constrained local-model artifact node through the existing shared engine, with Memo workspace tools. It explicitly refuses other runtime/tool nodes as review-only rather than pretending they ran. The proposal parser/compiler currently validate against the broader `RuntimeRegistry`, while the Work dispatch preflight accepts only `app.workspace` adapters; consequently a graph can be structurally valid and reference a registered browser/Android runtime yet still be non-dispatchable in Work. This readiness mismatch must be resolved by composing proposals from actual runnable adapters, or marking unavailable nodes honestly before the plan is presented. It is not a general cross-runtime DAG executor, and it does not automatically run an arbitrary graph to completion.

Relevant source:
- [Intent planner](../../core/src/main/kotlin/app/memo/android/orchestration/IntentPlanner.kt)
- [Capability compiler](../../core/src/main/kotlin/app/memo/android/orchestration/CapabilityCompiler.kt)
- [Durable Work graph checkpoint](../checkpoints/2026-11-28-durable-work-dag-execution.md)

### 2.4 Specialist execution paths remain alongside Talk

The repository still contains:
- a separate browser workflow model and UI in `BrowserWorkflow.kt`;
- Council run/turn state and its own workflow in `AiRuntimeViewModel.kt`;
- legacy native Android automation under `com.synthos.runtime`, including `AutomationAccessibilityService`, `WorkflowPolicy` and `SynthStore`;
- a Talk execution engine and adapter set under `app.memo.android`.

Some of these implementations are useful and should be retained behind adapters. Their coexistence is not automatically wrong during migration; treating them as one unified runtime before their lifecycles, data and capabilities are actually connected is wrong. The root-level `stopActiveWork()` currently fans cancellation out to `viewModel.stopAgentExecution()`, `browser.stopBrowserWorkflow()`, `browser.cancelPendingTask()`, `aiRuntime.cancelRun()` and `AutomationAccessibilityService.requestCancel()`, then separately reconciles external approvals. This is a useful emergency stop, but it is evidence that execution cancellation is still coordinated across several independent runtime APIs rather than represented by one canonical run lifecycle.

### 2.5 Persistence is not one coherent transaction boundary

The primary workspace is stored by Android Keystore-backed `EncryptedVault`. Native workflow definitions/run history are stored separately through `SynthStore`, with a separate file/key/storage path. Existing migration work intentionally preserves both stores. Do not combine, rename or discard either store without a versioned, authenticated, rollback-tested migration and install-over-existing evidence.

Relevant source:
- [Encrypted workspace vault](../../app/src/main/java/app/memo/android/data/EncryptedVault.kt)
- [Legacy native store](../../app/src/main/java/com/synthos/runtime/data/SynthStore.java)
- [Architecture map](../architecture/MEMO_SYSTEM_ARCHITECTURE.md)

### 2.6 The execution composition boundary is too close to the UI

The Talk Compose surface currently constructs the engine and adapter catalogue and supplies the execution closure. The `MemoWorkspaceViewModel` launches that closure in its own ViewModel coroutine scope and owns the durable run record; this is **not** evidence that the run coroutine itself is Compose-owned. However, engine/adapters and some runtime/UI callbacks are still assembled at the Talk screen boundary, while the app root creates the browser session and model ViewModel. This is a split dependency-composition boundary.

The correction must preserve the existing single run owner (`MemoWorkspaceViewModel`) and single engine (`AgentExecutionEngine`). Do not introduce a second coordinator, run store or execution lifecycle. Move capability/model composition behind an injected app-owned execution factory/host that the existing ViewModel invokes; keep approval, cancellation, journaling and terminal-state ownership in the existing ViewModel. Compose should render state and submit immutable user intent/context/permission selections. This is a source-level architectural finding; navigation/process-death behavior still requires runtime tests.

## 3. Product-coherence diagnosis

The problem is not simply missing features. The repository has several foundations that are not yet one system:

1. **Two planning semantics:** deterministic domain/template Work planning and model-directed Talk execution.
2. **More than one execution lifecycle:** shared Talk tool loop, constrained Work-node dispatch, specialist browser workflow and legacy Android workflow runner.
3. **Capability truth is fragmented:** the broad `RuntimeRegistry`, per-run Talk adapter builder, Work's workspace-only adapter preflight and specialist workflow implementations do not yet form one versioned registry of callable capabilities. The model-proposed Work graph path can validate against a broader descriptor set than the current executor can actually dispatch.
4. **Execution ownership is split:** the ViewModel owns the durable run job, while the UI constructs and configures the engine and captures runtime/UI dependencies.
5. **Persistence is split:** the encrypted primary workspace and native workflow store remain separate.
6. **The main user journey is incomplete:** a narrow Talk-to-workspace/browser slice exists, but arbitrary user outcomes cannot yet compose all required real capabilities, inspect them in Live, recover safely and produce verified deliverables.

This explains how the project can contain substantial code and passing CI while still feeling unlike the product described by the contract.

## 4. Target architecture — constraints, not premature rewrites

The target should have these boundaries:

- **Application execution host:** one lifecycle owner for every run. It owns the existing execution engine; it is not a second orchestrator.
- **One versioned capability registry:** each entry resolves to one concrete adapter and declares runtime, schema, readiness, permissions, risk, approval, timeout, cancellation, idempotency, evidence and postcondition/recovery behavior. Unavailable capabilities are omitted or truthfully reported unavailable.
- **Separate intelligence providers:** local and permitted remote models implement a provider contract; they do not own action capabilities.
- **One execution journal/control plane:** run identity, events, approvals, invocations, observations, cancellation and recovery use one lifecycle and one source of truth. Storage consolidation must preserve existing encrypted user data.
- **Replaceable runtime adapters:** workspace, browser, Android, file/code, document/media and future social providers implement the same capability contract. A runtime is not callable merely because its name appears in a catalogue.
- **One product data graph:** conversations, entities, tasks, projects, sources, evidence and artifacts retain provenance and are available across Talk, Live, Work and Studio.
- **Thin UI:** Talk expresses intent, Live observes/controls execution, Work exposes durable records/plans, Studio edits deliverables. These are projections/actions over shared state, not independent engines or stores.

The execution engine must support direct answers, one capability call and dynamically composed multi-step work without forcing trivial requests into DAGs. For complex work, a graph is an optional representation executed by the same dispatcher and run lifecycle.

## 5. First engineering package — PR #34

**Goal: make Work plan capability declarations match the actual executor, then complete one safe cross-runtime vertical slice.**

[Draft PR #34](https://github.com/ysfclc/memo/pull/34) implements the first slice:

- One explicit allowlist defines the tools a Work graph node can actually dispatch. The plan tool description is generated from that allowlist, and the same policy validates proposed graphs and Work-node preflight.
- Automated Work nodes are constrained to local-model ARTIFACT nodes on `app.models`, with `model.generate` and an explicit `app.workspace:workspace.save_artifact` grant. Manual work is represented as USER steps on `app.jobs`.
- A local-model Work node may optionally use the existing read-only browser adapters: `browser.navigate_https` (exact HTTPS URL from the original Talk message), `browser.capture_evidence` (encrypted, provenance-linked page capture), and `browser.open_observed_link` (same-origin link from the latest verified capture). Navigation/link traversal requires the evidence-capture grant.
- The Work screen receives the existing app-root `BrowserSession` and builds only the adapters explicitly granted to that node. The exact tool grant list is now included in the durable node input record.
- Browser prompt submission/response, external writes, Android automation, unsupported primary runtimes and nested Work-plan creation remain unavailable in Work. Unsupported work must be a manual user step rather than being presented as runnable.
- The implementation reuses the existing `AgentExecutionEngine`, `MemoWorkspaceViewModel` run ownership, encrypted event journal, approval machinery and postcondition verification. It adds no engine, run store, schema or product screen.

Regression tests cover the supported browser subset, evidence-grant dependency, exact local artifact node shape, manual user steps, and rejection of unsupported browser/Android/approval paths.

**Status at audit update:** PR #34 remains draft and unmerged. Baseline source head `8773eaa4ee722d43675db5e5e00f8eb5cbc4a547` passed exact-head CI #1436. The URL-scope head `25157367bc87aa91e3be26223210945bddd4dd83` passed exact-head CI #1440. The actionable validation-reason implementation `054c2848` passed every CI gate in #1444, including Android unit tests, lint, debug/release assembly, APK identity/signature checks and install-over-existing encrypted-store preservation/legacy recovery. Latest source head `44f8df8848d78f8b15abe4d93584197f3262bc6b` adds diagnostic assertions and passed exact-head CI #1445: source invariants, remote-runner tests, Android unit tests, lint, debug/release assembly, APK identity/signature checks and install-over-existing encrypted-store preservation/legacy recovery. Local `/testbed` now mirrors the four changed files byte-for-byte; `git diff --check`, `tools/verify_source.py` and all 12 remote-runner unit tests pass. No local Gradle/Android SDK or physical-device test is available. Pull-request CI skips the persistent Memo signing job and does not produce an installable release APK. CI acceptance is not device acceptance.

**Next package after this slice passes:** move model/tool/engine composition and durable event/approval handling out of Talk/Work Compose screens into one app-owned execution host invoked by the existing ViewModel. Preserve the existing ViewModel as the sole run owner and `AgentExecutionEngine` as the sole model-directed loop. Add a graph-level distinction between allowed and required tool invocations so navigation cannot complete successfully without verified, cited evidence. Then expand the same capability registry and dispatcher to Android and general cross-runtime Work DAG nodes. Do not add a second engine, scheduler or lifecycle owner. Build the first-class Social Platform domain on this shared foundation, not as a separate feature silo.

## 6. Open change inventory — do not merge blindly

Nine pre-existing PRs were open before this audit and implementation work; new draft PRs #33 and #34 are the documentation and first code slice described here. A three-dot comparison of each head branch against current main shows that **all nine have diverged**; none is a clean fast-forward, and GitHub reports mergeability false. The differences are substantial:

| PR | Topic | Head commits ahead of main | Main commits ahead of head | Changed files in comparison |
|---|---|---:|---:|---:|
| #31 | Strict Work graph decoding | 2 | 2 | 10 |
| #28 | Strict graph/proposal decoding | 6 | 4 | 9 |
| #25 | Safe continuation of interrupted Talk runs | 103 | 8 | 22 |
| #20 | Product integration | 188 | 14 | 42 |
| #18 | UI regression release gate | 3 | 16 | 3 |
| #15 | Browser page capture sharing | 14 | 20 | 9 |
| #11 | Browser workflow reliability | 38 | 20 | 18 |
| #8 | Memo stabilization | 516 | 22 | 110 |
| #10 | UI/UX recovery | 40 | 20 | 14 |

#31 and #28 both touch the graph decoder/parser and need overlap analysis. #20 and #8 are especially large integration branches; #25 and #10 also contain significant code changes. These are not safe to merge by title or wholesale. Inspect each PR's unique source delta against current main, recover only still-needed changes, then close or supersede stale branches deliberately. No PR is merged, closed or rewritten by this audit.

A direct content comparison confirms PR #20 is not a newer product baseline: current main's `MemoWorkspaceAgentTools.kt` contains 10 explicit postcondition verifiers versus 9 on PR #20; current main's `AgentExecutionEngine.kt` and `tools/verify_source.py` are also newer than that branch. PR #20 is therefore a stale integration snapshot, not a branch to rebase or merge wholesale. Current main remains the implementation baseline; recover only a demonstrably missing, still-valid capability from old branches.

## 7. Verification baseline and environment

- Current main: `da575a741caf30922e861334606921672ca896b8`.
- Latest main CI baseline observed: run #1420, ID `46240689757`, on source commit `b3ef0a2d60266dbd13585fd8b11c480c2e1cba23`. Main's later bot import commit updates build-status/source-checksum records; it is not itself the source commit named by that CI run.
- Device checklist: **0 of 59** checks marked complete in `DEVICE_ACCEPTANCE_CHECKLIST.md`.
- `/testbed` was initially absent. It has now been reconstructed from the available `/tmp/memo-src` source snapshot. Six key runtime/UI/test/verifier files were verified by Git blob SHA against current main. A local Git baseline maps to main `da575a741caf30922e861334606921672ca896b8` (synthetic local history; not a full clone).
- PR #34's four changed source/test files were applied locally and their Git blob hashes match the exact PR branch head `25157367bc87aa91e3be26223210945bddd4dd83` byte-for-byte. Local `git diff --check`, `python3 tools/verify_source.py`, and all 12 `remote-runner/tests` unittest cases pass.
- No local Gradle installation or Android SDK is available, so Kotlin compilation and Android tests rely on exact-head GitHub Actions. Baseline run #1436 passed all gates including install-over-existing encrypted-store preservation; the follow-up URL-scope head is under exact-head run #1440. No physical-device test or release APK is claimed.
- PR #33 triggered CI run [#1421 / 46883861830](https://github.com/ysfclc/memo/actions/runs/46883861830) on its first audit commit. That run validates the checked-out source without importing the historical ZIP, signing or repository writes. The audit branch has since been amended; the earlier run is not exact-head evidence for the latest documentation commit.
- GitHub file-edit API was used to author the PR branch because a network clone was unavailable. Unlike the initial audit state, the branch is now mirrored in `/testbed`, source-level checks are run locally, and exact file hashes are reconciled. Remote Actions remains the build/test authority until a local Gradle/Android SDK is available.

## 8. Audit disposition

**Keep:** the existing model-directed Talk engine, strict proposal parser/graph validator, encrypted workspace, adapter postcondition model, exact approval ledger, evidence model, and useful browser/native implementations.

**Refactor behind shared contracts:** engine construction/ownership, capability discovery/readiness, browser workflow, Council, Work graph dispatch, native Android runtime, event projection and persistence access.

**Do not do yet:** rewrite the application, merge old PRs wholesale, unify encrypted stores without migration evidence, add more primary navigation destinations, add another workflow/agent framework, or implement more domain-specific screens.

The initial source/architecture audit and a verified local source workspace are now available. PR #34 is the first bounded vertical slice: it makes Work graph declarations match the current executor and connects local-model artifact nodes to read-only browser evidence tools. It remains draft; do not merge until its latest exact-head CI passes and the browser-backed journey is accepted on a physical Android device.

The next engineering package is the execution-host refactor: move model/tool/engine composition and durable event/approval handling behind one app-owned execution boundary invoked by the existing ViewModel. Preserve one `AgentExecutionEngine` and one run owner; do not introduce a second scheduler, journal or lifecycle. Strengthen the source verifier to require that Compose screens submit execution requests rather than construct engines. In parallel, continue reconciling the remaining product contract and old PR deltas against current main. No additional feature expansion until this boundary is established.
