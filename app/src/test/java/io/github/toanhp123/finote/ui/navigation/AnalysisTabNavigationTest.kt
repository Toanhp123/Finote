package io.github.toanhp123.finote.ui.navigation

import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.ui.analysis.AnalysisSection
import io.github.toanhp123.finote.ui.analysis.AnalysisViewModel
import io.github.toanhp123.finote.ui.analysis.AnalysisViewModelTestBase
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException
import androidx.lifecycle.viewmodel.compose.viewModel as storedViewModel

private const val SETTLE_ROUNDS = 3

/**
 * Reports across tab switches, hosted as FinoteNavHost hosts it: the same decorators, [selectTab] and the real
 * [analysisEntry]. FinoteNavHost itself needs Hilt for every page, so it is not hosted here.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class AnalysisTabNavigationTest : AnalysisViewModelTestBase() {
    @get:Rule
    val rule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val backStack = mutableStateListOf<NavKey>(Overview)
    private val listed = FakeCategoryRepository()
    private val created = mutableListOf<AnalysisViewModel>()
    private lateinit var back: OnBackPressedDispatcher

    private fun showHost() {
        rule.setContent {
            FinoteTheme {
                val activityOwner = checkNotNull(LocalViewModelStoreOwner.current)
                back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                val snackbarState = rememberFinoteSnackbarState()
                FinoteScaffold(snackbarState = snackbarState, bottomBar = {}) {
                    NavDisplay(
                        backStack = backStack,
                        onBack = { backStack.removeLastOrNull() },
                        entryDecorators =
                            listOf(
                                rememberSaveableStateHolderNavEntryDecorator(),
                                rememberViewModelStoreNavEntryDecorator(),
                            ),
                        entryProvider =
                            entryProvider<NavKey> {
                                entry<Overview> { Text("overview") }
                                entry<Transactions> { Text("list") }
                                analysisEntry(backStack, snackbarState, PaddingValues()) {
                                    storedViewModel(viewModelStoreOwner = activityOwner) {
                                        viewModel(listedCategories = listed).also { created += it }
                                    }
                                }
                            },
                    )
                }
            }
        }
        settle()
    }

    // The ViewModel runs on the test Main dispatcher, the composition on the rule's clock: each feeds the other.
    private fun settle() {
        repeat(SETTLE_ROUNDS) {
            mainRule.dispatcher.scheduler.advanceUntilIdle()
            rule.waitForIdle()
        }
    }

    private fun pick(tab: NavKey) {
        rule.runOnIdle { selectTab(backStack, tab) }
        settle()
    }

    private fun text(id: Int) = context.getString(id)

    private fun pickOctoberCashFlow() {
        pick(Analysis)
        rule.onNodeWithContentDescription(text(R.string.overview_month_prev_cd)).performClick()
        settle()
        rule.onNodeWithText(text(R.string.analysis_section_cash_flow)).performClick()
        settle()
    }

    private fun assertOctoberCashFlow() {
        val locale = context.resources.configuration.locales[0]
        rule.onNodeWithText(formatMonthYear(october, locale)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.analysis_section_cash_flow)).assertIsSelected()
        assertEquals(
            october,
            created
                .last()
                .state.value.month,
        )
        assertEquals(
            AnalysisSection.CASH_FLOW,
            created
                .last()
                .state.value.section,
        )
    }

    @Test
    fun `the picked month and section survive another tab`() {
        showHost()
        assertTrue("no ViewModel before Reports is opened", created.isEmpty())
        pickOctoberCashFlow()

        pick(Transactions)
        rule.onNodeWithText("list").assertIsDisplayed()
        pick(Analysis)

        assertOctoberCashFlow()
        assertEquals(1, created.size)
    }

    @Test
    fun `Back goes to Overview, and the picked month and section survive it`() {
        showHost()
        pickOctoberCashFlow()

        rule.runOnIdle { back.onBackPressed() }
        settle()
        assertEquals(listOf<NavKey>(Overview), backStack.toList())
        rule.onNodeWithText("overview").assertIsDisplayed()
        pick(Analysis)

        assertOctoberCashFlow()
        assertEquals(1, created.size)
    }

    @Test
    fun `a failure on another tab shows nothing there, and coming back reloads`() {
        showHost()
        pick(Analysis)
        pick(Transactions)

        listed.failObserve = StorageException(IOException("disk"))
        listed.notifyChanged()
        settle()
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()

        // Only Resumed starts the ended chain again: nothing else is tapped.
        listed.failObserve = null
        listed.stored["cat-1"] = testCategory("cat-1")
        pick(Analysis)

        // The LoadFailed that waited for this return is stale: the reload is good.
        rule.onNodeWithText(text(R.string.load_error)).assertDoesNotExist()
        assertEquals(
            setOf("cat-1"),
            created
                .last()
                .state.value.categoriesById.keys,
        )
    }
}
