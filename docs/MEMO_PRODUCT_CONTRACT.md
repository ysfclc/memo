# Memo — Product Contract

**Version:** 1.0  
**Reconciled:** 5 November 2026; execution architecture locked 20 November 2026  
**Product:** Memo for Android  
**Integration branch:** `main`  
**Authority:** This document records the user's product decisions and is the product-level source of truth for future implementation. `TASKS.md` is the engineering execution ledger. Older architecture drafts and inherited app implementations are subordinate where they conflict with this contract. The full social platform requirements are specified in [SOCIAL_PLATFORM_PRODUCT_SPEC.md](SOCIAL_PLATFORM_PRODUCT_SPEC.md) and are equally in scope; they must not be reduced to content publishing.

**Delivery governance:** [../DEVELOPMENT_GOVERNANCE.md](../DEVELOPMENT_GOVERNANCE.md) defines how this contract is protected and verified. Stable capability IDs are tracked in [REQUIREMENT_TRACEABILITY.md](REQUIREMENT_TRACEABILITY.md); material decisions are recorded in [DECISION_LOG.md](DECISION_LOG.md).

## 1. The product in one sentence

**Memo is a personal AI operating agent on the phone: it understands what the user wants, assembles and runs the right workflow across the user's information, models, websites and Android apps, produces useful work, and keeps the user in control.**

Memo is not a chatbot skin, generic browser, CRM clone, static task manager, app launcher, or dashboard of disconnected modules.

### Binding execution architecture

[AI Execution Invariants](AI_EXECUTION_INVARIANTS.md) are part of this Product Contract and mandatory for every implementation. The user states an outcome; Memo determines which intelligence provider and real capabilities are appropriate. All tool-using requests from Talk follow one shared, bounded execution loop and dispatcher. Local/frontier models provide intelligence; browser, Android, code, files, media creation and workspace operations are separate replaceable capabilities. Plans and graphs are proposals, not execution. The engine must observe, verify and persist actual outcomes. Examples must never become hardcoded domains, templates, specialist workflow engines or mandatory screens.

Conversation is the easiest interface. It is not the database. Browser sessions, local models, frontier AI websites, native apps and automation services are replaceable capabilities—not separate products and never competing sources of truth.

## Personal value filter

Memo exists to turn thoughts into real progress, not to give the user another system to maintain. It should understand active goals and obligations, remember unfinished work, surface concrete next actions, and help the user decide what matters today.

The daily execution view should classify work as **MUST / SHOULD / COULD / NOT TODAY**. Tasks need a concrete outcome and a clear done condition, not vague entries such as "work on project." Memo should protect time for urgent commitments, paid work, job opportunities and customer acquisition before optional creation or endless configuration. It should support a practical shutdown and weekly review without turning those rituals into another administrative burden.

## 2. The user's intended experience

The user should be able to open Memo and immediately say, type, share or attach what is on their mind. They should not need to decide in advance whether a request belongs in a chat, a planner, a browser, a CRM or an automation screen.

One intent entry point should lead into one continuous flow:

1. Capture the intent and its inputs (text, voice, URL, files, images or shared content).
2. Understand the desired outcome, constraints and missing information. Ask a useful question when a material ambiguity blocks safe progress.
3. Retrieve relevant, permission-eligible context from the user's Memo workspace.
4. Assemble a typed, inspectable workflow from available capabilities. Workflows are dynamic and versioned, not a hardcoded checklist selected by keyword.
5. Route each step to the appropriate participant: deterministic code, a compatible local model, an explicitly permitted frontier AI website/app, the visible browser, a permitted Android app runtime, or the user.
6. Show the plan and meaningful progress. The user can inspect inputs, model/provider, capability, destination, outputs, evidence and current checkpoint.
7. Pause at human checkpoints. Every external, destructive or otherwise consequential action requires explicit approval bound to the exact content, destination and scope.
8. Verify the actual result using observable evidence or a postcondition. A model saying “done” is not proof.
9. Save the deliverable, source provenance, decisions, events and follow-up work into the same workspace. Resume safely after interruption without replaying uncertain side effects.

No fake progress, silent network fallback, hidden listening, or opaque agent behavior.

## 3. Four connected product surfaces

These are the primary user-facing surfaces. They are not separate applications or separate data silos.

### Talk — think and communicate with Memo

