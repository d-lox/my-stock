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
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.mystock.app.R
import com.mystock.app.ui.UiHelpers
import com.mystock.app.ui.components.*
import com.mystock.app.viewmodel.MyStockViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopProfileScreen(vm: MyStockViewModel) {
    val context = LocalContext.current
    val profile by vm.shopProfile.collectAsState()
    var displayName by remember { mutableStateOf(profile?.displayName.orEmpty()) }
    var tagline by remember { mutableStateOf(profile?.tagline.orEmpty()) }
    var phone by remember { mutableStateOf(profile?.phone.orEmpty()) }
    var email by remember { mutableStateOf(profile?.email.orEmpty()) }
    var address by remember { mutableStateOf(profile?.address.orEmpty()) }
    var logoUri by remember { mutableStateOf(profile?.logoUri) }

    LaunchedEffect(profile) {
        if (profile != null && displayName.isEmpty()) {
            displayName = profile!!.displayName
            tagline = profile!!.tagline.orEmpty()
            phone = profile!!.phone.orEmpty()
            email = profile!!.email.orEmpty()
            address = profile!!.address.orEmpty()
            logoUri = profile!!.logoUri
        }
    }

    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
                val dir = File(context.filesDir, "photos").apply { mkdirs() }
                val file = File(dir, "shop_logo_${System.currentTimeMillis()}.jpg")
                file.writeBytes(bytes)
                logoUri = file.absolutePath
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.profile_title)) }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MyStockTextField(displayName, { displayName = it }, stringResource(R.string.profile_display_name))
            MyStockTextField(tagline, { tagline = it }, stringResource(R.string.profile_tagline))
            MyStockTextField(phone, { phone = it }, stringResource(R.string.profile_phone), keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone)
            MyStockTextField(email, { email = it }, stringResource(R.string.profile_email))
            MyStockTextField(address, { address = it }, stringResource(R.string.profile_address), singleLine = false, maxLines = 3)
            SecondaryButton(stringResource(R.string.profile_logo_pick), onClick = { pickLogo.launch("image/*") })

            SectionTitle(stringResource(R.string.profile_preview))
            MyStockCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    logoUri?.let { path ->
                        val bitmap = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
                        bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(64.dp)) }
                    }
                    Column {
                        Text(displayName.ifBlank { stringResource(R.string.app_name) }, style = MaterialTheme.typography.titleLarge)
                        Text(tagline.ifBlank { stringResource(R.string.profile_visit_us) }, style = MaterialTheme.typography.bodyMedium)
                        if (phone.isNotBlank()) Text(phone, style = MaterialTheme.typography.bodySmall)
                        if (address.isNotBlank()) Text(address, style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.brand_tagline), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            PrimaryButton(stringResource(R.string.save), onClick = {
                if (displayName.isNotBlank()) {
                    vm.saveShopProfile(displayName, tagline, phone, email, address, logoUri) {
                        vm.showMessage(context.getString(R.string.profile_saved))
                    }
                }
            })
            SecondaryButton(stringResource(R.string.profile_share_card), onClick = {
                val lines = buildList {
                    add(displayName.ifBlank { context.getString(R.string.app_name) })
                    if (tagline.isNotBlank()) add(tagline)
                    add(context.getString(R.string.brand_tagline))
                    if (phone.isNotBlank()) add("${context.getString(R.string.profile_phone)}: $phone")
                    if (email.isNotBlank()) add(email)
                    if (address.isNotBlank()) add(address)
                }
                UiHelpers.shareText(context, displayName, lines.joinToString("\n"))
            })
        }
    }
}
