package com.flowtimer.app.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.HistoryPlaceholder
import com.flowtimer.app.ui.components.LocalGlassBackdrop
import com.flowtimer.app.ui.theme.AmbientBackground
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.timer.TimerScreen
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

enum class AppTab { Timer, History }

/**
 * App root (v1.1 glass redesign): the ambient gradient plus all screens
 * live in one layer captured by the app-wide [com.kyant0.backdrop.LayerBackdrop];
 * every glass surface (buttons, preset pill, floating nav) samples it via
 * [GlassSurface]. The bottom navigation is a floating glass pill instead
 * of a Material Scaffold bar — no navigation framework (D-56).
 */
@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(AppTab.Timer) }

    // F-5: Back on the history tab returns to the timer tab instead of
    // exiting the app while a session is running.
    BackHandler(enabled = tab == AppTab.History) {
        tab = AppTab.Timer
    }

    val backdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberLayerBackdrop { drawContent() }
    } else {
        null
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (backdrop != null) {
                // The recorded layer contains ONLY the ambient gradient — glass
                // surfaces sample it from anywhere in the layout without the
                // self-referencing render recursion that crashes libhwui when
                // they sit inside the recorded subtree.
                Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    AmbientBackground(modifier = Modifier.matchParentSize())
                }
            } else {
                AmbientBackground(modifier = Modifier.matchParentSize())
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = 132.dp),
            ) {
                when (tab) {
                    AppTab.Timer -> TimerScreen()
                    AppTab.History -> HistoryPlaceholder()
                }
            }

            GlassNavPill(
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            )
        }
    }
}

/**
 * Floating glass bottom navigation (v1.1): two items in one glass pill;
 * the selected item is an ink pill for contrast.
 */
@Composable
private fun GlassNavPill(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier,
        surfaceAlpha = 0.38f,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NavItem(
                iconRes = R.drawable.ic_tab_timer,
                label = stringResource(R.string.tab_timer),
                selected = selected == AppTab.Timer,
                onClick = { onSelect(AppTab.Timer) },
            )
            NavItem(
                iconRes = R.drawable.ic_tab_history,
                label = stringResource(R.string.tab_history),
                selected = selected == AppTab.History,
                onClick = { onSelect(AppTab.History) },
            )
        }
    }
}

@Composable
private fun NavItem(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val content: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (selected) FlowtimerColors.PureWhite else FlowtimerColors.InkMuted,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = FlowtimerTypography.smallLabel,
                color = if (selected) FlowtimerColors.PureWhite else FlowtimerColors.InkMuted,
            )
        }
    }
    if (selected) {
        Surface(
            shape = FlowtimerRadius.pill,
            color = FlowtimerColors.Ink,
            modifier = Modifier.clickable(onClick = onClick),
        ) {
            content()
        }
    } else {
        Box(modifier = Modifier.clickable(onClick = onClick)) {
            content()
        }
    }
}