- Continuous conversations with multiple named, resumable chats.
- One fast composer supporting text, voice, URLs, files, images and Android share intake as capabilities are implemented.
- Conversation context can include selected projects, people, jobs, sources, prior decisions and artifacts, with a visible context manifest.
- Local model assistance is available without cloud dependence where the device/runtime supports it.
- Frontier models can participate through their official signed-in websites/apps in a visible, sequential workflow. Optional API-compatible providers are separately configured and require explicit per-request consent and context disclosure.
- Council is a Talk workflow: selectable participants and roles, distinct responses, critique, evidence/claim comparison, preserved disagreement and a synthesis. It must not pretend that sequential website sessions are hidden parallel calls.
- Results can be turned into durable projects, decisions, tasks and artifacts without leaving the conversation.

### Live — see and control work

- One chronological execution/session view across workflow steps and runtimes.
- Show what is active, queued, waiting, blocked, failed, cancelled, completed or uncertain; show timestamps, participant/runtime, action, target, result and evidence.
- Browser and native-app sessions are visible runtime panes within Live, not disconnected primary products.
- The user can pause, resume, cancel, take over, inspect and approve at the correct checkpoint.
- Interrupted or uncertain external work becomes `NEEDS_REVIEW`; Memo never blindly replays it.
- A status is complete only after its defined postcondition is observed.

### Work — the user's persistent world

One local-first, searchable, typed and versioned graph for:
- projects, goals, tasks, plans and follow-ups;
- people, companies, contacts, relationships and opportunities;
- jobs, applications, interviews and career decisions;
- notes, sources, evidence, research, decisions and preferences;
- workflows, skills, capabilities, prompts, providers and execution history;
- artifacts and their revisions.

Job search and CRM are workflows/views over this shared graph, not separate databases. Records retain stable IDs, timestamps, provenance, source excerpts, confidence/review state and relationships. Duplicate resolution and destructive changes must be reviewable and reversible where possible. Work also owns a practical Today view, reminders, timers, alarms, camera/share capture, contacts and driving mode. These are everyday entry points into the same context and workflow graph, not disconnected utility screens. Today uses MUST / SHOULD / COULD / NOT TODAY and outcome-based tasks.

### Studio — create real deliverables

- Private, editable, versioned artifacts generated from selected context and evidence.
- Career documents, CVs, cover letters and job-specific applications; research reports; plans and proposals; notes and other documents; content drafts and media as capabilities mature.
- **Small interactive applications are also Studio deliverables.** The user can describe an app in Talk, have Memo build it, then open and use the working app inside Memo. A code listing, mock-up or screenshot alone does not satisfy this requirement.
- A generated app has versioned source, a declared data model/schema, persistent user-owned app data, an interactive preview/runtime, and visible build/test/verification status. The user can iterate on it through ordinary conversation and inspect its revision history.
- Generated apps run in an isolated app runtime. They do not inherit access to Memo's vault, provider credentials, other project files, network or Android capabilities. Any required file, network, connector or device operation is declared as a scoped capability and is mediated by Memo's existing capability registry and policy/approval boundary.
- Creating a private local app is distinct from publishing, sharing, installing or connecting it to external services. Those external actions require their own destination-aware preview and explicit approval.
- Self Model is a user-owned factual profile used as an evidence-controlled source—not a generic profile dashboard.
- Every factual claim about the user must be supported by an approved fact or explicitly marked for confirmation.
- Editing, revision comparison, export and artifact provenance are first-class.
- Publishing, submitting or syncing externally is a separate action with a complete preview, destination and explicit content-bound approval. Track a verified receipt and later metrics where supported.

**Architecture note:** app building is a capability within the existing Talk → shared execution engine → capability/runtime path, with the result managed in Studio. It must not introduce a separate planner, execution engine, permissions model or primary product surface. See the [comparative agentic-environment research](research/2026-12-11-agentic-environment-comparative-synthesis.md) for a non-binding architecture proposal.

Settings, model management, capability management, permissions and diagnostics are supporting controls. They must not displace these four surfaces.

## 4. Core workflows that define Memo

### UC-1 — Brainstorm into a real project

Voice/text idea → retrieve relevant project and personal context → clarify the goal → optionally consult selected frontier AIs/Council → compare claims, arguments and disagreements → produce a grounded synthesis → save project/decision → create linked tasks and next actions → show the result and provenance.

