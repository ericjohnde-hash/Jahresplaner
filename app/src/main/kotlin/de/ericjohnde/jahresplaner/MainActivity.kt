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
import de.ericjohnde.jahresplaner.ui.BridgesScreen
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
                var page by rememberSaveable { mutableStateOf("year") }
                val state by viewModel.ui.collectAsStateWithLifecycle()
                when (page) {
                    "settings" -> {
                        BackHandler { page = "year" }
                        SettingsScreen(
                            state = state,
                            onBack = { page = "year" },
                            onState = viewModel::setState,
                            onPartTime = viewModel::setPartTimeOff,
                            onEntitlement = viewModel::setEntitlement,
                            onCarryover = viewModel::setCarryover,
                            onFlexHours = viewModel::setFlexHours,
                            onFlexHoursPerDay = viewModel::setFlexHoursPerDay,
                            onSchoolInLuxembourg = viewModel::setSchoolInLuxembourg,
                            onBankHolidays = viewModel::setBankHolidays,
                            onBridgeFreeDays = viewModel::setBridgeFreeDays,
                            onPurchaseStart = viewModel::setPurchaseStart,
                            onPurchaseDays = viewModel::setPurchaseDays,
                            onHomeOfficeWeekdays = viewModel::setHomeOfficeWeekdays,
                            onOutsideQuota = viewModel::setOutsideQuota,
                            onCarryoverDeadline = viewModel::setCarryoverDeadline,
                        )
                    }
                    "bridges" -> {
                        BackHandler { page = "year" }
                        BridgesScreen(
                            state = state,
                            onBack = { page = "year" },
                            onOpenDay = { date ->
                                viewModel.focus(date)
                                page = "year"
                            },
                        )
                    }
                    else -> YearRoute(
                        viewModel,
                        onOpenSettings = { page = "settings" },
                        onOpenBridges = { page = "bridges" },
                    )
                }
            }
        }
    }
}
