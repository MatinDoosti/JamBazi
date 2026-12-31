package com.example.transport.relay

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * آمار لحظه‌ای سرور رله برای پایش و آزمون‌ها.
 */
data class RelayServerStats(
    val activeRooms: Int,
    val activeClients: Int,
    val boundPort: Int,
    val rejectedByCap: Long = 0L,
    val rejectedByRateLimit: Long = 0L,
    val trackedIps: Int = 0
)

/**
 * سرور رله سبک، خالص JVM و بدون دانش (Zero-Knowledge) برای اتاق‌های آنلاین «جمع‌بازی».
 *
 * ضمانت‌های امنیتی:
 * - فقط بسته‌های باینری مبهم (`ByteArray`) را بر اساس `(roomCode, peerSlotId)` مسیریابی می‌کند.
 * - هرگز محتوای بازی یا پیام‌های رمزنگاری‌شده Raft/HPKE/AEAD را بازرسی یا دستکاری نمی‌کند.
 * - ضد جعل: در مسیر مهمان به میزبان، سرور همیشه `peerSlotId` واقعی اتصال مهمان را جایگزین می‌کند.
 * - محدودسازی نرخ و ظرفیت: سقف سراسری اتصالات هم‌زمان، سقف به ازای هر IP و محدودکننده پنجره لغزان
 *   برای تلاش‌های ناموفق/نامعتبر پیوستن به اتاق (ضد حدس کد ۶رقمی).
 * - مدیریت کامل چرخه حیات: حذف خودکار مهمان قطع‌شده + ارسال `PeerLeft` به میزبان و بستن کامل اتاق هنگام قطع میزبان.
 */
