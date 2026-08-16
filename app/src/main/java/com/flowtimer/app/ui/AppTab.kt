package com.flowtimer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.flowtimer.app.R
import com.flowtimer.app.ui.components.HistoryPlaceholder
import com.flowtimer.app.ui.theme.AmbientBackground
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.timer.TimerScreen

enum class AppTab { Timer, History }

/**
 * App skeleton (D-56): state-based bottom navigation with the two tabs
 * Timer and Verlauf — no navigation framework. Colors come entirely from
 * the KitLightColors scheme (surfaceContainer / secondaryContainer);
 * the NavigationBar gets no per-item overrides.
 */
@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(AppTab.Timer) }

    // F-5: Back on the history tab returns to the timer tab instead of
    // exiting the app while a session is running.
    BackHandler(enabled = tab == AppTab.History) {
        tab = AppTab.Timer
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // v1.1 ambient gradient behind the whole app — Scaffold and nav bar
        // draw transparent so the lime → white → blue field shows through.
        AmbientBackground(modifier = Modifier.matchParentSize())

        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(containerColor = Color.Transparent) {
                NavigationBarItem(
                    selected = tab == AppTab.Timer,
                    onClick = { tab = AppTab.Timer },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_tab_timer),
                            contentDescription = null,
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.tab_timer),
                            style = FlowtimerTypography.smallLabel,
                        )
                    },
                )
                NavigationBarItem(
                    selected = tab == AppTab.History,
                    onClick = { tab = AppTab.History },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_tab_history),
                            contentDescription = null,
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.tab_history),
                            style = FlowtimerTypography.smallLabel,
                        )
                    },
                )
            }
        },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (tab) {
                    AppTab.Timer -> TimerScreen()
                    AppTab.History -> HistoryPlaceholder()
                }
            }
        }
    }
}