### UC-2 — Capture a person into CRM

Natural-language capture or shared contact/source → resolve possible existing person/company matches → research missing details only through permitted sources → label each field with source and confidence → show the completed record and relationship → user approves → save record and a useful follow-up task.

### UC-3 — Find and apply for jobs

Discover jobs through permitted sources → deduplicate and rank against the approved Self Model and user preferences → explain fit and missing requirements → user selects an opportunity → generate factual tailored documents in Studio → review exact application and destination → explicit approval before submission → verify and save the receipt/status.

### UC-4 — Create, publish and learn from content

Capture idea/source → use the user's approved positioning and content preferences → create editable private draft/assets → review factuality and presentation → preview exact channel/destination → user approves publication → verify receipt → ingest supported performance metrics as evidence for later improvement.

### UC-5 — Arbitrary user goal

Interpret the desired outcome and constraints → compose a bounded workflow from reusable capabilities → show dependencies and unresolved requirements → execute safe internal steps → checkpoint consequential actions → verify outputs → save artifacts and learnings. This is the general product capability, not a fifth hardcoded scenario.

### UC-6 — Operate the user's social world

Connect the user's permitted social accounts → inspect actual provider capabilities and permissions → unify supported feeds, conversations and engagement in one provider-aware experience → link people and activity to the canonical Work graph → research topics/audiences/opportunities → create channel-specific content and campaigns in Studio → preview and approve each external action → verify receipts → ingest real metrics and improve future decisions. This includes account management, feed/activity, inbox/DMs, comments/replies/reactions, relationship management, discovery/listening, publishing, analytics, personal brand, customer acquisition and monetization workflows. It is not limited to content generation or publishing. See [SOCIAL_PLATFORM_PRODUCT_SPEC.md](SOCIAL_PLATFORM_PRODUCT_SPEC.md) for capability and acceptance detail.

## 5. Intelligence and execution architecture

- **Local-first source of truth:** user data, records, workflow state, approvals and evidence remain in the encrypted on-device workspace by default. Memo must remain useful for local capture, search, organization and supported local inference without a cloud account.
- **Local model as coordinator:** when available and appropriate, a compatible on-device model helps interpret intent, plan, route, structure data and synthesize. Deterministic code owns validation, permissions, state transitions, budgets, hashes, retries and verification. If no compatible local model exists, Memo must state the limitation and use a safe deterministic fallback or ask the user; it must not claim that a small model has frontier reasoning quality.
- **Frontier intelligence:** the user wants to use real frontier AI systems. Prefer visible, user-signed-in official app/site sessions for the multi-provider Council and website workflows. Optional API providers are an explicit, separately configured route, never a hidden fallback. Show the destination and exact context/data scope before remote disclosure.
- **Capability registry:** versioned schemas for tools, runtimes, skills, providers, browser/native surfaces and outputs. Reuse matching capabilities; record versions in every execution manifest. Missing, conflicting or untrusted capabilities block or narrow the plan.
- **Workflow engine:** typed dependency graph (DAG), bounded step/time/iteration budgets, durable checkpoints, pause/resume/cancel, idempotency strategy, process-death recovery and postcondition verification. The Talk capability loop now enforces bounded adapter postcondition verification: current workspace search is deterministically recomputed, workspace writes and page capture are read back, and visible navigation is checked against the settled WebView. Missing/failed verification prevents success; uncertain writes stop for review. This is a safety gate for the current adapters, not a completed universal DAG executor
- **Visible runtimes:** browser and Android-app interaction must be observable, bounded and user-controllable. Browser selectors/surface schemas require versioning, drift detection, fixtures and safe takeover. Android Accessibility requires explicit permission and foreground/unlocked constraints; Memo must not imply arbitrary locked-screen app control.
- **One policy boundary:** approvals bind to exact artifact/content hash, destination, capability and scope. Changed payloads require new approval. A global stop/veto wins. Uncertain side effects enter review. Every important transition is audited.
- **One canonical data boundary:** conversations, work graph, workflow runs, approvals, evidence and artifacts must converge on a versioned encrypted workspace and migration path. Separate legacy stores are migration debt, not the target architecture.

## 6. Security, privacy and user control

