# 2026-11-28 — Durable, capability-driven Work DAG execution

## Purpose

Turn a validated, model-proposed `WorkflowGraph` into real, inspectable work. This is a general execution substrate: it must not recognise task domains, example phrases, keywords, or preselected workflows. A graph may contain unfamiliar combinations of registered runtimes and capabilities.

This checkpoint is an architecture and acceptance contract plus a partial implementation record. It does not claim that end-to-end DAG execution exists yet.

## Source audit: current boundary

- `WorkflowTaskProposalParser` and `WorkflowGraphValidator` already accept bounded, dependency-validated `TaskSpec` graphs.
- `WorkflowGraphValidator.topologicalOrder` provides a deterministic topological ordering, but there is no persisted per-node execution lifecycle or general scheduler.
- `WorkJobRecord` stores `workflowGraphJson` and a separate sequential `steps` list. The latter is not a faithful representation of DAG dependencies and must not be treated as the graph's execution journal.
- `AgentExecutionEngine` already provides the shared model/tool loop, registered capability adapters, budgets, approval callbacks, durable event integration at the host, cancellation handling and postcondition hooks. Reuse it for eligible model-directed nodes; do not create a second agent engine.
- `AgentRunRecord` is conversation/run scoped, not a durable per-Work-node invocation ledger.
- Current restart recovery moves an interrupted Work checkpoint to review and avoids automatic replay. Preserve that fail-closed behavior.

## Required architecture

### 1. One persisted graph-run record

Persist execution state alongside the owning Work job in the encrypted workspace. The record must bind:

- Work job ID and immutable graph digest
- exact source conversation and source USER message IDs
- graph schema version and runtime capability-manifest digest
- run ID, created/updated timestamps, cancellation state and aggregate budget counters
- ordered node-run records and an append-only transition history (or an equivalently tamper-evident event journal)

Do not infer node state from UI checkpoint titles, list order, or a reconstructed planner template. Existing `JobStepRecord` remains a human-facing checkpoint surface, not the authoritative DAG journal.

### 2. Per-node durable invocation lifecycle

Each node record binds the graph node ID, its validated capability set, a Memo-generated invocation ID, the graph idempotency key, attempt number, state, timestamps, bounded input/output references, evidence references, postcondition result, and safe failure/recovery reason.

Allowed states:

`BLOCKED` → `READY` → `PREPARED` → `RUNNING` → one of `SUCCEEDED`, `FAILED`, `WAITING_FOR_APPROVAL`, `NEEDS_REVIEW`, `CANCELLED`, `SKIPPED`.

Transitions are validated by a pure reducer. Terminal states cannot be overwritten by late callbacks. A node is READY only when every dependency is SUCCEEDED and the graph/run is not cancelled or blocked by a failed/uncertain dependency.

Persist PREPARED (including invocation ID, exact capability scope, input reference and idempotency envelope) before dispatch. Persist RUNNING before invoking any adapter. Persist the verified output/evidence and SUCCEEDED only after its postcondition passes and encrypted read-back confirms the transition.

### 3. Generic runtime dispatch

Resolve a node through a registry of installed executors/adapters using its exact participant, runtime ID and required capability IDs. Do not switch on task title, goal text, domain, or example phrases.

- A capability name on a different runtime is never interchangeable.
- Missing, unavailable, version-mismatched or unverified capabilities stop that node before invocation.
- A model-directed node reuses `AgentExecutionEngine` with only the exact adapters allowed by that node and its declared budget.
- A deterministic/runtime node uses its registered adapter contract; it must not be silently routed through a model.
- User/approval nodes remain user-controlled. An approval node is not an executable write capability.
- Unknown participant/runtime combinations fail closed and remain inspectable.

### 4. Approval and side-effect boundaries

No executor may broaden a TaskSpec's capability set or infer approval from graph structure alone. Bind any approval to the exact runtime, capability, destination, payload hash, node ID and invocation ID. Any payload or destination change invalidates the approval. External writes are never automatically retried.

### 5. Recovery, retry and cancellation

On process restart, reconcile each nonterminal invocation using an explicit adapter recovery contract:

