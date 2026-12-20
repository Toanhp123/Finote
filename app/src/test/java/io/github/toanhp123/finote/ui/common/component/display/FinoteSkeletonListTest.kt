package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteSkeletonListTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `skeleton list draws five rows by default`() {
        rule.setContent { FinoteTheme { FinoteSkeletonList(SIDE_PADDING) } }

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(5)
    }

    @Test
    fun `skeleton list draws the given row count`() {
        rule.setContent { FinoteTheme { FinoteSkeletonList(SIDE_PADDING, rows = 3) } }

        rule.onAllNodesWithTag(SKELETON_TAG).assertCountEquals(3)
    }

    // A skeleton stands in for its own list: it takes that list's side padding, not one of its own.
    @Test
    fun `skeleton list takes the side padding it is given`() {
        rule.setContent { FinoteTheme { FinoteSkeletonList(PaddingValues(horizontal = 24.dp)) } }

        rule.onAllNodesWithTag(SKELETON_TAG).onFirst().assertLeftPositionInRootIsEqualTo(24.dp)
    }
}

private val SIDE_PADDING = PaddingValues(horizontal = 16.dp)
