# Networking Architecture — JamBazi

## Supported Transports
JamBazi uses **two real, verified transports**:
1. **Wi-Fi / Hotspot TCP LAN (`TCP_LAN`)**
   - Full-duplex length-prefixed framing with stateful partial-read timeout resilience and buffered outbound writes.
   - Peer discovery via Android NSD (API 34+ `ServiceInfoCallback` cleanly unregistered; API 24–33 serialized `resolveService`) and UDP broadcast with directed subnet broadcast fallback and `RoomLost` TTL expiry.
   - NSD service names truncated by UTF-8 byte length.
2. **Optional Zero-Knowledge Online Relay (`ONLINE_RELAY`, JBRL)**
   - Standalone pure-JVM fat JAR (`jambazi-relay-server.jar`) with deployment templates under `deploy/relay/`.
   - Release builds enforce `tls://` for non-loopback hosts (cleartext `tcp://` restricted to loopback/dev).
   - Pre-auth `1 KiB` frame cap, short pre-auth timeout, per-frame read deadline, idle room TTL, atomic `maxRooms` guard, and bounded per-client outbound queues that drop stalled consumers without blocking active peers.

## Removed Legacy Transports
- **Bluetooth RFCOMM** and stub downgrade transports (`WIFI_DIRECT` / `NEARBY_OPTIONAL`) were completely removed in Batch 1.

## Permissions & Foreground Service
- **API 24–32:** `ACCESS_FINE_LOCATION` with `android:maxSdkVersion="32"` for `LocalOnlyHotspot` and Wi-Fi LAN discovery.
- **API 33+:** `NEARBY_WIFI_DEVICES` (`neverForLocation`).
- **No Bluetooth permissions** (`BLUETOOTH*` removed from `AndroidManifest.xml`).
- `JamBaziSessionForegroundService` declares `connectedDevice|dataSync`, acquires a `WifiLock` + bounded `PARTIAL_WAKE_LOCK` released in `onDestroy`, displays live peer count, and includes a `contentIntent` to return to `MainActivity`.

## Liveness & Disconnect/Reconnect Lifecycle
- Leader tracks peer liveness and proposes `MarkPlayerDisconnected` after the grace window, and `ReconnectPlayer` when the verified peer returns (unblocking mid-match rejoins and HPKE dealer recovery).
- Active `KeepAlive` frames receive explicit replies.
- `leaveRoomGracefully()` waits for `LeaveRoom` commit/ack with a bounded timeout.