- Confirmed completion: verify the exact invocation and postcondition, then settle it.
- Confirmed not-started: it may return to READY only if the adapter proves no side effect occurred.
- Unknown/ambiguous outcome: NEEDS_REVIEW; never replay blindly.
- A started write or destructive action with unknown outcome: NEEDS_REVIEW, no retry.
- Retries are bounded by graph/node budgets and adapter-declared idempotency/recovery guarantees. A model-proposed `maxRetries` alone is not permission to retry.
- Cancellation prevents new dispatch immediately; in-flight work is cancelled cooperatively and settled as known-complete, known-cancelled, or NEEDS_REVIEW.

### 6. Scheduler behavior

The scheduler repeatedly:
1. validates graph digest and current capability readiness;
2. derives READY nodes from persisted dependency states;
3. chooses only nodes within concurrency, time, model-call and external-write budgets;
4. persists PREPARED/RUNNING before dispatch;
5. collects verified results and commits state transitions;
6. pauses on approval, uncertainty, missing capability, budget exhaustion or cancellation;
7. finishes only when every node is terminal and all required nodes succeeded or were explicitly reviewed.

Concurrency starts at one. Parallel fan-out may be enabled only after journal compare-and-set semantics and cancellation/recovery are proven. No duplicate invocation may be started by concurrent UI taps, process recreation, or repeated scheduler wakeups.

## Acceptance criteria (must be generic, not task-demo driven)

- Pure reducer tests cover every legal/illegal transition, terminal immutability, stale callbacks and invalid event ordering.
- Graph scheduler tests use generated graphs with varied node counts, fan-out/fan-in, dependency depth and capability/runtime combinations. They do not contain special-case task phrases or domain labels.
- A node cannot start until all dependencies are SUCCEEDED; a failed/uncertain dependency blocks all descendants.
- Every dispatch has a previously persisted invocation ID and exact capability allowlist.
- A capability mismatch, unavailable adapter, malformed node output, failed postcondition, budget overrun or vault read-back failure cannot produce SUCCEEDED.
- Duplicate start requests produce at most one invocation.
- Process-death tests cover interruption before dispatch, after PREPARED, after RUNNING, during read-only work, during a local write, during approval, and after output persistence but before node settlement.
- Recovery never blindly repeats an invocation with an uncertain side-effect outcome.
- Cancellation, pause/resume and approval survive process death and navigation.
- Export/import round-trips the journal; legacy schema imports remain backward-compatible; tampered or unsupported journal records fail closed without destroying the user's existing data.
- Integration tests prove the same shared `AgentExecutionEngine` is used for model nodes and that no parallel Work-specific agent loop is introduced.
- Exact-head CI includes JVM/core tests, Android unit tests, lint, debug/release assembly, APK identity/signature checks and install-over-existing/data-preservation. Physical-device acceptance remains a separate gate.

## Implementation sequence

1. **Persistence contract:** introduce versioned per-node invocation records and a pure transition reducer; add encrypted backup/import round-trip and interrupted-run recovery tests. Do not dispatch nodes yet.
2. **Scheduler core:** implement dependency readiness, budget accounting, single-flight start and cancellation as a pure/testable coordinator over a persistence interface.
3. **Runtime adapter bridge:** register exact-runtime executors and run only one low-risk capability node through its existing adapter contract; reuse the shared agent engine for model nodes.
4. **Durable orchestration:** persist before/after each invocation, verify postconditions, recover without blind replay, and expose exact progress/evidence in Work.
5. **Expand capability coverage:** add runtime types only when their adapters, safety policies, evidence and recovery contracts are genuinely implemented.

A phase is not complete because a plan can be displayed or a unit test can simulate a successful result. Real adapter execution and durable evidence are required before claiming that Memo performed the work.

## Implementation status — 28 November 2026

The first persistence slice is now present on the active Work branch. It is deliberately narrower than a DAG executor:

