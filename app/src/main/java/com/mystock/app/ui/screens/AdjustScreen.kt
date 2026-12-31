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
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.core.CoreBridge
import com.mystock.app.data.repository.MovementTypes
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockAdjustScreen(vm: MyStockViewModel, productId: String, locationId: String, rolledState: String) {
    val context = LocalContext.current
    val product = vm.products.collectAsState().value.find { it.id == productId }
    val balance = vm.balanceRows.collectAsState().value.firstOrNull {
        it.productId == productId && it.locationId == locationId && it.rolledState == rolledState
    }
    val locations = vm.locations.collectAsState().value
    var selectedLocation by remember { mutableStateOf(locationId.ifEmpty { locations.firstOrNull()?.id.orEmpty() }) }
    var mode by remember { mutableStateOf(0) } // 0 add, 1 remove, 2 zero out
    var bundles by remember { mutableIntStateOf(0) }
    var units by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }
    var pinDialog by remember { mutableStateOf(false) }
    var pendingZero by remember { mutableStateOf(false) }

    val multiplier = product?.bundleMultiplier ?: 1

    fun apply(pinVerified: Boolean, zeroOut: Boolean) {
        val sign = if (mode == 1 || zeroOut) -1 else 1
        vm.quickAdjust(
            productId = productId,
            locationId = selectedLocation,
            deltaBundles = if (zeroOut) 0 else sign * bundles,
            deltaUnits = if (zeroOut) 0 else sign * units,
            movementType = if (mode == 0) MovementTypes.PURCHASE else MovementTypes.SALE_ADJ,
            rolledState = rolledState,
            note = note.takeIf { it.isNotBlank() },
            pinVerified = pinVerified,
            zeroOut = zeroOut
        ) { ok ->
            if (ok) {
                vm.showMessage(context.getString(R.string.settings_saved))
                vm.back()
            } else {
                vm.showMessage(context.getString(R.string.error_generic))
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.adjust_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(product?.name.orEmpty(), style = MaterialTheme.typography.titleMedium)
            val currentTotal = balance?.let { CoreBridge.totalUnits(multiplier, it.sealedBundles, it.looseUnits) } ?: 0
            Text(stringResource(R.string.inventory_total_stock,
                stringResource(R.string.home_stock_breakdown,
                    balance?.sealedBundles ?: 0, balance?.looseUnits ?: 0, currentTotal)))

            var locationExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = locationExpanded, onExpandedChange = { locationExpanded = it }) {
                OutlinedTextField(
                    value = locations.find { it.id == selectedLocation }?.name ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.product_location)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locationExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = locationExpanded, onDismissRequest = { locationExpanded = false }) {
                    locations.forEach { loc ->
                        DropdownMenuItem(text = { Text(loc.name) }, onClick = {
                            selectedLocation = loc.id; locationExpanded = false
                        })
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPill(stringResource(R.string.adjust_add), mode == 0, { mode = 0 })
                FilterPill(stringResource(R.string.adjust_remove), mode == 1, { mode = 1 })
                FilterPill(stringResource(R.string.adjust_zero_out), mode == 2, { mode = 2 })
            }

            if (mode != 2) {
                QuantityStepper("${stringResource(R.string.transfer_bundles)} (${product?.bundleUnitName ?: "bundle"})", bundles, { bundles = it })
                QuantityStepper("${stringResource(R.string.transfer_units)} (${product?.baseUnit ?: "piece"})", units, { units = it })
            } else {
                Text(stringResource(R.string.adjust_override_warning), color = MaterialTheme.colorScheme.error)
            }
            MyStockTextField(note, { note = it }, stringResource(R.string.note))

            PrimaryButton(stringResource(R.string.adjust_apply), onClick = {
                val requested = bundles * multiplier + units
                val needsPin = mode == 2 || (mode == 1 && requested > currentTotal)
                if (needsPin) {
                    pendingZero = mode == 2
                    pinDialog = true
                } else {
                    apply(false, false)
                }
            })
        }
    }

    if (pinDialog) {
        PinPromptDialog(
            description = stringResource(R.string.adjust_override_warning),
            onDismiss = { pinDialog = false },
            onVerify = { pin, result ->
                vm.verifyPinAsync(pin) { valid ->
                    result(valid)
                    if (valid) {
                        pinDialog = false
                        apply(true, pendingZero)
                    }
                }
            }
        )
    }
}