- No external write or destructive side effect without explicit, current, content-bound approval.
- No secrets, private context or provider cookies in logs, source control or build artifacts.
- No hidden always-on microphone. Screen-off voice entry must obey Android foreground-service and permission rules, expose clear microphone status and a real stop control. Quick entry must degrade honestly if the OS blocks an action.
- No arbitrary app control, security bypass, password capture, CAPTCHA bypass or invisible operation. Sensitive windows and user takeover stop automation.
- Remote requests show the provider, destination, exact context scope and reason; deny/cancel is always available.
- Encrypt local workspace and credentials with OS-backed keys; backups are explicit, authenticated and recoverable. Migrations preserve existing data.
- No false success. Persist actual outputs and evidence, including failure and uncertainty.

## 7. Product and design constraints

- Android-only product target, with English, Polish and Turkish interface support.
- One coherent, polished mobile design system; responsive layouts, keyboard-safe composer, accessible touch targets, useful motion/haptics and reduced-motion support.
- Fast entry, not a maze of tabs and specialist tools. Primary surfaces are Talk, Live, Work and Studio.
- Browser, model catalogue, app automation and settings are capabilities that appear when the current task needs them.
- Every visible control must do what it says. No placeholder screens, toy browser, fake downloads/progress, invented data or “AI agent” labels around a static checklist.
- Preserve existing app identity, signing, encrypted user data and migration compatibility. Do not ask the user to reinstall for ordinary feature updates.

## 8. What Memo is not

- Not a browser-first product with a chat tab.
- Not a generic chatbot with a few CRUD screens.
- Not a dashboard whose cards merely link to disconnected tools.
- Not a static, keyword-selected checklist marketed as dynamic planning.
- Not a local-model-only product that ignores the user's explicit desire to consult frontier AIs.
- Not an unrestricted background agent that hides actions or bypasses Android controls.
- Not a SaaS requiring account signup or cloud storage to hold the user's own knowledge.

## 9. Current source reality — 21 November 2026

This is a source audit, not a device-acceptance claim.

| Intended capability | Current Memo 1 source reality |
|---|---|
| Four primary surfaces | The active bottom navigation is now Talk / Live / Work / Studio. Live provides an initial activity/work/approval view; Browser and Apps are secondary runtime routes. Studio has its own route but is still primarily Self Model and local artifact generation. The old Home composable remains legacy source, not a primary destination. |
| One intent entry point | Talk has one text/voice “Start with Memo” composer and a provider-agnostic execution loop for bounded workspace/browser capabilities. Successful tool calls require postcondition verification; unverified reads fail and uncertain writes require review. Dynamic intent-to-outcome DAG execution and broad file/image/media input/capability coverage are still incomplete. The old split planner/chat Home implementation is no longer the primary entry. |
| Dynamic workflow engine | Work jobs persist schema-v1 typed DAG proposals. Core now also exposes TaskSpec-based dynamic fan-out/join compilation and a strict untrusted-JSON proposal parser that resolves capabilities against exact runtime IDs, applies bounded budgets and generates app-owned idempotency keys. The active Talk path still uses deterministic domain templates; model-generated TaskSpec proposals are not wired into Talk and no DAG executor/durable node journal exists yet. |
| Live control | Live shows browser workflow state, active saved jobs/tasks, approval decisions, recent activity and durable Talk-run summaries/evidence. It links to Browser, Apps and Approvals. It is not yet a unified cross-runtime event journal with inline runtime panes, pause/resume/takeover or universal postcondition evidence. |
| Frontier Council | Talk now exposes Council from the conversation list and conversation header, but Council still opens a separate route and does not yet share the Talk conversation's context and unified Live timeline end to end. |
| Browser/app runtime | A provider-specific WebView browser workflow exists. Native Accessibility automation is bounded and permission-gated, with separate legacy persistence. Neither is a universal DOM/native capability system. |
| Work graph | Conversations, entities, jobs, tasks and evidence exist. Full project/contact/opportunity/application CRUD and cross-runtime provenance are incomplete. |
| Studio | Studio now has a primary destination, but the screen is still primarily Self Model fact extraction and local-model CV-style artifact generation. General artifact editing/versioning/export and publishing/metrics remain incomplete. |
| Social platform | The current contract/backlog only describe a narrow content-to-publishing/metrics journey and generic ChannelAccount/ProviderAdapter data concepts. No complete feed, inbox, engagement, listening, account management or social analytics implementation is evidenced. Treat the entire social platform spec as unimplemented until source paths and provider-backed acceptance tests prove otherwise. |
| Voice | Chat tap-to-talk delegates to Android speech recognition. Full local ASR/TTS, always-on voice and dependable lock-screen command execution are not implemented. |
| Model platform | Curated LiteRT-LM catalogue and optional API-compatible provider exist. GGUF/llama.cpp and device-wide model discovery are not integrated. |
| Data layer | Primary Compose vault and native workflow `SynthStore` remain separate. This violates the target single-store boundary and requires a safe migration. |

