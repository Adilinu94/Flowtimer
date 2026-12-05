package com.flowtimer.app.ui.sensor

import android.content.Context
import android.content.ContextWrapper
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.flowtimer.app.sensor.BlePermissionPolicy
import kotlinx.coroutines.flow.StateFlow

/**
 * AppRoot-level permission request host (plan §5.2). Rendering it inside
 * `AppRoot` guarantees exactly one launcher registration per process;
 * screens trigger requests by bumping [requestTick] through the nav
 * actions. The host itself holds no UI.
 */
@Composable
fun RepCounterPermissionHost(requestTick: StateFlow<Int>) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    var handledTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(requestTick) {
        requestTick.collect { tick ->
            if (tick > handledTick) {
                handledTick = tick
                markAskedForBlePermission(context)
                launcher.launch(
                    BlePermissionPolicy.requiredRuntimePermissions(Build.VERSION.SDK_INT).toTypedArray(),
                )
            }
        }
    }
}

/** True when at least one request happened and the system says "don't ask". */
private const val PREFS_NAME = "rep_counter_permission_host"

/** Remembers that the user was already asked once (permanent-denial hint). */
fun hasAskedForBlePermission(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean("asked", false)

fun markAskedForBlePermission(context: Context) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean("asked", true).apply()
}

/**
 * Whether permission UI should offer "open app settings" instead of the
 * request again: asked before, still missing, and rationale is denied.
 */
fun isPermanentlyDenied(context: Context): Boolean {
    if (!hasAskedForBlePermission(context)) return false
    if (BlePermissionPolicy.hasAll(context, Build.VERSION.SDK_INT)) return false
    val activity = context.findActivity() ?: return false
    return BlePermissionPolicy.requiredRuntimePermissions(Build.VERSION.SDK_INT)
        .any { permission -> !activity.shouldShowRequestPermissionRationale(permission) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
