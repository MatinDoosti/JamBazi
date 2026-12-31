# Project Status — JamBazi v1.5.0 (Release Gate)

- **Package ID:** `com.jambazi.app` (`versionCode = 6`, `versionName = "1.5.0"`, `minSdk = 24`, `targetSdk = 36`)
- **Registered Games:** 24/24 live-wired through Raft + Room (`17` Solo AI, `22` Pass-and-Play, `17/17` hidden-information plugins cryptographically sealed)
- **Transports:** Wi-Fi/Hotspot `TCP_LAN` + optional TLS `ONLINE_RELAY` (`jambazi-relay-server.jar`). Bluetooth & stub transports removed.
- **Audio:** 100% offline local SAF audio (`LocalMusicScanner`, SHA-256 stable IDs) + unified single `SoundPool` in `GameSfxSynthesizer`. Online music scraping removed.
- **Persistence:** `JamBaziDatabase` v2 + `RaftLogDatabase` v3 (`MIGRATION_2_3`, fail-closed WAL corruption handling, indexed DAO lookups) + DataStore (`ReplaceFileCorruptionHandler`).
- **UI/UX:** Android 15/16 `adjustResize` + `imePadding()`, edge-to-edge `statusBarsPadding()` + `displayCutoutPadding()`, `minimumInteractiveComponentSize()`, adaptive large-screen orientation, `BackHandler`, safe `SavedStateHandle` route restoration, OS reduced-motion support.
- **Typography:** Single-weight `vazirmatn.ttf` (`400`) remains bundled cleanly (no fabricated weights); multi-weight `500/600/700` `.ttf` files can be dropped into `app/src/main/res/font/` if desired later.
