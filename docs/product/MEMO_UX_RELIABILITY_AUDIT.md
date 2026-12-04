# Memo UI/UX and reliability audit — 2026-11-09

Status: source-based audit and implementation contract. No visual/device acceptance is claimed.

## Product standard

Memo's four primary surfaces remain Talk, Live, Work and Studio. The user should be able to express an outcome once, understand what Memo is doing, intervene at meaningful checkpoints, and find the resulting work again. The UI must be the visible expression of one coherent product and one source of truth—not a launcher for unrelated mini-apps.

Do not redesign by adding more cards, buttons, tabs, or decorative dashboard metrics. Reduce choices, clarify state, and make the main journeys complete.

## Source observations

Inspected the active Android Compose source on this security branch, based on ysfclc-patch-1.

1. **Navigation is conceptually four-surface but implementation routes are broader.** The bottom bar exposes Talk, Live, Work and Studio, while Browser, Apps, Approvals, Council, Models and Settings are secondary destinations. This is directionally consistent with the product contract. The header's More route is the entry to system functions; keep those secondary.
2. **The earlier dashboard diagnosis is stale.** On current main, `AppTab.HOME` renders `ChatsWorkspaceScreen`; the private legacy `HomeScreen` composable has no active route. The live Talk landing is a conversation index with Council and Import buttons, a large Start-with-Memo composer, a separate conversation search field and repeated conversation panels. Do not redesign the dead HomeScreen. Simplify the active ChatsWorkspaceScreen instead.
3. **The entry screen has competing actions.** The capture composer is the main action, but Conversations, Connected work and Self Model & Artifact Studio appear directly below it, alongside global search and dashboard sections. This competes with the single-intent-entry principle and makes the first screen longer and more administrative than it needs to be.
4. **Global search is a local in-memory scan, not a unified indexed search.** It searches conversations/messages, entities, jobs and evidence directly from the current snapshot, caps each result type at three, and returns different destinations (entities go to Work rather than the matching record). The field is honestly labelled local in its result state, but "Search everything" can imply broader coverage. Search needs one result model, stable deep links, type filters and an explicit scope/coverage statement.
5. **More is too implementation-facing.** It exposes a runtime registry and raw capability descriptors. That may help diagnostics, but it is not an everyday user task. Keep diagnostics available under an advanced/system section, and present user-facing controls in terms of what the user can accomplish.
6. **Screen ownership is fragmented across large files.** MemoWorkspaceApp.kt and WorkspaceScreens.kt are each about 1,900 lines and contain navigation/orchestration alongside screen implementations. This increases regression risk and makes it harder to test individual journeys. Refactor by feature and state ownership, not by cosmetic file splitting alone.
7. **Live is currently a summary with links.** It surfaces active jobs/tasks, approvals and recent activity, then sends the user to separate Browser and Apps screens. The product contract calls for one chronological cross-runtime execution timeline with pause, resume, takeover, cancellation, evidence and uncertainty. Do not call a summary dashboard a complete control room.
8. **Social platform is a product-scope gap, not a design omission.** No first-class social publishing, inbox, feed, discovery, engagement or analytics journey is represented in the four primary surfaces. Preserve this requirement in the product roadmap; do not silently omit it or add a disconnected social dashboard.

## Follow-up usability fix

The native workflow editor now defaults to a supported observation step and offers only wait/delay step types. It explains that Tap and Back are unavailable until exact-action approval exists. This prevents users from building a workflow that the fail-closed runner will inevitably reject. Existing drafts containing blocked steps remain visible so users can remove or revise them rather than having them silently rewritten.

## First reliability fix landed on this branch

The Talk capture handoff previously cleared the composer before the parent had confirmed that a conversation and source message were durably accepted. If the workspace hit its conversation limit or message persistence failed, the user's draft could disappear. The callback now returns an acceptance result; the composer clears only when the handoff succeeds. A plan-generation failure after the source message is saved still preserves the request in its linked conversation. This is a narrow reliability fix, not a completed UX redesign; it still needs Android compilation, automated UI coverage and device verification.

## UX implementation sequence

