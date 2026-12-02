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

## Saves & backups
- 3 save slots, picked on the title screen.
- Saves live in the app's private storage and are **deleted on uninstall**. In Settings, pick a
  backup folder (Downloads, SD card, or a folder your own sync app watches): the game backs up
  every slot nightly (~3 AM, keeps the last 5) and whenever it's opened after 24h without one.
- Export / import plain `.json` save files from Settings or the title screen.
- Phone-to-phone: SEND on one phone shows a QR code + code; RECEIVE on the other (same Wi-Fi).
- If a save is damaged, the game loads the previous save or the newest folder backup instead.

## Custom art
Drop PNG sprite sheets into `app/src/main/assets/sprites/` (see the README there) to replace the
code-drawn pixel art piece by piece.

## Game content (data files)
All items, monsters, gathering nodes, maps, recipes, Trader stock, quests, shards, refinery,
upgrades and mini-bosses live in `app/src/main/assets/content/world1.json`.
- Edit it and push: the game loads it at startup. Broken references are rejected with a message
  and the game falls back to the built-in defaults.
- On the phone: Settings → tap the version 7 times → Developer tools → EXPORT CONTENT writes
  `frontier-content.json` to your backup folder. Edit it there and restart the game to try
  changes without rebuilding. Delete it to go back to normal.

## Tests
`gradle :app:testReleaseUnitTest` runs the headless game tests (map pathing, saves and
migrations, AFK, quests, refinery, enhancing, content loading). GitHub Actions runs them
before every APK build.
