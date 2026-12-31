package com.mystock.app.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import android.graphics.BitmapFactory
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mystock.app.R
import com.mystock.app.data.db.ProductEntity
import com.mystock.app.data.repository.RolledStates
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel
import kotlinx.coroutines.flow.first
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorScreen(vm: MyStockViewModel, productId: String?, barcode: String?, qrPayload: String?) {
    val context = LocalContext.current
    var existing by remember { mutableStateOf<ProductEntity?>(null) }
    val categories by vm.categories.collectAsState()
    val locations by vm.locations.collectAsState()

    var name by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var sku by remember { mutableStateOf("") }
    var code by remember { mutableStateOf(barcode.orEmpty()) }
    var qr by remember { mutableStateOf(qrPayload.orEmpty()) }
    var baseUnit by remember { mutableStateOf("piece") }
    var bundleUnit by remember { mutableStateOf("bundle") }
    var multiplier by remember { mutableStateOf("1") }
    var minAlert by remember { mutableStateOf("0") }
    var deadDays by remember { mutableStateOf(vm.deadStockDays.value.toString()) }
    var locationId by remember { mutableStateOf("") }
    var sealed by remember { mutableStateOf("0") }
    var loose by remember { mutableStateOf("0") }
    var rolledState by remember { mutableStateOf(RolledStates.NONE) }
    var photoPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(productId) {
        if (productId != null) {
            val found = vm.products.first { list -> list.any { it.id == productId } }.firstOrNull { it.id == productId }
            if (found != null) {
                existing = found
                name = found.name
                categoryId = found.categoryId
                sku = found.sku.orEmpty()
                code = found.barcode.orEmpty()
                qr = found.qrPayload.orEmpty()
                baseUnit = found.baseUnit
                bundleUnit = found.bundleUnitName
                multiplier = found.bundleMultiplier.toString()
                minAlert = found.minStockAlert.toString()
                deadDays = found.deadStockDays.toString()
                photoPath = found.photoUri
            }
        }
    }

    LaunchedEffect(locations) {
        if (locationId.isEmpty()) locationId = locations.firstOrNull()?.id.orEmpty()
    }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var locationExpanded by remember { mutableStateOf(false) }

    val photoFile = remember {
        File(context.filesDir, "photos/product_${System.currentTimeMillis()}.jpg").apply { parentFile?.mkdirs() }
    }
    val photoUri = remember {
        FileProvider.getUriForFile(context, "com.mystock.app.fileprovider", photoFile)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) photoPath = photoFile.absolutePath
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(if (existing == null) R.string.product_new_title else R.string.product_edit_title)) }) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MyStockTextField(name, { name = it; error = null }, stringResource(R.string.product_name),
                isError = name.isBlank() && error != null)

            ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { categoryExpanded = it }) {
                OutlinedTextField(
                    value = categories.find { it.id == categoryId }?.name ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.product_category)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.none)) }, onClick = {
                        categoryId = null; categoryExpanded = false
                    })
                    categories.forEach { cat ->
                        DropdownMenuItem(text = { Text(cat.name) }, onClick = {
                            categoryId = cat.id; categoryExpanded = false
                        })
                    }
                }
            }
            SecondaryButton(stringResource(R.string.product_add_category), onClick = { showCategoryDialog = true })

            MyStockTextField(sku, { sku = it }, stringResource(R.string.product_sku))
            MyStockTextField(code, { code = it }, stringResource(R.string.product_barcode), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)
            MyStockTextField(qr, { qr = it }, stringResource(R.string.product_qr))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MyStockTextField(baseUnit, { baseUnit = it }, stringResource(R.string.product_base_unit),
                    modifier = Modifier.weight(1f))
                MyStockTextField(bundleUnit, { bundleUnit = it }, stringResource(R.string.product_bundle_unit),
                    modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MyStockTextField(multiplier, { multiplier = it.filter { c -> c.isDigit() } },
                    stringResource(R.string.product_bundle_multiplier), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    modifier = Modifier.weight(1f))
                MyStockTextField(minAlert, { minAlert = it.filter { c -> c.isDigit() } },
                    stringResource(R.string.product_min_stock), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    modifier = Modifier.weight(1f))
            }
            MyStockTextField(deadDays, { deadDays = it.filter { c -> c.isDigit() } },
                stringResource(R.string.product_dead_days), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number)

            if (existing == null) {
                SectionTitle(stringResource(R.string.product_opening_stock))
                ExposedDropdownMenuBox(expanded = locationExpanded, onExpandedChange = { locationExpanded = it }) {
                    OutlinedTextField(
                        value = locations.find { it.id == locationId }?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.product_location)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locationExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = locationExpanded, onDismissRequest = { locationExpanded = false }) {
                        locations.forEach { loc ->
                            DropdownMenuItem(text = { Text(loc.name) }, onClick = {
                                locationId = loc.id; locationExpanded = false
                            })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MyStockTextField(sealed, { sealed = it.filter { c -> c.isDigit() } },
                        stringResource(R.string.product_sealed), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        modifier = Modifier.weight(1f))
                    MyStockTextField(loose, { loose = it.filter { c -> c.isDigit() } },
                        stringResource(R.string.product_loose), keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                        modifier = Modifier.weight(1f))
                }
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
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(if (photoPath == null) R.string.product_photo_add else R.string.product_photo_replace),
                    onClick = { takePhoto.launch(photoUri) }, Modifier.weight(1f))
                if (photoPath != null) {
                    SecondaryButton(stringResource(R.string.product_photo_remove), onClick = { photoPath = null })
                }
            }
            photoPath?.let { path ->
                val bitmap = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
                bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(140.dp)) }
            }

            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            PrimaryButton(stringResource(R.string.product_save), onClick = {
                val mult = multiplier.toIntOrNull() ?: 0
                error = when {
                    name.isBlank() -> context.getString(R.string.product_required_name)
                    mult < 1 -> context.getString(R.string.product_invalid_multiplier)
                    else -> null
                }
                if (error == null) {
                    vm.saveProduct(
                        existing = existing,
                        name = name,
                        categoryId = categoryId,
                        sku = sku,
                        barcode = code,
                        qrPayload = qr,
                        photoUri = photoPath,
                        baseUnit = baseUnit,
                        bundleUnitName = bundleUnit,
                        bundleMultiplier = mult,
                        minStockAlert = minAlert.toIntOrNull() ?: 0,
                        deadStockDays = deadDays.toIntOrNull() ?: 60,
                        locationId = locationId,
                        sealedBundles = sealed.toIntOrNull() ?: 0,
                        looseUnits = loose.toIntOrNull() ?: 0,
                        rolledState = rolledState,
                        onSaved = { vm.back(); vm.showMessage(context.getString(R.string.settings_saved)) }
                    )
                }
            })
        }
    }

    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text(stringResource(R.string.product_add_category)) },
            text = {
                MyStockTextField(newCategory, { newCategory = it }, stringResource(R.string.product_category))
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newCategory.isNotBlank()) {
                        vm.addCategory(newCategory) {
                            vm.showMessage(context.getString(R.string.settings_saved))
                        }
                        showCategoryDialog = false
                        newCategory = ""
                    }
                }) { Text(stringResource(R.string.add)) }
            },
            dismissButton = { TextButton(onClick = { showCategoryDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
