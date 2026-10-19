package com.flowtimer.app.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerTheme
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The bottom nav is icon-only (Phase 17): the German tab names did not fit
 * their column in the label role and were cut off mid-word. The name
 * therefore has to survive as an accessibility label — otherwise the tab
 * becomes an anonymous button for TalkBack.
 *
 * This test reads the *merged* semantics of each tab, i.e. exactly what an
 * assistive technology announces when it focuses the tab.
 */
@RunWith(RobolectricTestRunner::class)
class NavItemSemanticsTest {

    @get:Rule
    val compose = createComposeRule()

    private fun renderTab(selected: Boolean, onClick: () -> Unit = {}) {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                NavItem(
                    iconRes = R.drawable.ic_tab_home,
                    label = "Heute",
                    selected = selected,
                    onClick = onClick,
                )
            }
        }
    }

    @Test
    fun `the icon-only tab still announces its name`() {
        renderTab(selected = false)
        val node = compose.onNodeWithContentDescription("Heute").fetchSemanticsNode()
        assertNotNull(
            "the tab must carry a content description, otherwise it is an anonymous button",
            node.config.getOrNull(SemanticsProperties.ContentDescription),
        )
    }

    @Test
    fun `the selected tab is announced as selected and keeps its click action`() {
        var clicked = false
        renderTab(selected = true, onClick = { clicked = true })
        val node = compose.onNodeWithContentDescription("Heute").fetchSemanticsNode()
        assertTrue(
            "the selected tab must announce its selected state",
            node.config.getOrNull(SemanticsProperties.Selected) == true,
        )
        assertNotNull(
            "the tab must stay clickable",
            node.config.getOrNull(SemanticsActions.OnClick),
        )
        compose.onNodeWithContentDescription("Heute").performClick()
        assertTrue("the click handler must fire", clicked)
    }

    @Test
    fun `no visible tab name is drawn next to the icon`() {
        renderTab(selected = false)
        // The name lives in the semantics only — a visible text node would
        // mean the old label is still there (and would clip again).
        compose.onAllNodesWithText("HEUTE").assertCountEquals(0)
    }
}
