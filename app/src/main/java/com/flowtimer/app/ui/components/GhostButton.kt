package com.flowtimer.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Kit white pill (v1.1 Kit redesign): filled PureWhite pill without border
 * with an Ink label. Replaces the v1.0 outlined ghost button; the class name
 * stays so call sites are unaffected.
 */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = FlowtimerColors.Surface,
            contentColor = FlowtimerColors.TextPrimary,
        ),
    ) {
        Text(text = text, style = FlowtimerTypography.caption)
    }
}
