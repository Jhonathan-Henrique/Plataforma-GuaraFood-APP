package com.guarafood.app.ui.screens.merchant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.ui.components.CategoryPicker
import com.guarafood.app.ui.components.EmptyState
import com.guarafood.app.ui.components.FoodThumbnail
import com.guarafood.app.ui.components.FormTextField
import com.guarafood.app.ui.components.LoadingIndicator
import com.guarafood.app.ui.components.PriceLabel
import com.guarafood.app.ui.components.SecondaryText

/** [items] nulo indica que o cardápio ainda está carregando. */
@Composable
internal fun MerchantMenuTab(
    items: List<MenuItem>?,
    busyIds: Set<String>,
    onAddClick: () -> Unit,
    onEditClick: (MenuItem) -> Unit,
    onAvailableChange: (MenuItem, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        Button(
            onClick = onAddClick,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("Adicionar Item", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
        }
        when {
            items == null -> LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).padding(48.dp))
            items.isEmpty() -> EmptyState("Seu cardápio está vazio", "Adicione o primeiro item para começar a vender.")
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items.sortedWith(compareBy({ it.section }, { it.name })), key = { it.id }) { item ->
                    MerchantItemCard(
                        item = item,
                        isBusy = item.id in busyIds,
                        onEditClick = { onEditClick(item) },
                        onAvailableChange = { onAvailableChange(item, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MerchantItemCard(
    item: MenuItem,
    isBusy: Boolean,
    onEditClick: () -> Unit,
    onAvailableChange: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FoodThumbnail(
                item.category,
                Modifier.size(72.dp).clip(MaterialTheme.shapes.medium),
                emojiSize = 34.sp,
                emoji = item.emoji,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                SecondaryText(item.section)
                if (item.description.isNotEmpty()) {
                    Text(
                        item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PriceLabel(item)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(
                    checked = item.isAvailable,
                    onCheckedChange = onAvailableChange,
                    enabled = !isBusy,
                    modifier = Modifier.semantics { contentDescription = "${item.name} disponível" },
                )
                SecondaryText(if (item.isAvailable) "Disponível" else "Pausado")
                IconButton(onClick = onEditClick) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar ${item.name}")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MenuItemEditor(
    state: ItemEditorState,
    onFormChange: (MenuItemForm) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val form = state.form
    val enabled = !state.isSaving
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                if (state.original == null) "Adicionar item" else "Editar item",
                style = MaterialTheme.typography.headlineSmall,
            )
            FormTextField(
                form.name,
                { onFormChange(form.copy(name = it)) },
                "Nome do item",
                Modifier.fillMaxWidth(),
                error = state.errors.name,
                enabled = enabled,
                capitalization = KeyboardCapitalization.Words,
            )
            FormTextField(
                form.description,
                { onFormChange(form.copy(description = it)) },
                "Descrição (opcional)",
                Modifier.fillMaxWidth(),
                error = state.errors.description,
                enabled = enabled,
                singleLine = false,
                capitalization = KeyboardCapitalization.Sentences,
            )
            CategoryPicker(form.category, { onFormChange(form.copy(category = it)) }, enabled)
            FormTextField(
                form.section,
                { onFormChange(form.copy(section = it)) },
                "Aba do cardápio (opcional)",
                Modifier.fillMaxWidth(),
                error = state.errors.section,
                hint = "Ex.: Combos. Vazio usa a categoria.",
                enabled = enabled,
                capitalization = KeyboardCapitalization.Words,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormTextField(
                    form.price,
                    { onFormChange(form.copy(price = it)) },
                    "Preço (R$)",
                    Modifier.weight(1f),
                    error = state.errors.price,
                    enabled = enabled,
                    keyboardType = KeyboardType.Decimal,
                )
                FormTextField(
                    form.promoPrice,
                    { onFormChange(form.copy(promoPrice = it)) },
                    "Promoção (R$)",
                    Modifier.weight(1f),
                    error = state.errors.promoPrice,
                    hint = "Vazio: sem promoção.",
                    enabled = enabled,
                    keyboardType = KeyboardType.Decimal,
                )
            }
            state.failure?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = onSave,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (state.isSaving) {
                    LoadingIndicator(Modifier.size(22.dp))
                } else {
                    Text("Salvar item", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
