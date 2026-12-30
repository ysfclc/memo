# Memo roadmap — product rebaseline

**Product:** Memo for Android  
**Integration branch:** `main` (feature work remains isolated on short-lived branches/worktrees).
**Product contract:** [docs/MEMO_PRODUCT_CONTRACT.md](docs/MEMO_PRODUCT_CONTRACT.md)  
**Execution ledger:** [TASKS.md](TASKS.md)

**Workflow governance:** [DEVELOPMENT_GOVERNANCE.md](DEVELOPMENT_GOVERNANCE.md)  
**Requirement traceability:** [docs/REQUIREMENT_TRACEABILITY.md](docs/REQUIREMENT_TRACEABILITY.md)  
**Decision history:** [docs/DECISION_LOG.md](docs/DECISION_LOG.md)

## Product promise

Memo is a personal AI operating agent. One intent entry point connects Talk, Live, Work and Studio. It plans and executes bounded workflows across the user's encrypted workspace, compatible local models, explicitly permitted frontier AI websites/apps, browser sessions and Android runtimes. It creates useful deliverables, records provenance and keeps consequential actions under the user's control. Its first-class domains include the user's social world: connected accounts, supported feeds and inboxes, engagement, relationships, discovery, publishing, analytics and growth—not merely content generation.

This is not a browser-first app, chatbot skin, static planner or disconnected dashboard.

## Verified source/build baseline — 5 November 2026

