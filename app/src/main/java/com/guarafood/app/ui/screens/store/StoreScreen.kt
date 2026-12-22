package com.guarafood.app.ui.screens.store

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.guarafood.app.data.AppContainer
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.ui.components.AmberBadge
import com.guarafood.app.ui.components.DeliveryTimeLabel
import com.guarafood.app.ui.components.EmptyState
import com.guarafood.app.ui.components.FoodThumbnail
import com.guarafood.app.ui.components.PriceLabel
import com.guarafood.app.ui.components.RatingLabel
import com.guarafood.app.ui.components.formatBrl

@Composable
fun StoreScreen(
    storeId: String,
    onBackClick: () -> Unit,
    onItemClick: (String) -> Unit,
    viewModel: StoreViewModel = viewModel(key = storeId) { StoreViewModel(storeId, AppContainer.storeRepository) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var openStoryIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val store = uiState.store

    Box(Modifier.fillMaxSize()) {
        if (store != null) {
            LazyColumn {
                item(key = "dados") { StoreHeader(store) }
                if (uiState.stories.isNotEmpty()) {
                    item(key = "videos") { StoriesSection(uiState.stories, onStoryClick = { openStoryIndex = it }) }
                }
                item(key = "abas") { MenuTabs(uiState.tabs, uiState.selectedTab, viewModel::onTabClick) }
                if (uiState.tabs.isEmpty()) {
                    item(key = "sem-cardapio") { EmptyState("Cardápio em breve", "A loja ainda está montando o cardápio.") }
                }
                items(uiState.visibleItems, key = { it.id }) { item ->
                    MenuItemRow(item, onClick = { onItemClick(item.id) })
                }
                item(key = "recuo") { Spacer(Modifier.navigationBarsPadding()) }
            }
        } else if (!uiState.isLoading) {
            EmptyState(
                "Loja não encontrada",
                "Ela pode ter saído do GuaraFood.",
                Modifier.align(Alignment.Center),
            )
        }
        FilledIconButton(
            onClick = onBackClick,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.statusBarsPadding().padding(12.dp),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
        }
    }

    openStoryIndex?.let { index ->
        StoryPlayer(
            stories = uiState.stories,
            initialIndex = index,
            onClose = { openStoryIndex = null },
            onItemClick = { itemId ->
                openStoryIndex = null
                onItemClick(itemId)
            },
        )
    }
}

private val CoverHeight = 180.dp
private val LogoSize = 76.dp

@Composable
private fun StoreHeader(store: Store) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        Box {
            FoodThumbnail(store.category, Modifier.fillMaxWidth().height(CoverHeight), emojiSize = 84.sp)
            StoreLogo(store, Modifier.padding(start = 16.dp, top = CoverHeight - LogoSize / 2))
            StatusBadge(store.isOpen, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp))
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("${store.name} - ${store.neighborhood}", style = MaterialTheme.typography.headlineMedium)
            RatingLabel(store.rating, store.reviewCount, reviewText = "(${store.reviewCount} avaliações)")
            Row(verticalAlignment = Alignment.CenterVertically) {
                DeliveryTimeLabel(store)
                Text(
                    " • Entrega ${formatBrl(store.deliveryFeeCents)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Iniciais da loja até existir upload de logotipo. */
@Composable
private fun StoreLogo(store: Store, modifier: Modifier = Modifier) {
    val initials = store.name.split(" ").filter { it.length > 2 }.take(2).joinToString("") { it.take(1).uppercase() }
    Surface(
        modifier = modifier.size(LogoSize).clearAndSetSemantics { },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box(
            Modifier.padding(4.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun StatusBadge(isOpen: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (isOpen) colors.tertiaryContainer else colors.surfaceVariant,
        contentColor = if (isOpen) colors.onTertiaryContainer else colors.onSurfaceVariant,
    ) {
        Text(
            if (isOpen) "Aberto" else "Fechado",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun StoriesSection(stories: List<MenuStory>, onStoryClick: (Int) -> Unit) {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        Text(
            "Vídeos do Cardápio",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 10.dp).semantics { heading() },
        )
        LazyRow(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(stories, key = { _, story -> story.video.id }) { index, story ->
                Column(
                    Modifier
                        .width(136.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClickLabel = "Assistir ao vídeo") { onStoryClick(index) },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FoodThumbnail(
                            story.item.category,
                            Modifier.fillMaxWidth().height(92.dp).clip(MaterialTheme.shapes.medium),
                            emojiSize = 46.sp,
                            emoji = story.item.emoji,
                        )
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                .padding(6.dp),
                        )
                    }
                    Text(
                        story.video.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuTabs(tabs: List<String>, selectedTab: String?, onTabClick: (String) -> Unit) {
    if (tabs.isEmpty()) return
    PrimaryScrollableTabRow(
        selectedTabIndex = tabs.indexOf(selectedTab).coerceAtLeast(0),
        edgePadding = 4.dp,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        tabs.forEach { tab ->
            Tab(
                selected = tab == selectedTab,
                onClick = { onTabClick(tab) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text(tab, style = MaterialTheme.typography.titleSmall) },
            )
        }
    }
}

@Composable
private fun MenuItemRow(item: MenuItem, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 16.dp)) {
        Row(
            Modifier.padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FoodThumbnail(
                item.category,
                Modifier.size(88.dp).clip(MaterialTheme.shapes.medium),
                emojiSize = 40.sp,
                emoji = item.emoji,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (item.isMostOrdered) AmberBadge("Mais pedido")
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                PriceLabel(item)
            }
            FilledIconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "Adicionar ${item.name}")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
