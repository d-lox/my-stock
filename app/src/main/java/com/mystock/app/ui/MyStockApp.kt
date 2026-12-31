package com.mystock.app.ui

import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.mystock.app.R
import com.mystock.app.data.repository.BackupImportResult
import com.mystock.app.ui.components.PinPromptDialog
import com.mystock.app.ui.navigation.AppRoute
import com.mystock.app.ui.navigation.MainTab
import com.mystock.app.ui.screens.*
import com.mystock.app.ui.theme.MyStockTheme
import com.mystock.app.viewmodel.MyStockViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyStockApp(vm: MyStockViewModel, crashReport: String? = null) {
    if (crashReport != null) {
        CrashReportScreen(crashReport)
        return
    }
    val theme by vm.themeMode.collectAsState()
    val stack by vm.navStack.collectAsState()
    val route = stack.lastOrNull() ?: AppRoute.Language
    val pinChallenge by vm.pinChallenge.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        launch { vm.messages.collect { snackbarHostState.showSnackbar(it) } }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                vm.importSnapshotJson(content) { result ->
                    when (result) {
                        is BackupImportResult.Success -> {
                            vm.finishOnboarding()
                            vm.resetTo(AppRoute.Home)
                            vm.showMessage(context.getString(R.string.backup_import_success))
                        }
                        is BackupImportResult.Failure ->
                            vm.showMessage(context.getString(R.string.backup_import_error))
                    }
                }
            }
        }
    }

    MyStockTheme(theme) {
        val showBottomBar = route in setOf(
            AppRoute.Home, AppRoute.Inventory, AppRoute.Money, AppRoute.Dues, AppRoute.Settings
        )
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        val tabs = listOf(
                            Triple(MainTab.HOME, Icons.Default.Home, R.string.nav_home),
                            Triple(MainTab.INVENTORY, Icons.Default.Inventory2, R.string.nav_inventory),
                            Triple(MainTab.MONEY, Icons.Default.AccountBalanceWallet, R.string.nav_money),
                            Triple(MainTab.DUES, Icons.Default.PriceCheck, R.string.nav_dues),
                            Triple(MainTab.MENU, Icons.Default.Menu, R.string.nav_menu)
                        )
                        tabs.forEach { (tab, icon, labelRes) ->
                            NavigationBarItem(
                                selected = route == tab.route,
                                onClick = { vm.resetTo(tab.route) },
                                icon = { Icon(icon, contentDescription = stringResource(labelRes)) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.padding(padding)
            ) {
                when (route) {
                    AppRoute.Language -> LanguageScreen(vm)
                    AppRoute.AccountSetup -> AccountSetupScreen(vm, onRestoreBackup = {
                        restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    })
                    AppRoute.BusinessSetup -> BusinessSetupScreen(vm)
                    AppRoute.LocationSetup -> LocationSetupScreen(vm)
                    AppRoute.Home -> HomeScreen(vm)
                    AppRoute.Inventory -> InventoryScreen(vm)
                    is AppRoute.ProductEditor -> ProductEditorScreen(
                        vm, route.productId, route.barcode, route.qrPayload
                    )
                    is AppRoute.StockAdjust -> StockAdjustScreen(vm, route.productId, route.locationId, route.rolledState)
                    is AppRoute.Transfer -> TransferScreen(vm, route.productId, route.fromLocationId)
                    AppRoute.Scanner -> ScannerScreen(vm)
                    AppRoute.AuditLog -> AuditLogScreen(vm)
                    AppRoute.Backup -> BackupScreen(vm)
                    AppRoute.Profile -> ShopProfileScreen(vm)
                    AppRoute.Money -> MoneyScreen(vm)
                    AppRoute.Dues -> DuesScreen(vm)
                    AppRoute.Settings -> SettingsScreen(vm)
                    AppRoute.LocationsManager -> LocationsManagerScreen(vm)
                    AppRoute.ComingSoon -> ComingSoonScreen(vm)
                    AppRoute.ChangePin -> ChangePinScreen(vm)
                }
            }
        }

        pinChallenge?.let { challenge ->
            PinPromptDialog(
                description = challenge.description,
                onDismiss = { vm.dismissPinChallenge() },
                onVerify = { pin, result ->
                    vm.verifyPinAsync(pin) { valid -> result(valid) }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CrashReportScreen(report: String) {
    val context = LocalContext.current
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.crash_title)) }) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.crash_desc), style = MaterialTheme.typography.bodyMedium)
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(report, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
            Button(
                onClick = { UiHelpers.shareText(context, "MyStock error report", report) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.crash_share)) }
        }
    }
}
