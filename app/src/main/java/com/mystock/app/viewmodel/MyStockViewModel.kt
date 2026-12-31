package com.mystock.app.viewmodel

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mystock.app.data.db.*
import com.mystock.app.data.model.*
import com.mystock.app.data.repository.BackupImportResult
import com.mystock.app.data.repository.MovementTypes
import com.mystock.app.data.repository.PrefKeys
import com.mystock.app.data.repository.RolledStates
import com.mystock.app.data.repository.StockRepository
import com.mystock.app.ui.navigation.AppRoute
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class PinChallenge(val description: String, val onAuthorized: suspend () -> Unit)

class MyStockViewModel(application: Application) : AndroidViewModel(application) {
    val repository = StockRepository(application, MyStockDatabase.getInstance(application))

    private val _navStack = MutableStateFlow<List<AppRoute>>(listOf(AppRoute.Language))
    val navStack = _navStack.asStateFlow()
    val currentRoute: AppRoute get() = _navStack.value.lastOrNull() ?: AppRoute.Home

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private val _pinChallenge = MutableStateFlow<PinChallenge?>(null)
    val pinChallenge = _pinChallenge.asStateFlow()

    val inventoryLocationFilter = MutableStateFlow<String?>(null)
    val inventoryDefaultFilter = MutableStateFlow(InventoryFilter.ALL)
    fun setInventoryLocationFilter(locationId: String?) {
        inventoryLocationFilter.value = locationId
    }
    fun setInventoryDefaultFilter(filter: InventoryFilter) {
        inventoryDefaultFilter.value = filter
    }

    val business = repository.observeBusiness().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val businessId = business.map { it?.id.orEmpty() }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val language = MutableStateFlow("hi")
    val themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val deadStockDays = MutableStateFlow(60)
    val currencyConfigured = MutableStateFlow("INR")

