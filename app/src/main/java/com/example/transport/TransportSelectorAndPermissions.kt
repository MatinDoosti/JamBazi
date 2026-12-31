package com.example.transport

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * محدوده مجوزهای اندرویدی برای هر زیرسامانه شبکه محلی آفلاین.
 */
enum class PermissionRequirementScope {
    TCP_LAN,
    LOCAL_ONLY_HOTSPOT,
    FOREGROUND_NOTIFICATION
}

/**
 * بررسی‌کننده API-Aware مجوزهای اندروید (API 24 تا API 36) با رعایت کامل سیاست‌های Google Play:
 * - عدم درخواست مجوز موقعیت مکانی در اندروید ۱۳+ برای Wi-Fi محلی (`NEARBY_WIFI_DEVICES` با `neverForLocation`).
 * - کاملاً قابل آزمون در JVM و Robolectric با تزریق `sdkInt` و تابع `isGranted`.
 */
class TransportPermissionChecker(
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val isGranted: (String) -> Boolean
) {
    // sdkInt is injected for JVM/Robolectric testing and guards every API 33 permission constant at runtime.
    @android.annotation.SuppressLint("InlinedApi")
    fun requiredPermissionsFor(scope: PermissionRequirementScope): List<String> {
        return when (scope) {
            PermissionRequirementScope.TCP_LAN -> {
                // سوکت TCP محلی (Wi-Fi / Hotspot) صرفاً مجوزهای عادی install-time دارد و نیاز به مجوز runtime ندارد.
                emptyList()
            }
            PermissionRequirementScope.LOCAL_ONLY_HOTSPOT -> {
                when {
                    sdkInt >= Build.VERSION_CODES.TIRAMISU -> listOf(Manifest.permission.NEARBY_WIFI_DEVICES)
                    sdkInt >= Build.VERSION_CODES.O -> listOf(Manifest.permission.ACCESS_FINE_LOCATION)
                    else -> emptyList()
                }
            }
            PermissionRequirementScope.FOREGROUND_NOTIFICATION -> {
                if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                    listOf(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    emptyList()
                }
            }
        }
    }

    fun missingPermissionsFor(scope: PermissionRequirementScope): List<String> {
        return requiredPermissionsFor(scope).filterNot { perm -> isGranted(perm) }
    }

    fun hasAllPermissionsFor(scope: PermissionRequirementScope): Boolean =
        missingPermissionsFor(scope).isEmpty()

    companion object {
        fun fromContext(context: Context): TransportPermissionChecker {
            val appCtx = context.applicationContext
            return TransportPermissionChecker(
                sdkInt = Build.VERSION.SDK_INT,
                isGranted = { permission ->
                    ContextCompat.checkSelfPermission(appCtx, permission) == PackageManager.PERMISSION_GRANTED
                }
            )
        }
    }
}

/**
 * تصویر لحظه‌ای قابلیت‌ها و مجوزهای سخت‌افزاری دستگاه برای تصمیم‌گیری قطعی [TransportSelector].
 */
data class TransportCapabilitiesSnapshot(
    val wifiOrHotspotLanAvailable: Boolean = true
)

sealed interface TransportSelectionResult {
    data class Selected(
        val selectedKind: TransportKind,
        val fallbackChain: List<TransportKind>,
        val userOverride: TransportMode,
        val reasonFa: String
    ) : TransportSelectionResult

    data class Unavailable(
        val requestedMode: TransportMode,
        val missingPermissions: List<String>,
        val reasonFa: String
    ) : TransportSelectionResult
}

/**
 * انتخاب‌گر قطعی لایه انتقال آفلاین بر بستر Wi-Fi / Hotspot TCP LAN (کارکرد تضمینی روی همه گوشی‌ها بدون سرویس گوگل).
 */
