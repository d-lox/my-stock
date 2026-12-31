package com.mystock.app.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.data.model.MovementFilter
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun movementLabel(type: String): String {
    val context = LocalContext.current
    return when (type) {
        "OPENING" -> context.getString(R.string.movement_opening)
        "PURCHASE" -> context.getString(R.string.movement_purchase)
        "TRANSFER" -> context.getString(R.string.movement_transfer)
        "SALE_ADJ" -> context.getString(R.string.movement_sale_adj)
        "UNROLL_BUNDLE" -> context.getString(R.string.movement_unroll)
        "MANUAL_OVERRIDE" -> context.getString(R.string.movement_override)
        else -> context.getString(R.string.movement_audit_fix)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val movements by vm.movements.collectAsState()
    var filter by remember { mutableStateOf(MovementFilter.ALL) }
    val visible = movements.filter { filter == MovementFilter.ALL || it.movementType == filter.name }
    val formatter = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.audit_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                MovementFilter.entries.forEach { f ->
                    FilterPill(stringResource(if (f == MovementFilter.ALL) R.string.audit_filter_all else movementLabel(f.name)),
                        filter == f, { filter = f })
                }
            }
            Spacer(Modifier.height(8.dp))
            if (visible.isEmpty()) EmptyState(stringResource(R.string.audit_empty))
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(visible, key = { it.id }) { m ->
                    MyStockCard {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(movementLabel(m.movementType), style = MaterialTheme.typography.titleMedium)
                            if (m.pinVerified) {
                                Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)) {
                                    Text(stringResource(R.string.audit_pin_verified), color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                        Text(m.productName, style = MaterialTheme.typography.bodyLarge)
                        Text("${m.fromLocationName ?: "—"} → ${m.toLocationName ?: "—"}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${stringResource(R.string.transfer_bundles)}: ${m.deltaBundles} • ${stringResource(R.string.transfer_units)}: ${m.deltaUnits}",
                            style = MaterialTheme.typography.bodyMedium)
                        if (!m.note.isNullOrBlank()) Text(m.note, style = MaterialTheme.typography.bodySmall)
                        Text("${stringResource(R.string.audit_actor, m.actorLabel)} • ${formatter.format(Date(m.createdAt))}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
