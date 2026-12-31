package com.mystock.app.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.ui.UiHelpers
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(vm: MyStockViewModel) {
    val context = LocalContext.current

    val createJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            vm.exportSnapshotJson { json ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    vm.showMessage(context.getString(R.string.settings_saved))
                }.onFailure { vm.showMessage(context.getString(R.string.error_generic)) }
            }
        }
    }
    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            vm.exportInventoryCsv { csv ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                    vm.showMessage(context.getString(R.string.settings_saved))
                }.onFailure { vm.showMessage(context.getString(R.string.error_generic)) }
            }
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            if (content.isNullOrBlank()) {
                vm.showMessage(context.getString(R.string.backup_import_error))
            } else {
                vm.requestPin(context.getString(R.string.backup_pin_required)) {
                    vm.importSnapshotJson(content) { result ->
                        when (result) {
                            is com.mystock.app.data.repository.BackupImportResult.Success ->
                                vm.showMessage(context.getString(R.string.backup_import_success))
                            is com.mystock.app.data.repository.BackupImportResult.Failure ->
                                vm.showMessage(context.getString(R.string.backup_import_error))
                        }
                    }
                }
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.backup_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.backup_schema_note), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)

            MyStockCard {
                PrimaryButton(stringResource(R.string.backup_export_json), onClick = {
                    createJson.launch("mystock_backup.json")
                })
                Spacer(Modifier.height(8.dp))
                SecondaryButton(stringResource(R.string.backup_export_csv), onClick = {
                    createCsv.launch("mystock_inventory.csv")
                })
            }
            MyStockCard {
                PrimaryButton(stringResource(R.string.backup_restore), onClick = {
                    openBackup.launch(arrayOf("application/json", "text/plain", "*/*"))
                })
            }
            MyStockCard {
                SecondaryButton(stringResource(R.string.backup_share), onClick = {
                    vm.exportSnapshotJson { json ->
                        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                        val file = File(dir, "mystock_backup.json")
                        file.writeText(json)
                        UiHelpers.shareFile(context, file, "application/json")
                    }
                })
                Spacer(Modifier.height(8.dp))
                SecondaryButton(stringResource(R.string.backup_local), onClick = {
                    vm.createLocalBackup { vm.showMessage(context.getString(R.string.backup_local_saved)) }
                })
            }
            MyStockCard {
                Text(stringResource(R.string.backup_cloud_sync), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.backup_cloud_not_configured), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