class JamBaziRelayServer(
    private val bindHost: String = "0.0.0.0",
    private val port: Int = 0,
    private val maxRooms: Int = 500,
    private val maxPeersPerRoom: Int = 12,
    private val readTimeoutMs: Int = 45_000,
    private val preAuthTimeoutMs: Int = 5_000,
    private val idleRoomTtlMs: Long = 30L * 60L * 1_000L,
    private val maxTotalClients: Int = 1_500,
    private val maxConnectionsPerIp: Int = 16,
    private val maxFailedJoinsPerWindow: Int = 12,
    private val joinRateWindowMs: Long = 60_000L,
    private val joinCooldownMs: Long = 60_000L,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val trustProxyProtocol: Boolean = false,
    private val maxCreateRoomsPerWindow: Int = 12,
    private val maxOutboundQueueSize: Int = 64
) {
    init {
        require(port in 0..65_535) { "port must be in 0..65535" }
        require(maxRooms in 1..10_000) { "maxRooms must be in 1..10000" }
        require(maxPeersPerRoom in 2..64) { "maxPeersPerRoom must be in 2..64" }
        require(readTimeoutMs >= 500) { "readTimeoutMs must be >= 500" }
        require(preAuthTimeoutMs >= 200) { "preAuthTimeoutMs must be >= 200" }
        require(idleRoomTtlMs >= 500L) { "idleRoomTtlMs must be >= 500" }
        require(maxOutboundQueueSize in 4..1024) { "maxOutboundQueueSize must be in 4..1024" }
        require(maxTotalClients >= 1) { "maxTotalClients must be >= 1" }
        require(maxConnectionsPerIp >= 1) { "maxConnectionsPerIp must be >= 1" }
        require(maxFailedJoinsPerWindow >= 1) { "maxFailedJoinsPerWindow must be >= 1" }
        require(joinRateWindowMs >= 1_000L) { "joinRateWindowMs must be >= 1000" }
        require(joinCooldownMs >= 1_000L) { "joinCooldownMs must be >= 1000" }
    }

    private val random = SecureRandom()
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val running = AtomicBoolean(false)

    private val rooms = ConcurrentHashMap<String, RelayRoom>()
    private val roomAllocationLock = Any()
    private val allClients = ConcurrentHashMap.newKeySet<ClientConnection>()
    private val totalClientsCount = AtomicInteger(0)
    private val clientsPerIp = ConcurrentHashMap<String, Int>()
    private val rejectedByCapCount = AtomicLong(0L)
    private val rejectedByRateLimitCount = AtomicLong(0L)
    private val clientThreadSeq = AtomicInteger(0)
    private val writerThreadSeq = AtomicInteger(0)
    private val droppedSlowConsumersCount = AtomicLong(0L)
    // Dedicated cached executors prevent blocking socket I/O from starving Dispatchers.IO or room senders.
    private val clientExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "JBRL-Client-${clientThreadSeq.incrementAndGet()}").apply { isDaemon = true }
    }
    private val writerExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "JBRL-Writer-${writerThreadSeq.incrementAndGet()}").apply { isDaemon = true }
    }
    private val acceptExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "JBRL-Accept").apply { isDaemon = true }
    }
    private val reaperExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "JBRL-Reaper").apply { isDaemon = true }
    }
    private val createRoomRateLimiter = IpJoinRateLimiter(
        maxFailedAttempts = maxCreateRoomsPerWindow.coerceAtLeast(1),
        windowMs = joinRateWindowMs,
        cooldownMs = joinCooldownMs,
        clockMs = clockMs
    )
    private val maxBadPacketsPerConnection = 8
    private val joinRateLimiter = IpJoinRateLimiter(
        maxFailedAttempts = maxFailedJoinsPerWindow,
        windowMs = joinRateWindowMs,
        cooldownMs = joinCooldownMs,
        clockMs = clockMs
    )

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptJob: Job? = null

    @Volatile
    private var actualPort: Int = 0

    fun stats(): RelayServerStats = RelayServerStats(
        activeRooms = rooms.size,
        activeClients = allClients.size,
        boundPort = actualPort,
        rejectedByCap = rejectedByCapCount.get(),
        rejectedByRateLimit = rejectedByRateLimitCount.get(),
        trackedIps = clientsPerIp.size
    )

    suspend fun start(): Int {
        if (!running.compareAndSet(false, true)) {
            return actualPort
        }
        return withContext(ioDispatcher) {
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress(InetAddress.getByName(bindHost), port), 64)
            serverSocket = srv
            actualPort = srv.localPort
            acceptExecutor.execute {
                acceptLoop(srv)
            }
            val sweepIntervalMs = (idleRoomTtlMs / 4L).coerceIn(250L, 60_000L)
            reaperExecutor.scheduleAtFixedRate(
                { runCatching { reapIdleRooms() } },
                sweepIntervalMs,
                sweepIntervalMs,
                java.util.concurrent.TimeUnit.MILLISECONDS
            )
            actualPort
        }
    }

    private fun reapIdleRooms() {
        val cutoff = clockMs() - idleRoomTtlMs
        for (room in rooms.values.toList()) {
            if (room.lastActivityMs <= cutoff) {
                closeRoomAndGuests(room, "ROOM_IDLE_TIMEOUT")
                room.host.closeQuietly()
            }
        }
    }

    suspend fun stop() {
        if (!running.compareAndSet(true, false)) return
        val srv = serverSocket
        serverSocket = null
        actualPort = 0
        acceptJob?.cancel()
        acceptJob = null

        val roomSnapshot = ArrayList<RelayRoom>(rooms.size).also { out ->
            for (room in rooms.values) out.add(room)
        }
        rooms.clear()
        roomSnapshot.forEach { it.guests.clear() }

        val clientsSnapshot = ArrayList<ClientConnection>(allClients.size).also { out ->
            for (client in allClients) out.add(client)
        }
        allClients.clear()
        clientsPerIp.clear()
        totalClientsCount.set(0)
        joinRateLimiter.clear()
        createRoomRateLimiter.clear()

        withContext(ioDispatcher) {
            runCatching { srv?.close() }
            clientsSnapshot.forEach { it.closeQuietly() }
        }
        acceptExecutor.shutdownNow()
        reaperExecutor.shutdownNow()
        clientExecutor.shutdownNow()
        writerExecutor.shutdownNow()
        scope.cancel()
    }

    private fun acceptLoop(srv: ServerSocket) {
        while (running.get() && !srv.isClosed) {
            val socket = try {
                srv.accept()
            } catch (_: IOException) {
                if (!running.get() || srv.isClosed) break
                continue
            }
            if (totalClientsCount.get() >= maxTotalClients) {
                rejectedByCapCount.incrementAndGet()
                runCatching {
                    clientExecutor.execute {
                        rejectOverCapacitySocket(socket, "Relay server connection capacity reached")
                    }
                }.onFailure { runCatching { socket.close() } }
                continue
            }

            try {
                clientExecutor.execute {
                    handleAcceptedSocket(socket)
                }
            } catch (_: Throwable) {
                runCatching { socket.close() }
            }
        }
    }

    private fun handleAcceptedSocket(socket: Socket) {
        val rawRemoteIp = socket.inetAddress?.hostAddress ?: "unknown"
        val input: DataInputStream
        val resolvedIp: String
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            // Short pre-auth timeout blocks Slowloris connections before room binding.
            socket.soTimeout = preAuthTimeoutMs
            input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            resolvedIp = if (trustProxyProtocol) {
                readProxyProtocolV1SourceIp(input) ?: rawRemoteIp
            } else {
                rawRemoteIp
            }
        } catch (_: IOException) {
            runCatching { socket.close() }
            return
        }

        if (!tryAcquireClientSlot(resolvedIp)) {
            rejectedByCapCount.incrementAndGet()
            rejectOverCapacitySocket(socket, "Relay server connection capacity reached")
            return
        }

        val conn = try {
            ClientConnection(socket, resolvedIp, writerExecutor, maxOutboundQueueSize) {
                droppedSlowConsumersCount.incrementAndGet()
            }
        } catch (_: IOException) {
            releaseClientSlot(resolvedIp)
            runCatching { socket.close() }
            return
        }

        allClients += conn
        handleClient(conn, input)
    }

    private fun readProxyProtocolV1SourceIp(input: DataInputStream): String? {
        // HAProxy PROXY v1 header max length is 108 bytes, ending with \r\n
        val buf = StringBuilder(64)
        while (buf.length < 108) {
            val b = input.read()
            if (b == -1) throw IOException("EOF while reading PROXY protocol header")
            if (b == '\n'.code) break
            if (b != '\r'.code) buf.append(b.toChar())
        }
        val line = buf.toString()
        if (!line.startsWith("PROXY ")) return null
        val parts = line.split(' ')
        if (parts.size < 3 || parts[1] == "UNKNOWN") return null
        return parts[2].takeIf { it.isNotBlank() && it.length <= 45 }
    }

    private fun tryAcquireClientSlot(remoteIp: String): Boolean {
        if (totalClientsCount.incrementAndGet() > maxTotalClients) {
            totalClientsCount.decrementAndGet()
            return false
        }
        var allowed = false
        clientsPerIp.compute(remoteIp) { _, current ->
            val count = current ?: 0
            if (count >= maxConnectionsPerIp) {
                allowed = false
                current
            } else {
                allowed = true
                count + 1
            }
        }
        if (!allowed) {
            totalClientsCount.decrementAndGet()
        }
        return allowed
    }

    private fun releaseClientSlot(remoteIp: String) {
        clientsPerIp.computeIfPresent(remoteIp) { _, current ->
            val next = current - 1
            if (next <= 0) null else next
        }
        totalClientsCount.updateAndGet { current -> if (current > 0) current - 1 else 0 }
    }

    private fun rejectOverCapacitySocket(socket: Socket, reason: String) {
        runCatching {
            socket.soTimeout = 1_000
            val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            RelayProtocolCodec.writePacket(out, RelayPacket.RelayError(RelayErrorCode.SERVER_CAPACITY, reason))
        }
        runCatching { socket.close() }
    }

    private fun handleClient(conn: ClientConnection, input: DataInputStream) {
        var ownedRoom: RelayRoom? = null
        var joinedRoom: RelayRoom? = null
        var guestSlot = 0
        var badPackets = 0

        try {
            while (running.get() && !conn.isClosed) {
                val isAuthenticated = ownedRoom != null || joinedRoom != null
                val maxFrameBytes = if (isAuthenticated) {
                    RelayProtocolCodec.MAX_FRAME_BYTES
                } else {
                    RelayProtocolCodec.PRE_AUTH_MAX_FRAME_BYTES
                }
                val packet = RelayProtocolCodec.readPacketOrNull(input, maxFrameBytes) ?: break
                when (packet) {
                    is RelayPacket.Ping -> {
                        ownedRoom?.touch(clockMs())
                        joinedRoom?.touch(clockMs())
                        conn.sendBestEffort(RelayPacket.Pong(packet.nonce))
                    }

                    is RelayPacket.Pong -> Unit

                    is RelayPacket.CreateRoom -> {
                        if (ownedRoom != null || joinedRoom != null) {
                            conn.sendBestEffort(
                                RelayPacket.RelayError(RelayErrorCode.UNAUTHORIZED, "Already bound to a room")
                            )
                            if (++badPackets >= maxBadPacketsPerConnection) break
                            continue
                        }
                        if (!createRoomRateLimiter.isAllowed(conn.remoteIp)) {
                            rejectedByRateLimitCount.incrementAndGet()
                            conn.sendAndClose(
                                RelayPacket.RelayError(RelayErrorCode.SERVER_CAPACITY, "Too many room creation attempts; please retry later")
                            )
                            break
                        }
                        createRoomRateLimiter.recordFailure(conn.remoteIp)
                        val roomMaxPeers = packet.maxPeers.coerceIn(2, maxPeersPerRoom)
                        val now = clockMs()
                        val createdResult = synchronized(roomAllocationLock) {
                            if (rooms.size >= maxRooms) {
                                CreateOutcome.OverCapacity
                            } else if (packet.preferredRoomCode.isNotEmpty()) {
                                val normalized = RelayProtocolCodec.normalizeRoomCode(packet.preferredRoomCode)
                                if (normalized == null) {
                                    CreateOutcome.InvalidCode
                                } else {
                                    val candidate = RelayRoom(normalized, conn, roomMaxPeers, now)
                                    if (rooms.putIfAbsent(normalized, candidate) != null) {
                                        CreateOutcome.AlreadyExists
                                    } else {
                                        CreateOutcome.Created(candidate)
                                    }
                                }
                            } else {
                                val allocated = allocateUniqueRoomLocked(conn, roomMaxPeers, now)
                                if (allocated == null) CreateOutcome.OverCapacity else CreateOutcome.Created(allocated)
                            }
                        }
                        val createdRoom = when (createdResult) {
                            CreateOutcome.OverCapacity -> {
                                conn.sendAndClose(
                                    RelayPacket.RelayError(RelayErrorCode.SERVER_CAPACITY, "Relay server room capacity reached")
                                )
                                break
                            }
                            CreateOutcome.InvalidCode -> {
                                conn.sendAndClose(
                                    RelayPacket.RelayError(RelayErrorCode.INVALID_ROOM_CODE, "Invalid 6-digit room code")
                                )
                                break
                            }
                            CreateOutcome.AlreadyExists -> {
                                conn.sendAndClose(
                                    RelayPacket.RelayError(RelayErrorCode.ROOM_ALREADY_EXISTS, "Room code already in use")
                                )
                                break
                            }
                            is CreateOutcome.Created -> createdResult.room
                        }
                        ownedRoom = createdRoom
                        runCatching { conn.socket.soTimeout = readTimeoutMs }
                        conn.sendBestEffort(RelayPacket.RoomCreated(createdRoom.roomCode))
                    }

                    is RelayPacket.JoinRoom -> {
                        if (ownedRoom != null || joinedRoom != null) {
                            conn.sendBestEffort(
                                RelayPacket.RelayError(RelayErrorCode.UNAUTHORIZED, "Already bound to a room")
                            )
                            if (++badPackets >= maxBadPacketsPerConnection) break
                            continue
                        }
                        if (!joinRateLimiter.isAllowed(conn.remoteIp)) {
                            rejectedByRateLimitCount.incrementAndGet()
                            conn.sendAndClose(
                                RelayPacket.RelayError(
                                    RelayErrorCode.SERVER_CAPACITY,
                                    "Too many join attempts; please retry later"
                                )
                            )
                            break
                        }
                        val normalized = RelayProtocolCodec.normalizeRoomCode(packet.roomCode)
                        if (normalized == null) {
                            joinRateLimiter.recordFailure(conn.remoteIp)
                            conn.sendAndClose(
                                RelayPacket.RelayError(RelayErrorCode.INVALID_ROOM_CODE, "Invalid 6-digit room code")
                            )
                            break
                        }
                        val room = rooms[normalized]
                        if (room == null) {
                            joinRateLimiter.recordFailure(conn.remoteIp)
                            conn.sendAndClose(
                                RelayPacket.RelayError(RelayErrorCode.ROOM_NOT_FOUND, "Room not found")
                            )
                            break
                        }
                        val assignedSlot = room.tryAddGuest(conn)
                        if (assignedSlot == null) {
                            conn.sendAndClose(
                                RelayPacket.RelayError(RelayErrorCode.ROOM_FULL, "Room is full")
                            )
                            break
                        }
                        room.touch(clockMs())
                        joinedRoom = room
                        guestSlot = assignedSlot
                        runCatching { conn.socket.soTimeout = readTimeoutMs }
                        conn.sendBestEffort(RelayPacket.JoinAccepted(room.roomCode, assignedSlot))
                        room.host.sendBestEffort(RelayPacket.PeerJoined(assignedSlot))
                    }

                    is RelayPacket.RelayData -> {
                        val hostRoom = ownedRoom
                        val guestRoom = joinedRoom
                        when {
                            hostRoom != null -> {
                                hostRoom.touch(clockMs())
                                val target = hostRoom.guests[packet.peerSlotId]
                                if (target != null) {
                                    // From host -> guest: peerSlotId is always 0 (host)
                                    target.sendBestEffort(RelayPacket.RelayData(0, packet.payload))
                                }
                            }
                            guestRoom != null -> {
                                guestRoom.touch(clockMs())
                                // ANTI-SPOOFING: always stamp the sender's true authenticated slotId
                                guestRoom.host.sendBestEffort(RelayPacket.RelayData(guestSlot, packet.payload))
                            }
                            else -> {
                                conn.sendBestEffort(
                                    RelayPacket.RelayError(RelayErrorCode.UNAUTHORIZED, "Must create or join a room first")
                                )
                                if (++badPackets >= maxBadPacketsPerConnection) break
                            }
                        }
                    }

                    is RelayPacket.KickPeer -> {
                        val hostRoom = ownedRoom
                        if (hostRoom == null) {
                            conn.sendBestEffort(
                                RelayPacket.RelayError(RelayErrorCode.UNAUTHORIZED, "Only host can kick peers")
                            )
                            if (++badPackets >= maxBadPacketsPerConnection) break
                            continue
                        }
                        val target = hostRoom.guests.remove(packet.peerSlotId)
                        if (target != null) {
                            target.sendAndClose(RelayPacket.PeerLeft(packet.peerSlotId, packet.reason))
                            hostRoom.host.sendBestEffort(RelayPacket.PeerLeft(packet.peerSlotId, packet.reason))
                        }
                    }

                    is RelayPacket.CloseRoom -> {
                        val hostRoom = ownedRoom
                        if (hostRoom == null) {
                            conn.sendBestEffort(
                                RelayPacket.RelayError(RelayErrorCode.UNAUTHORIZED, "Only host can close room")
                            )
                            if (++badPackets >= maxBadPacketsPerConnection) break
                            continue
                        }
                        closeRoomAndGuests(hostRoom, packet.reason)
                        ownedRoom = null
                        break
                    }

                    else -> {
                        conn.sendBestEffort(
                            RelayPacket.RelayError(RelayErrorCode.PROTOCOL_ERROR, "Unexpected client packet: ${packet.javaClass.simpleName}")
                        )
                        if (++badPackets >= maxBadPacketsPerConnection) break
                    }
                }
            }
        } catch (_: IOException) {
            // Client disconnected or sent malformed frame; handled in finally cleanup
        } catch (_: OutOfMemoryError) {
            // Fail closed on OOM without leaking socket or client slot
            conn.closeQuietly()
        } finally {
            allClients.remove(conn)
            releaseClientSlot(conn.remoteIp)
            conn.closeAfterPendingWrites()
            ownedRoom?.let { room ->
                closeRoomAndGuests(room, "HOST_DISCONNECTED")
            }
            joinedRoom?.let { room ->
                val removed = room.guests.remove(guestSlot, conn)
                if (removed) {
                    room.host.sendBestEffort(RelayPacket.PeerLeft(guestSlot, "DISCONNECTED"))
                }
            }
        }
    }

    private sealed interface CreateOutcome {
        data class Created(val room: RelayRoom) : CreateOutcome
        data object OverCapacity : CreateOutcome
        data object InvalidCode : CreateOutcome
        data object AlreadyExists : CreateOutcome
    }

    private fun allocateUniqueRoomLocked(host: ClientConnection, maxPeers: Int, nowMs: Long): RelayRoom? {
        repeat(64) {
            val code = (100_000 + random.nextInt(900_000)).toString()
            val candidate = RelayRoom(code, host, maxPeers, nowMs)
            if (rooms.putIfAbsent(code, candidate) == null) {
                return candidate
            }
        }
        return null
    }

    private fun closeRoomAndGuests(room: RelayRoom, reason: String) {
        if (!rooms.remove(room.roomCode, room)) return
        val guests = room.guests.values.toList()
        room.guests.clear()
        guests.forEach { guest ->
            guest.sendAndClose(RelayPacket.CloseRoom(reason))
        }
    }

    private class RelayRoom(
        val roomCode: String,
        val host: ClientConnection,
        val maxTotalPeers: Int,
        initialActivityMs: Long
    ) {
        @Volatile
        var lastActivityMs: Long = initialActivityMs
            private set

        val nextSlot = AtomicInteger(1)
        val guests = ConcurrentHashMap<Int, ClientConnection>()
        private val slotLock = Any()

        fun touch(nowMs: Long) {
            if (nowMs > lastActivityMs) {
                lastActivityMs = nowMs
            }
        }

        fun tryAddGuest(conn: ClientConnection): Int? = synchronized(slotLock) {
            val maxGuests = (maxTotalPeers - 1).coerceAtLeast(1)
            if (guests.size >= maxGuests) return null
            val slot = nextSlot.getAndIncrement()
            guests[slot] = conn
            slot
        }
    }

    private class ClientConnection(
        val socket: Socket,
        val remoteIp: String,
        private val writerExecutor: java.util.concurrent.ExecutorService,
        maxOutboundQueueSize: Int,
        private val onSlowConsumerDropped: () -> Unit
    ) {
        private val closed = AtomicBoolean(false)
        private val closeAfterDrain = AtomicBoolean(false)
        private val closeLock = Any()
        private var draining: Boolean = false
        private val outboundQueue = ArrayDeque<RelayPacket>(maxOutboundQueueSize.coerceAtMost(64))
        private val maxQueueSize: Int = maxOutboundQueueSize
        private val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))

        val isClosed: Boolean
            get() = closed.get() || socket.isClosed

        /**
         * Non-blocking bounded enqueue: drops slow consumers immediately instead of stalling
         * the sender/room thread.
         */
        fun sendBestEffort(packet: RelayPacket): Boolean {
            var shouldSchedule = false
            var dropped = false
            synchronized(closeLock) {
                if (isClosed || closeAfterDrain.get()) return false
                if (outboundQueue.size >= maxQueueSize) {
                    dropped = true
                } else {
                    outboundQueue.addLast(packet)
                    if (!draining) {
                        draining = true
                        shouldSchedule = true
                    }
                }
            }
            if (dropped) {
                onSlowConsumerDropped()
                closeQuietly()
                return false
            }
            if (shouldSchedule) {
                submitDrain()
            }
            return true
        }

        /**
         * Enqueues a final terminal packet (e.g. `RelayError`, `PeerLeft`, `CloseRoom`) and
         * closes the socket only after the writer thread finishes flushing it.
         */
        fun sendAndClose(packet: RelayPacket) {
            var shouldSchedule = false
            var closeNow = false
            synchronized(closeLock) {
                if (isClosed || !closeAfterDrain.compareAndSet(false, true)) return
                if (outboundQueue.size >= maxQueueSize) {
                    closeNow = true
                } else {
                    outboundQueue.addLast(packet)
                    if (!draining) {
                        draining = true
                        shouldSchedule = true
                    }
                }
            }
            if (closeNow) {
                closeQuietly()
            } else if (shouldSchedule) {
                submitDrain()
            }
        }

        fun closeAfterPendingWrites() {
            var closeNow = false
            synchronized(closeLock) {
                closeAfterDrain.set(true)
                if (!draining && outboundQueue.isEmpty()) {
                    closeNow = true
                }
            }
            if (closeNow) {
                closeQuietly()
            }
        }

        private fun submitDrain() {
            try {
                writerExecutor.execute {
                    try {
                        while (true) {
                            val next: RelayPacket?
                            var shouldClose = false
                            synchronized(closeLock) {
                                if (isClosed) {
                                    draining = false
                                    outboundQueue.clear()
                                    return@execute
                                }
                                next = outboundQueue.removeFirstOrNull()
                                if (next == null) {
                                    draining = false
                                    shouldClose = closeAfterDrain.get()
                                }
                            }
                            if (next == null) {
                                if (shouldClose) {
                                    closeQuietly()
                                }
                                break
                            }
                            RelayProtocolCodec.writePacket(output, next)
                        }
                    } catch (_: IOException) {
                        synchronized(closeLock) { draining = false }
                        closeQuietly()
                    } catch (_: OutOfMemoryError) {
                        synchronized(closeLock) { draining = false }
                        closeQuietly()
                    }
                }
            } catch (_: Throwable) {
                synchronized(closeLock) { draining = false }
                closeQuietly()
            }
        }

        fun closeQuietly() {
            if (!closed.compareAndSet(false, true)) return
            synchronized(closeLock) {
                draining = false
                outboundQueue.clear()
            }
            runCatching { socket.close() }
        }
    }

    /**
     * محدودکننده پنجره لغزان سبک برای هر IP روی تلاش‌های ناموفق/نامعتبر پیوستن به اتاق.
     * از حدس زدن کدهای ۶رقمی جلوگیری کرده و ورودی‌های منقضی‌شده را برای جلوگیری از نشت حافظه پاک‌سازی می‌کند.
     */
    private class IpJoinRateLimiter(
        private val maxFailedAttempts: Int,
        private val windowMs: Long,
        private val cooldownMs: Long,
        private val clockMs: () -> Long
    ) {
        private data class IpEntry(
            val failedTimestampsMs: ArrayDeque<Long> = ArrayDeque(),
            var cooldownUntilMs: Long = 0L
        )

        private val entries = ConcurrentHashMap<String, IpEntry>()
        private val opCounter = AtomicInteger(0)

        fun isAllowed(ip: String): Boolean {
            val now = clockMs()
            maybePrune(now)
            val entry = entries[ip] ?: return true
            synchronized(entry) {
                if (entry.cooldownUntilMs > now) return false
                pruneEntry(entry, now)
                if (entry.failedTimestampsMs.size >= maxFailedAttempts) {
                    entry.cooldownUntilMs = now + cooldownMs
                    return false
                }
                return true
            }
        }

        fun recordFailure(ip: String) {
            val now = clockMs()
            entries.compute(ip) { _, existing ->
                val target = existing ?: IpEntry()
                synchronized(target) {
                    pruneEntry(target, now)
                    target.failedTimestampsMs.addLast(now)
                    if (target.failedTimestampsMs.size >= maxFailedAttempts) {
                        target.cooldownUntilMs = now + cooldownMs
                    }
                }
                target
            }
            maybePrune(now)
        }

        fun clear() {
            entries.clear()
        }

        private fun pruneEntry(entry: IpEntry, now: Long) {
            val cutoff = now - windowMs
            while (entry.failedTimestampsMs.isNotEmpty() && entry.failedTimestampsMs.first() <= cutoff) {
                entry.failedTimestampsMs.removeFirst()
            }
        }

        private fun maybePrune(now: Long) {
            if ((opCounter.incrementAndGet() and 63) != 0) return
            val iterator = entries.entries.iterator()
            while (iterator.hasNext()) {
                val item = iterator.next()
                val entry = item.value
                val shouldRemove = synchronized(entry) {
                    pruneEntry(entry, now)
                    entry.cooldownUntilMs <= now && entry.failedTimestampsMs.isEmpty()
                }
                if (shouldRemove) {
                    iterator.remove()
                }
            }
        }
    }
}
