package de.ericjohnde.jahresplaner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import de.ericjohnde.jahresplaner.ui.SettingsScreen
import de.ericjohnde.jahresplaner.ui.YearRoute
import de.ericjohnde.jahresplaner.ui.YearViewModel
import de.ericjohnde.jahresplaner.ui.theme.JahresplanerTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JahresplanerTheme {
                val viewModel: YearViewModel = viewModel()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                if (showSettings) {
                    val state by viewModel.ui.collectAsStateWithLifecycle()
                    BackHandler { showSettings = false }
                    SettingsScreen(
                        state = state,
                        onBack = { showSettings = false },
                        onState = viewModel::setState,
                        onPartTime = viewModel::setPartTimeOff,
                        onEntitlement = viewModel::setEntitlement,
                        onCarryover = viewModel::setCarryover,
                    )
                } else {
                    YearRoute(viewModel, onOpenSettings = { showSettings = true })
                }
            }
        }
    }
}
