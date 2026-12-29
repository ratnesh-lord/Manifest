# MANIFEST

*Think it. Feel it. Become it.* A native Android app (Kotlin, Jetpack Compose, Room, Hilt).

> **Build status:** the debug APK builds on GitHub Actions, unit tests pass, and an automated walk-through passes
> on Android 10 and Android 16 emulators. It has not been tested on a physical phone. See `docs/TESTING.md`.

## Get the APK
1. Open the repository's **Actions** tab and choose the latest green **Build APK** run.
2. Under **Artifacts**, download `manifest-debug-apk` (sign in to GitHub first).
3. Unzip it, open `app-debug.apk` and allow installs from that source.

Each GitHub build may be signed with a different debug key, so updating can require uninstalling first.
Export a backup in Profile before you do. A signed release build (below) avoids this.

## Build in Android Studio
Open the folder, let it sync (JDK 17, Android SDK 36), then run `app`, or run `./gradlew assembleDebug`.

## Signed release APK
Create a key once, keep it private and backed up:

    keytool -genkeypair -v -keystore manifest.jks -alias manifest -keyalg RSA -keysize 4096 -validity 10000

Then:

    export MANIFEST_KEYSTORE=/absolute/path/manifest.jks
    export MANIFEST_STORE_PASSWORD=...  MANIFEST_KEY_ALIAS=manifest  MANIFEST_KEY_PASSWORD=...
    ./gradlew assembleRelease

Output: `app/build/outputs/apk/release/`. Losing the key means you cannot update installed copies.

## Online AI coach (optional)
The app works offline with a rule-based coach. For model replies, host `backend/server.mjs` (Node 20+) behind
HTTPS with `GEMINI_API_KEY` and `GEMINI_MODEL` set, then enter its address in Profile → AI preferences.
The proxy has per-address and total daily caps but **no user sign-in**; add authentication before public release.

## Architecture
    ui/      Compose screens and view models
    domain/  pure Kotlin rules, content and offline coach
    data/    Room (20 tables), DataStore, images, backup, coach client
    system/  reminders, speech, ambient sound, board export

The layering is pragmatic: view models use Room DAOs and entities directly rather than through separate
interfaces and mappers. `CoachService` is an interface so the provider can be swapped.

## Not included or simplified
- Firebase sign-in and cloud sync (optional in the brief).
- Per-habit reminders; 369 has one reminder (afternoon).
- "Private" journal entries hide previews; they are not encrypted or locked.
- Rich text is bold, italic and bullets typed as markers, with a preview.
- Ambient sounds are synthesised (rain, ocean, drone), with no music tracks.
- Audio stops when you leave the screen or the app.
- Illustrations and particle effects are limited to gradients and a star field.
- No migrations yet: this is schema version 1.
