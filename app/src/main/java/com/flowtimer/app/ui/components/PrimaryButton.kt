package com.flowtimer.app.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * The primary lime CTA (56 dp pill, BRAND-SYSTEM.md). Press feedback comes from
 * the shared [pressScale] so every pressable element in the app uses the same
 * spring — this used to be a hand-rolled copy with StiffnessMedium instead of
 * FlowtimerMotion.press(), giving the main CTA a different feel than the rest.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressScale(interactionSource),
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = FlowtimerColors.AccentLime,
            contentColor = FlowtimerColors.OnPrimary, // stays dark on lime in both themes
            disabledContainerColor = FlowtimerColors.Track.copy(alpha = 0.4f),
            disabledContentColor = FlowtimerColors.TextSecondary,
        ),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        Text(
            text = text,
            style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
    }
}
