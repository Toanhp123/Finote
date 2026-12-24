package io.github.toanhp123.finote.ui.settings.accountactions

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The route over the real view model: what it says, and what it does with the menu request and the two buttons. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h900dp")
class AccountActionsRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val fixture = ActionsFixture()
    private val menuChanges = mutableListOf<AccountMenuRequest?>()
    private val opened = mutableListOf<String>()
    private var menu by mutableStateOf<AccountMenuRequest?>(null)
    private lateinit var source: MenuSource

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private fun show(viewModel: AccountActionsViewModel) {
        rule.setContent {
            FinoteTheme {
                val snackbarState = rememberFinoteSnackbarState()
                FinoteModalHost {
                    FinoteScaffold(snackbarState = snackbarState) {
                        source = rememberMenuSource("Row")
                        Box(Modifier.size(48.dp).menuSource(source))
                        AccountActionsRoute(
                            viewModel = viewModel,
                            menu = menu,
                            onMenuChange = { request ->
                                menuChanges += request
                                menu = request
                            },
                            snackbarState = snackbarState,
                            onOpenEditor = { id -> opened += "editor $id" },
                            onOpenTransactions = { id -> opened += "transactions $id" },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun send(
        viewModel: AccountActionsViewModel,
        intent: AccountActionsIntent,
    ) {
        rule.runOnUiThread { viewModel.onIntent(intent) }
        rule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "vi-w360dp-h900dp")
    fun `archiving the primary account shows both sentences`() {
        val viewModel = fixture.viewModel(bank("a").copy(isPrimary = true), bank("b"), bank("c"))
        show(viewModel)

        send(viewModel, AccountActionsIntent.ActionPicked("b", AccountAction.ARCHIVE))
        // Without a star lost only the first sentence shows.
        rule.onNodeWithText("Đã lưu trữ b").assertExists()

        rule.mainClock.advanceTimeBy(SNACKBAR_MILLIS)
        send(viewModel, AccountActionsIntent.ActionPicked("a", AccountAction.ARCHIVE))
        rule.onNodeWithText("Đã lưu trữ a. Hiện chưa có tài khoản chính.").assertExists()
    }

    @Test
    fun `a failed first read drops the menu and shows the load error`() {
        fixture.repo.observeFailure = storageFailure()
        val viewModel = fixture.viewModel(bank("a"))
        show(viewModel)
        rule.runOnUiThread { menu = AccountMenuRequest("a", source) }

        send(viewModel, AccountActionsIntent.MenuRequested("a"))

        assertEquals(listOf<AccountMenuRequest?>(null), menuChanges)
        rule.onNodeWithText(text(R.string.load_error)).assertExists()
    }

    @Test
    fun `a refused delete shows its reason`() {
        fixture.repo.liveCounts["a"] = 1
        val viewModel = fixture.viewModel(bank("a"), bank("b"))
        show(viewModel)
        send(viewModel, AccountActionsIntent.ActionPicked("a", AccountAction.DELETE))

        rule.onNodeWithText(text(R.string.action_delete)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.account_error_has_transactions)).assertExists()
    }

    @Test
    fun `the sheet buttons open the editor and the transactions`() {
        val viewModel = fixture.viewModel(bank("a"))
        show(viewModel)

        send(viewModel, AccountActionsIntent.Opened("a"))
        rule.onNodeWithText(text(R.string.account_menu_view_transactions)).performClick()
        rule.waitForIdle()
        send(viewModel, AccountActionsIntent.Opened("a"))
        rule.onNodeWithText(text(R.string.action_edit)).performClick()
        rule.waitForIdle()

        assertEquals(listOf("transactions a", "editor a"), opened)
    }

    private companion object {
        /** Past a message without an action. */
        const val SNACKBAR_MILLIS = 15_000L
    }
}
