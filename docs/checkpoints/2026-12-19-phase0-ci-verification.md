# Phase 0 Android baseline CI verification request — 19 December 2026

**Purpose:** obtain inspectable Android build/test evidence for the unchanged application source at current main.

## Exact source under test

- Base main: `4a3b3dcb7dc28c5e32cffac8bf6aff6d7fb1a93f`.
- Branch: `ci/phase0-mainline-verification-2026-12-19`.
- This branch is based directly on main and changes only this documentation file.
- No Kotlin, Java, Gradle, manifest, resource, source checksum manifest, signing, encrypted-store, package identity or application code is changed.

## Why this validation exists

The current-main push workflow runs #1559 and #1567 both report failure, but the available GitHub check suites expose zero check runs, the Actions job endpoints expose zero jobs, and no artifacts or logs are retained. The failure point is unknown.

The build workflow also runs on pull requests targeting main. A non-draft documentation-only pull request lets the same Android source be validated through the PR path without modifying main or inventing an application-code change.

## Expected evidence

Inspect the exact-head GitHub Actions workflow for this pull request and record:
- source invariant and remote-runner test results;
- core and app JVM test results;
- lint and debug/release APK assembly;
- APK package/signature identity checks;
- encrypted-store instrumentation and emulator install-over-existing/data-preservation results, where included in the PR workflow;
- artifact/log availability and any failed job/step.

A successful result establishes CI evidence for the Android source at the base SHA (the only difference is this documentation file). It does not establish physical-device acceptance, a pinned-signed release APK or user-phone compatibility.

## Scope and safety

This PR is a CI diagnostic only. Do not merge it to main. Do not change application source, data formats, encryption keys, signing configuration, runtime behavior or architecture. Close it after recording the result; retain the run URL and exact tested head SHA in the Phase 0 assessment.