    val locations = businessId.flatMapLatest { repository.observeLocations(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val categories = businessId.flatMapLatest { repository.observeCategories(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val products = businessId.flatMapLatest { repository.observeProducts(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val balanceRows = businessId.flatMapLatest { repository.observeBalanceRows(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val movements = businessId.flatMapLatest { repository.observeMovements(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val stockSummaries = businessId.flatMapLatest { repository.observeStockSummaries(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val locationOverviews = businessId.flatMapLatest { repository.observeLocationOverviews(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val moneyEntries = businessId.flatMapLatest { repository.observeMoneyEntries(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val dueParties = businessId.flatMapLatest { repository.observeDueParties(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val shopProfile = businessId.flatMapLatest { repository.observeShopProfile(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val featureInterests = repository.observeFeatureInterests()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val savedLang = repository.getPref(PrefKeys.LANGUAGE, "hi")
            language.value = savedLang
            themeMode.value = when (repository.getPref(PrefKeys.THEME, "SYSTEM")) {
                "LIGHT" -> ThemeMode.LIGHT
                "DARK" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            deadStockDays.value = repository.getPref(PrefKeys.DEAD_STOCK_DAYS, "60").toIntOrNull() ?: 60
            currencyConfigured.value = repository.getPref(PrefKeys.CURRENCY, "INR")
            val onboarded = repository.isOnboarded()
            if (onboarded) {
                _navStack.value = listOf(AppRoute.Home)
            }
        }
    }

    fun navigate(route: AppRoute) {
        if (currentRoute == route) return
        _navStack.value = _navStack.value + route
    }

    fun back() {
        if (_navStack.value.size > 1) _navStack.value = _navStack.value.dropLast(1)
    }

    fun resetTo(route: AppRoute) {
        _navStack.value = listOf(route)
    }

    fun replaceCurrent(route: AppRoute) {
        _navStack.value = _navStack.value.dropLast(1) + route
    }

    fun showMessage(text: String) {
        _messages.tryEmit(text)
    }

    fun finishOnboarding() {
        viewModelScope.launch { repository.finishOnboarding() }
    }

    fun setLanguage(code: String) {
        language.value = code
        viewModelScope.launch { repository.setPref(PrefKeys.LANGUAGE, code) }
        runCatching { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code)) }
    }

    fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
        viewModelScope.launch { repository.setPref(PrefKeys.THEME, mode.name) }
    }

    fun setDeadStockDays(days: Int) {
        deadStockDays.value = days.coerceIn(1, 365)
        viewModelScope.launch { repository.setPref(PrefKeys.DEAD_STOCK_DAYS, deadStockDays.value.toString()) }
    }

    fun requestPin(description: String, action: suspend () -> Unit) {
        _pinChallenge.value = PinChallenge(description, action)
    }

    fun dismissPinChallenge() {
        _pinChallenge.value = null
    }

    fun verifyPinAsync(pin: String, callback: (Boolean) -> Unit) {
        viewModelScope.launch {
            val valid = repository.verifyOwnerPin(pin)
            callback(valid)
            if (valid) {
                val action = _pinChallenge.value?.onAuthorized
                _pinChallenge.value = null
                action?.invoke()
            }
        }
    }

    fun createAccount(phone: String, pin: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.createOwnerAccount(phone, pin)
            runCatching { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.value)) }
            onDone()
            navigate(AppRoute.BusinessSetup)
        }
    }

    fun completeBusinessSetup(
        displayName: String,
        shopType: String,
        customLabel: String?,
        importStarter: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repository.completeBusinessSetup(displayName, shopType, customLabel, importStarter)
            onDone()
            navigate(AppRoute.LocationSetup)
        }
    }

    fun saveOnboardingLocations(locations: List<LocationEntity>, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.saveLocations(locations)
            repository.finishOnboarding()
            onDone()
            resetTo(AppRoute.Home)
        }
    }

    fun saveProduct(
        existing: ProductEntity?,
        name: String,
        categoryId: String?,
        sku: String?,
        barcode: String?,
        qrPayload: String?,
        photoUri: String?,
        baseUnit: String,
        bundleUnitName: String,
        bundleMultiplier: Int,
        minStockAlert: Int,
        deadStockDays: Int,
        locationId: String,
        sealedBundles: Int,
        looseUnits: Int,
        rolledState: String,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            val bid = repository.getBusiness()?.id ?: return@launch
            val now = System.currentTimeMillis()
            if (existing == null) {
                val product = ProductEntity(
                    id = UUID.randomUUID().toString(),
                    businessId = bid,
                    categoryId = categoryId,
                    sku = sku?.trim()?.takeIf { it.isNotEmpty() },
                    barcode = barcode?.trim()?.takeIf { it.isNotEmpty() },
                    qrPayload = qrPayload?.trim()?.takeIf { it.isNotEmpty() },
                    name = name.trim(),
                    photoUri = photoUri,
                    baseUnit = baseUnit.trim().ifEmpty { "piece" },
                    bundleUnitName = bundleUnitName.trim().ifEmpty { "bundle" },
                    bundleMultiplier = bundleMultiplier.coerceAtLeast(1),
                    minStockAlert = minStockAlert.coerceAtLeast(0),
                    deadStockDays = deadStockDays.coerceAtLeast(1),
                    isActive = true,
                    updatedAt = now
                )
                val safeLocation = locationId.ifEmpty { repository.database.stockDao().getLocations(bid).firstOrNull()?.id.orEmpty() }
                if (safeLocation.isNotEmpty()) {
                    repository.database.stockDao().createProductWithOpeningStock(
                        product, safeLocation, sealedBundles, looseUnits, rolledState
                    )
                } else {
                    repository.database.stockDao().insertProduct(product)
                }
            } else {
                repository.database.stockDao().updateProduct(
                    existing.copy(
                        name = name.trim(),
                        categoryId = categoryId,
                        sku = sku?.trim()?.takeIf { it.isNotEmpty() },
                        barcode = barcode?.trim()?.takeIf { it.isNotEmpty() },
                        qrPayload = qrPayload?.trim()?.takeIf { it.isNotEmpty() },
                        photoUri = photoUri,
                        baseUnit = baseUnit.trim().ifEmpty { "piece" },
                        bundleUnitName = bundleUnitName.trim().ifEmpty { "bundle" },
                        bundleMultiplier = bundleMultiplier.coerceAtLeast(1),
                        minStockAlert = minStockAlert.coerceAtLeast(0),
                        deadStockDays = deadStockDays.coerceAtLeast(1),
                        updatedAt = now
                    )
                )
            }
            onSaved()
        }
    }

    fun bindCodeToExistingProduct(productId: String, code: String, asQr: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            val dao = repository.database.stockDao()
            val product = dao.getProduct(productId) ?: return@launch
            if (asQr) dao.updateProduct(product.copy(qrPayload = code.trim(), updatedAt = System.currentTimeMillis()))
            else dao.bindBarcode(productId, code.trim(), System.currentTimeMillis())
            onDone()
        }
    }

    fun quickAdjust(
        productId: String,
        locationId: String,
        deltaBundles: Int,
        deltaUnits: Int,
        movementType: String = MovementTypes.SALE_ADJ,
        rolledState: String = RolledStates.NONE,
        note: String? = null,
        pinVerified: Boolean = false,
        zeroOut: Boolean = false,
        onResult: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = repository.database.stockDao().adjustStock(
                productId = productId,
                locationId = locationId,
                deltaBundles = deltaBundles,
                deltaUnits = deltaUnits,
                rolledState = rolledState,
                movementType = movementType,
                note = note,
                pinVerified = pinVerified,
                zeroOut = zeroOut
            )
            onResult(ok)
        }
    }

    fun transferStock(
        productId: String,
        fromLocationId: String,
        toLocationId: String,
        bundles: Int,
        units: Int,
        rolledState: String,
        note: String?,
        pinVerified: Boolean = false,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val ok = repository.database.stockDao().transferStock(
                productId, fromLocationId, toLocationId, bundles, units, rolledState,
                note = note, pinVerified = pinVerified
            )
            onResult(ok)
        }
    }

    fun unrollBundle(
        productId: String,
        locationId: String,
        bundles: Int,
        note: String?,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val ok = repository.database.stockDao().unrollBundle(productId, locationId, bundles, note = note)
            onResult(ok)
        }
    }

    fun deleteProduct(product: ProductEntity, pinDescription: String, onDeleted: () -> Unit) {
        requestPin(pinDescription) {
            repository.database.stockDao().deleteProductSafely(product)
            onDeleted()
        }
    }

    fun addMoneyEntry(channel: String, direction: String, amountPaise: Long, note: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            val bid = repository.getBusiness()?.id ?: return@launch
            repository.addMoneyEntry(bid, channel, direction, amountPaise)
            onDone()
        }
    }

    fun addDueParty(name: String, phone: String?, direction: String, balancePaise: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            val bid = repository.getBusiness()?.id ?: return@launch
            repository.addDueParty(bid, name, phone, direction, balancePaise)
            onDone()
        }
    }

    fun adjustDueParty(party: DuePartyEntity, deltaPaise: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.adjustDueParty(party, deltaPaise)
            onDone()
        }
    }

    fun saveShopProfile(
        displayName: String,
        tagline: String?,
        phone: String?,
        email: String?,
        address: String?,
        logoUri: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val bid = repository.getBusiness()?.id ?: return@launch
            repository.database.ledgerDao().insertShopProfile(
                ShopProfileEntity(
                    businessId = bid,
                    displayName = displayName.trim(),
                    tagline = tagline?.trim()?.takeIf { it.isNotEmpty() },
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    email = email?.trim()?.takeIf { it.isNotEmpty() },
                    address = address?.trim()?.takeIf { it.isNotEmpty() },
                    logoUri = logoUri,
                    updatedAt = System.currentTimeMillis()
                )
            )
            onDone()
        }
    }

    fun addCategory(name: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val bid = repository.getBusiness()?.id ?: return@launch
            repository.addCategory(bid, name)
            onDone()
        }
    }

    fun saveLocations(locations: List<LocationEntity>, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.saveLocations(locations)
            onDone()
        }
    }

