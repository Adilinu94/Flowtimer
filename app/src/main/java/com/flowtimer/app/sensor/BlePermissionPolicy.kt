package com.flowtimer.app.sensor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Single source of truth for BLE runtime permissions (plan §5.1).
 *
 * Operation-specific on purpose: scanning needs the scan right, a direct
 * GATT connection needs the connect right. A user who already paired the
 * chip must not be blocked by a missing scan right (and vice versa).
 *
 * - SDK 31+: `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` (runtime permissions).
 * - SDK 26–30: BLE scanning is gated by `ACCESS_FINE_LOCATION`; the legacy
 *   `BLUETOOTH`/`BLUETOOTH_ADMIN` rights are normal permissions (granted at
 *   install when declared) but are still checked so a stripped manifest
 *   fails closed instead of crashing in the BLE stack.
 */
object BlePermissionPolicy {
    /** Runtime permissions needed to scan for a counter. */
    fun scanPermissions(sdkInt: Int): List<String> =
        if (sdkInt >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    /** Runtime permissions needed to open a GATT connection to a known chip. */
    fun connectPermissions(sdkInt: Int): List<String> =
        if (sdkInt >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
            )
        }

    /** Everything a "connect a new counter" flow may ask for in one request. */
    fun requiredRuntimePermissions(sdkInt: Int): List<String> =
        (scanPermissions(sdkInt) + connectPermissions(sdkInt)).distinct()

    fun hasAll(context: Context, permissions: List<String>): Boolean =
        permissions.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }

    fun canScan(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        hasAll(context, scanPermissions(sdkInt))

    fun canConnect(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
        hasAll(context, connectPermissions(sdkInt))

    fun hasAll(context: Context, sdkInt: Int): Boolean =
        hasAll(context, requiredRuntimePermissions(sdkInt))
}
