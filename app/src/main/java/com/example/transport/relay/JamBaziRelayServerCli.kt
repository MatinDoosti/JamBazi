package com.example.transport.relay

import java.util.concurrent.CountDownLatch
import kotlin.system.exitProcess
import kotlinx.coroutines.runBlocking

internal data class RelayCliConfig(
    val host: String,
    val port: Int,
    val maxRooms: Int,
    val maxTotalClients: Int,
    val maxConnectionsPerIp: Int,
    val trustProxyProtocol: Boolean
)

internal fun parseRelayCliArgs(
    args: Array<String>,
    env: Map<String, String> = System.getenv()
): RelayCliConfig {
    var host = env["RELAY_HOST"]?.takeIf { it.isNotBlank() } ?: "0.0.0.0"
    var port = (env["PORT"] ?: env["RELAY_PORT"])?.toIntOrNull() ?: 7443
    var maxRooms = env["RELAY_MAX_ROOMS"]?.toIntOrNull() ?: 256
    var maxTotalClients = env["RELAY_MAX_CLIENTS"]?.toIntOrNull() ?: 1_500
    var maxConnectionsPerIp = env["RELAY_MAX_PER_IP"]?.toIntOrNull() ?: 16
    var trustProxyProtocol = env["RELAY_PROXY_PROTOCOL"]?.equals("true", ignoreCase = true) == true

    fun requireValue(flag: String, idx: Int): String {
        if (idx >= args.size) {
            throw IllegalArgumentException("Missing value for CLI flag '$flag'")
        }
        return args[idx].trim()
    }

    fun requireIntValue(flag: String, raw: String): Int {
        return raw.toIntOrNull()
            ?: throw IllegalArgumentException("Invalid integer value '$raw' for CLI flag '$flag'")
    }

    var i = 0
    while (i < args.size) {
        when (val flag = args[i]) {
            "--host" -> {
                host = requireValue(flag, ++i)
                if (host.isEmpty()) throw IllegalArgumentException("--host must not be blank")
            }
            "--port" -> port = requireIntValue(flag, requireValue(flag, ++i))
            "--max-rooms" -> maxRooms = requireIntValue(flag, requireValue(flag, ++i))
            "--max-clients" -> maxTotalClients = requireIntValue(flag, requireValue(flag, ++i))
            "--max-per-ip" -> maxConnectionsPerIp = requireIntValue(flag, requireValue(flag, ++i))
            "--proxy-protocol" -> trustProxyProtocol = true
            else -> throw IllegalArgumentException("Unknown CLI flag: '$flag'")
        }
        i++
    }

    require(port in 0..65_535) { "port must be in 0..65535, got $port" }
    require(maxRooms in 1..10_000) { "maxRooms must be in 1..10000, got $maxRooms" }
    require(maxTotalClients >= 1) { "maxClients must be >= 1, got $maxTotalClients" }
    require(maxConnectionsPerIp >= 1) { "maxPerIp must be >= 1, got $maxConnectionsPerIp" }

    return RelayCliConfig(
        host = host,
        port = port,
        maxRooms = maxRooms,
        maxTotalClients = maxTotalClients,
        maxConnectionsPerIp = maxConnectionsPerIp,
        trustProxyProtocol = trustProxyProtocol
    )
}

/**
 * اجرای مستقل سرور رله بدون دانش «جمع‌بازی» روی هر کامپیوتر یا VPS با صفر وابستگی اضافه.
 *
 * مثال‌ها:
 * - آرگومان‌ها: `--host 0.0.0.0 --port 7443 --max-rooms 256`
 * - متغیرهای محیطی: `RELAY_HOST`, `PORT` / `RELAY_PORT`, `RELAY_MAX_ROOMS`
 */
fun main(args: Array<String>) {
    val cfg = try {
        parseRelayCliArgs(args)
    } catch (ex: IllegalArgumentException) {
        System.err.println("JamBazi relay CLI error: ${ex.message}")
        System.err.println("Allowed flags: --host, --port, --max-rooms, --max-clients, --max-per-ip, --proxy-protocol")
        exitProcess(2)
    }

    val server = JamBaziRelayServer(
        bindHost = cfg.host,
        port = cfg.port,
        maxRooms = cfg.maxRooms,
        maxTotalClients = cfg.maxTotalClients,
        maxConnectionsPerIp = cfg.maxConnectionsPerIp,
        trustProxyProtocol = cfg.trustProxyProtocol
    )
    val shutdownLatch = CountDownLatch(1)

    Runtime.getRuntime().addShutdownHook(
        Thread {
            runBlocking { server.stop() }
            shutdownLatch.countDown()
        }
    )

    val boundPort = runBlocking { server.start() }
    println("JamBazi zero-knowledge relay server (JBRL v${RelayProtocolCodec.PROTOCOL_VERSION}) listening on ${cfg.host}:$boundPort (maxRooms=${cfg.maxRooms})")
    shutdownLatch.await()
}
