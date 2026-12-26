package io.github.toanhp123.finote

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.toanhp123.finote.automation.FinoteNotificationListener
import io.github.toanhp123.finote.domain.common.ToolsEnabled
import io.github.toanhp123.finote.domain.notification.port.SettleScheduler
import io.github.toanhp123.finote.domain.setup.repository.SetupRepository
import io.github.toanhp123.finote.domain.setup.usecase.ObserveAmountsHiddenUseCase
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.isNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.notification.EXTRA_OPEN_TAB
import io.github.toanhp123.finote.ui.common.notification.OpenTabRequest
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.navigation.FinoteNavHost
import io.github.toanhp123.finote.work.BalanceRefresher
import io.github.toanhp123.finote.work.WorkTrashPurgeScheduler
import kotlinx.coroutines.launch
import javax.inject.Inject

// AppCompatActivity: per-app language below API 33 and FragmentActivity for BiometricPrompt.
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject
    lateinit var setupRepository: SetupRepository

    @Inject
    lateinit var observeAmountsHidden: ObserveAmountsHiddenUseCase

    @Inject
    lateinit var settleScheduler: SettleScheduler

    @Inject
    lateinit var balanceRefresher: BalanceRefresher

    @Inject
    lateinit var trashPurgeScheduler: WorkTrashPurgeScheduler

    @Inject
    @field:ToolsEnabled
    @JvmField
    var isToolsEnabled: Boolean = false

    // A new instance for each tap on an alert; the nav host reacts to the change.
    private var openTabRequest by mutableStateOf<OpenTabRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A recreated activity must not jump to the tab again.
        if (savedInstanceState == null) consumeOpenTab(intent)
        settleScheduler.settleNow()
        trashPurgeScheduler.enable()
        // STARTED, not once: an app kept in Recents must catch up, and the day can change while it is on screen.
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { balanceRefresher.run() } }
        if (isNotificationListenerEnabled(this)) FinoteNotificationListener.rebindIfDisconnected(this)
        val amountsHidden = observeAmountsHidden()
        setContent {
            // A StateFlow: the first frame already has the stored choice, so an amount never flashes.
            val isAmountsHidden by amountsHidden.collectAsStateWithLifecycle()
            FinoteTheme {
                // Outside the host: sheets, dialogs and the lifted menu row compose at the host.
                CompositionLocalProvider(LocalAmountsHidden provides isAmountsHidden) {
                    FinoteModalHost {
                        FinoteNavHost(
                            shouldStartAtSetup = !setupRepository.isSetupDone(),
                            isToolsEnabled = isToolsEnabled,
                            openTabRequest = openTabRequest,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        consumeOpenTab(intent)
    }

    private fun consumeOpenTab(intent: Intent) {
        // Any app can send the extra: openTabFromAlert acts on the targets it knows and on nothing else.
        intent.getStringExtra(EXTRA_OPEN_TAB)?.let { openTabRequest = OpenTabRequest(it) }
        intent.removeExtra(EXTRA_OPEN_TAB)
    }
}
