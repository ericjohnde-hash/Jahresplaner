package de.ericjohnde.jahresplaner

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.ericjohnde.jahresplaner.core.MojouHtmlParser
import de.ericjohnde.jahresplaner.ui.BridgesScreen
import de.ericjohnde.jahresplaner.ui.JournalScreen
import de.ericjohnde.jahresplaner.ui.SettingsScreen
import de.ericjohnde.jahresplaner.ui.YearRoute
import de.ericjohnde.jahresplaner.ui.YearViewModel
import de.ericjohnde.jahresplaner.ui.theme.JahresplanerTheme

class MainActivity : ComponentActivity() {
    private val incomingIntent = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingIntent.value = intent
        enableEdgeToEdge()
        setContent {
            JahresplanerTheme {
                val viewModel: YearViewModel = viewModel()
                var page by rememberSaveable { mutableStateOf("year") }
                val state by viewModel.ui.collectAsStateWithLifecycle()
                val pending by incomingIntent
                LaunchedEffect(pending) {
                    val current = pending ?: return@LaunchedEffect
                    consumeImport(current, viewModel)
                    incomingIntent.value = null
                }
                val importPicker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    uri?.let(viewModel::importFromUri)
                }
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
                            onOvertimePayoutEnabled = viewModel::setOvertimePayoutEnabled,
                            onOvertimePayoutDates = viewModel::setOvertimePayoutDates,
                            onImportFile = {
                                importPicker.launch(
                                    arrayOf(
                                        "text/html",
                                        "text/plain",
                                        "application/xhtml+xml",
                                        "application/octet-stream",
                                    ),
                                )
                            },
                            onOpenJournal = { page = "journal" },
                            onDismissImportMessage = viewModel::clearImportMessage,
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
                    "journal" -> {
                        BackHandler { page = "year" }
                        JournalScreen(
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
                        onOpenJournal = { page = "journal" },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntent.value = intent
    }

    private fun consumeImport(intent: Intent, viewModel: YearViewModel) {
        val html = sharedHtml(intent)
        val uri = sharedUri(intent)
        when {
            html != null -> viewModel.importHtml(html)
            uri != null -> viewModel.importFromUri(uri)
            else -> return
        }
        intent.action = Intent.ACTION_MAIN
        intent.data = null
        intent.removeExtra(Intent.EXTRA_STREAM)
        intent.removeExtra(Intent.EXTRA_TEXT)
    }

    private fun sharedHtml(intent: Intent): String? {
        if (intent.action != Intent.ACTION_SEND) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return text.takeIf { MojouHtmlParser.isMojou(it) }
    }

    private fun sharedUri(intent: Intent): Uri? {
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> streamExtra(intent)
            else -> null
        }
    }

    private fun streamExtra(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}