- `WorkJobRecord` can carry a versioned per-node invocation journal in the existing encrypted workspace. The journal binds to the owning job, exact source conversation/message, exact serialized graph digest, exact node IDs and persisted dependency lists.
- `WorkGraphExecutionRecord.createFor` creates invocation identities from the validated graph. The pure `WorkGraphScheduler` selects nodes using topological dependencies and persisted states, returning explicit Eligible/Ready/Blocked/Approval/Recovery/Completed/Stopped decisions; it does not dispatch or mutate state.
- The journal reducer enforces dependency success before readiness and rechecks dependencies before preparation/dispatch, PREPARED before dispatch, one active invocation, exact input-hash binding for approval, and distinct cancelled terminal state.
- MemoWorkspaceViewModel exposes durable graph lifecycle operations: source-linked start, graph-derived next decision, READY transition, input-digest preparation, RUNNING transition, and verified settlement. Each operation writes the encrypted workspace, reopens it, and checks the exact journal identity/status before reporting success.
- Each Work checkpoint now retains its exact graph node ID through encrypted snapshot serialization. The existing Work UI uses the scheduler to select only the next dependency-eligible node and currently dispatches only the exact registered `LOCAL_MODEL` / `app.models` / `model.generate` node through the existing shared `AgentExecutionEngine`. Its engine run ID is the node invocation ID. PREPARED and RUNNING are read-back verified before the engine starts; after the run, the exact source-bound Studio artifact is reopened from the encrypted vault, its content digest is recomputed, and only then may the graph node become SUCCEEDED. Cancellation and unexpected engine errors settle to NEEDS_REVIEW rather than replay.
- A node cannot be marked SUCCEEDED without a `VerifiedWorkOutput` carrying a read-back SHA-256 digest that matches the expected digest.
- PREPARED/RUNNING nodes recover to NEEDS_REVIEW after process death. No invocation is replayed automatically.
- Workspace backup schema is now version 8. Schema 7 imports remain supported; older readers are required to reject schema 8 rather than silently dropping the execution journal.
- JVM regression tests cover dependency gates, prepared-before-start, single-flight dispatch, output digest mismatch, approval binding, no-replay recovery, exact graph/source binding, schema-8 round-trip and schema-7 migration.

## Follow-up implementation — 29 November 2026

The Work proposal/execution contract now separates a node's primary intelligence/runtime requirements from its callable tool grants:

- TaskSpec.toolCapabilities stores explicit {runtimeId, capabilityId} grants independently of requiredCapabilities. A local model provider no longer implicitly authorizes workspace, browser or Android tools.
- WorkflowTaskProposalParser accepts only bounded typed grants; CapabilityCompiler.compileForTasks resolves every grant against its exact owning runtime; WorkflowGraphCompiler derives side-effect policy from trusted runtime metadata and preserves the existing approval dependency/zero-retry gate.
- The graph JSON and graph digest include the grants. AgentWorkPlanPolicy includes them in the human checkpoint projection and rejects edited grant descriptions.
- The first local artifact node is executable only when workspace.save_artifact is explicitly granted. Its shared-engine adapter list is filtered to the exact declared app.workspace grants; ungranted adapters are not exposed and unsupported runtime grants fail closed.
- WorkGraphBudgetPolicy subtracts model calls and elapsed time from durable AgentRunRecord entries whose IDs belong to this graph's invocation journal. The selected node's timeout and explicit tool-grant count further bound its shared-engine configuration. This accounting currently covers the local-model Work adapter; it is not yet a multi-runtime resource ledger.

This is still not general multi-runtime execution. Work currently dispatches only local-model artifact nodes with supported Memo workspace adapters. Browser/frontier, Android, deterministic app-runtime, remote-model and user/approval participants still need real Work adapters and lifecycle integration. The scheduler still advances one user-selected eligible node at a time; it does not automatically run the graph to completion.

**Still not implemented:** a general scheduler loop that automatically continues across arbitrary graph nodes; capability-manifest digest binding; append-only transition history; dispatch for deterministic, browser/frontier, Android-app, remote-model and user/approval nodes; dynamic graph budget accounting; user-facing pause/resume/cancel controls; and complete per-node progress/evidence UI. The current Work UI dispatches one eligible local-model node at a time through the shared engine and stops at human review or any unsupported participant/runtime/capability. `VerifiedWorkOutput.verifyObserved` only compares digests; the first local-model path now computes the observed digest from a fresh encrypted-vault read before constructing it.

This is a durable transition API and reducer foundation. It makes each individual state change verifiable, but without runtime dispatch and a UI-driven scheduler it is not end-to-end Work execution and must not be presented as such.