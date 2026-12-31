package com.mystock.app.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.core.MoneyFormatter
import com.mystock.app.data.model.InventoryFilter
import com.mystock.app.data.model.StockSummary
import com.mystock.app.data.model.StockTag
import com.mystock.app.ui.UiHelpers
import com.mystock.app.ui.components.*
import com.mystock.app.ui.navigation.AppRoute
import com.mystock.app.viewmodel.MyStockViewModel

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val summaries by vm.stockSummaries.collectAsState()
    val locations by vm.locations.collectAsState()
    val locationFilter by vm.inventoryLocationFilter.collectAsState()
    var filter by remember { mutableStateOf(vm.inventoryDefaultFilter.value) }
    var search by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<StockSummary?>(null) }

    LaunchedEffect(Unit) { vm.setInventoryDefaultFilter(InventoryFilter.ALL) }

    val visible = summaries.filter { item ->
        val matchesFilter = when (filter) {
            InventoryFilter.ALL -> true
            InventoryFilter.LOW -> StockTag.LOW in item.tags
            InventoryFilter.FAST -> StockTag.FAST in item.tags
            InventoryFilter.DEAD -> StockTag.DEAD in item.tags
        }
        val matchesLocation = locationFilter == null || item.byLocation.any { it.locationId == locationFilter }
        val q = search.trim()
        val matchesSearch = q.isEmpty() || listOfNotNull(
            item.product.name, item.product.sku, item.product.barcode, item.product.qrPayload
        ).any { it.contains(q, ignoreCase = true) }
        matchesFilter && matchesLocation && matchesSearch
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.inventory_title)) },
                actions = {
                    IconButton(onClick = {
                        vm.buildShortageText(stringResource(R.string.inventory_share_shortage_title)) { text ->
                            if (text.isBlank()) vm.showMessage(context.getString(R.string.inventory_no_shortages))
                            else UiHelpers.shareText(context, stringResource(R.string.inventory_share_shortage_title), text)
                        }
                    }) { Icon(Icons.Default.Share, contentDescription = stringResource(R.string.inventory_export_shortage)) }
                    IconButton(onClick = { vm.navigate(AppRoute.ProductEditor()) }) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.inventory_add_item))
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text(stringResource(R.string.inventory_search_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterPill(stringResource(R.string.filter_all), filter == InventoryFilter.ALL, { filter = InventoryFilter.ALL })
                FilterPill(stringResource(R.string.filter_low), filter == InventoryFilter.LOW, { filter = InventoryFilter.LOW })
                FilterPill(stringResource(R.string.filter_fast), filter == InventoryFilter.FAST, { filter = InventoryFilter.FAST })
                FilterPill(stringResource(R.string.filter_dead), filter == InventoryFilter.DEAD, { filter = InventoryFilter.DEAD })
            }
            Spacer(Modifier.height(8.dp))
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                OutlinedTextField(
                    value = locations.find { it.id == locationFilter }?.name ?: stringResource(R.string.all),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.filter_location)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.all)) },
                        onClick = { vm.setInventoryLocationFilter(null); expanded = false }
                    )
                    locations.forEach { loc ->
                        DropdownMenuItem(
                            text = { Text(loc.name) },
                            onClick = { vm.setInventoryLocationFilter(loc.id); expanded = false }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (visible.isEmpty()) {
                EmptyState(stringResource(R.string.inventory_empty))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(visible, key = { it.product.id }) { item ->
                        InventoryItemCard(
                            item = item,
                            onAdjust = {
                                val target = item.byLocation.firstOrNull { b -> locationFilter == null || b.locationId == locationFilter }
                                val locId = target?.locationId ?: locations.firstOrNull()?.id.orEmpty()
                                if (locId.isNotEmpty()) {
                                    vm.navigate(AppRoute.StockAdjust(item.product.id, locId, target?.rolledStates?.firstOrNull() ?: "NONE"))
                                }
                            },
                            onEdit = { vm.navigate(AppRoute.ProductEditor(item.product.id)) },
                            onDelete = { pendingDelete = item }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.dialog_delete_title),
            message = stringResource(R.string.dialog_delete_message),
            onConfirm = {
                vm.deleteProduct(item.product, stringResource(R.string.inventory_pin_required)) {
                    vm.showMessage(context.getString(R.string.settings_saved))
                }
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InventoryItemCard(
    item: StockSummary,
    onAdjust: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val p = item.product
    MyStockCard {
        Text(p.name, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
            StatusBadge(item.status)
            if (StockTag.FAST in item.tags && item.status != StockTag.FAST) StatusBadge(StockTag.FAST)
            if (StockTag.DEAD in item.tags && item.status != StockTag.DEAD) StatusBadge(StockTag.DEAD)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.inventory_total_stock,
                stringResource(R.string.home_stock_breakdown, item.totalBundles, item.totalLoose, item.totalUnits) +
                    " " + p.baseUnit),
            style = MaterialTheme.typography.bodyMedium
        )
        item.byLocation.forEach { loc ->
            Text(
                "• ${loc.locationName}: ${loc.sealedBundles} ${p.bundleUnitName} + ${loc.looseUnits} ${p.baseUnit} (${loc.totalUnits})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (p.sku != null || p.barcode != null) {
            Text(
                listOfNotNull(p.sku?.let { "SKU: $it" }, p.barcode?.let { "BC: $it" }).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HairlineDivider(Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SecondaryButton(stringResource(R.string.inventory_adjust), onAdjust, Modifier.weight(1f))
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.inventory_edit))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}
