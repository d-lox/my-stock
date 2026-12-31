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
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val entries by vm.moneyEntries.collectAsState()
    var channel by remember { mutableStateOf("CASH") }
    var direction by remember { mutableStateOf("IN") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date()) }
    val todayEntries = entries.filter { it.entryDate == today }
    val todayIn = todayEntries.filter { it.direction == "IN" }.sumOf { it.amountPaise }
    val todayOut = todayEntries.filter { it.direction == "OUT" }.sumOf { it.amountPaise }
    val displayFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.money_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(stringResource(R.string.money_today_in), MoneyFormatter.formatPaise(todayIn), Modifier.weight(1f))
                MetricCard(stringResource(R.string.money_today_out), MoneyFormatter.formatPaise(todayOut), Modifier.weight(1f))
            }
            Text("${stringResource(R.string.money_today_net)}: ${MoneyFormatter.formatPaise(todayIn - todayOut)}",
                style = MaterialTheme.typography.titleMedium)

            MyStockCard {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterPill(stringResource(R.string.money_cash), channel == "CASH", { channel = "CASH" })
                    FilterPill(stringResource(R.string.money_upi), channel == "ONLINE_UPI", { channel = "ONLINE_UPI" })
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterPill(stringResource(R.string.money_in), direction == "IN", { direction = "IN" })
                    FilterPill(stringResource(R.string.money_out), direction == "OUT", { direction = "OUT" })
                }
                Spacer(Modifier.height(8.dp))
                MyStockTextField(amount, { amount = it }, stringResource(R.string.money_amount),
                    keyboardType = KeyboardType.Decimal)
                MyStockTextField(note, { note = it }, stringResource(R.string.money_note))
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.money_add_entry), onClick = {
                    val paise = MoneyFormatter.parseRupeesToPaise(amount)
                    if (paise == null) {
                        vm.showMessage(context.getString(R.string.money_invalid_amount))
                    } else {
                        vm.addMoneyEntry(channel, direction, paise, note.takeIf { it.isNotBlank() }) {
                            amount = ""
                            note = ""
                            vm.showMessage(context.getString(R.string.money_saved))
                        }
                    }
                })
            }

            SectionTitle(stringResource(R.string.money_history))
            if (entries.isEmpty()) EmptyState(stringResource(R.string.money_empty))
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(entries, key = { it.id }) { entry ->
                    MyStockCard {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${stringResource(if (entry.direction == "IN") R.string.money_in else R.string.money_out)} • ${stringResource(if (entry.channel == "CASH") R.string.money_cash else R.string.money_upi)}",
                                style = MaterialTheme.typography.titleMedium)
                            Text(MoneyFormatter.formatPaise(entry.amountPaise), style = MaterialTheme.typography.titleMedium)
                        }
                        if (!entry.note.isNullOrBlank()) Text(entry.note, style = MaterialTheme.typography.bodyMedium)
                        Text("${entry.entryDate} • ${displayFormat.format(Date(entry.createdAt))}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    MyStockCard(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
