package com.example.transport

import android.Manifest
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransportSelectorAndPermissionsTest {

    @Test
    fun autoSelection_selectsTcpLanWhenAvailableAndUnavailableOtherwise() {
        val checker = TransportPermissionChecker(sdkInt = Build.VERSION_CODES.TIRAMISU) { true }
        val selector = TransportSelector(checker)

        val available = selector.select(
            requestedMode = TransportMode.AUTO,
            capabilities = TransportCapabilitiesSnapshot(wifiOrHotspotLanAvailable = true)
        )
        assertTrue(available is TransportSelectionResult.Selected)
        val selected = available as TransportSelectionResult.Selected
        assertEquals(TransportKind.TCP_LAN, selected.selectedKind)
        assertEquals(listOf(TransportKind.TCP_LAN), selected.fallbackChain)

        val manual = selector.select(
            requestedMode = TransportMode.WIFI_HOTSPOT_LAN,
            capabilities = TransportCapabilitiesSnapshot(wifiOrHotspotLanAvailable = true)
        )
        assertTrue(manual is TransportSelectionResult.Selected)
        assertEquals(TransportKind.TCP_LAN, (manual as TransportSelectionResult.Selected).selectedKind)

        val none = selector.select(
            requestedMode = TransportMode.AUTO,
            capabilities = TransportCapabilitiesSnapshot(wifiOrHotspotLanAvailable = false)
        )
        assertTrue(none is TransportSelectionResult.Unavailable)
        assertTrue((none as TransportSelectionResult.Unavailable).missingPermissions.isEmpty())
    }

    @Test
    fun permissionChecker_adaptsAcrossApi28Api31AndApi33_withoutBluetoothPermissions() {
        val api28 = TransportPermissionChecker(sdkInt = 28) { false }
        assertTrue(api28.requiredPermissionsFor(PermissionRequirementScope.FOREGROUND_NOTIFICATION).isEmpty())
        assertTrue(api28.requiredPermissionsFor(PermissionRequirementScope.TCP_LAN).isEmpty())
        assertEquals(
            listOf(Manifest.permission.ACCESS_FINE_LOCATION),
            api28.requiredPermissionsFor(PermissionRequirementScope.LOCAL_ONLY_HOTSPOT)
        )

        val api31 = TransportPermissionChecker(sdkInt = 31) { false }
        assertEquals(
            listOf(Manifest.permission.ACCESS_FINE_LOCATION),
            api31.requiredPermissionsFor(PermissionRequirementScope.LOCAL_ONLY_HOTSPOT)
        )
        assertTrue(api31.requiredPermissionsFor(PermissionRequirementScope.TCP_LAN).isEmpty())

        val api33 = TransportPermissionChecker(sdkInt = 33) { false }
        assertEquals(
            listOf(Manifest.permission.NEARBY_WIFI_DEVICES),
            api33.requiredPermissionsFor(PermissionRequirementScope.LOCAL_ONLY_HOTSPOT)
        )
        assertEquals(
            listOf(Manifest.permission.POST_NOTIFICATIONS),
            api33.requiredPermissionsFor(PermissionRequirementScope.FOREGROUND_NOTIFICATION)
        )
        assertFalse(
            PermissionRequirementScope.entries.any { scope ->
                val perms = api33.requiredPermissionsFor(scope)
                Manifest.permission.ACCESS_FINE_LOCATION in perms ||
                    Manifest.permission.ACCESS_COARSE_LOCATION in perms
            }
        )
        assertFalse(
            PermissionRequirementScope.entries.any { scope ->
                api33.requiredPermissionsFor(scope).any { it.contains("BLUETOOTH") }
            }
        )
    }

    @Test
    fun transportEnums_excludeRemovedBluetoothAndStubTransports() {
        assertEquals(
            listOf(TransportMode.AUTO, TransportMode.WIFI_HOTSPOT_LAN),
            TransportMode.entries
        )
        assertEquals(
            listOf(TransportKind.TCP_LAN, TransportKind.ONLINE_RELAY),
            TransportKind.entries
        )
    }
}