### UX-1 — Make Talk a true single entry point
- Reshape the current Talk landing state so its primary purpose is unmistakable: one composer for text/voice/share/attachments as capabilities become real.
- Keep conversation history and resume actions within Talk, not as a competing top-level concept.
- Remove the three competing shortcut buttons from the primary capture card; expose contextual destinations after intent interpretation or in the relevant surface.
- Preserve explicit review-before-run and no-external-send-by-default behavior.
- Never clear a draft before its handoff has been durably accepted. Show recoverable errors and preserve user text on failure.

### UX-2 — Make Live trustworthy
- One chronological event stream across all runtimes, with clear actor, target, current step, last verified outcome, timestamps and evidence.
- Use consistent states: queued, running, waiting for approval, blocked, failed, cancelled, completed, needs review.
- Put pause/resume/cancel/takeover beside the active run; global Stop remains visible.
- Distinguish "request sent", "provider acknowledged", "side effect started", and "verified complete". Never flatten these into a green success state.

### UX-3 — Make Work navigable and forgiving
- One searchable graph with record detail routes, relationships, provenance, revisions, archive/undo and safe merge previews.
- Provide Today (MUST / SHOULD / COULD / NOT TODAY) as the default useful view, not a large set of CRUD tables.
- Every record search result must open the matching record, not merely its containing section.

### UX-4 — Make Studio a real deliverable workspace
- Consistent editor, autosave status, revision history, compare/restore, evidence links and export.
- Private drafts by default. Publishing remains a separate destination-bound approval flow.
- Remove Self Model as a standalone dead-end; make it a source for grounded artifacts.

### UX-5 — System capabilities are contextual
- Browser, native app automation, model management, Council, permissions and diagnostics remain available, but appear when relevant to a task.
- Advanced diagnostics show technical details; everyday UI shows plain-language status and next action.
- Capability unavailability must be visible before a run, not discovered after failure.

### UX-6 — Reliability and accessibility
- Every button has a single clear action and disabled/loading/error/success state.
- Preserve drafts and scroll/navigation state across configuration changes and recoverable failures.
- Keyboard/IME-safe layouts, screen-reader labels, minimum touch targets, contrast, large text and reduced motion.
- Test empty, loading, offline, vault-locked, permission-denied, stale-runtime, interrupted and large-data states.
- Add Compose UI tests for the critical paths and screenshot/regression tests for the primary surfaces; verify on a real Android device before claiming UX completion.

## Acceptance journeys

1. New user opens Memo, enters one intent, receives a clear interpretation/clarifying question or saved draft, and can continue without choosing a subsystem.
2. Returning user resumes the correct conversation or active job without searching several screens.
3. A run shows its actual runtime and current step; stop/cancel is available; uncertain side effects become review, never auto-replayed.
4. Search finds a conversation, project/person, job/task and artifact/evidence, and each result opens the exact record with source/provenance.
5. User edits a deliverable, sees saved state, restores a prior revision, and exports without losing work.
6. User can reach model/provider, browser, native apps, approvals and settings without those controls dominating the main product.
7. Social workflows remain part of Memo's product contract and are integrated into Talk/Live/Work/Studio rather than shipped as a disconnected dashboard.

## Guardrails for this pass

- Do not make a large visual rewrite before stabilizing navigation/state ownership and adding UI journey tests.
- Do not remove user-visible capabilities just to simplify screenshots; move them to contextual/advanced entry points.
- Do not add placeholder screens, fake metrics, inert controls or generic dashboard cards.
- Preserve encrypted workspace data, signing identity, migrations, English/Polish/Turkish support and the user's existing workflows.
- Treat the current audit as source inspection only. CI, emulator and physical-device acceptance are still required.


## Current-main re-audit — 4 December 2026

**Inspected baseline:** `ed6d0e7d607944dfb8a2bec7ec6d2eb248340fde`. This section supersedes stale route descriptions above; it is source inspection, not visual/device acceptance.

### Active experience

