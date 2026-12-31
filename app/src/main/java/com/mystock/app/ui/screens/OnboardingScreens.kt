package com.mystock.app.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.core.SecurityUtils
import com.mystock.app.data.db.LocationEntity
import com.mystock.app.data.repository.ShopTypes
import com.mystock.app.ui.components.*
import com.mystock.app.ui.theme.SlateBlue
import com.mystock.app.viewmodel.MyStockViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(vm.language.value) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.size(64.dp)
            )
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.brand_tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.language_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        listOf("hi" to (R.string.language_hindi to R.string.language_hindi_sub),
               "en" to (R.string.language_english to R.string.language_english_sub)).forEach { (code, labels) ->
            val isSelected = selected == code
            MyStockCard(
                onClick = { selected = code },
                modifier = Modifier.selectable(selected = isSelected, onClick = { selected = code }, role = Role.RadioButton)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(stringResource(labels.first), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(labels.second), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = SlateBlue)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(stringResource(R.string.language_continue), onClick = {
            vm.setLanguage(selected)
            vm.navigate(com.mystock.app.ui.navigation.AppRoute.AccountSetup)
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSetupScreen(vm: MyStockViewModel, onRestoreBackup: () -> Unit) {
    val context = LocalContext.current
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.account_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.account_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        MyStockTextField(phone, { phone = it.filter { c -> c.isDigit() }.take(10) },
            stringResource(R.string.phone_label), keyboardType = KeyboardType.Phone)
        MyStockTextField(pin, { pin = it.filter { c -> c.isDigit() }.take(6) },
            stringResource(R.string.pin_label), keyboardType = KeyboardType.NumberPassword, isPassword = true)
        MyStockTextField(confirm, { confirm = it.filter { c -> c.isDigit() }.take(6) },
            stringResource(R.string.pin_confirm_label), keyboardType = KeyboardType.NumberPassword, isPassword = true)

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        MyStockCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.otp_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.otp_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.otp_locked), style = MaterialTheme.typography.labelLarge, color = SlateBlue)
                }
            }
        }

        SecondaryButton(stringResource(R.string.restore_backup_onboarding), onClick = onRestoreBackup)
        PrimaryButton(stringResource(R.string.account_create), onClick = {
            error = when {
                phone.length != 10 -> context.getString(R.string.phone_error)
                !SecurityUtils.isValidPin(pin) -> context.getString(R.string.pin_length_error)
                pin != confirm -> context.getString(R.string.pin_mismatch)
                else -> null
            }
            if (error == null) {
                vm.createAccount(phone, pin) {}
            }
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSetupScreen(vm: MyStockViewModel) {
    var name by remember { mutableStateOf("") }
    var shopType by remember { mutableStateOf(ShopTypes.BOOK_STATIONERY) }
    var customLabel by remember { mutableStateOf("") }
    var starter by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }

    val typeLabels = listOf(
        ShopTypes.BOOK_STATIONERY to R.string.shop_book,
        ShopTypes.KIRANA to R.string.shop_kirana,
        ShopTypes.ELECTRICAL to R.string.shop_electrical,
        ShopTypes.SPORTS to R.string.shop_sports,
        ShopTypes.CUSTOM to R.string.shop_custom
    )

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.business_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.business_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        MyStockTextField(name, { name = it; error = false }, stringResource(R.string.business_name_label),
            isError = error, supportingText = if (error) stringResource(R.string.business_name_required) else null)

        Text(stringResource(R.string.business_type_label), style = MaterialTheme.typography.titleMedium)
        typeLabels.forEach { (key, labelRes) ->
            val selected = shopType == key
            MyStockCard(modifier = Modifier.selectable(selected = selected, onClick = { shopType = key }, role = Role.RadioButton),
                onClick = { shopType = key }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(labelRes), style = MaterialTheme.typography.bodyLarge)
                    if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = SlateBlue)
                }
            }
        }

        if (shopType == ShopTypes.CUSTOM) {
            MyStockTextField(customLabel, { customLabel = it }, stringResource(R.string.custom_type_label))
        }

        MyStockCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.starter_pack_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.starter_pack_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = starter, onCheckedChange = { starter = it })
            }
        }
        PrimaryButton(stringResource(R.string.business_continue), onClick = {
            if (name.isBlank()) error = true
            else vm.completeBusinessSetup(name, shopType, customLabel.takeIf { it.isNotBlank() }, starter) {}
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSetupScreen(vm: MyStockViewModel) {
    val initialShops = listOf(
        LocationEntity(UUID.randomUUID().toString(), "", stringResource(R.string.shop_default_1), "SHOP", 0),
        LocationEntity(UUID.randomUUID().toString(), "", stringResource(R.string.godown_default_1), "GODOWN", 1)
    )
    var locations by remember { mutableStateOf(initialShops) }
    var newName by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf("SHOP") }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.location_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.location_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill(stringResource(R.string.shop_label), newType == "SHOP", { newType = "SHOP" }, Modifier.weight(1f))
            FilterPill(stringResource(R.string.godown_label), newType == "GODOWN", { newType = "GODOWN" }, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MyStockTextField(newName, { newName = it }, stringResource(R.string.location_name_hint), modifier = Modifier.weight(1f))
            Button(onClick = {
                if (newName.isNotBlank()) {
                    locations = locations + LocationEntity(UUID.randomUUID().toString(), "", newName.trim(), newType, locations.size)
                    newName = ""
                }
            }, modifier = Modifier.height(56.dp)) { Text(stringResource(R.string.add_location)) }
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(locations) { index, loc ->
                MyStockCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loc.name, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(if (loc.type == "SHOP") R.string.shop_label else R.string.godown_label),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { if (index > 0) locations = locations.swap(index, index - 1) }) {
                            Text("↑")
                        }
                        IconButton(onClick = { if (index < locations.lastIndex) locations = locations.swap(index, index + 1) }) {
                            Text("↓")
                        }
                        IconButton(onClick = { if (locations.size > 1) locations = locations.filterIndexed { i, _ -> i != index } }) {
                            Text("×")
                        }
                    }
                }
            }
        }
        PrimaryButton(stringResource(R.string.finish_setup), onClick = {
            vm.saveOnboardingLocations(locations.mapIndexed { i, l -> l.copy(sortOrder = i) }) {}
        })
    }
}

private fun <T> List<T>.swap(i: Int, j: Int): List<T> = toMutableList().also {
    val tmp = it[i]; it[i] = it[j]; it[j] = tmp
}
