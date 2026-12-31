# Raft Consensus — JamBazi

## Core Guarantees
- Single-writer actor-serialized `RaftNode` per room managing elections, replication, snapshots, and membership changes.
- Persistent `currentTerm`, `votedFor`, and log entries via `RoomRaftStorage` (`RaftLogDatabase` v3).
- Leader commits a no-op entry per term (`noOpCommittedInCurrentTerm`) before proposing dealer deals or bot/lifecycle actions.
- `AppendEntries` validates entry contiguity (`entry.index == request.prevLogIndex + 1 + i`) and `entry.term <= request.term`.
- Overflow-safe `currentTerm + 1L` guard and higher-term DoS protection for non-voters/unknown peers.
- `RaftRpcBinaryCodec` validates negative lengths and top-level frame size bounds.

## Authenticated Command Metadata
- Every `RaftLogEntry` stores `originPeerId: String?` and `consensusLogicalMs: Long` (persisted via `MIGRATION_2_3`).
- `RoomAndGameStateMachine` routes governance and all **24 live-wired game engines** through a unified deterministic log.
