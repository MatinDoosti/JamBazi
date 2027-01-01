# Security Architecture — JamBazi

## Identity, Key Exchange & Persistent Trust
- **Device identity:** `Ed25519` / `ECDSA_P256` identity keys backed by fail-closed `AndroidKeyStore` (silent fallback to in-memory stores on Android production paths was removed in Batch 2; JVM unit tests inject in-memory stores explicitly).
- **Session encryption:** Tink 1.16.0 (`AES-256-GCM`, `Ed25519`, `X25519`, `HKDF-SHA256`, RFC 9180 `HPKE`). Previous keys are zeroized on re-handshake.
- **Peer trust store:** `EncryptedFilePeerTrustStore` persists `VERIFIED` pins, `REJECTED` blocks, and `KEY_MISMATCH` records using Tink AEAD encryption excluded from backups. Unverified `SAS_PENDING` entries are capped and LRU-evicted.

## Authenticated Raft Origin Binding
- Every committed `RaftLogEntry` carries:
  - `originPeerId: String?` (leader-authenticated proposer identity)
  - `consensusLogicalMs: Long` (monotonic leader-stamped timestamp)
- `RoomGameRaftBridge` exposes `proposerPlayerId` and `consensusLogicalMs` in `GameSessionContext`.
- All networked game commands (including Chess, TajerShahr, Mafia dealer commits, `RoomGovernanceStateMachine`, and all 7 `-actor:` state machines) enforce strict `proposerPlayerId` authorization.

## 19/19 Cryptographically Sealed Hidden-Information Plugins
All 19 hidden-information/sealed plugins enforce `requiresPrivateSealing = true` and `hiddenStateSealerHook.isSealingEnabled = true`:
- **Original 7:** `chahar_barg`, `codenames`, `haft_khabis`, `hokm`, `mafia`, `spy`, `uno`
- **Batch 3A (5):** `battleship`, `bluff`, `gol_ya_pooch`, `kahroba`, `pantomime`
- **Batch 3B (5):** `daberna`, `esm_famil`, `khafashi`, `sher_yadet_nare`, `trivia`
- **v1.1 / v1.6.0 New Flagship Games (2):** `dasteh_joor` (`JBDJ` — 18th sealed plugin, direct A→B HPKE card pass via `CardDeckHpkeEngine` + 128B fixed padding + `localReactionMs` anti-cheat bounds), `takhteh_gachi` (`JBTG` — 19th sealed plugin, 256B fixed-padded word choices/secret word via `TakhtehGachiWordSealer` + private anti-leak fuzzy guess handling)

Key guarantees:
- **Fixed-length block padding** prior to Tink HPKE sealing to eliminate ciphertext-length side channels.
- **Domain-separated SHA-256 commitments** with 32-byte CSPRNG salts (`roomId`, `gameId`, `matchId`, `roundNumber`, `playerId`, `salt`).
- **Leader dealer commit race protection:** local secret caches are populated only on `ProposalResult.Accepted` and guarded against overwrite while a proposal is uncommitted in the Raft log.
- **`SnakesAndLadders`:** CSPRNG commit-reveal match seed on networked matches instead of a predictable public seed.

## Local Audio & Cleartext Restrictions
- Online song scraping (`OnlineSongPreviewClient`) was completely removed in Batch 1. Audio uses offline **Storage Access Framework (`LocalMusicScanner`)** with SHA-256 stable track IDs.
- Cleartext `http://` audio URLs are disallowed in `SongAudioPlaybackManager`.
