# R-001 repository shape inventory — 2026-12-25

## Purpose and boundaries

This is an inventory-only slice following the merge of PR #59. It records branch names and open-PR references, maps the documentation landscape, and identifies files that need Yusuf's privacy/retention decision.

**No branches were deleted. No documentation was moved, renamed, consolidated, rewritten, or removed. No secrets or personal notes were copied into this report.** This report does not authorize any of those actions.

## Baseline and CI evidence

- PR #59: https://github.com/ysfclc/memo/pull/59
- Merge commit: `55cf2ae578e743ed71bcfec3fe46ad1afd02e88c`
- Automated post-build source-import commit: `bafe06ea03563ba0aebac70d3a1183a94eb8e858`
- Main Android workflow: https://github.com/ysfclc/memo/actions/runs/51793024989 — all jobs passed.
- Main wrapper-bootstrap workflow: https://github.com/ysfclc/memo/actions/runs/51793024874 — passed.
- Vercel status on merge commit: success.
- Android workflow verified source invariants, remote-runner tests, core and app unit tests, debug/release lint and APK assembly, APK identity/signature, emulator install-over-existing data preservation, isolated pinned-certificate signing, and artifact publication. ZIP-import and PR-only debug-artifact staging steps were skipped because this was a direct-source push, not an incoming ZIP upload or PR run.
- Main workflow artifacts: `Memo-Android-ci-APKs`, `Memo-Android-Integrated-Repository`, and `Memo-Android-Build-Reports`.

## 1. Branch inventory

### Count reconciliation

The pre-creation GitHub branch search returned **77 existing branches**, not 47. This is the 77-name baseline listed below. Creating this inventory PR added `r001/branch-docs-secret-inventory-2026-12-25`, so the live count is now **78 branches**. The baseline includes `main`, the still-existing branch from merged PR #59, nine branches that appeared to correspond to pre-existing open PRs, and 66 branches without a current open-PR association in those search results. The current open-PR count is now 10 because this inventory PR is also open.

| Classification | Count | Interpretation |
|---|---:|---|
| Main | 1 | Current integration branch |
| Candidate branches for open PRs | 9 | Keep while their PRs remain open; mapping is by matching branch name/topic and is provisional |
| Merged PR #59 branch | 1 | `r001/repo-governance`; merged branch still exists |
| Unlinked / lineage review needed | 66 | No open PR association surfaced; not automatically stale or safe to delete |
| **Total** | **77** | Pre-creation baseline; the new inventory PR branch is the 78th current branch |

**Evidence limitation:** the branch-search endpoint returned names but not head SHAs, last-commit dates, ahead/behind counts, protection status, or merge-base relationships. Therefore the unlinked classification is a review queue, not a deletion recommendation. Exact branch lineage and reachability still need a separate read-only comparison pass before Yusuf can decide what to archive or delete.

### Open PRs and likely branch candidates

