package com.mystock.app.ui.screens

import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.mystock.app.R
import com.mystock.app.core.CoreBridge
import com.mystock.app.data.db.ProductEntity
import com.mystock.app.data.repository.MovementTypes
import com.mystock.app.ui.components.*
import com.mystock.app.ui.navigation.AppRoute
import com.mystock.app.viewmodel.MyStockViewModel
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val balances by vm.balanceRows.collectAsState()
    val locations by vm.locations.collectAsState()
    val products by vm.products.collectAsState()

    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }

    var torchOn by remember { mutableStateOf(false) }
    var continuous by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var scannedProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var unknownCode by remember { mutableStateOf<String?>(null) }
    var bindExisting by remember { mutableStateOf(false) }
    var selectedBindProduct by remember { mutableStateOf("") }
    var selectedLocation by remember { mutableStateOf("") }
    var unrollDialog by remember { mutableStateOf(false) }
    var unrollBundles by remember { mutableIntStateOf(1) }
    var lastCode by remember { mutableStateOf<String?>(null) }
    var locked by remember { mutableStateOf(false) }

    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    fun feedback() {
        runCatching {
            val vibrator = context.getSystemService(Vibrator::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(70, 140))
            } else {
                @Suppress("DEPRECATION") vibrator?.vibrate(70)
            }
        }
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 60)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
            tone.release()
        }
    }

    fun handleCode(code: String) {
        if (locked && !continuous) return
        if (code == lastCode && !continuous) return
        lastCode = code
        if (!continuous) locked = true
        feedback()
        scope.launch {
            val found = runCatching { vm.repository.database.stockDao().findProductByCode(code) }.getOrNull()
            scannedProduct = found
            unknownCode = if (found == null) code else null
            if (found != null) {
                val loc = balances.filter { it.productId == found.id }
                    .maxByOrNull { it.sealedBundles * found.bundleMultiplier + it.looseUnits }?.locationId
                selectedLocation = loc ?: locations.firstOrNull()?.id.orEmpty()
            }
        }
    }

    LaunchedEffect(hasPermission, previewView) {
        val view = previewView ?: return@LaunchedEffect
        if (!hasPermission) return@LaunchedEffect
        val scanner = BarcodeScanning.getClient()
        ProcessCameraProvider.getInstance(context).addListener({
            val provider = runCatching { ProcessCameraProvider.getInstance(context).get() }.getOrNull() ?: return@addListener
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(executor) { imageProxy ->
                val mediaImage = imageProxy.image
                if (mediaImage == null) {
                    imageProxy.close()
                    return@setAnalyzer
                }
                val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                scanner.process(input)
                    .addOnSuccessListener { barcodes ->
                        barcodes.firstOrNull()?.rawValue?.let { code -> handleCode(code) }
                    }
                    .addOnCompleteListener { imageProxy.close() }
            }
            runCatching {
                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
                camera?.cameraControl?.enableTorch(torchOn)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    LaunchedEffect(torchOn) {
        runCatching { camera?.cameraControl?.enableTorch(torchOn) }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.scanner_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!hasPermission) {
                Column(modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.scanner_permission_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.scanner_permission_desc), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(stringResource(R.string.scanner_grant), onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) })
                }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                previewView = this
                            }
                        },
                        update = {},
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = torchOn, onClick = { torchOn = !torchOn },
                            label = { Icon(if (torchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                contentDescription = stringResource(R.string.scanner_torch)) })
                        FilterChip(selected = continuous, onClick = { continuous = !continuous; locked = false },
                            label = { Text(stringResource(if (continuous) R.string.scanner_continuous else R.string.scanner_single)) })
                    }
                    Text(stringResource(R.string.scanner_hint), color = Color.White,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp))
                }
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(stringResource(R.string.scanner_manual_code), onClick = {
                        unknownCode = "MANUAL-${System.currentTimeMillis() % 100000}"
                        scannedProduct = null
                    }, Modifier.weight(1f))
                    if (locked) SecondaryButton(stringResource(R.string.retry), onClick = { locked = false; lastCode = null })
                }
            }
        }
    }

    unknownCode?.let { code ->
        ModalBottomSheet(onDismissRequest = { unknownCode = null; bindExisting = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.scanner_unknown_title), style = MaterialTheme.typography.titleMedium)
                Text("${stringResource(R.string.scanner_code_label)}: $code", style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.scanner_unknown_desc), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!bindExisting) {
                    PrimaryButton(stringResource(R.string.scanner_bind_new), onClick = {
                        unknownCode = null
                        vm.navigate(AppRoute.ProductEditor(barcode = code))
                    })
                    if (products.isNotEmpty()) {
                        SecondaryButton(stringResource(R.string.scanner_bind_existing), onClick = { bindExisting = true })
                    }
                } else {
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                        OutlinedTextField(
                            value = products.find { it.id == selectedBindProduct }?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.transfer_product)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            products.forEach { p ->
                                DropdownMenuItem(text = { Text(p.name) }, onClick = { selectedBindProduct = p.id; expanded = false })
                            }
                        }
                    }
                    PrimaryButton(stringResource(R.string.save), onClick = {
                        if (selectedBindProduct.isNotEmpty()) {
                            vm.bindCodeToExistingProduct(selectedBindProduct, code, asQr = false) {
                                unknownCode = null
                                bindExisting = false
                                vm.showMessage(context.getString(R.string.scanner_bind_success))
                            }
                        }
                    })
                }
            }
        }
    }

    scannedProduct?.let { product ->
        val productBalances = balances.filter { it.productId == product.id }
        val multiplier = product.bundleMultiplier
        ModalBottomSheet(onDismissRequest = { scannedProduct = null; locked = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.scanner_known_title), style = MaterialTheme.typography.titleMedium)
                Text(product.name, style = MaterialTheme.typography.titleLarge)
                var expanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = locations.find { it.id == selectedLocation }?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.product_location)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        locations.forEach { loc ->
                            DropdownMenuItem(text = { Text(loc.name) }, onClick = { selectedLocation = loc.id; expanded = false })
                        }
                    }
                }
                productBalances.forEach { b ->
                    val total = CoreBridge.totalUnits(multiplier, b.sealedBundles, b.looseUnits)
                    Text("• ${b.locationName} (${b.rolledState}): ${b.sealedBundles} ${product.bundleUnitName} + ${b.looseUnits} ${product.baseUnit} = $total",
                        style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SecondaryButton(stringResource(R.string.scanner_plus_one), onClick = {
                        vm.quickAdjust(product.id, selectedLocation, 0, 1, movementType = MovementTypes.PURCHASE)
                    }, Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.scanner_plus_bundle), onClick = {
                        vm.quickAdjust(product.id, selectedLocation, 1, 0, movementType = MovementTypes.PURCHASE)
                    }, Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.scanner_minus_one), onClick = {
                        vm.quickAdjust(product.id, selectedLocation, 0, -1, movementType = MovementTypes.SALE_ADJ)
                    }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SecondaryButton(stringResource(R.string.scanner_transfer), onClick = {
                        scannedProduct = null
                        vm.navigate(AppRoute.Transfer(product.id, selectedLocation))
                    }, Modifier.weight(1f))
                    SecondaryButton(stringResource(R.string.scanner_unroll), onClick = { unrollDialog = true }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (unrollDialog) {
        AlertDialog(
            onDismissRequest = { unrollDialog = false },
            title = { Text(stringResource(R.string.unroll_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.unroll_bundles))
                    QuantityStepper(stringResource(R.string.transfer_bundles), unrollBundles, { unrollBundles = it.coerceAtLeast(1) })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = scannedProduct
                    if (p != null) {
                        vm.unrollBundle(p.id, selectedLocation, unrollBundles, null) { ok ->
                            vm.showMessage(context.getString(if (ok) R.string.unroll_success else R.string.error_generic))
                        }
                    }
                    unrollDialog = false
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { unrollDialog = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
