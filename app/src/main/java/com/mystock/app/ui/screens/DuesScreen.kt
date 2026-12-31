package com.mystock.app.ui.screens

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.core.MoneyFormatter
import com.mystock.app.data.db.DuePartyEntity
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuesScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val parties by vm.dueParties.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var adjusting by remember { mutableStateOf<DuePartyEntity?>(null) }
    val receivable = parties.filter { it.direction == "RECEIVABLE" }.sumOf { it.balancePaise }
    val payable = parties.filter { it.direction == "PAYABLE" }.sumOf { it.balancePaise }

    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.dues_title)) },
            actions = { TextButton(onClick = { showAdd = true }) { Text(stringResource(R.string.dues_add_party)) } })
    }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBox(stringResource(R.string.dues_receivable), MoneyFormatter.formatPaise(receivable), Modifier.weight(1f))
                MetricBox(stringResource(R.string.dues_payable), MoneyFormatter.formatPaise(payable), Modifier.weight(1f))
            }
            if (parties.isEmpty()) EmptyState(stringResource(R.string.dues_empty))
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(parties, key = { it.id }) { party ->
                    MyStockCard {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text(party.name, style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(if (party.direction == "RECEIVABLE") R.string.dues_receivable else R.string.dues_payable),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (!party.phone.isNullOrBlank()) Text(party.phone, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(MoneyFormatter.formatPaise(party.balancePaise), style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(stringResource(R.string.dues_adjust), onClick = { adjusting = party })
                    }
                }
            }
        }
    }

    if (showAdd) AddPartyDialog(
        onDismiss = { showAdd = false },
        onSave = { name, phone, direction, paise ->
            vm.addDueParty(name, phone, direction, paise) {
                showAdd = false
                vm.showMessage(context.getString(R.string.dues_saved))
            }
        }
    )

    adjusting?.let { party ->
        AdjustDueDialog(party = party, onDismiss = { adjusting = null }, onAdjust = { delta ->
            vm.adjustDueParty(party, delta) {
                adjusting = null
                vm.showMessage(context.getString(R.string.dues_saved))
            }
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    MyStockCard(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddPartyDialog(
    onDismiss: () -> Unit,
    onSave: (String, String?, String, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf("RECEIVABLE") }
    var balance by remember { mutableStateOf("0") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dues_add_party)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MyStockTextField(name, { name = it }, stringResource(R.string.dues_party_name))
                MyStockTextField(phone, { phone = it }, stringResource(R.string.dues_party_phone), keyboardType = KeyboardType.Phone)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterPill(stringResource(R.string.dues_receivable), direction == "RECEIVABLE", { direction = "RECEIVABLE" })
                    FilterPill(stringResource(R.string.dues_payable), direction == "PAYABLE", { direction = "PAYABLE" })
                }
                MyStockTextField(balance, { balance = it }, stringResource(R.string.dues_balance), keyboardType = KeyboardType.Decimal)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val paise = MoneyFormatter.parseRupeesToPaise(balance) ?: 0L
                if (name.isNotBlank()) onSave(name.trim(), phone.takeIf { it.isNotBlank() }, direction, paise)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdjustDueDialog(party: DuePartyEntity, onDismiss: () -> Unit, onAdjust: (Long) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var add by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${stringResource(R.string.dues_adjust)} — ${party.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${stringResource(R.string.dues_balance)}: ${MoneyFormatter.formatPaise(party.balancePaise)}")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterPill("+", add, { add = true })
                    FilterPill("−", !add, { add = false })
                }
                MyStockTextField(amount, { amount = it }, stringResource(R.string.dues_adjust_amount), keyboardType = KeyboardType.Decimal)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val paise = MoneyFormatter.parseRupeesToPaise(amount)
                if (paise != null) onAdjust(if (add) paise else -paise)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