| PR | Title | Likely branch candidate | Status |
|---|---|---|---|
| [#60](https://github.com/ysfclc/memo/pull/60) | D-002: add generic Work graph executor coordinator | `feat/d002-general-work-executor` | Open |
| [#58](https://github.com/ysfclc/memo/pull/58) | D-005: deterministic performance fixtures and baseline protocol | `d005-performance-baseline` | Open |
| [#56](https://github.com/ysfclc/memo/pull/56) | Phase 1: isolated fixture app and bounded record interface | `phase-1/fixture-app-kernel` | Open |
| [#54](https://github.com/ysfclc/memo/pull/54) | Architecture: lock Phase 0 preservation and phased agentic environment program | `architecture/agentic-environment-program-2026-12-18` | Open |
| [#53](https://github.com/ysfclc/memo/pull/53) | Research: agentic environment architecture synthesis for Memo | `research/agentic-environment-synthesis-2026-12-11` | Open |
| [#52](https://github.com/ysfclc/memo/pull/52) | Record current mainline execution and CI acceptance state | `ci/phase0-mainline-verification-2026-12-19` | Open |
| [#15](https://github.com/ysfclc/memo/pull/15) | Add explicit browser page capture sharing | `feature/browser-share-capture-2026-11-20` | Open |
| [#11](https://github.com/ysfclc/memo/pull/11) | Fix browser workflow reliability and add general research mode | `fix/browser-workflow-reliability-2026-11-20` | Open |
| [#10](https://github.com/ysfclc/memo/pull/10) | Memo UI/UX recovery: establish Compose regression gates | `work/ui-ux-recovery-2026-11-15` | Open |

These branch-to-PR pairings are candidate associations based on matching topics and names; they were not independently verified from PR head metadata in this inventory pass.

### Merged R-001 branch

- `r001/repo-governance` — source branch for merged PR #59. It remains present. No deletion was attempted.

### Complete branch-name inventory

The following is the complete 77-name result, grouped by namespace for readability. Names are preserved exactly as returned.

**agent/**
- `agent/canonical-release-apk-2026-11-21`
- `agent/live-model-call-journal-2026-11-21`
- `agent/postcondition-verification-20261121`
- `agent/talk-execution-loop-2026-11-20`

**architecture / archive / audit / automation / build / CI**
- `architecture/agentic-environment-program-2026-12-18`
- `archive/phase-0-baseline-2026-12-18-4a3b3dcb`
- `audit/memo-release-baseline-2026-11-22`
- `audit/product-coherence-2026-12-02`
- `audit/product-completeness-2026-11-23`
- `automation/memo-capability-id-uniqueness-20261204`
- `automation/memo-current-state-audit-20261211`
- `build/product-core-integration-2026-11-21`
- `ci/phase0-mainline-verification-2026-12-19`

**D-005 / design / docs**
- `d005-performance-baseline`
- `design/durable-work-dag-execution-2026-11-28`
- `design/memo-product-experience-2026-12-04`
- `docs/finalize-integration-verification-2026-11-22`
- `docs/record-work-evidence-2026-12-04`
- `docs/restore-user-input-history-2026-12-06`
- `docs/restore-user-input-history-mainline-2026-12-06`
- `docs/verified-export-ci-record-2026-11-22`

**feat/**
- `feat/accessibility-capture-evidence-2026-12-06`
- `feat/accessibility-capture-evidence-mainline-2026-12-06`
- `feat/d002-general-work-executor`
- `feat/memo-unified-execution-host-2026-12-02`
- `feat/talk-safe-continuation-mainline-2026-12-06`
- `feat/work-browser-tool-composition-2026-12-02`
- `feat/work-required-tool-evidence-contract-2026-12-03`

**feature/**
- `feature/browser-share-capture-2026-11-20`
- `feature/inspect-and-continue-talk-runs-2026-11-23`
- `feature/live-execution-timeline-2026-11-22`
- `feature/live-execution-timeline-rebased-2026-11-22`
- `feature/sales-operations-use-cases-2026-11-10`
- `feature/sales-ops-account-research`
- `feature/talk-dynamic-work-plans-2026-11-27`
- `feature/talk-safe-continuation-core-2026-11-25`
- `feature/unified-work-step-execution-2026-11-27`
- `feature/verified-studio-file-export-2026-11-22`
- `feature/work-local-model-step-execution-2026-11-27`

**fix/**
- `fix/apk-version-monotonicity-2026-11-14`
- `fix/apk-version-monotonicity-mainline-2026-11-26`
- `fix/browser-workflow-reliability-2026-11-20`
- `fix/d-001-model-composed-work-plans`
- `fix/durable-triage-evidence-2026-12-04`
- `fix/memo-ci-incoming-snapshot-restore`
- `fix/memo-page-level-scrolling-2026-11-21`
- `fix/review-detail-approval-actions-20261205`
- `fix/strict-persisted-workflow-graph-decoding-2026-12-06`
- `fix/strict-task-proposal-envelope-2026-11-27`
- `fix/strict-work-graph-mainline-2026-11-27`
- `fix/strict-workflow-graph-decoding-2026-11-27`
- `fix/talk-retry-state-recovery-2026-12-06`
- `fix/typed-capture-triage-2026-12-04`

**governance / integration / main / memo / phase / R-001 / refactor / research / restore**
- `governance/agent-execution-invariants-2026-11-20`
- `governance/memo-ui-regression-release-gate`
- `integration/memo-mainline-2026-11-10`
- `integration/memo-product-completeness-2026-11-23`
- `main`
- `memo/mission-1-safe-browser-submission`
- `memo-workflow-governance-2026-11-09`
- `phase-1/fixture-app-kernel`
- `r001/repo-governance`
- `refactor/shared-execution-host-2026-12-02`
- `research/agentic-environment-synthesis-2026-12-11`
- `restore-complete-product-scope-2026-11-09`

**security / stabilization / UX / work / owner patch**
- `security/isolate-ci-signing-2026-11-09`
- `security/native-automation-approval-2026-11-09`
- `security/org-json-20260719-2026-12-06`
- `security/org-json-fixed-mainline-2026-12-06`
- `security/patch-org-json-cve-2026-59171`
- `stabilization/usable-stage-2026-11-10`
- `ux/capture-as-evidence-2026-12-04`
- `ux/experience-navigation-rebuild-2026-11-09`
- `ux/memo-token-foundation-2026-12-04`
- `work/talk-run-inspection-2026-11-22`
- `work/ui-ux-recovery-2026-11-15`
- `ysfclc-patch-1`

## 2. Documentation consolidation inventory

This section is an index and overlap assessment only. It does not choose which historical files to delete or merge.

### Current authority and navigation

- `README.md` — product orientation and current implementation overview.
- `AGENTS.md` — agent operating constraints.
- `DEVELOPMENT_GOVERNANCE.md` — repository workflow and decision/change-control governance.
- `docs/README.md` — documentation index and source-of-truth hierarchy.
- `docs/MEMO_PRODUCT_CONTRACT.md` — product contract.
- `docs/AI_EXECUTION_INVARIANTS.md` — execution architecture invariants.
- `docs/SOCIAL_PLATFORM_PRODUCT_SPEC.md` — social-platform product specification.
- `docs/REQUIREMENT_TRACEABILITY.md` — requirements and traceability.
- `docs/DECISION_LOG.md` — decision record.
- `TASKS.md` and `ROADMAP.md` — task plan and roadmap.
- `BUILD.md` and `SECURITY.md` — build instructions and private vulnerability-reporting policy.

### Active operational and implementation records

- `IMPLEMENTATION_CONTRACT.md`
- `IMPLEMENTATION_LOG.md`
- `BUILD_STATUS.md`
- `SOURCE_SHA256SUMS.txt`
- `FEATURE_AUDIT.md`
- `PRODUCT_GAP_REGISTRY.md`
- `MEMO-PATCH1-AUDIT.md`
- `MEMO2_ALIGNMENT_MATRIX.md`
- `DEVICE_ACCEPTANCE_CHECKLIST.md`
- `CHANGELOG.md`
- `REMOTE_RUNNER_SETUP.md`
- `docs/USER_INPUT_LEDGER.md`

These files serve different purposes (contract, chronological log, build state, source integrity, product audit, requirements, or user-input provenance). Similar subject matter does not make them interchangeable.

### Dated audit, checkpoint, and handoff material

- `docs/MEMO_REORIENTATION_AND_FEEDBACK_BASELINE_2026-11-17.md`
- `docs/PRODUCT_INTEGRITY_AUDIT_2026-11-19.md`
- `docs/SESSION_CHECKPOINT_2026-11-20_AGENT_EXECUTION_CONSTRAINTS.md`
- `docs/SESSION_CHECKPOINT_TEMPLATE.md`
- `docs/checkpoints/2026-11-21-agent-postcondition-baseline.md`
- `docs/handoff/MEMO-FRESH-START-MASTER-LEDGER.md`
- `docs/handoff/Memo_Architecture_Design_Blueprint.md`
- `docs/handoff/SOURCE-SNAPSHOT-PROVENANCE.md`
- `docs/handoff/ci-history/run68-latest-failure-2026-11-03/Memo-Build-Validation.txt`
- `docs/handoff/ci-history/run73-kotlin-compile-2026-11-05/Memo-Build-Validation.txt`
- `docs/security/CI_CREDENTIAL_BOUNDARIES.md`

### Consolidation observations (no action taken)

1. `README.md` and `docs/README.md` are complementary entry points, not duplicates: one introduces the product; the other indexes documentation.
2. `BUILD.md` is procedural; `BUILD_STATUS.md` is chronological state/evidence. Keep the distinction unless a future proposal demonstrates a safe replacement.
3. `SECURITY.md` is the public reporting policy; `docs/security/CI_CREDENTIAL_BOUNDARIES.md` is a technical CI-boundary record. They should link to each other, not be collapsed blindly.
4. The product contract, execution invariants, requirements, decisions, tasks, roadmap, and implementation contract are separate governance layers. A future index can improve discoverability without merging their content.
5. The 5 November master ledger and architecture blueprint are historical/review-draft material and contain older assumptions. Preserve their historical value; if superseded, add explicit supersession metadata rather than silently rewriting history.
6. `docs/USER_INPUT_LEDGER.md` is explicitly append-only and retains verbatim user wording. Do not move, rewrite, publish, or delete it without Yusuf's explicit decision.

## 3. Secret and personal-note sweep — owner decision required

### Secret scan findings

Targeted default-branch searches were made for credential-bearing filenames/variables and common secret markers. The GitHub workflow itself contains secret-detection patterns; search hits for `BEGIN PRIVATE KEY` were the scanner's regex, not a private key. Searches for common GitHub/AWS credential prefixes returned no matching files. No literal credential value was surfaced in the reviewed excerpts.

**This is not a full secret-scanner run or a Git-history scan.** It does not prove that no secret exists in older commits, binary artifacts, ZIPs, other branches, or unindexed content.

Exact files requiring context-aware review:

| File | What was found | Classification |
|---|---|---|
| `.github/workflows/build-apk.yml` | References GitHub Actions secret variables for isolated signing and includes patterns for rejecting private keys, common token forms, and secret-bearing files. No literal secret value was found in the returned excerpts. | Secret-handling implementation; not itself evidence of a leaked secret |
| `tools/ci/circleci-android.sh` | Names the CircleCI signing environment variables (`MEMO_UPLOAD_KEYSTORE_BASE64`, store password, key alias, key password). Search excerpt shows variable names and validation, not values. | Credential-variable references |
| `docs/security/CI_CREDENTIAL_BOUNDARIES.md` | Describes the historical CI credential-exposure path and states the audit found no evidence the credentials had been stolen. | Security audit/history; contains sensitive operational context |
| `docs/handoff/Memo_Architecture_Design_Blueprint.md` | Defines a `RESTRICTED_SECRET` classification and discusses token/key handling conceptually. No actual credential was found. | Design guidance, not a secret |
| `BUILD_STATUS.md` | Contains a pinned signing-certificate SHA-256 fingerprint. A certificate fingerprint is public identification metadata, not the private signing key. | Public certificate metadata; owner may still choose whether to retain it in a public status file |

### Personal / private project-note candidates

| Exact file | Why it is on the review list | Proposed handling pending Yusuf's decision |
|---|---|---|
| `docs/USER_INPUT_LEDGER.md` | Append-only record containing verbatim user wording, product corrections, preferences, and feedback. | Treat as owner-controlled/private project context. Decide whether this repo should remain public and whether this file should stay in it. No move or rewrite. |
| `docs/handoff/MEMO-FRESH-START-MASTER-LEDGER.md` | Historical audit includes retained conversation/project context, earlier branch state, and prior working assumptions. Its dated findings are not current repository state. | Decide whether to retain in the repository's historical handoff archive or restrict visibility. No move or deletion. |
| `docs/handoff/Memo_Architecture_Design_Blueprint.md` | Review-draft architecture material; contains project design context but no direct personal identifier or credential surfaced in the inspected excerpts. | Historical design draft; privacy classification is lower confidence. No move. |
| `docs/checkpoints/2026-11-21-agent-postcondition-baseline.md` | Dated working checkpoint that references project state and open PRs. | Operational project record, not identified as a personal note. Retain pending archive policy. |

No separate personal diary or private-notes file was found by the targeted filename/content searches. That is a search result, not proof of absence across all branches and history.

### Exact owner-decision list

**Privacy / visibility decision requested for these files:**
1. `docs/USER_INPUT_LEDGER.md`
2. `docs/handoff/MEMO-FRESH-START-MASTER-LEDGER.md`
3. `docs/handoff/Memo_Architecture_Design_Blueprint.md`
4. `docs/checkpoints/2026-11-21-agent-postcondition-baseline.md`

**Credential-handling review list (no literal secret identified):**
1. `.github/workflows/build-apk.yml`
2. `tools/ci/circleci-android.sh`
3. `docs/security/CI_CREDENTIAL_BOUNDARIES.md`
4. `BUILD_STATUS.md`
5. `docs/handoff/Memo_Architecture_Design_Blueprint.md`

No files were moved, rewritten, deleted, or exposed by this inventory. No branch was deleted. Decisions on public/private classification, historical retention, branch archival, and deletion remain with Yusuf.
