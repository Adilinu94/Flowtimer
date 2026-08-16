package com.flowtimer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Final Kit empty state for the Verlauf tab (D-56). Phase 7 builds the
 * real session list exactly on top of this surface — no throwaway
 * interim design.
 */
@Composable
fun HistoryPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FlowtimerColors.ScaffoldBackground)
            .padding(FlowtimerSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_tab_history),
            contentDescription = null,
            tint = FlowtimerColors.BlueGrey,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.history_empty_title),
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.Ink,
        )
        Text(
            text = stringResource(R.string.history_empty_body),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.InkMuted,
            textAlign = TextAlign.Center,
        )
    }
}