The current build passing CI does not mean the product is complete. The source baseline is buildable; the product gaps above remain open and must be addressed in implementation.

## 10. Build order and acceptance

1. **Protect the foundation:** keep install/update identity stable; add automated emulator install-over-existing and app-private-data preservation tests, then confirm on a physical phone; consolidate persistence with migration tests.
2. **Make Talk the real entry point:** unify capture and conversation, context selection, local/frontier routing, multi-chat and Council handoffs. A single intent must not force the user to choose “chat” versus “plan.”
3. **Build the actual orchestrator:** typed TaskSpec and versioned workflow graph, dynamic capability assembly, runtime routing, budgets, checkpoints, cancellation, audit and postconditions. Replace keyword-only static planning as the execution brain.
4. **Build Live:** one cross-runtime event timeline and visible browser/native sessions with pause, takeover, approval, resume and verification.
5. **Complete Work:** canonical graph and useful end-to-end CRM, job/opportunity and project workflows.
6. **Complete Studio:** evidence-grounded artifacts, editor/revisions/export and approved publishing flow.
7. **Build the social platform:** provider capability audit, account connections, unified supported feed/inbox, engagement, relationship graph, listening/discovery, channel-specific publishing, analytics and bounded automation. Follow the staged delivery sequence in SOCIAL_PLATFORM_PRODUCT_SPEC.md; do not ship a decorative feed ahead of real provider/data/security contracts.
8. **Make voice a first-class entry path:** foreground live voice, quick entry, local ASR/TTS and an Android-compliant lock-screen/notification/shortcut experience.
9. **Harden and verify:** unit/integration tests, CI, physical-device acceptance, privacy/security, performance and accessibility.

### End-to-end acceptance gates

- A brainstorm can become a saved project with decisions and linked tasks after a traceable multi-AI consultation.
- A contact can be captured, deduplicated, enriched with sourced fields and approved into Work.
- A job can be discovered, ranked, turned into a factual application in Studio, submitted only after approval and tracked with a verified receipt.
- A content idea can become a reviewed private artifact, be published only after approval and have real metrics captured.
- Two eligible social accounts can provide real, provenance-preserving feed/inbox data; supported replies and engagement are approved and verified; unsupported provider capabilities are explicitly disclosed.
- Social activity can link to Work contacts/opportunities; channel-specific content can be approved/published with independent receipts and evidence-backed metrics.
- An arbitrary task can compose and execute a bounded workflow with visible Live state and safe recovery.

No feature is complete because a screen or button exists. Require source changes, named tests, green CI, and physical-device evidence for Android-specific behavior.


## UC-7 — Sales Operations and industrial account research

Memo can support a one-person, evidence-backed B2B sales-operations practice through the existing Talk / Work / Live / Studio product. The domain sequence is Discover → Research → Qualify → Permissioned route → Approved interaction → Proposal → Delivery → Report. The six detailed use cases, operator constraints, service hypothesis, compliance gates and acceptance criteria live in [docs/use-cases/sales-operations/README.md](use-cases/sales-operations/README.md).

This does not create a separate CRM or authorise scraping, cold-message automation, fabricated company facts, inferred consent, unapproved external actions or legal/tax decisions. The first implementation milestone is account research using existing Work entities and source evidence; outbound actions are explicitly outside that first slice.


## 10 November 2026 — Unified experience implementation

The Android experience rebuild implements the first integrated foundation for the broader product direction in [MEMO_EXPERIENCE_NAVIGATION_REBUILD.md](product/MEMO_EXPERIENCE_NAVIGATION_REBUILD.md), using the [Signal & Graphite design system](product/MEMO_DESIGN_SYSTEM.md). This does not narrow Memo to sales or make social/business workflows separate products. They remain capabilities connected through Memo's shared personal/work graph, intent interface, execution timeline, approvals and studio.

