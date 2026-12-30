# 30 December 2026 — Talk public-site visit and page-scroll regression

**Status:** merged and released; exact-head PR CI, mainline build, isolated signing and public-asset verification passed. Physical-device acceptance remains open and is not claimed.

## Exact baseline and scope

- Repository: `ysfclc/memo` only.
- Base source commit: `6e0757c2be69813f2100a92a620d9aa3bfbff640`.
- One defect only: Talk could not reliably make an ordinary public-site visit visible/actionable, exposed irrelevant saved-context excerpts, and clipped its lower action row.
- No new capability, route, intent classifier, domain keyword list, model provider, approval ledger or workflow engine is introduced.
- PR 69 is an unrelated duplicate legacy-removal PR and is not part of this change.

## Root cause established in source

- `WorkspaceScreens.kt`: `useWorkspaceContext` defaulted to `true`; Talk assembled other conversations, entities, jobs and evidence, retrieved up to six excerpts and inserted them in the request prompt. The selected request controls were expanded by default and the UI printed the matching record type/title/excerpt directly.
- The conversation destination split its content among a fixed header/control block, a separately scrolling `LazyColumn`, a browser panel and a separate bottom action/composer surface. The action pair shared a narrow horizontal row. This violated `docs/UI_REGRESSION_CONTRACT.md`'s page-level scroll rule and could leave the latest result below the visible region.
- The shared engine already registered the real `runtime.browser / browser.open_proposed_destination` adapter. The direct no-approval root cause was an approval-envelope allowlist mismatch: `AgentExecutionEngine.execute` accepted only `EXTERNAL_WRITE` and `DESTRUCTIVE`, while this adapter constructs a valid `EXTERNAL_NAVIGATION` envelope. The engine therefore rejected the envelope before calling `onApprovalRequired`; no durable `ActionApprovalRecord` was created and the inbox had nothing actionable to show. The correction admits this already-defined browser-navigation risk label while retaining all exact runtime/capability/destination/title/payload checks, human approval and postcondition verification.
- A second post-approval defect existed in the same adapter: `BrowserProposedDestinationAdapter.invokeApproved` saved its `BROWSER_APPROVED_NAVIGATION` evidence with the default empty `EvidenceRecord.taskId`. `MemoWorkspaceViewModel.awaitAgentApproval` stores the action with `jobId = conversationId`, while `ActionApprovalLedger.completeVerified` only accepts evidence whose `taskId` equals that job ID. A loaded page could therefore remain `NEEDS_REVIEW` rather than becoming a verified completed visit. The adapter now binds `taskId = conversationId`; a core regression proves evidence from a different conversation cannot complete the action, and the source verifier enforces that binding.
- The same shared adapter validates a public HTTPS destination, opens the visible Memo WebView only after the one-use grant, and verifies the settled page. Separately, the shared engine prompt did not clearly teach the generic site-visit outcome for a named public site without a user-supplied URL; the new instruction covers that generic outcome without a domain list or special-case route.
- The durable approval broker and global approval inbox already existed; Talk did not expose a pending website approval card or direct inbox action in the active conversation.

## Change made

- Add generic model guidance to resolve public-site visit requests through the already-registered browser adapter; exact user approval and a verified visible page remain mandatory. Ambiguous targets/unavailable capabilities must block truthfully.
- Keep request controls collapsed. Saved context is off by default, candidates are not assembled until the user opts in, raw source excerpts are removed from the request screen, and context consent resets after each launched request.
- Show a pending exact browser destination and a button to the existing approval inbox in the originating Talk conversation.
- Replace the split conversation list/footer with one vertical page-level scroll surface, return focus to the latest messages/outcome, and stack the two page actions at full width.
- Admit the adapter's existing `EXTERNAL_NAVIGATION` risk in the shared approval-envelope contract; add engine tests for approved navigation and unavailable-capability blocked outcomes.
- Bind the approved navigation evidence `taskId` to the originating conversation so the existing exact-action ledger can complete only against matching evidence.
- Extend Android Compose regression coverage and a static guard for collapsed controls, page-level scrolling, actionable approval and no raw source-type labels; preserve the UI contract and signing identity.

## Verification ledger

- Root-cause source review: complete against base commit above.
- Exact-head PR checks passed on `7dffacbaf7398a6f2e56ba6690ba072c827bc421`: [main Android build/install preservation](https://github.com/ysfclc/memo/actions/runs/52657325669), [D-005 emulator fixtures](https://github.com/ysfclc/memo/actions/runs/52657325650), [Gradle wrapper bootstrap](https://github.com/ysfclc/memo/actions/runs/52657325673).
- Mainline build, install-over-existing preservation, source update and artifact preparation passed on merge commit `61d1258aa10d04b1365d4ed429c3b6c0763b341e`: [run 52659893302](https://github.com/ysfclc/memo/actions/runs/52659893302). Isolated pinned-certificate signing and arm64 APK upload passed in that run. Bootstrap: [run 52659893258](https://github.com/ysfclc/memo/actions/runs/52659893258).
- Prerelease publication and public-asset re-download verification passed: [run 52659893259](https://github.com/ysfclc/memo/actions/runs/52659893259).
- Physical phone: not tested by the implementation agent. User's phone verdict remains authoritative.
- Still unverified: the actual on-device model's site-name resolution for arbitrary sites, real website login/signed-in state, real-device layout/keyboard behavior, and install-over-existing on the user's phone. CI emulator data-preservation passed but is not physical-device acceptance.

## Exact candidate evidence

- PR: [#73](https://github.com/ysfclc/memo/pull/73), merged.
- Merge commit: `61d1258aa10d04b1365d4ed429c3b6c0763b341e`.
- CI: exact-head PR build [52657325669](https://github.com/ysfclc/memo/actions/runs/52657325669), D-005 [52657325650](https://github.com/ysfclc/memo/actions/runs/52657325650), bootstrap [52657325673](https://github.com/ysfclc/memo/actions/runs/52657325673); mainline build [52659893302](https://github.com/ysfclc/memo/actions/runs/52659893302), bootstrap [52659893258](https://github.com/ysfclc/memo/actions/runs/52659893258), publish [52659893259](https://github.com/ysfclc/memo/actions/runs/52659893259). All passed.
- Release tag: `memo-android-prerelease-2026-12-30-arm64`.
- Direct APK: https://github.com/ysfclc/memo/releases/download/memo-android-prerelease-2026-12-30-arm64/Memo-Android-release-arm64.apk
- APK: 23,736,708 bytes; SHA-256 `eb19c1bbea7e7c3bf4ed6a6eedf126d81f6365b096f48f83dde0ef60519871f6`; versionName `4.0.0-memo`; versionCode `449649082`; ABI `arm64-v8a` only; pinned signing certificate SHA-256 `a15b8b21e4d9ef43cbba01e8230491796c75c6ee41b3f5c674558aced5fb134a`.
