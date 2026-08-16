package com.flowtimer.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography

@Composable
fun PrimaryButton(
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
            containerColor = FlowtimerColors.AccentLime,
            contentColor = FlowtimerColors.Ink,
        ),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        Text(
            text = text,
            style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
        )
    }
}
