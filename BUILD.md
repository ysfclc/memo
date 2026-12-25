# Build and verification

## Prerequisites
Use JDK 17 and the Android SDK platform and build-tools versions declared in Gradle and CI. Set ANDROID_HOME or configure untracked local.properties. First dependency download requires network access. Never commit SDK paths or credentials.

## Fresh clone
From the repository root:

```sh
sha256sum gradle/wrapper/gradle-wrapper.jar
# Expected: ad16bca46cb71bb5887c546860d93992aeee35c1fdaf4a242b0a612375d937e0
./gradlew --version
python3 tools/verify_source.py
./gradlew --no-daemon --stacktrace :core:test :app:testDebugUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease :app:assembleReleaseAndroidTest
```

On Windows use gradlew.bat and Get-FileHash -Algorithm SHA256. The wrapper JAR is sourced from the official Gradle v8.14.7 tag (the 8.14.6 source tag contains an older wrapper); the distribution remains pinned to 8.14.6. Compare the official wrapper and distribution hashes against https://gradle.org/release-checksums/. The wrapper checks the distribution on first download. Do not substitute an arbitrary JAR.

## CI and evidence
Open a PR against main. The Android workflow checks source invariants, remote-runner tests, unit tests, lint, APK assembly, identity and emulator upgrade behavior; see .github/workflows/build-apk.yml for exact gates. Record commit, commands, run URL, job results and skipped checks. Verify main separately after merge. CI uses pinned Gradle via setup-gradle; wrapper bootstrap is a separate check.

A CI-signed APK is not a production release or physical-device acceptance. Production signing and publication require maintainer authorization. See docs/security/CI_CREDENTIAL_BOUNDARIES.md.
