package com.guarafood.app.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.guarafood.app.data.AppContainer
import com.guarafood.app.data.model.CommissionPolicy
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.ui.components.AmberBadge
import com.guarafood.app.ui.components.EmptyState
import com.guarafood.app.ui.components.FoodThumbnail
import com.guarafood.app.ui.components.StoreCard
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.components.tint
import com.guarafood.app.ui.theme.GuaraFoodTheme

private val ScreenPadding = 16.dp

@Composable
fun HomeScreen(
    onStoreClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onItemClick: (String) -> Unit,
    viewModel: HomeViewModel = viewModel { HomeViewModel(AppContainer.storeRepository) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(uiState, viewModel::onCategoryClick, onStoreClick, onSearchClick, onNotificationsClick, onItemClick)
}

@Composable
private fun HomeContent(
    uiState: HomeUiState,
    onCategoryClick: (FoodCategory) -> Unit,
    onStoreClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onItemClick: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        HomeHeader(onSearchClick, onNotificationsClick)
        LazyColumn(contentPadding = PaddingValues(vertical = 16.dp)) {
            item(key = "categorias") { CategoryRow(uiState.selectedCategory, onCategoryClick) }
            item(key = "banners") { BannerRow(Modifier.padding(top = 20.dp)) }
            if (uiState.mostOrdered.isNotEmpty()) {
                item(key = "titulo-mais-pedidos") {
                    // Enquanto nenhum item tem pedidos contados, não há "mais pedidos" de verdade.
                    val hasOrders = uiState.mostOrdered.any { it.item.orderCount > 0 }
                    SectionTitle(if (hasOrders) "Mais pedidos em Guarabira" else "Novidades em Guarabira")
                }
                item(key = "mais-pedidos") {
                    // Trocar o filtro recria a lista, para ela voltar ao início.
                    key(uiState.selectedCategory) { MostOrderedRow(uiState.mostOrdered, onStoreClick, onItemClick) }
                }
            }
            item(key = "titulo-ranking") { SectionTitle("Ranking de Restaurantes", showStar = true) }
            if (uiState.ranking.isEmpty()) {
                item(key = "ranking-vazio") {
                    EmptyState(
                        "Nenhuma loja por aqui",
                        if (uiState.selectedCategory == null) {
                            "Verifique sua internet ou volte mais tarde: novas lojas estão chegando."
                        } else {
                            "Toque na categoria de novo para ver todas."
                        },
                    )
                }
            }
            itemsIndexed(uiState.ranking, key = { _, store -> store.id }) { index, store ->
                StoreCard(
                    store = store,
                    onClick = { onStoreClick(store.id) },
                    position = index + 1,
                    modifier = Modifier.padding(horizontal = ScreenPadding, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(onSearchClick: () -> Unit, onNotificationsClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = ScreenPadding, end = 6.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        "Entregar em",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("Guarabira, PB", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = onNotificationsClick) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Notificações")
                }
            }
            Surface(
                onClick = onSearchClick,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Text("Busque lanches, restaurantes...", style = MaterialTheme.typography.bodyLarge)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun CategoryRow(selected: FoodCategory?, onCategoryClick: (FoodCategory) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(FoodCategory.entries, key = { it.name }) { category ->
            val isSelected = category == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(selected = isSelected, role = Role.Tab) { onCategoryClick(category) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .width(64.dp),
            ) {
                val border = if (isSelected) {
                    Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), CircleShape)
                } else {
                    Modifier
                }
                Box(
                    Modifier.size(60.dp).clip(CircleShape).background(category.tint).then(border),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(category.emoji, fontSize = 28.sp)
                }
                Text(
                    category.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

private data class Banner(val overline: String, val title: String, val subtitle: String, val emoji: String)

private val Banners = listOf(
    Banner(
        "O DELIVERY DE GUARABIRA",
        "Taxa justa para Guarabira",
        "Só ${CommissionPolicy.PERCENT}% por pedido para as lojas",
        "🍔",
    ),
    Banner(
        "SEJA UM PARCEIRO",
        "${CommissionPolicy.FREE_TRIAL_DAYS} dias grátis",
        "Para os primeiros parceiros",
        "🤝",
    ),
)

@Composable
private fun BannerRow(modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = ScreenPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(Banners, key = { it.title }) { banner ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillParentMaxWidth(0.94f),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(banner.overline, style = MaterialTheme.typography.labelMedium)
                        Text(banner.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            banner.subtitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Text(banner.emoji, fontSize = 60.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, showStar: Boolean = false) {
    Row(
        Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = 26.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        if (showStar) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun MostOrderedRow(
    items: List<PopularItem>,
    onStoreClick: (String) -> Unit,
    onItemClick: (String) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.item.id }) { popular ->
            Card(
                onClick = { onStoreClick(popular.item.storeId) },
                modifier = Modifier.width(164.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Box {
                    FoodThumbnail(
                        popular.item.category,
                        Modifier.fillMaxWidth().height(120.dp),
                        emojiSize = 44.sp,
                        emoji = popular.item.emoji,
                    )
                    if (popular.item.isMostOrdered) {
                        AmberBadge("Mais pedido", Modifier.padding(8.dp))
                    }
                }
                Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 4.dp)) {
                    Text(
                        popular.item.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        popular.storeName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatBrl(popular.item.currentPriceCents), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.weight(1f))
                        AddButton(popular.item, onClick = { onItemClick(popular.item.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AddButton(item: MenuItem, onClick: () -> Unit) {
    FilledIconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(Icons.Filled.Add, contentDescription = "Adicionar ${item.name}", modifier = Modifier.size(20.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFAFAFA, heightDp = 900)
@Composable
private fun HomePreview() {
    val store = Store("1", "Guará Burguer", "Centro", FoodCategory.LANCHES, 4.9, 210, 25, 40, isOpen = true)
    val item = MenuItem("1", "1", "X-Guará Especial", "", 1990, FoodCategory.LANCHES, 320)
    GuaraFoodTheme {
        HomeContent(HomeUiState(null, listOf(PopularItem(item, store.name)), listOf(store)), {}, {}, {}, {}, {})
    }
}
