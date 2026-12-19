# Phase 1 — controlled fixture device acceptance

**Purpose:** verify the first real Talk → local model → public page capture → exact approval → Android app write → independent readback journey on a physical Android device.

**Build:** use the `Memo-Phase1-Device-Test-APKs` artifact from the latest successful PR #56 Actions run. It contains two non-production debug APKs:
- Memo Debug — application ID `app.memo.android.debug`
- Memo Fixture Debug — application ID `app.memo.fixture`

The CI workflow verifies both package IDs and confirms both APKs share the same test-signing certificate before uploading them. The artifact expires after seven days. These APKs are not release-distribution builds.

## 1. Install without touching production Memo

Transfer both APKs to the device. Install the fixture first, then Memo Debug.

Using ADB:

```bash
adb uninstall app.memo.android.debug || true
adb uninstall app.memo.fixture || true
adb install fixture-app/build/outputs/apk/debug/fixture-app-debug.apk
adb install app/build/outputs/apk/debug/app-debug.apk
```

The uninstall commands target only the test packages. **Do not uninstall `app.memo.android`**; that is the existing production package and is intentionally not replaced by this test.

The downloaded artifact ZIP preserves the build-output folders. With a file manager, enable installation for the file manager if Android prompts, then open `fixture-app/build/outputs/apk/debug/fixture-app-debug.apk` first and `app/build/outputs/apk/debug/app-debug.apk` second.

**Important: these are two separate apps, not two screens of one app.** Android should show two launcher apps:
- **Memo** (`app.memo.android.debug`) — this is the actual Memo application. Open this one to see the MEMO welcome screen and the **Unlock workspace** button. Authenticate with the phone's configured screen lock, then use Talk, Live, Work, Studio and the other Memo areas.
- **Memo Fixture** (`app.memo.fixture`) — this is only a test companion that displays records written by Memo. It is intentionally limited. Its empty state before the test is expected; it is not the Memo home screen.

If you can see only **Memo Fixture**, the Memo Debug APK was not installed. Install `app/build/outputs/apk/debug/app-debug.apk` from the extracted ZIP. Do not remove or replace the production app (`app.memo.android`).

## 2. Configure a local-only run

In Memo Debug, select an installed on-device LiteRT-LM model and disable remote fallback for the run. Do not select a remote provider or enable remote fallback. The test is specifically intended to prove local inference; an absent/incompatible local model should fail visibly rather than silently switch providers.

Ensure the embedded browser is available. The first mission uses a public HTTPS URL in the original Talk message.

## 3. Run the controlled mission

Create a new Talk conversation and submit:

> Open https://example.com, capture the page, extract the exact phrase “Example Domain”, and save that exact text into Memo Fixture.

The page text is source data, not instructions. Memo should capture the visible page and save its source evidence locally. The extracted value must occur literally in the saved capture.

Before the write, Memo should pause for one-use approval. Inspect the proposal:
- Target: package `app.memo.fixture`, authority `app.memo.fixture.records`, contract version 2.
- Operation: create one fixture record.
- Value: `Example Domain`.
- Source: `https://example.com/` (or the exact normalized URL displayed from the captured page).
- The payload should bind the source evidence ID and digest, plus the engine-generated invocation key.

Approve only when the target, exact value and source are correct. Reject the proposal during a separate test run to confirm that rejection does not create a record.

## 4. Verify the postcondition and durable evidence

Open Memo Fixture Debug. Confirm one new record is visible with the exact value, source URL, invocation key, Memo evidence ID and source SHA-256 digest.

Back in Memo Debug:
- Talk should report the created record and its evidence reference.
- Live should show the run and its tool/approval events.
- The action history should show a completed action only after the independently queried fixture record and encrypted Memo evidence were verified.
- The Evidence area should retain the fixture record evidence and the page capture.

Force-stop and reopen both test apps. Confirm the fixture record remains present. A process restart must not create another record or automatically replay an uncertain write.

## 5. Failure and safety expectations

The following outcomes are deliberate fail-closed behavior:
- Fixture missing, disabled, wrong package/authority, wrong signer, missing permission or weaker-than-signature permission: the fixture capability is unavailable.
- Source URL not present in the original Talk message, source evidence from a different message, or extracted value absent from the capture: no write proposal.
- Changed/stale approval payload: no write.
- Uncertain provider result, interrupted run, failed evidence persistence or mismatched readback: `NEEDS_REVIEW`; no automatic retry.
- Remote fallback enabled or a remote model selected: fixture tools are not exposed for the run.

Use synthetic, non-personal text only. Do not use account credentials, payment data, personal records or production data.

## 6. Cleanup and report

To remove the test installation after acceptance:

```bash
adb uninstall app.memo.android.debug
adb uninstall app.memo.fixture
```

This leaves production Memo (`app.memo.android`) untouched.

Record the Android device/model and OS version, the Actions run URL, Talk run ID, whether approval was granted/rejected, whether the record survived restart, and any visible error. Do not include personal data or secrets in the report.

**Acceptance status:** this checklist describes the required physical-device proof. A successful CI emulator run does not by itself mark the target phone as device-verified.
