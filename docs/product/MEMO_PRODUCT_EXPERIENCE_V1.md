# Memo Product Experience — UX and Data Contract

**Status:** Design proposal; implementation not authorized until product direction is accepted  
**Date:** 4 December 2026  
**Base:** `main` at `ed6d0e7d607944dfb8a2bec7ec6d2eb248340fde`  
**Authority:** `docs/MEMO_PRODUCT_CONTRACT.md`; this document translates that contract into an implementable experience and capture contract. It does not supersede the product contract.

---

## 1. Goals, users and entity model

### Product goal

Memo is a personal AI operating agent on the phone. The user states an outcome once; Memo understands the intent, gathers permitted context, proposes a plan, uses available capabilities, verifies the result and preserves the work with provenance. The user should not have to decide whether something belongs in a CRM, task manager, browser, model manager or automation tool.

The four product surfaces remain:

- **Talk — express intent.** One continuous conversation and one composer for text, voice, share, URL, files and images as supported.
- **Live — supervise work.** One truthful timeline of runs, actions, approvals, failures, recovery and evidence.
- **Work — retain and retrieve the user's world.** Typed records, relationships, Today, search, source material and review.
- **Studio — make and revise deliverables.** Private drafts, editing, versions, evidence and export.

These are views over one encrypted workspace, not four databases. Settings, providers, models, permissions, browser controls and diagnostics are contextual/advanced destinations.

### User goals and primary flows

| User goal | Entry | Happy path | Recovery / exception |
|---|---|---|---|
| Think or ask | Talk composer | Send intent → answer or clarifying question → continue same thread | Draft remains if generation, network or vault fails |
| Save something from another app | Android Share / explicit Capture | Preserve original source → show source and capture method → offer useful next choices | If save fails, preserve pending input and offer retry; never claim it was saved |
| Turn material into a record | Talk or capture review | Extract candidates → resolve duplicates → show field-level evidence → user confirms typed record | Ambiguous fields stay unknown; low confidence goes to review |
| Get work done | Talk | Clarify outcome → inspect proposed plan → approve consequential steps → observe execution in Live | Interrupted/uncertain side effects become NEEDS_REVIEW; never auto-replay |
| Decide what matters today | Work / Today | Review MUST, SHOULD, COULD, NOT TODAY → open task and linked context | Empty Today explains how to add or schedule work |
| Find something | Global search / Work | Search conversations, records, sources, jobs and artifacts → open exact item | No result explains search scope and offers query correction |
| Create a deliverable | Talk → Studio | Generate private draft → edit → inspect evidence → version/export | Autosave state and recoverable draft remain visible |

### Canonical domain model

A capture is not automatically an entity. Keep these record families separate:

| Family | Canonical discriminator | Purpose |
|---|---|---|
| Person | `PERSON` | A real individual with sourced identity and optional relationship to an organization |
| Organization | `ORGANIZATION` | A company, institution or other organization |
| Project | `PROJECT` | A goal or body of work with an outcome |
| Task | `TASK` | An actionable commitment with a done condition |
| Opportunity | `OPPORTUNITY` + required `opportunityKind` | A job, commercial opportunity, partnership or other explicitly named opportunity |
| Application | `APPLICATION` | A user's application to a job/opportunity |
| Decision | `DECISION` | A recorded choice, rationale and date |
| Note | `NOTE` | User-authored knowledge that is not another entity type |
| Source evidence | `EvidenceRecord.kind` | Immutable captured material and provenance; not a CRM entity |
| Conversation | `ConversationRecord` | The conversational thread and messages |
| Execution | `WorkJobRecord` / agent run | Proposed and executed work, checkpoints and outcome |
| Deliverable | Explicit artifact kind | A private generated/editable output with revisions and source links |

**There is no generic `OFFER` entity and no inference rule that creates one because the word “offer” appears.** A job listing is an `OPPORTUNITY` with `opportunityKind=JOB`; a sales deal is `OPPORTUNITY` with `opportunityKind=COMMERCIAL`; a quotation/proposal, if later supported, gets its own explicit type and schema. An offer letter is source evidence or a document artifact until its meaning and intended action are confirmed.

**Source-level defect confirmed:** current `OutcomeParser` allows the broad `KNOWLEDGE` and `ARTIFACT` types alongside domain types, and silently skips rows with unsupported types, missing titles or missing/unsupported source excerpts. `MemoWorkspaceViewModel.createEntity()` accepts any syntactically valid normalized type string and defaults to `APPROVED`; it does not consult a canonical registry. This does not prove which runtime path produced the user's observed “offer” records, but it confirms that semantic boundaries are not centrally enforced and that some invalid model proposals can disappear without entering triage.