- Source snapshot: `382c65c1bf6dbc37d87fd766bf4796a2e76a400d`
- Integrated branch head after CI handoff: `6d0e20dca47350d7b53ce8b82dca866bac1f45a9`
- GitHub Actions run #93: [success](https://github.com/ysfclc/memo/actions/runs/42048273575)
- `:core:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, source invariants, remote-runner tests and APK package/signature identity gates passed.
- APK identity: `app.memo.android.debug`; CI verifies the configured persistent signing certificate and increasing version code.
- Artifact generation succeeded. This is CI evidence only. Install-over-existing, user-data preservation, audio, WebView sign-in, Accessibility and real workflow behavior have **not** been accepted on a physical device.

## Product reality check

The active shell is Talk / Live / Work / Studio. Talk has one text/voice composer and now routes requests through the shared model-directed AgentExecutionEngine for the currently callable workspace/browser adapter set. It can invoke tools, observe results, persist run events and require adapter postcondition verification. Model-proposed TaskSpec graphs can be saved as Work drafts; a durable Work-node journal and constrained local-model node dispatch also exist. These are real but narrow execution foundations, not the finished agent. The legacy keyword/template planner has been removed; Work plan creation and revision use model composition. Council remains a separate route; BrowserWorkflow and native Accessibility automation retain specialist execution paths; runtime panes are not yet unified in Live; the cross-runtime DAG scheduler, broad capability registry/adapters, process-death recovery, and unified Live controls remain incomplete. Studio remains mostly Self Model and local artifact generation. See the source-to-vision matrix and current source correction in TASKS.md.

## Ordered delivery plan

### P0 — Protect user data and installability
- [x] Repeatable branch-only GitHub Actions build pipeline.
- [x] Persistent APK signing identity and fail-closed certificate check.
- [ ] Physical-device install-over-existing test, including confirmation that existing encrypted workspace data survives.
- [~] Isolate the primary encrypted workspace and native workflow/run store into distinct files, preserving and authenticating either legacy payload before atomic migration. API 35 instrumentation now covers both migration directions and an in-place APK upgrade; single-store consolidation and physical-device acceptance remain open.
- [ ] APK size/native dependency budget and device resource baseline.

### P1 — Restore the intended product shell
- [~] Replace Home / Chats / Work / Browser / More as primary navigation with **Talk / Live / Work / Studio**. First four-surface navigation is in source and CI #99 passed; the old Home composable still exists as legacy code and physical-device UX acceptance is open.
- [~] Put one universal composer/intent entry point at the centre; Talk now has a single text/voice composer, but attachments and dynamic intent-to-workflow routing remain open.
- [~] Keep Talk request controls collapsed, make saved context opt-in per request, expose the existing exact-URL approval from the active conversation, and preserve one page-level scroll surface; site-name resolution and physical-device acceptance remain unverified.
- [~] Move browser and native-app sessions into Live as task-bound runtime panes; Browser, Apps and Approvals are now reached from Live, but still open as secondary screens rather than inline panes.
- [~] Integrate Council into Talk conversations; Talk now exposes Council entry points, but shared conversation context and one Live execution timeline are not integrated yet.
- [~] Give Studio its own artifact workspace; Studio is a primary destination, but currently remains mostly Self Model and local artifact generation.
- [ ] Keep model, capability, permission and diagnostics management in supporting settings, not primary navigation.

### P2 — Implement the real orchestrator
- [~] Typed TaskSpec proposal contract, exact-runtime capability assembly and bounded dynamic DAG validation are in core with parser/tests. Talk now uses the shared model-directed AgentExecutionEngine for its current workspace/browser adapters and can save model-proposed TaskSpec drafts. The durable Work graph journal and constrained local-model node dispatch exist; the old deterministic IntentPlanner has been removed. General cross-runtime DAG scheduling, adapter coverage and recovery remain open.
- [ ] Dynamic capability assembly from a versioned registry; inspectable manifest, gaps, trust, runtime readiness and budgets.
- [ ] Unified runtime routing for deterministic tools, local model, frontier website/app sessions, browser, native app and human checkpoints.
- [~] Extend the existing encrypted Talk run/event journal and Work-node invocation journal into one coherent cross-runtime lifecycle with app-owned execution, pause/resume, cancellation, process-death recovery, idempotency and safe review of uncertain outcomes.
- [ ] One content/destination/scope-bound approval policy across every external/destructive runtime.
- [ ] Postcondition and evidence protocol; no model-asserted completion.

### P3 — Make Talk intelligent and useful
- [ ] Continuous multi-chat UX with a single multimodal composer, selected context and visible context manifest.
- [ ] Local model coordination with true streaming, cancellation and truthful hardware/runtime capability diagnostics.
- [ ] Frontier Council as a selectable workflow, not a separate toy screen or hidden parallelism.
- [ ] Voice input/output and fast capture from share sheet, notification and launcher entry points.
- [ ] GGUF/llama.cpp backend and broader compatible model discovery after runtime interfaces are stable.
- [ ] Add voice/URL/file/image/share-sheet inputs to the same Talk composer; do not create separate specialist entry points.

### P4 — Make Live the control room
- [ ] Unified chronological event stream across all workflow steps and runtimes.
- [ ] Visible browser/app view attached to the active workflow; inspect, pause, take over and return safely.
- [ ] Step state, current actor, target, payload preview, evidence, postcondition and timestamps.
- [ ] Global Stop, review of uncertain actions, resumable checkpoints and truthful failure states.
- [ ] DOM/semantic element picker, versioned surface schemas, recorder and replay fixtures.

### P5 — Make Work the user's operating graph
- [ ] Canonical versioned records for projects, tasks, contacts, people, organizations, opportunities, jobs, applications, decisions, sources, evidence and relationships.
- [ ] Full create/read/update/archive/delete with provenance, revisions, undo and dependency-aware destructive previews.
- [ ] Today view with MUST / SHOULD / COULD / NOT TODAY, outcome-based tasks, reminders, timers, alarms, camera/share capture, contacts and driving mode.
- [ ] End-to-end CRM capture and sourced enrichment.
- [ ] End-to-end job discovery, ranking, factual tailoring, approval-backed apply and verified application tracking.
- [ ] Search, deduplication, safe merge and graph navigation.

### P6 — Make Studio produce deliverables
- [ ] General artifact types, editor, autosave, revision history, diff/restore and export.
- [ ] Self Model ingestion with exact-source fact proposals and human approval.
- [ ] CV, cover letter, job-tailored application and research/document outputs.
- [ ] Content drafts and media pipeline with private-by-default workflow.
- [ ] Channel publishing preview, exact approval, verified receipt and metrics ingestion.

### P6.5 — Build the full social platform (not just publishing)
- [ ] Provider/API/terms/cost audit for LinkedIn, Instagram, Facebook Pages, X, TikTok, YouTube, Reddit and Threads; record actual scopes, account eligibility, capability gaps and last-checked sources. Evaluate the existing separate WhatsApp/Troy workflow without duplicating it.
- [ ] Versioned provider capability contracts and encrypted domain schemas for accounts, feeds/items, conversations/messages, engagement actions, campaigns/posts and metric samples.
- [ ] Account connection centre: connect/disconnect/reconnect, scopes, health, sync status, per-account capability matrix and revocation.
- [ ] Read-only unified activity/feed with provenance, pagination, filtering, deduplication, refresh/offline states and explicit provider coverage gaps.
- [ ] Unified supported inbox for DMs, comments, mentions and replies; conversation search, participant identity resolution and Work/CRM linking.
- [ ] Provider-supported engagement actions with exact account/target/content preview, approval, verified receipt and safe uncertain-outcome handling.
- [ ] Studio content calendar/queue, channel-specific variants, real media assets, destination previews, per-destination approval, scheduling only where supported and independent publish receipts.
- [ ] Listening/discovery for user-selected topics, people, brands and competitors with bounded monitoring, sourced digests and follow-up tasks.
- [ ] Source-linked account/post analytics, metrics history and evidence-backed learning; no invented metrics or attribution.
- [ ] Personal-brand, customer-acquisition and monetization workflows linked to Self Model, CRM, opportunities and measurable outcomes.
- [ ] User-authored automation rules with opt-in scopes, rate/volume limits, quiet hours, audit, global stop and strict anti-spam policy.
- [ ] Real-account acceptance across at least two eligible providers, including permission denial, token expiry, rate limit, partial sync, disconnect/delete and ambiguous-send recovery.

Detailed contract and acceptance scenarios: [docs/SOCIAL_PLATFORM_PRODUCT_SPEC.md](docs/SOCIAL_PLATFORM_PRODUCT_SPEC.md). No decorative feed UI before provider, data and security contracts are proven.

### P7 — Voice and everyday use
- [ ] Reliable foreground voice session with interruption/barge-in and local ASR/TTS.
- [ ] Android-compliant lock-screen/notification/Quick Settings/launcher entry; honest degraded behavior when locked.
- [ ] English, Polish and Turkish voice and intent fixtures.
- [ ] Today view, reminders, briefings and driving mode backed by actual graph/run data.

### P8 — Release hardening
- [ ] Physical-device acceptance for every Android-dependent critical path.
- [ ] Security/privacy review, redacted diagnostics, permissions centre and recovery drills.
- [ ] Accessibility, reduced motion, performance and battery/resource budgets.
- [ ] Final feature-to-evidence ledger; no stale completion marks or production claims without proof.

## Delivery rule

A task closes only with a real implementation, named tests, green CI and device/security evidence where applicable. Documentation is the contract and ledger—not a substitute for the product.


## M7 — Sales Operations vertical slice

Start with M7.A1: evidence-backed industrial account research inside Work, transparent ICP scoring with unknowns, duplicate-safe review and operator accept/reject. No outbound contact. Qualification, permissioned engagement, inbound/listening, proposal and delivery follow in the order defined by [the Sales Operations use cases](use-cases/sales-operations/README.md).

## 2 December 2026 — Work browser evidence execution slice

Draft PR #34 aligns Work graph declarations with the executor and reuses the existing Talk/Work execution engine and run journal. Local-model artifact nodes can now receive explicit workspace grants and a bounded read-only browser subset: exact public HTTPS URLs supplied in the original Talk message, visible-page evidence capture and same-origin observed-link navigation. Unsupported primary runtimes and external writes fail closed.

This is not the general workflow engine. `TaskSpec.toolCapabilities` still means allowed grants, not mandatory tool calls; the graph cannot yet guarantee that every successful navigation is followed by captured and cited evidence. Frontier and Android runtime dispatch, universal DAG scheduling, per-node invocation recovery, cancellation/resume and physical-device acceptance remain open. Exact-head CI #1445 passed. PR #34 remains draft pending Android device acceptance and explicit pinned-signing approval; persistent signing is not run by pull-request CI.

**Next architecture package:** one app-owned execution host invoked by the existing ViewModel. Move model/tool/engine composition and durable event/approval handling out of Compose screens without creating another engine, run owner, scheduler or journal. Then add graph-level required-tool/postcondition contracts and broaden runtime adapters under the same capability/approval model. The first-class Social Platform remains a specified domain to build on this shared foundation, not a separate feature silo.
