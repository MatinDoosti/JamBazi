# Persistence Architecture — JamBazi

## Room Databases
1. **`JamBaziDatabase` (v2)** — App-level profile, saved game config presets, and party match history.
2. **`RaftLogDatabase` (v3)** — Per-room durable Raft log, hard state (`currentTerm`, `votedFor`), snapshots, and applied action index.
   - Room filename incorporates a SHA-256 hex prefix of `roomId` to avoid 32-char sanitization collisions.
   - Explicit **`MIGRATION_2_3`** schema migration exported in `app/schemas/`; `fallbackToDestructiveMigration()` is forbidden.
   - Indexed `findExistingActionIndex` DAO lookup eliminates `O(N²)` full-log BLOB scans and avoids Android's ~2 MB `CursorWindow` limit.
   - Fail-closed WAL corruption handling preserves Raft Election Safety (§5.2) instead of silently wiping persisted term/vote state.

## Preferences DataStore
- `DataStoreAppPreferencesRepository` configures a `ReplaceFileCorruptionHandler` to recover cleanly to defaults on `CorruptionException`.
- Stores theme, audio/haptics/animation toggles, game speed, bot difficulty, visual styles, party rosters, player stats archive, party tournament archive, and optional relay endpoint.

## Rollback-Safe Idempotency
- `IdempotentActionExecutor` does not mutate in-memory `appliedActionIds` before `runAtomically` commits and avoids full-table reloads on every apply.

## Backups
- `android:allowBackup="false"` with explicit `backup_rules.xml` and `data_extraction_rules.xml` excluding keystores and encrypted peer trust records.
