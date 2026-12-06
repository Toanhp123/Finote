package io.github.toanhp123.finote.ui.cashentry

import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.withCreationCallback
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

// Translucent host so the sheet floats over whatever app the user was in.
@AndroidEntryPoint
class CashEntryActivity : AppCompatActivity() {
    // This host only adds: editing runs in the main window, as a nav entry.
    private val viewModel: CashEntryViewModel by viewModels(
        extrasProducer = {
            defaultViewModelCreationExtras.withCreationCallback<CashEntryViewModel.Factory> { it.create(null) }
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The sheet animates itself, so the window close animation would only slow the exit. Before API 34 the
        // theme's null windowAnimationStyle is all there is: overridePendingTransition is deprecated (warnings fail).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        setContent {
            FinoteTheme {
                FinoteModalHost {
                    CashEntryRoute(viewModel, onClose = ::finish)
                }
            }
        }
    }
}