### Entity schema contract (proposed registry)

All entities share: `id: UUID (required, immutable)`, `type: enum (required)`, `title: string (required, 1–160 chars)`, `description: string (optional, max 4,000)`, `reviewStatus: PROPOSED | APPROVED | REJECTED | MERGED`, `createdAt/updatedAt: epoch millis`, `sourceEvidenceIds: UUID[]`, `fieldProvenance: per-field source references`. Relationships are separate typed edges with source evidence; they are never inferred from matching names alone.

| Type | Required fields | Optional fields and validation |
|---|---|---|
| PERSON | `displayName` | `email` (normalized address), `phone` (E.164 when possible), `role`, `organizationId`; sensitive personal data is excluded unless necessary and explicitly justified |
| ORGANIZATION | `displayName` | `legalName`, `website` (HTTPS normalized), `domains[]`, `industry`, `location`, `registrationId`; possible duplicates are suggestions, never auto-merged |
| PROJECT | `name`, `desiredOutcome` | `status` (explicit enum), `startAt`, `targetAt`, `ownerId`; dates must be valid and ordered |
| TASK | `title`, `status`, `doneCondition` | `dueAt`, `priority` (MUST/SHOULD/COULD/NOT_TODAY), `projectId`, `assigneeId`; a task needs a concrete done condition |
| OPPORTUNITY | `title`, `opportunityKind`, `status` | `organizationId`, `personIds[]`, `location`, `workMode`, `employmentType`, `compensation`, `currency`, `problemHypothesis`, `nextStep`, `probability`; probability is optional and forbidden unless evidence supports it; currency uses ISO 4217 |
| APPLICATION | `opportunityId`, `stage` | `organizationId`, `submittedAt`, `followUpAt`, `artifactIds[]`, `receiptEvidenceId`; opportunity reference must exist |
| DECISION | `question`, `outcome`, `decidedAt` | `rationale`, `alternatives[]`, `projectId`; date must be valid |
| NOTE | `body` | `title`, `tags[]`, `relatedEntityIds[]`; note remains a note unless the user converts it |

The registry must reject unknown type IDs, unknown required fields, invalid enums, malformed references and silently coerced values. Optional unknown values remain null/unknown, not fabricated defaults. `EntityRecord(type: String, properties: Map<String,String>)` is the current compatibility shape; the registry/typed validators must be introduced before changing persistence or UI editors. Existing encrypted snapshots and backups must remain readable.

### Capture and classification contract

**Capture is a two-stage process: preserve first, interpret second.**

1. **Intake:** accept only user-initiated text, URL, share, file, image, voice transcript, browser capture or explicit Accessibility capture. Record source type, app/site identity where available, timestamp, capture method, permission scope and content digest.
2. **Preserve:** save the exact source as immutable evidence. Do not create an entity, task, opportunity or conversation classification as a side effect of storing source material.
3. **Interpret:** extraction may propose typed candidates. Every candidate has a declared type, field-level values, exact source excerpt/offset, confidence, extractor/model and validation result.
4. **Triage:** if type or required fields are ambiguous, status is `UNCLASSIFIED` / `NEEDS_REVIEW`. The user chooses: keep as source only, create a typed record, link to an existing record, create a task, or discard. No silent fallback.
5. **Validate:** normalize and validate every field; check duplicate candidates and referenced IDs; keep unknowns unknown; show human-readable fix hints.
6. **Commit:** only a validated, user-confirmed proposal becomes an entity. Preserve the original evidence and append the decision to its audit history.
7. **Round-trip:** read the committed record back from encrypted storage and render the same normalized values and provenance before showing success.

Capture metadata contract: `sourceType`, `captureMethod`, `sourceLabel`, `sourceReference`, `capturedAt`, `contentDigest`, `permissionScope`, `extractorId/version`, `classificationStatus`, `candidateType`, `confidence`, `fieldProvenance`, `reviewDecision`, `reviewedAt`. Never include editable field values or password contents from Android Accessibility capture. Do not claim a capture is complete when the platform exposes only a partial accessibility tree.

**Confidence policy:** do not invent a numeric confidence threshold until the classifier is calibrated against a labelled test set. Until then, every generated entity proposal requires human confirmation; uncertain or incomplete proposals remain in triage.

---

## 2. Design tokens — Signal & Graphite v2 proposal

The repository already has a Signal & Graphite foundation in `MemoTheme.kt`. Keep the identity; do not layer on a second palette. Complete the missing semantic roles and migrate components to tokens. Values below are proposed token contracts; existing brand values are retained where present.

