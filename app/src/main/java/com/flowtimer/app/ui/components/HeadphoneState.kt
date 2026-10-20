package com.flowtimer.app.ui.components

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.flowtimer.app.service.RestFeedback

/**
 * Live state of the headphone output the chime is allowed to use.
 *
 * The chime never plays on the phone speaker (gym-quietness rule), so
 * "no headphones connected" means "no sound at all" — and the app used to
 * stay silent about that. The settings screen now says which case it is.
 *
 * Wired headsets, USB headsets and Bluetooth headsets (A2DP / LE audio) all
 * count; the same set the playback path accepts.
 */
@Composable
fun rememberHeadphoneConnected(): State<Boolean> {
    val context = LocalContext.current
    // produceState: the first read and every later update happen outside the
    // composition, so the state is never written while it is being read.
    return produceState(initialValue = RestFeedback.isHeadphoneConnected(context), context) {
        value = RestFeedback.isHeadphoneConnected(context)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                value = RestFeedback.isHeadphoneConnected(receiverContext ?: context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
        }
        // The receiver is registered on the application context: the settings
        // screen can leave the composition while a headset is plugged in.
        context.registerReceiver(receiver, filter)
        awaitDispose { context.unregisterReceiver(receiver) }
    }
}
