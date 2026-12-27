# Musenger skeleton (UI demo)

No login, no network, dummy data in memory.

## Build
JDK 17 and Android SDK 36:

    ./gradlew assembleDebug

APK: app/build/outputs/apk/debug/app-debug.apk

Or push the contents of this folder to a GitHub repo root; `.github/workflows/build.yml`
builds the APK and attaches it to the run.

## Status
Not compiled by the author: the Android SDK and Maven downloads were unreachable.
Only a Kotlin syntax parse and a manual review were done.

## Differences from the reference
- Light/System theme and accent swatches only show selection; the app stays dark.
- Device photos, export, backup, biometric lock and attachments only show a message.
- The splash design annotation is not shown. A real system status bar replaces the mock 9:41.
- Changed from VERSIONS.md snippet: `kotlinOptions` -> `compilerOptions` (Kotlin 2.2).