### Semantic colors

| Token | Light | Dark | Meaning |
|---|---|---|---|
| canvas | `#F4F6F2` | `#0B1210` | App background |
| surface | `#FCFDFC` | `#121B18` | Main content |
| surface-raised | `#FFFFFF` | `#19231F` | Menus, focused panels |
| border | `#D1DAD3` | `#35443D` | Dividers and outlines |
| text-primary | `#17201D` | `#E5EEE9` | Main text |
| text-secondary | `#46534D` | `#B6C5BD` | Supporting text |
| text-disabled | `#7D8881` | `#7E8C84` | Disabled content |
| accent | `#087A63` | `#72E2BE` | Intent, focus, selected state |
| success | `#176B52` | `#83DDB9` | Verified success |
| warning | `#805000` | `#FFC66E` | Needs attention |
| danger | `#B3261E` | `#FFB4AB` | Error/destructive |
| info | `#315D9B` | `#A8C8FF` | Informational |
| AI accent | `#6262A7` | `#BDBBFF` | AI/Council only |

Every semantic state also has an on-color/container pair. Color never carries meaning alone. Contrast must be measured for text, icons, borders and focus indicators; the palette is not considered AA-certified until measured.

### Other tokens

| Family | Token contract |
|---|---|
| Typography | Five visual sizes: Display 32sp / 38 line; Heading 22sp / 28; Body 16sp / 24; Label 14sp / 20; Metadata 12sp / 16. Use weight, not extra sizes, for hierarchy. Respect system font scaling. |
| Spacing | 4, 8, 12, 16, 24, 32, 40, 48dp; compact page gutter 20dp, wider layouts 24–32dp |
| Radius | 8, 12, 16, 24dp; pill only for compact filter/status |
| Elevation | 0, 1, 3, 8dp; prefer border/tonal contrast over shadows |
| Motion | 120ms instant, 180ms quick, 240ms standard, 320ms expressive; ease-out enter, ease-in exit; respect animator scale |
| Z layers | content 0, sticky/contextual 10, navigation 20, transient feedback 30, sheet/dialog 40, system-owned overlay 50 |
| Width classes | compact <600dp, medium 600–839dp, expanded ≥840dp; adapt to window, not device model |
| Density | comfortable default; compact only for dense evidence/event lists, with identical touch-target minimums |
| Touch | 48dp minimum for every interactive target; visual icon may be smaller inside the target |

No component may define local hex colors, spacing values, corner radii or typography sizes. Exceptions require a named semantic token and a reason.

---

## 3. Component inventory and interaction states

All components inherit the tokens above and support light/dark themes, font scaling, TalkBack semantics and 48dp targets.

| Component | Contract | Required states |
|---|---|---|
| App shell | One contextual header, one primary navigation model, global privacy/stop affordance | default, selected, expanded, compact, loading, vault-locked |
| Navigation item | One destination and stable back stack; no duplicate labels for internal routes | default, selected, focused, disabled |
| Page header | Screen title, optional context and at most one primary action | default, contextual, loading |
| Talk composer | One input surface; text, voice, URL, file, image and share only when capability exists | empty, editing, attachment, recording, submitting, saved, failed, permission-denied |
| Source preview | Source identity, capture method, time, content coverage and digest/provenance | loading, saved, partial, unsupported, failed, retry |
| Classification review | Explicit type, field candidates, confidence/evidence and user decision | unclassified, proposed, validation-error, duplicate-warning, accepted, rejected |
| Entity row/detail | Type-specific icon/label, title, status, key fields, source and relationships | default, selected, proposed, approved, archived, missing-source |
| Evidence row/detail | Source kind, origin, timestamp, preview and integrity/provenance | saved, partial, truncated, unsupported, unavailable |
| Task row | Outcome, done condition, due date, priority and status | queued, running, needs-review, completed, blocked, failed |
| Execution event | Actor, capability, target, time, actual result and evidence | queued, running, waiting-approval, blocked, failed, uncertain, cancelled, verified |
| Studio editor | Clear draft/published boundary, autosave, revisions and export | clean, dirty, saving, saved, offline, save-error, export-error |
| Search | One result model with type filters and exact deep links | idle, typing, loading, results, no-results, unavailable |
| Filter chip | Named filter, count only when grounded | default, selected, disabled |
| Primary/secondary action | One clear consequence; no inert or ambiguous action | default, pressed, focused, disabled, loading, success, error |
| Sheet/dialog | Blocking decisions only; exact consequence and reversible path | open, validating, submitting, success, error |
| Banner/toast | Banner for persistent issues; toast for transient confirmations | info, warning, error, success |
| Empty/loading/error | Explain why and give one useful recovery/action | empty, skeleton, offline, permission-denied, vault-locked, retryable, terminal |

