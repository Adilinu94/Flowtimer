package com.flowtimer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Breakpoint for the large-screen layout — Material's "medium" window class.
 * The app targets API 37, where the orientation/resizability opt-out is gone,
 * so a foldable or tablet *will* run this app at ≥ 600 dp whether it wants to
 * or not (design/V4-UMBAU.md §1.1).
 */
const val WIDE_LAYOUT_MIN_WIDTH_DP = 600

/**
 * True on a large screen.
 *
 * Reads the *window* width, not the display width: with the API 37 resizability
 * rules a tablet in split-screen gives the app a narrow window, and a
 * display-based check would keep the rail layout on a strip that has no room
 * for it. A live read also means unfolding or dragging the divider switches the
 * layout in place, without an activity restart.
 */
@Composable
fun rememberIsWideLayout(): Boolean {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    return with(density) {
        windowInfo.containerSize.width.toDp() >= WIDE_LAYOUT_MIN_WIDTH_DP.dp
    }
}

/**
 * Vertical navigation for large screens. The bottom bar is a thumb-reach
 * solution: on a tablet it is simultaneously too far from where the content is
 * and wastes a full row of vertical space that the list actually needs.
 *
 * Same item anatomy and same selection as the bottom pill — only the axis
 * changes, so the two layouts cannot drift apart visually. Icon-only here
 * as well: the tab names did not fit their column, and a vertical rail
 * gains nothing from a text line that the glyph already carries.
 */
@Composable
fun FlowtimerNavRail(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier,
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.38f,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = FlowtimerSpacing.sm,
                vertical = FlowtimerSpacing.md,
            ),
            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RailItem(R.drawable.ic_tab_home, stringResource(R.string.tab_home), selected == AppTab.Home) {
                onSelect(AppTab.Home)
            }
            RailItem(R.drawable.ic_tab_exercises, stringResource(R.string.tab_exercises), selected == AppTab.Exercises) {
                onSelect(AppTab.Exercises)
            }
            RailItem(R.drawable.ic_tab_build, stringResource(R.string.tab_build), selected == AppTab.Build) {
                onSelect(AppTab.Build)
            }
            RailItem(R.drawable.ic_tab_progress, stringResource(R.string.tab_progress), selected == AppTab.Progress) {
                onSelect(AppTab.Progress)
            }
        }
    }
}

@Composable
private fun RailItem(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(FlowtimerSize.navRailItemWidth)
            .heightIn(min = FlowtimerSize.touchTarget)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            // The name is no longer written under the icon, so it has to live
            // on the focusable node itself — a content description on the
            // icon would leave the tab announced without a name.
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // Same white dot as the bottom bar, so the two nav layouts cannot
        // drift apart visually.
        Box(
            modifier = Modifier
                .size(FlowtimerSize.navIndicator)
                .clip(FlowtimerRadius.pill)
                .background(if (selected) FlowtimerColors.TextDisplay else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                // The label is already on the selectable node above; a second
                // one here would make every tab read itself out twice.
                contentDescription = null,
                tint = if (selected) {
                    if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
                } else FlowtimerColors.TextSecondary,
                modifier = Modifier.size(FlowtimerSize.navIcon),
            )
        }
    }
}

/**
 * Right-hand pane of the master-detail layout before anything is selected.
 * Without it the pane would be a blank rectangle that reads as a rendering bug.
 */
@Composable
fun DetailPanePlaceholder(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = FlowtimerTypography.bodyStrong,
            color = FlowtimerColors.TextSecondary,
            modifier = Modifier.padding(PaddingValues(FlowtimerSpacing.xl)),
        )
    }
}
