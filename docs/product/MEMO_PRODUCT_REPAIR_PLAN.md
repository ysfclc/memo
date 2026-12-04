# Memo product repair plan — 4 December 2026

**Repository baseline:** `ed6d0e7d607944dfb8a2bec7ec6d2eb248340fde`
**Implementation branch:** `ux/capture-as-evidence-2026-12-04`
**Status:** source audit and isolated first capture fix; no Gradle/Android CI or device acceptance claimed.

## Product diagnosis

Memo's contract is a personal AI operating agent: the user expresses an outcome, Memo finds relevant context and callable capabilities, executes under deterministic policy, verifies the result, and keeps the work/source evidence available to the user.

The current experience leaks internal implementation concepts:
- Talk presents several competing controls before the user starts a conversation.
- Work foregrounds generic Entities / Archive / Plans administration rather than the user's commitments and outcomes.
- Evidence is buried under the Browser/Tools secondary destination.
- The UI has shared visual tokens, but the main problem is information architecture and unclear task flow.
- A source excerpt check is being treated as if it were enough to validate a model-proposed record type.

## Source findings

### Active Talk and Work

- `AppTab.HOME` routes to `ChatsWorkspaceScreen`. The old private `HomeScreen` is unused; earlier audit text describing it as the active home is stale.
- Talk's landing shows Council and Import at equal prominence, a large composer, a separate conversation search and repeated conversation panels. The selected-conversation view adds model selection, context/privacy controls and execution actions around the composer.
- Work shows Today, Entities, Archive and Plans. Entities uses generic entity search, account creation, add-entity, proposal count, cards, and approve/reject. This exposes storage vocabulary rather than a user-centred model.
- `EntityEditDialog` edits title, description and properties, not type. Proposal review offers approve/reject. A wrong type cannot be corrected in place.
- The current four primary surfaces remain Talk, Live, Work and Studio. Browser, Apps, Approvals, Council, Models and Settings are secondary; do not add more top-level destinations before clarifying the existing four.

### Capture path

- `AutomationAccessibilityService.captureCurrentSurface` reads visible Android Accessibility labels from the foreground third-party app. It excludes editable field values and passwords. It does not capture pixels, OCR, app-private data or the entire page.
- The bridge passes source package, app label, text and capture time to MainActivity.
- On baseline main, MainActivity routed this special capture through the generic share-sheet text path; Memo imported it as a conversation with source reference `Android share sheet`. The app identity was embedded in the title rather than retained as structured source metadata.
- The old `CaptureRecord` and `SynthStore.saveCapture` have no active call site in the current source search. The separate `MemoRecord.OPPORTUNITY` model is legacy native-runtime data, not the current Talk extraction type.
- Current `OutcomeParser` accepts PROJECT, TASK, DECISION, KNOWLEDGE, PERSON, ORGANIZATION, ARTIFACT and SELF_MODEL_FACT. It rejects OFFER/OPPORTUNITY. It verifies an exact source excerpt but does not validate semantic correctness of the proposed type. Existing parser tests do not test classification accuracy. The report that everything becomes “offer” is not reproducible from this parser on the inspected main baseline; an alternate capture route or a different installed APK remains possible.

## Implemented first slice

Branch `ux/capture-as-evidence-2026-12-04`:
- Separates Accessibility Capture from generic Android share-sheet imports.
- Creates immutable `ACCESSIBILITY_CAPTURE` evidence with source label/package/time/method, SHA-256 content digest and explicit `UNCLASSIFIED` metadata.
- Uses the existing encrypted workspace, not the legacy native store.
- Enforces the existing 15,000-character evidence serialization limit and records/displays truncation.
- Uses deterministic capture identity so retrying the same capture does not create duplicates.
- Requires exact encrypted-vault read-back before acknowledging success.
- Keeps failed captures pending for retry or explicit discard.
- Opens the Evidence section and detail after a successful save.
- Does not create an entity, task, offer or opportunity and does not send the capture to a model/provider.

## Research → findings → decision → rationale

- **Android navigation:** official Android guidance recommends three to five peer destinations at one hierarchy level, with navigation bar on compact windows and adaptive rail/drawer at larger widths. Memo's four primary surfaces fit this better than promoting every subsystem to the bottom bar. Source: https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-and-nav-patterns
- **Adaptive behavior:** use window-size classes, not device-name checks; navigation components should adapt as window size changes. Source: https://developer.android.com/develop/adaptive-apps/guides/use-window-size-classes
- **Accessibility:** Android recommends at least 48dp touch targets. Source: https://developer.android.com/guide/topics/ui/accessibility/apps
- **Decision:** preserve the four-surface product model, make Talk the single intent entry, make Live the execution control room, make Work about user outcomes, add a discoverable Library for immutable source material, and keep Studio focused on deliverables. Preserve the existing design tokens; do not reskin before the workflows are clear.

## Repair sequence

1. **Capture integrity (current branch):** source evidence is saved and read-back verified before any interpretation.
2. **Classification correctness:** separate raw evidence from inferred entities; make extraction opt-in; add semantic type guardrails, confidence/rationale and an explicit unclassified fallback; allow reclassification before approval; test mixed-content fixtures.
3. **Library and Work information architecture:** make captures discoverable; present Today/projects/tasks/people and review as human concepts; remove generic CRM-style entity administration from the default path.
4. **Talk and navigation simplification:** one primary composer, conversation history in the same surface, contextual import/Council/model controls, preserve drafts and state.
5. **Live and Studio coherence:** one run timeline with actual states/evidence; Studio as a real editable deliverable workspace.
6. **Visual and accessibility acceptance:** screenshot/Compose journey tests in light/dark and EN/PL/TR; TalkBack, 48dp touch targets, large text, keyboard/IME, offline/empty/error/permission states; actual-device upgrade acceptance.

## Acceptance criteria

- Raw capture never becomes an inferred entity by default.
- Source identity, capture method, timestamp, digest and truncation are inspectable.
- No capture is acknowledged until exact vault read-back succeeds.
- Model extraction cannot silently convert unrelated material into an offer/opportunity.
- Each proposed type has a source quote and a rationale; low-confidence candidates remain unclassified.
- The user can correct type, title, description and properties before approval.
- A capture can be found again without navigating through an unrelated Browser destination.
- Primary journeys pass automated Compose tests and real-device acceptance before a release candidate is generated.

## Rollback

This change adds no database/store, encryption-key, backup-schema, permission, package-identity, signing or version-code migration. Reverting the application commits leaves any already-saved `ACCESSIBILITY_CAPTURE` records in the existing Evidence collection; `EvidenceRecord.kind` is a bounded string, so older readers should preserve the record as generic evidence, although their presentation of the new kind has not been device-tested. Before merge, rollback is simply to discard this isolated branch. After merge, revert the source commits; do not delete user evidence.

## Verification boundary

The capture-policy Kotlin logic was compiled in a standalone harness with minimal stubs and passed stable-identity, type, content-bound and truncation checks. Remote source inspection checks passed for the handoff, metadata, read-back, retry, and UI wiring. Android Gradle compilation, core/app unit tests, lint, emulator and physical-device tests have not run. The build workflow is the only repository workflow and its PR path assembles APKs; the APK gate is closed, so no PR/CI build or APK was triggered.