Avoid tables as the default mobile layout. Use readable lists, grouped sections and type-specific detail views. Tables are reserved for genuinely comparative, column-oriented information.

---

## 4. Screen-by-screen information architecture

### Talk — the actual home

**Goal:** express an outcome and continue naturally without choosing a subsystem.

- Entry: app launch, notification deep link, share intake, voice shortcut.
- Main layout: contextual greeting/title; one conversation timeline; one anchored composer; attachment/voice affordances; small context indicator when context is active.
- Conversation history is a drawer/sheet or secondary list within Talk, not another primary destination.
- Context appears as removable, inspectable chips; no hidden workspace context.
- Results can render inline as a proposed plan, record proposal, evidence preview or artifact card with a clear next action.
- Empty: one sentence explaining what Memo can help with and the composer; no metrics or dashboard cards.
- Loading: conversation skeleton and visible generation state.
- Error/offline: preserve draft and show retry/provider status; do not silently switch providers.
- Success: response or saved result appears in the same thread with links to the exact record/evidence.

### Live — supervision, not a status dashboard

**Goal:** understand and control what Memo is actually doing.

- Entry: active-run indicator, Talk plan, notification, Live destination.
- Main layout: chronological run stream; each run expands into events, current step, capability/runtime, target, approvals, outputs and evidence.
- Pause/resume/cancel/takeover only when the runtime supports the operation; label unsupported actions honestly.
- Empty: “Nothing running” plus recent completed work; no fabricated activity.
- Loading: event skeleton preserving chronology.
- Error: runtime/capability failure, whether an external action may have occurred, evidence and safe recovery.
- Success: verified postcondition and durable output; distinguish provider acknowledgement from verified completion.

### Work — records and Today

**Goal:** find, review and act on persistent information.

- Default: Today with MUST / SHOULD / COULD / NOT TODAY; overdue and needs-review are visible without invented priority.
- Secondary: unified search and filters across people, organizations, projects, tasks, opportunities, applications, decisions, notes and evidence.
- Record detail: type-specific fields, relationships, activity, field-level provenance, source excerpts, revisions and safe actions.
- New record: type picker or explicit conversion from a reviewed capture; never a free-text generic record editor.
- Empty: explain the empty collection and offer one relevant create/import path.
- Loading: grouped skeleton rows.
- Error/offline: local records remain readable; write failure preserves edits.
- Success: exact record read-back, linked source and activity event.

### Studio — creation and revision

**Goal:** create something useful and keep control of its content.

- Entry: artifact result in Talk, existing artifact in Work, Studio destination.
- Main layout: editor canvas, clear title/type, autosave indicator, source/evidence references, revision history and export.
- Empty: start from a user request or an existing source; no fake template inventory.
- Loading: restore draft and show its saved revision.
- Error: preserve unsaved edits; retry save/export with explicit status.
- Success: exact revision persisted and export verified.

### Supporting destinations

Browser, Apps, Approvals, Council, Models, Settings, permissions and diagnostics remain reachable from contextual actions or an advanced/system area. Do not add them to primary navigation. A capability is shown only when its implementation is available and its permission/readiness is known.

---

## 5. Implementation sequence (phase-gated)

This document is the design gate, not authorization for a broad visual rewrite.

1. **UX-0 — accept this contract.** Resolve any product-model disagreement before pixel work.
2. **UX-1 — data integrity foundation.** Add a canonical record-type registry and field validators; add source-capture provenance and explicit triage state; tests for all discriminators, unknown types, duplicate links, exact excerpts and round-trip. Preserve encrypted snapshot compatibility.
3. **UX-2 — design tokens and primitives.** Complete semantic light/dark tokens, five-size typography scale, spacing/radius/motion/density tokens and reusable interaction components. Remove one-off styling from touched screens.
4. **UX-3 — Talk first.** Replace the dashboard-like landing with the single continuous Talk experience; history stays inside Talk; preserve drafts and state.
5. **UX-4 — capture review.** Build source preview and explicit typed proposal review. Never infer `OFFER` as a default.
6. **UX-5 — Work, Live and Studio migration.** Exact deep links, record provenance, chronological run inspection and real editor/revision flows.
7. **UX-6 — visual/accessibility acceptance.** Screenshot tests, Compose semantics/UI tests, 320/768/1024/1440/1920 width review, light/dark, large text, keyboard, Polish/Turkish/English, TalkBack and physical-device verification.

