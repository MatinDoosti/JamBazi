# Room Governance — JamBazi

## State Machine (`RoomGovernanceStateMachine`)
- Governs room lifecycle (`LOBBY` → `IN_MATCH` → `LOBBY` / `CLOSED`) with **14 governance opcodes**, including:
  - Room creation, join, leave, kick
  - Match start (calling `plugin.validateConfig(...)` so invalid configs never leave rooms stuck in `IN_MATCH`) and `CompleteMatch`
  - Early-termination voting (with 30s saturating/monotonic consensus-time cooldown and active-participant timeout resolution)
  - `MarkPlayerDisconnected` and `ReconnectPlayer` driven by leader peer-liveness tracking

## Security Invariants
- Enforces unique `nodeId` among seated players on `JoinRoom` (preventing vote stuffing).
- Verifies identity/`nodeId` binding on `ReconnectPlayer` (preventing seat hijacking).
- Rejoining `LEFT` players cannot jump the host succession queue.
- Governance commands validate `proposerPlayerId` from Raft's authenticated `originPeerId`.