- Primary destinations are Talk, Live, Work and Studio. Browser, Apps, Approvals, Council, Models and Settings are secondary destinations.
- Talk is `ChatsWorkspaceScreen`, not the unused legacy `HomeScreen`. Its landing places Council and Import at equal prominence above the main composer, then a separate conversation search and a card-heavy conversation list. In a selected conversation, model selection, remote/context permissions and execution controls compete for attention with the message composer.
- Work is organized around Today, Entities, Archive and Plans. The Entities surface is a generic record-administration view: entity search, Account creation, generic add, proposed-outcome review and cards with Approve/Reject. The structure exposes internal storage vocabulary instead of the user's projects, commitments, sources and people.
- `EntityCard` offers only Approve/Reject for proposals. `EntityEditDialog` edits title, description and properties but not type. A semantically wrong type therefore cannot be corrected in place.
- The Signal & Graphite tokens/primitives exist. This is an information-architecture and workflow problem, not a missing palette problem.

### Capture and classification trace

1. `AutomationAccessibilityService.captureCurrentSurface` reads Android Accessibility labels from the visible third-party app. It explicitly excludes editable field values and passwords. This is not a screenshot, OCR, full page extraction or access to private app data.
2. `MemoRuntimeBridge.openForExternalCapture` passed the source package, app label and text to `MainActivity`.
3. Before the new isolated branch change, `MainActivity.captureShareIntent` put this text into the same pending share-sheet fields used for generic imported conversations. `MemoWorkspaceApp` then called `importConversation(title, "Android share sheet", text)`. Source package identity was embedded in a title string rather than a structured source-evidence record.
4. The legacy `CaptureRecord`/`SynthStore.saveCapture` API has no active call site in the current repository search. It must not be mistaken for the live encrypted workspace capture path.
5. The current `OutcomeParser` accepts PROJECT, TASK, DECISION, KNOWLEDGE, PERSON, ORGANIZATION, ARTIFACT and SELF_MODEL_FACT. It rejects OFFER/OPPORTUNITY. Its source check proves that an excerpt exists, not that the model's chosen type is semantically correct. Existing tests cover exact source excerpts, invalid types and duplicate names, but not semantic classification accuracy.
6. The legacy `MemoRecord.OPPORTUNITY` type belongs to the separate `com.synthos` runtime model; the active Talk `OutcomeParser` does not use it. The reported “everything becomes offer” behavior is therefore not reproduced by the current main extraction allowlist. It may refer to a different capture route or an installed APK that does not match this source baseline.

### First corrective slice

Branch `ux/capture-as-evidence-2026-12-04` changes the floating Accessibility Capture handoff to save an immutable `ACCESSIBILITY_CAPTURE` EvidenceRecord in the existing encrypted workspace. It stores source label/package/time/method/digest and `UNCLASSIFIED`; no entity, task or opportunity is created. The ViewModel verifies exact read-back before acknowledging the capture. Failed writes remain pending for retry or explicit discard. The capture opens the existing Evidence section after save.

This is source-verified only. Gradle, Android UI tests, emulator, APK and physical-device acceptance are still open.

### Product repair direction

- **Talk:** one unmistakable intent composer; conversation history stays in the same surface. Council, Import, model configuration and advanced context controls become contextual/secondary, not equal primary actions.
- **Live:** one honest run timeline, actual execution state, approval and intervention.
- **Work:** show outcomes users understand (Today, projects, tasks, people/organizations and review queue); keep raw sources separate from inferred records. Do not make generic entity CRUD the default experience.
- **Library:** a discoverable home for immutable captures and evidence, with source identity, timestamp, integrity, preview and explicit follow-on actions.
- **Studio:** deliverables and revisions, not a generic record dashboard.
- **Capture/extraction:** preserve first, interpret second. Extraction is opt-in and produces a reviewable proposal with source quote, type rationale and uncertainty. Low-confidence material stays unclassified. The user must be able to reclassify a proposal before approval.

### Acceptance gates

- A screen capture survives navigation/recomposition and is read-back verified in the encrypted vault; source metadata and truncation are visible; no entity is silently created.
- Mixed-content fixtures (email, product page, job listing, social post, personal note, invoice, task list and irrelevant screen) produce distinct, source-grounded proposals; unrelated content is never forced into OFFER/OPPORTUNITY.
- Proposal review supports edit/reclassify/approve/reject; wrong-type records can be corrected without deleting/recreating them.
- Compose journey tests cover Talk → capture → Library → source review → optional extraction → type correction.
- Light/dark, EN/PL/TR, TalkBack, 48dp touch targets, empty/loading/error/offline/vault-locked states and physical Redmi-class phone acceptance are recorded before calling the UX work complete.
