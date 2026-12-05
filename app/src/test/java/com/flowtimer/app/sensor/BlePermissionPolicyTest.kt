package com.flowtimer.app.sensor

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Plan §5.1: SDK-abhängige, operationsspezifische BLE-Rechte. */
@RunWith(RobolectricTestRunner::class)
class BlePermissionPolicyTest {
    @Test
    fun `sdk 31 plus braucht scan und connect getrennt`() {
        assertEquals(listOf(Manifest.permission.BLUETOOTH_SCAN), BlePermissionPolicy.scanPermissions(34))
        assertEquals(listOf(Manifest.permission.BLUETOOTH_CONNECT), BlePermissionPolicy.connectPermissions(34))
        assertEquals(
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT),
            BlePermissionPolicy.requiredRuntimePermissions(31),
        )
    }

    @Test
    fun `sdk 26 bis 30 braucht standort zum scannen, bluetooth zum verbinden`() {
        assertEquals(listOf(Manifest.permission.ACCESS_FINE_LOCATION), BlePermissionPolicy.scanPermissions(29))
        assertEquals(
            listOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN),
            BlePermissionPolicy.connectPermissions(28),
        )
    }

    @Test
    fun `direktverbindung haengt nicht am scan-recht`() {
        // Operationsspezifisch (plan §5.1): wer den Chip kennt, braucht zum
        // Verbinden nur das Connect-Recht — Scan darf nicht allein blockieren.
        assertFalse(BlePermissionPolicy.scanPermissions(34).contains(Manifest.permission.BLUETOOTH_CONNECT))
        assertFalse(BlePermissionPolicy.connectPermissions(34).contains(Manifest.permission.BLUETOOTH_SCAN))
    }
}
