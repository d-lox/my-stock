package com.mystock.app.ui.screens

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
import com.mystock.app.data.repository.RolledStates
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferScreen(vm: MyStockViewModel, initialProductId: String?, initialFromLocationId: String?) {
    val context = LocalContext.current
    val products by vm.products.collectAsState()
    val locations by vm.locations.collectAsState()
    val balances by vm.balanceRows.collectAsState()

    var productId by remember { mutableStateOf(initialProductId.orEmpty()) }
    var fromId by remember { mutableStateOf(initialFromLocationId.orEmpty()) }
    var toId by remember { mutableStateOf("") }
    var bundles by remember { mutableIntStateOf(0) }
    var units by remember { mutableIntStateOf(1) }
    var rolledState by remember { mutableStateOf(RolledStates.NONE) }
    var note by remember { mutableStateOf("") }
    var override by remember { mutableStateOf(false) }
    var pinDialog by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(products, locations) {
        if (productId.isEmpty()) productId = products.firstOrNull()?.id.orEmpty()
        if (fromId.isEmpty()) fromId = locations.firstOrNull()?.id.orEmpty()
        if (toId.isEmpty()) toId = locations.drop(1).firstOrNull()?.id ?: locations.firstOrNull()?.id.orEmpty()
    }

    val product = products.find { it.id == productId }
    val multiplier = product?.bundleMultiplier ?: 1
    val sourceBalance = balances.firstOrNull {
        it.productId == productId && it.locationId == fromId && it.rolledState == rolledState
    }
    val available = sourceBalance?.let { CoreBridge.totalUnits(multiplier, it.sealedBundles, it.looseUnits) } ?: 0

    fun submit(pinVerified: Boolean) {
        if (fromId == toId) {
            error = context.getString(R.string.transfer_same_location)
            return
        }
        vm.transferStock(
            productId = productId,
            fromLocationId = fromId,
            toLocationId = toId,
            bundles = bundles,
            units = units,
            rolledState = rolledState,
            note = note.takeIf { it.isNotBlank() },
            pinVerified = pinVerified
        ) { ok ->
            if (ok) {
                vm.showMessage(context.getString(R.string.transfer_success))
                vm.back()
            } else {
                error = context.getString(R.string.transfer_insufficient)
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.transfer_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {

            ListPicker(stringResource(R.string.transfer_product), products.map { it.id to it.name }, productId) { productId = it }
            ListPicker(stringResource(R.string.transfer_from), locations.map { it.id to it.name }, fromId) { fromId = it }
            ListPicker(stringResource(R.string.transfer_to), locations.map { it.id to it.name }, toId) { toId = it }

            Text(stringResource(R.string.inventory_total_stock,
                stringResource(R.string.home_stock_breakdown,
                    sourceBalance?.sealedBundles ?: 0, sourceBalance?.looseUnits ?: 0, available)))

            Text(stringResource(R.string.product_rolled_state), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RolledStates.ALL.forEach { state ->
                    val label = when (state) {
                        RolledStates.NONE -> R.string.rolled_none
                        RolledStates.ROLLED -> R.string.rolled_rolled
                        else -> R.string.rolled_unrolled
                    }
                    FilterPill(stringResource(label), rolledState == state, { rolledState = state })
                }
            }
            QuantityStepper("${stringResource(R.string.transfer_bundles)} (${product?.bundleUnitName ?: "bundle"})", bundles, { bundles = it })
            QuantityStepper("${stringResource(R.string.transfer_units)} (${product?.baseUnit ?: "piece"})", units, { units = it })
            MyStockTextField(note, { note = it }, stringResource(R.string.note))

            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = override, onCheckedChange = { override = it })
                Text(stringResource(R.string.transfer_override_pin), style = MaterialTheme.typography.bodyMedium)
            }
            if (override) Text(stringResource(R.string.adjust_override_warning), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)

            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            PrimaryButton(stringResource(R.string.transfer_submit), onClick = {
                error = null
                if (override) pinDialog = true else submit(false)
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
                    if (valid) { pinDialog = false; submit(true) }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListPicker(label: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = options.find { it.first == selected }?.second ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
        }
    }
}