    fun updateBusinessName(name: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val current = repository.getBusiness() ?: return@launch
            repository.database.stockDao().updateBusiness(
                current.copy(name = name.trim(), updatedAt = System.currentTimeMillis())
            )
            onDone()
        }
    }

    fun toggleFeatureInterest(featureKey: String) {
        viewModelScope.launch { repository.toggleFeatureInterest(featureKey) }
    }

    fun exportSnapshotJson(onResult: (String) -> Unit) {
        viewModelScope.launch { onResult(repository.backupRepository.exportSnapshotJson()) }
    }

    fun exportInventoryCsv(onResult: (String) -> Unit) {
        viewModelScope.launch { onResult(repository.backupRepository.exportInventoryCsv()) }
    }

    fun createLocalBackup(onResult: (String) -> Unit) {
        viewModelScope.launch { onResult(repository.backupRepository.createLocalBackup(getApplication())) }
    }

    fun importSnapshotJson(content: String, onResult: (BackupImportResult) -> Unit) {
        viewModelScope.launch { onResult(repository.backupRepository.importSnapshotJson(content)) }
    }

    fun buildShortageText(label: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val bid = repository.getBusiness()?.id ?: return@launch
            onResult(repository.buildShortageShareText(bid, label))
        }
    }

    fun changeOwnerPin(newPin: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.changeOwnerPin(newPin)
            onDone()
        }
    }
}
