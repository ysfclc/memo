# Session checkpoint — agentic environment comparative research

## Session identity

- **Date/time/timezone:** 2026-12-11 / Europe-Warsaw
- **Repository:** `ysfclc/memo`
- **Branch:** `research/agentic-environment-synthesis-2026-12-11`
- **Main baseline:** `4a3b3dcb7dc28c5e32cffac8bf6aff6d7fb1a93f`
- **Branch head before this checkpoint file:** `7b30f02ca5ba4d1c0c03246b1014e0993f715c03`
- **PR:** Not yet created at checkpoint authoring.
- **Working tree state:** Changes were made through GitHub content APIs on the dedicated branch. A local Git worktree was not used/inspected.
- **Requirements / records:** INPUT-2026-12-11-001 through -004; MEMO-STUDIO-002; ARCH-001; RESEARCH-001.

## User outcome

Perform a deep comparative study of Muse, OpenAI Dots, Grok Bot and relevant open-source implementations; compare their product/architecture lessons with Memo's user-approved intent and actual implementation; derive an original Memo architecture synthesis; preserve the distinct identity of each project; record the result in Memo first.

The user explicitly clarified: learn from the systems; do not copy code. This work package is research and documentation, not implementation.

## Baseline inspected

- Product Contract, AI Execution Invariants, AGENTS.md, DEVELOPMENT_GOVERNANCE.md, IMPLEMENTATION_CONTRACT.md, DECISION_LOG.md and USER_INPUT_LEDGER.md.
- Requirement Traceability and the 2 December 2026 product-coherence audit.
- Memo source: AgentExecutionEngine, AgentCapabilityRegistry, LocalModelRunner and ProviderSettingsStore.
- Public engineering/product sources for Meta Muse, OpenAI Dots and Grok Bot.
- Public source repositories: Ashhart/OpenBOT, Jccrump/openbot and CopilotKit/OpenBot. Nightly Labs openbot was checked to disambiguate the repository name and license.
- Mainline Memo baseline is the exact SHA above. The research note records competitor commit references where source inspection was performed.

## Work completed

1. Added `docs/research/2026-12-11-agentic-environment-comparative-synthesis.md`:
   - comparative analysis of the products and repositories;
   - source/evidence quality and limitations;
   - comparison against Memo's current binding contract and source baseline;
   - original proposed architecture covering intelligence, orchestration, execution, trust/policy, memory, proactivity and app-building;
   - adopt/adapt/reject recommendations and a staged proof sequence;
   - clear separation between established user decisions and open technical choices.
2. Added `docs/product/PRODUCT_IDENTITY_BOUNDARIES.md` for Memo, Trader, BusyBee, QRKey, EBO/Juicer, VaultOS, Locco and explicitly unknown project definitions.
3. Updated `docs/MEMO_PRODUCT_CONTRACT.md` to record the user's explicit requirement to create and run small interactive apps within Studio, with scoped permissions and the existing shared execution path.
4. Added `MEMO-STUDIO-002` to `docs/REQUIREMENT_TRACEABILITY.md` with status **specified**, not implemented.
5. Appended INPUT-2026-12-11-001 through -004 to `docs/USER_INPUT_LEDGER.md`.
6. Added RESEARCH-001 to `docs/DECISION_LOG.md`, explicitly recording that the architecture proposal is non-binding until user review.

## Verification evidence

| Check | Exact method | Commit / environment | Result |
|---|---|---|---|
| Branch creation | GitHub branch API from exact main SHA | Branch `research/agentic-environment-synthesis-2026-12-11` | Confirmed |
| File persistence | Re-fetched all six changed documents from the research branch | Branch head `7b30f02...` | Confirmed; expected sections/IDs present |
| Change scope | Compare main to research branch | main `4a3b3dcb...` → head `7b30f02...` | 6 commits; exactly 6 documentation files changed; no source files |
| Android build / unit tests | Not run | Documentation-only work | Not applicable; no Android source/build changes |
| CI / APK / device | Not run | Documentation-only work | Not claimed |
| Other repositories | No writes issued | Only `ysfclc/memo` changed | Confirmed by work scope |

## Decisions and deviations

- The research synthesis is a proposal, not a replacement for the Android-first Product Contract and not a new approved implementation architecture.
- The mini-app capability is a user-stated requirement and is marked **specified**. No code exists for it as a result of this work.
- The current shared `AgentExecutionEngine` and encrypted Work model remain the Memo foundation. No parallel orchestrator, journal, approval ledger or store is proposed.
- No competitor code was copied.
- No other project repository was changed.
- No product/platform technology choice (desktop OS, VM provider, local model family, app sandbox implementation) was silently made.

## Risks, blockers and unresolved questions

- A proper local model fleet and larger-model host require hardware/runtime feasibility work; the current Android LiteRT runner alone is not evidence of workstation-scale inference.
- The security architecture and app sandbox need a concrete threat model and platform-specific implementation spike.
- Dots' detailed implementation and some proprietary product internals are not public; the note labels those gaps rather than guessing.
- Competitor technical blogs/docs are author-published descriptions, not independent security audits.
- The user must review the synthesis before any architecture proposal becomes an implementation work package.

## Recovery / rollback

- Documentation-only commits on the dedicated branch.
- No data schema, encrypted store, app ID, signing, model files or runtime behavior changed.
- Revert the documentation commits or close the branch/PR if the user rejects the direction; no migration or runtime rollback is required.

## Next recommended action

Have the user review the comparative synthesis and product identity map. Only after that, convert any accepted architecture slice into a separately scoped work package with explicit hardware assumptions, source baseline, acceptance tests and rollback plan.

## User-facing handoff

- **Genuinely recorded:** comparative research, Memo-vs-competitor gap analysis, proposed architecture synthesis, distinct product identity notes and the mini-app requirement.
- **Not implemented:** model manager expansion, computer/runtime supervisor, policy/credential broker, proactivity scheduler and interactive app builder.
- **Not tested:** Android builds, emulator, physical device, real accounts or runtime behavior; no code was changed.