class TransportSelector(
    @Suppress("UNUSED_PARAMETER") private val permissionChecker: TransportPermissionChecker
) {
    fun select(
        requestedMode: TransportMode,
        capabilities: TransportCapabilitiesSnapshot
    ): TransportSelectionResult {
        return when (requestedMode) {
            TransportMode.AUTO -> {
                if (capabilities.wifiOrHotspotLanAvailable) {
                    TransportSelectionResult.Selected(
                        selectedKind = TransportKind.TCP_LAN,
                        fallbackChain = listOf(TransportKind.TCP_LAN),
                        userOverride = TransportMode.AUTO,
                        reasonFa = reasonLabelFor(TransportKind.TCP_LAN)
                    )
                } else {
                    TransportSelectionResult.Unavailable(
                        requestedMode = TransportMode.AUTO,
                        missingPermissions = emptyList(),
                        reasonFa = "هیچ بستر شبکه محلی فعالی (وای‌فای یا هات‌اسپات) در دسترس نیست."
                    )
                }
            }
            TransportMode.WIFI_HOTSPOT_LAN -> {
                if (capabilities.wifiOrHotspotLanAvailable) {
                    TransportSelectionResult.Selected(
                        selectedKind = TransportKind.TCP_LAN,
                        fallbackChain = listOf(TransportKind.TCP_LAN),
                        userOverride = requestedMode,
                        reasonFa = "انتخاب دستی شبکه محلی وای‌فای / هات‌اسپات"
                    )
                } else {
                    TransportSelectionResult.Unavailable(
                        requestedMode = requestedMode,
                        missingPermissions = emptyList(),
                        reasonFa = "شبکه محلی وای‌فای یا هات‌اسپات در دسترس نیست."
                    )
                }
            }
        }
    }

    private fun reasonLabelFor(kind: TransportKind): String = when (kind) {
        TransportKind.TCP_LAN -> "انتخاب خودکار: شبکه محلی وای‌فای / هات‌اسپات"
        TransportKind.ONLINE_RELAY -> "اتاق آنلاین (رله رمزنگاری‌شده سرتاسری)"
    }
}

/**
 * هماهنگ‌کننده یکپارچه لایه‌های انتقال (`TCP_LAN` و `ONLINE_RELAY`)
 * که تمام رویدادهای لایه فعال را در یک جریان واحد به کنترلر نشست تحویل می‌دهد.
 */
class TransportOrchestrator(
    private val transportsByKind: Map<TransportKind, LocalPeerTransport>,
    initialKind: TransportKind = TransportKind.TCP_LAN
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val switchMutex = Mutex()
    private val unifiedEvents = MutableSharedFlow<TransportEvent>(replay = 16, extraBufferCapacity = 512)
    val events: Flow<TransportEvent> = unifiedEvents.asSharedFlow()

    @Volatile
    private var activeKind: TransportKind = initialKind

    @Volatile
    private var forwardJob: Job? = null

    init {
        require(initialKind in transportsByKind) {
            "Initial transport kind $initialKind is not registered in TransportOrchestrator"
        }
        attachEventForwarder(transportsByKind.getValue(initialKind))
    }

    fun activeTransportKind(): TransportKind = activeKind

    fun activeTransport(): LocalPeerTransport = transportsByKind.getValue(activeKind)

    suspend fun switchTransport(newKind: TransportKind): Result<TransportKind> = switchMutex.withLock {
        val next = transportsByKind[newKind]
            ?: return@withLock Result.failure(IllegalArgumentException("Transport $newKind is not registered"))
        if (newKind == activeKind) return@withLock Result.success(newKind)
        val prev = transportsByKind.getValue(activeKind)
        prev.stopDiscovery()
        prev.stopServer()
        if (prev is TcpLocalPeerTransport) {
            for (connId in prev.activeConnectionIds()) {
                prev.closeConnection(connId, reason = "TRANSPORT_SWITCH")
            }
        }
        forwardJob?.cancel()
        activeKind = newKind
        attachEventForwarder(next)
        Result.success(newKind)
    }

    suspend fun shutdownAll() {
        switchMutex.withLock {
            forwardJob?.cancel()
            forwardJob = null
            for (transport in transportsByKind.values) {
                runCatching { transport.shutdown() }
            }
            scope.cancel()
        }
    }

    private fun attachEventForwarder(transport: LocalPeerTransport) {
        forwardJob?.cancel()
        forwardJob = scope.launch {
            transport.events.collect { ev ->
                unifiedEvents.emit(ev)
            }
        }
    }
}
