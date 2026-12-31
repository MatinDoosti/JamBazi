# Bug Closure Log — JamBazi Audit (Phase 1 + Batches 1–4)

All critical, high, and medium audit findings have been resolved:
- **B1, B2, C5, C6 (Auth/Origin):** Closed via authenticated `RaftLogEntry.originPeerId` & `consensusLogicalMs` (`MIGRATION_2_3`).
- **B5, C10, C13 (Relay):** Closed via pre-auth `1 KiB` cap, timeouts, idle TTL, atomic `maxRooms`, bounded outbound queues, release `tls://` enforcement, and CLI strictness.
- **B6 (Bluetooth):** Completely removed (`BLUETOOTH*` permissions, UI, and stub transports).
- **B7 (Hidden Information):** Closed — **17/17** hidden-info plugins cryptographically sealed with fixed-length HPKE padding and domain-separated salted SHA-256 commit-reveal, plus CSPRNG seed for `SnakesAndLadders` and uncommitted-log dealer overwrite guard across all 7 dealers.
- **B10, C7, C18–C34 (Gameplay/Rules/Bots):** Closed in Batch 1 with targeted regression tests.
- **C2, C3, C4 (Crypto/TrustStore):** Closed via fail-closed `AndroidKeyStore`, `EncryptedFilePeerTrustStore`, and capped LRU `SAS_PENDING`.
- **C9, C16 (Liveness/Framing):** Closed via `MarkPlayerDisconnected` / `ReconnectPlayer`, `KeepAlive` replies, and stateful partial-read TCP framing.
- **C33 (Online Song Scraping):** Completely removed (`OnlineSongPreviewClient` deleted, cleartext `http://` disallowed).
- **C37, C39, C40, C42 (UI/Assets/Tests):** Closed in Batch 4 (`adjustResize` + `imePadding`, top/cutout insets on 5 screens, `public/` + 19 unused drawables removed, docs/strings synced, real `JamBaziInstrumentedSmokeTest.kt` added).
- **Open manual polish item (C41):** Optional multi-weight `Vazirmatn` `.ttf` drop-in (`500/600/700`); single-weight `vazirmatn.ttf` (`400`) remains safely intact without fabricated weights.
