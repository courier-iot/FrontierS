# Starfarers: Frontier S

An Idleon-style side-scrolling idle RPG for Android, set in the Starfarers universe.
Up to three starfarers (Vanguard, Gunslinger, Void Mage) hunt, mine and harvest across Kepler-9.
Whoever you're not playing keeps working AFK.

## Build
Push to `main`. GitHub Actions builds the APK and publishes a release tagged `vX.Y.Z` (from `versionName` in `app/build.gradle.kts`).

## Signing (recommended)
Add these repo secrets so every release is signed with the same key (installs update in place):
- `SIGNING_KEYSTORE_BASE64` – your .jks file, base64-encoded
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

Without them, the APK is debug-signed.
