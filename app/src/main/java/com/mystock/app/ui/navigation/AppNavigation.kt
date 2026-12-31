package com.mystock.app.ui.navigation

sealed interface AppRoute {
    data object Language : AppRoute
    data object AccountSetup : AppRoute
    data object BusinessSetup : AppRoute
    data object LocationSetup : AppRoute
    data object Home : AppRoute
    data object Inventory : AppRoute
    data class ProductEditor(
        val productId: String? = null,
        val barcode: String? = null,
        val qrPayload: String? = null
    ) : AppRoute
    data class StockAdjust(
        val productId: String,
        val locationId: String,
        val rolledState: String = "NONE"
    ) : AppRoute
    data class Transfer(
        val productId: String? = null,
        val fromLocationId: String? = null
    ) : AppRoute
    data object Scanner : AppRoute
    data object AuditLog : AppRoute
    data object Backup : AppRoute
    data object Profile : AppRoute
    data object Money : AppRoute
    data object Dues : AppRoute
    data object Settings : AppRoute
    data object LocationsManager : AppRoute
    data object ComingSoon : AppRoute
    data object ChangePin : AppRoute
}

enum class MainTab(val route: AppRoute) {
    HOME(AppRoute.Home),
    INVENTORY(AppRoute.Inventory),
    MONEY(AppRoute.Money),
    DUES(AppRoute.Dues),
    MENU(AppRoute.Settings)
}
