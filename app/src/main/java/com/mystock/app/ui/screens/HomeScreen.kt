package com.mystock.app.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.data.model.LocationStockOverview
import com.mystock.app.ui.components.MyStockCard
import com.mystock.app.ui.components.SectionTitle
import com.mystock.app.ui.navigation.AppRoute
import com.mystock.app.ui.theme.StatusLow
import com.mystock.app.viewmodel.MyStockViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MyStockViewModel) {
    val overviews = vm.locationOverviews.collectAsState().value
    val shops = overviews.filter { it.type == "SHOP" && it.isActive }
    val godowns = overviews.filter { it.type == "GODOWN" && it.isActive }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.home_title), style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickAction(Icons.Default.QrCodeScanner, stringResource(R.string.home_quick_scan), Modifier.weight(1f)) {
                vm.navigate(AppRoute.Scanner)
            }
            QuickAction(Icons.Default.SwapHoriz, stringResource(R.string.home_quick_transfer), Modifier.weight(1f)) {
                vm.navigate(AppRoute.Transfer())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickAction(Icons.Default.Add, stringResource(R.string.home_quick_add), Modifier.weight(1f)) {
                vm.navigate(AppRoute.ProductEditor())
            }
            QuickAction(Icons.Default.WarningAmber, stringResource(R.string.home_quick_shortage), Modifier.weight(1f)) {
                vm.setInventoryLocationFilter(null)
                vm.setInventoryDefaultFilter(com.mystock.app.data.model.InventoryFilter.LOW)
                vm.navigate(AppRoute.Inventory)
            }
        }

        if (shops.isNotEmpty()) {
            SectionTitle(stringResource(R.string.home_shops))
            shops.forEach { overview ->
                LocationCard(overview, onClick = {
                    vm.setInventoryLocationFilter(overview.locationId)
                    vm.navigate(AppRoute.Inventory)
                })
            }
        }
        if (godowns.isNotEmpty()) {
            SectionTitle(stringResource(R.string.home_godowns))
            godowns.forEach { overview ->
                LocationCard(overview, onClick = {
                    vm.setInventoryLocationFilter(overview.locationId)
                    vm.navigate(AppRoute.Inventory)
                })
            }
        }
        if (shops.isEmpty() && godowns.isEmpty()) {
            MyStockCard { Text(stringResource(R.string.home_no_locations), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.heightIn(min = 76.dp).clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationCard(overview: LocationStockOverview, onClick: () -> Unit) {
    MyStockCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(overview.name, style = MaterialTheme.typography.titleMedium)
            if (overview.shortageCount > 0) {
                Surface(color = StatusLow.copy(alpha = 0.12f), shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)) {
                    Text(
                        stringResource(R.string.home_shortage, overview.shortageCount),
                        color = StatusLow,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.home_sku_count, overview.productCount), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.home_stock_breakdown, overview.sealedBundles, overview.looseUnits, overview.totalUnits),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