Every implementation step is independently reviewable and reversible. No schema migration, encrypted-store format change, APK or release is permitted as part of this design-only step.

### Acceptance checklist

- [ ] One obvious entry point; no CRM-style dashboard between launch and conversation.
- [ ] Four primary surfaces retain one shared source of truth.
- [ ] No `OFFER` catch-all; unknown type remains explicitly unclassified and requires triage.
- [ ] Every entity type has a discriminator, required/optional fields and validators.
- [ ] Every proposed field has source evidence and field-level provenance.
- [ ] Duplicate resolution is non-destructive and reviewable.
- [ ] Save success is confirmed by encrypted read-back.
- [ ] All screen states are designed: empty, loading, error, offline, permission-denied, vault-locked, success and recovery.
- [ ] No component-local hardcoded visual tokens.
- [ ] Light/dark, dynamic type, TalkBack, keyboard and localization are accepted.
- [ ] Screenshot/interaction tests pass at supported window sizes.
- [ ] Existing backups, package identity, signing and encrypted data remain compatible.

---

## 6. Self-audit and known gaps

### Gate A — visual and interaction quality

**Not passed yet; no new screen is being presented.** The current repository already contains a Signal & Graphite foundation, but its own design document marks component migration, visual previews, screenshot tests and device verification incomplete. The older UX audit explicitly records a dashboard layer between Talk and the actual conversation experience, competing shortcuts, an implementation-facing More area, and a summary-style Live screen. The proposal removes the dashboard as the home mental model rather than merely restyling it.

### Gate B — semantic and data integrity

**Not passed yet; design contract defined, implementation pending.** Current `EntityRecord` has a free-form string type and string map for properties; `createEntity` normalizes arbitrary type names and permits a default approved status. This is too permissive for the proposed typed registry. The existing model does keep evidence, tasks, entities and conversations as separate families, which is a sound starting point. The proposed schema makes the boundaries explicit and prevents an unknown capture from being coerced into a convenient entity.

### What looks dated? What is being coerced? What state is missing?

- **Dated:** the product experience becomes dashboard-like when the user is shown multiple competing shortcuts, global search, metrics and specialist destinations before reaching the conversation. The remedy is fewer choices and contextual disclosure, not more cards.
- **Coercion risk:** arbitrary entity type strings, generic string properties, default review status and downstream extraction without a type registry can permit semantically invalid records. `OutcomeParser` also silently discards invalid/unknown proposal rows rather than surfacing them for triage. The precise production path behind the user's reported “everything becomes offer” behavior is **not yet reproduced**; do not claim a single root cause until the failing input and resulting record are traced end to end.
- **Missing or unverified:** explicit capture triage, field-level provenance in every record editor, calibrated classifier confidence, exact-record deep links from all search results, complete Live timeline, general Studio editor, UI screenshot coverage and physical-device accessibility acceptance.

---

## 7. Research references

Internal sources inspected on 4 December 2026:

- `docs/MEMO_PRODUCT_CONTRACT.md` — binding product goals, four surfaces and core flows.
- `docs/product/MEMO_UX_RELIABILITY_AUDIT.md` — prior source audit and UX implementation sequence.
- `docs/product/MEMO_DESIGN_SYSTEM.md` and `MemoTheme.kt` — Signal & Graphite foundation and acknowledged migration gaps.
- `Models.kt`, `MemoWorkspaceViewModel.kt`, `WorkspaceScreens.kt`, `MemoWorkspaceApp.kt` — current record shape, create/update behavior and Compose navigation/screens.
- `TASKS.md`, `ROADMAP.md`, `PRODUCT_GAP_REGISTRY.md` — open product and engineering gaps.

External Android guidance checked on 4 December 2026:

- [Build adaptive navigation](https://developer.android.com/develop/adaptive-apps/guides/build-adaptive-navigation) — window-aware navigation rather than fixed device assumptions.
- [Get started with adaptive apps](https://developer.android.com/develop/adaptive-apps/guides/get-started-with-adaptive-apps) — compact/medium/expanded window classes and list-detail layouts.
- [Accessibility in Jetpack Compose](https://developer.android.com/codelabs/jetpack-compose-accessibility) — 48dp minimum touch targets and TalkBack validation.
- [Compose accessibility API defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) — use built-in semantics correctly and verify custom controls.

No dependency versions or runtime security patterns are changed by this design-only proposal. Dependency/CVE review is required before implementation touches dependencies.

**Decision:** retain the existing native Compose stack and Signal & Graphite identity; fix the product mental model and typed capture contract before large-scale screen styling. This is the smallest reversible path that addresses both “I don't want to open it” and “it stores the wrong thing.”