## 21 November 2026 — Talk-created private Markdown artifact slice

Talk can now expose a generic `workspace.save_artifact` capability through the shared provider-agnostic execution loop. It stores a private Markdown draft as an encrypted `STUDIO_ARTIFACT` with source conversation/message provenance, source excerpt digest, content digest and version metadata. The engine requires the exact draft and evidence reference to be read back before reporting success. Studio lists the draft and the existing Evidence dialog supports editing with revision history, copying and Markdown export. This is a bounded text-artifact increment; it does not imply filesystem code execution, PDF/image/video generation, or external publishing. Those remain separate capability and approval milestones.

## 21 November 2026 — Talk approved browser prompt submission

Talk now exposes `browser.submit_prompt` as its first external-write capability through the same provider-agnostic execution loop. The approval request binds the exact HTTPS destination and exact prompt payload to a one-use action-ledger grant. After approval, Memo rechecks the visible page, uses the visible text composer, verifies that the exact prompt appears as a submitted message and the composer is cleared, and stores encrypted submission evidence with prompt/page digests and source provenance. The action ledger is completed only after evidence read-back. Any changed page, uncertain outcome, cancellation or persistence mismatch stops at `NEEDS_REVIEW`; Memo never automatically resends. This does not yet provide arbitrary browser controls, form filling, file uploads or response polling. Sharing the page's response text with the model remains subject to the existing explicit browser-page consent.

## 21 November 2026 — Consent-gated browser response capture

When the user separately enables browser-page sharing, Talk can expose `browser.capture_response` after a successful `browser.submit_prompt`. It requires the exact submission evidence ID, verifies the completed action ledger, checks the browser's original submission baseline, and waits for a new assistant response that remains stable across repeated polls. Lost baseline, unsupported page structure or timeout stops for review; Memo does not resend the prompt. The response is saved as encrypted `BROWSER_PROMPT_RESPONSE` evidence with prompt/response/page digests and source provenance, then returned to Talk explicitly as untrusted external content. Studio exposes both the approved prompt and captured response under Browser research evidence. The capability is not advertised when page-sharing consent is disabled. This is a bounded response adapter, not a general page-event subscription or arbitrary browser automation.

## 2 December 2026 — current source reality update

This dated addendum supersedes only the 21 November source observations below; it does not change the product target.

- **Talk → Work:** Talk can propose and persist typed TaskSpec graphs. Draft PR #34 aligns the Work graph proposal with the actual executor profile. Automated Work nodes remain local-model artifact nodes; unsupported primary runtimes are represented as manual user steps.
- **Work browser slice:** local-model artifact nodes can receive explicit workspace grants and a bounded read-only browser subset: exact public HTTPS navigation supplied in the original Talk message, visible-page evidence capture and same-origin navigation to links observed in that capture. Missing/insecure user URLs are rejected at plan time. Browser prompt submission, arbitrary clicks, form filling, uploads, external writes and Android automation remain unavailable in Work.
- **Shared execution:** Work reuses the existing `AgentExecutionEngine`, `MemoWorkspaceViewModel` run owner, encrypted Talk event journal and approval path. Compose still constructs engine/tool execution for Talk and Work; a single app-owned execution host is still needed. The Work graph store and primary encrypted workspace remain separate stores, so this is not yet one transaction/event boundary.
- **Evidence limitation:** `TaskSpec.toolCapabilities` currently describes allowed grants, not mandatory tool invocations. The model is instructed to capture evidence and each capture adapter verifies its own read-back, but graph-level enforcement that every successful navigation is followed by a capture and cited evidence ID remains open.
- **Verification:** baseline PR #34 CI #1436, URL-scope CI #1440 and actionable-validation CI #1444 passed exact-head checks including Android unit tests, lint, debug/release assembly and install-over-existing encrypted-store preservation. Latest diagnostic-test head passed exact-head CI #1445. No physical-device acceptance, pinned-signing run or release APK is claimed.

The full dynamic cross-runtime DAG executor, frontier/native runtime dispatch, required-tool contract, unified execution host, store convergence, Council integration, complete voice/attachment pipeline, Studio modalities and the first-class Social Platform domain remain product requirements, not completed features.
