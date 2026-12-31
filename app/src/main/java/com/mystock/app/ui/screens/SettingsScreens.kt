package com.mystock.app.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mystock.app.BuildConfig
import com.mystock.app.R
import com.mystock.app.core.CoreBridge
import com.mystock.app.core.SecurityUtils
import com.mystock.app.data.db.LocationEntity
import com.mystock.app.data.model.ThemeMode
import com.mystock.app.ui.components.*
import com.mystock.app.ui.navigation.AppRoute
import com.mystock.app.viewmodel.MyStockViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val lang by vm.language.collectAsState()
    val theme by vm.themeMode.collectAsState()
    val deadDays by vm.deadStockDays.collectAsState()
    var deadDaysInput by remember(deadDays) { mutableStateOf(deadDays.toString()) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)

        MyStockCard {
            SectionTitle(stringResource(R.string.settings_language))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPill(stringResource(R.string.language_hindi), lang == "hi", { vm.setLanguage("hi") })
                FilterPill(stringResource(R.string.language_english), lang == "en", { vm.setLanguage("en") })
            }
        }
        MyStockCard {
            SectionTitle(stringResource(R.string.settings_theme))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPill(stringResource(R.string.theme_system), theme == ThemeMode.SYSTEM, { vm.setThemeMode(ThemeMode.SYSTEM) })
                FilterPill(stringResource(R.string.theme_light), theme == ThemeMode.LIGHT, { vm.setThemeMode(ThemeMode.LIGHT) })
                FilterPill(stringResource(R.string.theme_dark), theme == ThemeMode.DARK, { vm.setThemeMode(ThemeMode.DARK) })
            }
        }
        MyStockCard {
            MyStockTextField(deadDaysInput, { deadDaysInput = it.filter { c -> c.isDigit() } },
                stringResource(R.string.settings_default_dead_days), keyboardType = KeyboardType.Number)
            SecondaryButton(stringResource(R.string.save), onClick = {
                val days = deadDaysInput.toIntOrNull() ?: 60
                vm.setDeadStockDays(days)
                vm.showMessage(context.getString(R.string.settings_saved))
            })
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.settings_currency_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Engine: ${CoreBridge.engineLabel}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MyStockCard {
            SettingsRow(stringResource(R.string.settings_change_pin)) { vm.navigate(AppRoute.ChangePin) }
            HairlineDivider()
            SettingsRow(stringResource(R.string.settings_manage_locations)) { vm.navigate(AppRoute.LocationsManager) }
            HairlineDivider()
            SettingsRow(stringResource(R.string.settings_business_details)) { vm.navigate(AppRoute.Profile) }
            HairlineDivider()
            SettingsRow(stringResource(R.string.settings_backup_restore)) { vm.navigate(AppRoute.Backup) }
            HairlineDivider()
            SettingsRow(stringResource(R.string.settings_audit_log)) { vm.navigate(AppRoute.AuditLog) }
            HairlineDivider()
            SettingsRow(stringResource(R.string.settings_coming_soon)) { vm.navigate(AppRoute.ComingSoon) }
        }
        MyStockCard {
            Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.brand_tagline), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsRow(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationsManagerScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val saved by vm.locations.collectAsState()
    var locations by remember(saved) { mutableStateOf(saved) }
    var newName by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf("SHOP") }
    var renaming by remember { mutableStateOf<LocationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    LaunchedEffect(saved) { locations = saved }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.locations_manage_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPill(stringResource(R.string.locations_add_shop), newType == "SHOP", { newType = "SHOP" })
                FilterPill(stringResource(R.string.locations_add_godown), newType == "GODOWN", { newType = "GODOWN" })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MyStockTextField(newName, { newName = it }, stringResource(R.string.location_name_hint), modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (newName.isNotBlank()) {
                        locations = locations + LocationEntity(UUID.randomUUID().toString(), "", newName.trim(), newType, locations.size, true)
                        newName = ""
                    }
                }, modifier = Modifier.height(56.dp)) { Text(stringResource(R.string.add)) }
            }
            locations.forEachIndexed { index, loc ->
                MyStockCard {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loc.name, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(if (loc.type == "SHOP") R.string.shop_label else R.string.godown_label),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Switch(checked = loc.isActive, onCheckedChange = { active ->
                                    locations = locations.mapIndexed { i, l -> if (i == index) l.copy(isActive = active) else l }
                                })
                                Text(stringResource(if (loc.isActive) R.string.locations_active else R.string.locations_inactive),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        TextButton(onClick = { renaming = loc; renameText = loc.name }) { Text(stringResource(R.string.edit)) }
                        TextButton(onClick = { if (index > 0) locations = swap(locations, index, index - 1) }) { Text("↑") }
                        TextButton(onClick = { if (index < locations.lastIndex) locations = swap(locations, index, index + 1) }) { Text("↓") }
                        TextButton(onClick = { locations = locations.filterIndexed { i, _ -> i != index } }) { Text(stringResource(R.string.remove_location)) }
                    }
                }
            }
            PrimaryButton(stringResource(R.string.save), onClick = {
                if (locations.any { it.isActive }) {
                    vm.saveLocations(locations.mapIndexed { i, l -> l.copy(businessId = vm.businessId.value, sortOrder = i) }) {
                        vm.showMessage(context.getString(R.string.settings_saved))
                        vm.back()
                    }
                } else {
                    vm.showMessage(context.getString(R.string.location_at_least_one))
                }
            })
        }
    }

    renaming?.let { loc ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.edit)) },
            text = { MyStockTextField(renameText, { renameText = it }, stringResource(R.string.location_name_hint)) },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) {
                        locations = locations.map { if (it.id == loc.id) it.copy(name = renameText.trim()) else it }
                        renaming = null
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

private fun <T> swap(list: List<T>, i: Int, j: Int): List<T> = list.toMutableList().also {
    val tmp = it[i]; it[i] = it[j]; it[j] = tmp
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComingSoonScreen(vm: MyStockViewModel) {
    val interests by vm.featureInterests.collectAsState()
    val features = listOf(
        "sms_otp" to (R.string.feature_sms_title to R.string.feature_sms_desc),
        "gst_billing" to (R.string.feature_gst_title to R.string.feature_gst_desc),
        "staff_roles" to (R.string.feature_staff_title to R.string.feature_staff_desc),
        "regional_langs" to (R.string.feature_langs_title to R.string.feature_langs_desc),
        "cloud_sync" to (R.string.feature_cloud_title to R.string.feature_cloud_desc)
    )
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.coming_soon_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.coming_soon_subtitle), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            features.forEach { (key, labels) ->
                val interest = interests.find { it.featureKey == key }
                MyStockCard {
                    Text(stringResource(labels.first), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(labels.second), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        SecondaryButton(stringResource(if (interest?.interested == true) R.string.coming_soon_interested else R.string.coming_soon_interest),
                            onClick = { vm.toggleFeatureInterest(key) })
                        if (interest != null && interest.tapCount > 0) {
                            Text(stringResource(R.string.coming_soon_taps, interest.tapCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePinScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.pin_change_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MyStockTextField(current, { current = it.filter { c -> c.isDigit() }.take(6) },
                stringResource(R.string.pin_current), keyboardType = KeyboardType.NumberPassword, isPassword = true)
            MyStockTextField(newPin, { newPin = it.filter { c -> c.isDigit() }.take(6) },
                stringResource(R.string.pin_label), keyboardType = KeyboardType.NumberPassword, isPassword = true)
            MyStockTextField(confirm, { confirm = it.filter { c -> c.isDigit() }.take(6) },
                stringResource(R.string.pin_confirm), keyboardType = KeyboardType.NumberPassword, isPassword = true)
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            PrimaryButton(stringResource(R.string.save), onClick = {
                error = when {
                    !SecurityUtils.isValidPin(newPin) -> context.getString(R.string.pin_length_error)
                    newPin != confirm -> context.getString(R.string.pin_mismatch)
                    else -> null
                }
                if (error == null) verifying = true
            })
        }
    }
    if (verifying) {
        PinPromptDialog(description = stringResource(R.string.pin_dialog_desc),
            onDismiss = { verifying = false },
            onVerify = { pin, result ->
                vm.verifyPinAsync(pin) { valid ->
                    result(valid)
                    if (valid) {
                        verifying = false
                        vm.changeOwnerPin(newPin) {
                            vm.showMessage(context.getString(R.string.pin_changed))
                            vm.back()
                        }
                    }
                }
            })
    }
}
