package com.guarafood.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.guarafood.app.R

enum class BottomTab(val route: String, val label: String) {
    HOME(Routes.HOME, "Início"),
    SEARCH(Routes.SEARCH, "Busca"),
    ORDERS(Routes.ORDERS, "Pedidos"),
    PROFILE(Routes.PROFILE, "Perfil"),
}

@Composable
private fun BottomTab.icon(selected: Boolean): Painter = when (this) {
    BottomTab.HOME -> rememberVectorPainter(if (selected) Icons.Filled.Home else Icons.Outlined.Home)
    BottomTab.SEARCH -> rememberVectorPainter(Icons.Filled.Search)
    BottomTab.ORDERS -> painterResource(R.drawable.ic_receipt)
    BottomTab.PROFILE -> rememberVectorPainter(if (selected) Icons.Filled.Person else Icons.Outlined.Person)
}

@Composable
fun GuaraFoodBottomBar(currentRoute: String?, onTabClick: (BottomTab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            BottomTab.entries.forEach { tab ->
                val selected = tab.route == currentRoute
                NavigationBarItem(
                    selected = selected,
                    onClick = { onTabClick(tab) },
                    icon = { Icon(tab.icon(selected), contentDescription = null) },
                    label = { Text(tab.label) },
                    colors = appNavigationItemColors(),
                )
            }
        }
    }
}

@Composable
internal fun appNavigationItemColors(): NavigationBarItemColors = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.primary,
    selectedTextColor = MaterialTheme.colorScheme.primary,
    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)
