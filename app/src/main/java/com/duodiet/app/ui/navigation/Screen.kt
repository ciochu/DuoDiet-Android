package com.duodiet.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Planner : Screen("planner", "Planer", Icons.Filled.SoupKitchen, Icons.Outlined.SoupKitchen)
    data object Recipes : Screen("recipes", "Przepisy", Icons.Filled.MenuBook, Icons.Outlined.MenuBook)
    data object Fridge : Screen("fridge", "Lodówka", Icons.Filled.Kitchen, Icons.Outlined.Kitchen)
    data object Shopping : Screen("shopping", "Zakupy", Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart)
    data object Profiles : Screen("profiles", "Rodzina", Icons.Filled.Group, Icons.Outlined.Group)

    // Ekrany podrzędne
    data object Scanner : Screen("scanner", "Skaner", Icons.Filled.DocumentScanner, Icons.Outlined.DocumentScanner)
    data object Optimizer : Screen("optimizer", "Wyrównywacz", Icons.Filled.Tune, Icons.Outlined.Tune)
    data object Catalog : Screen("catalog", "Baza EAN", Icons.Filled.QrCodeScanner, Icons.Outlined.QrCodeScanner)
}
