package com.flowtimer.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerColors

@Composable
fun SoundPicker(
    onPickSystem: () -> Unit,
    onPickCustom: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.sound_picker_title),
                color = FlowtimerColors.PureWhite,
            )
        },
        confirmButton = {
            TextButton(onClick = onPickSystem) {
                Text(
                    text = stringResource(R.string.sound_system),
                    color = FlowtimerColors.SignatureLime,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onPickCustom) {
                Text(
                    text = stringResource(R.string.sound_custom),
                    color = FlowtimerColors.PureWhite,
                )
            }
        },
    )
}
