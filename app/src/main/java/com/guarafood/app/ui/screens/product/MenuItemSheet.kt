package com.guarafood.app.ui.screens.product

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.ui.components.AmberBadge
import com.guarafood.app.ui.components.FoodThumbnail
import com.guarafood.app.ui.components.PriceLabel
import com.guarafood.app.ui.components.QuantityStepper
import com.guarafood.app.ui.components.formatBrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuItemSheet(state: MenuItemSheetState, viewModel: MenuItemSheetViewModel) {
    ModalBottomSheet(
        onDismissRequest = viewModel::close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.imePadding()) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ItemSummary(state)
                if (state.item.options.isNotEmpty()) OptionsSection(state, viewModel::onOptionChange)
                NoteField(state.note, viewModel::onNoteChange)
            }
            AddBar(state, viewModel::onQuantityChange, viewModel::onAddClick)
        }
    }

    state.storeToReplace?.let { storeName ->
        AlertDialog(
            onDismissRequest = viewModel::onReplaceCancel,
            title = { Text("Trocar de loja?") },
            text = { Text("Sua sacola tem itens de $storeName. Para adicionar este item, ela será esvaziada.") },
            confirmButton = { TextButton(viewModel::onReplaceConfirm) { Text("Esvaziar e adicionar") } },
            dismissButton = { TextButton(viewModel::onReplaceCancel) { Text("Manter sacola") } },
        )
    }
}

@Composable
private fun ItemSummary(state: MenuItemSheetState) {
    val item = state.item
    FoodThumbnail(
        item.category,
        Modifier.fillMaxWidth().height(190.dp).clip(MaterialTheme.shapes.large),
        emojiSize = 100.sp,
        emoji = item.emoji,
    )
    if (item.isMostOrdered || item.promoPriceCents != null) {
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.isMostOrdered) AmberBadge("Mais pedido")
            if (item.promoPriceCents != null) AmberBadge("Promoção")
        }
    }
    Text(item.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(
        item.description,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PriceLabel(item)
    Text(
        "Vendido por ${state.store.name}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun OptionsSection(state: MenuItemSheetState, onOptionChange: (MenuOption, Int) -> Unit) {
    Column(Modifier.padding(top = 12.dp)) {
        Text("Adicionais", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        state.item.options.forEach { option ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(option.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (option.priceCents > 0) "+ ${formatBrl(option.priceCents)}" else "Sem custo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                QuantityStepper(
                    quantity = state.quantityOf(option),
                    onQuantityChange = { onOptionChange(option, it) },
                    subject = option.name,
                    range = 0..option.maxQuantity,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun NoteField(note: String, onNoteChange: (String) -> Unit) {
    OutlinedTextField(
        value = note,
        onValueChange = onNoteChange,
        label = { Text("Observação para a cozinha") },
        placeholder = { Text("Ex.: bem passado, sem maionese") },
        supportingText = { Text("${note.length}/${MenuItemSheetViewModel.MAX_NOTE_LENGTH}") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = MaterialTheme.shapes.medium,
        maxLines = 3,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
    )
}

@Composable
private fun AddBar(state: MenuItemSheetState, onQuantityChange: (Int) -> Unit, onAddClick: () -> Unit) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.store.isOpen) {
            QuantityStepper(state.quantity, onQuantityChange, state.item.name, 1..Cart.MAX_LINE_QUANTITY)
        }
        Button(
            onClick = onAddClick,
            enabled = state.store.isOpen,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
        ) {
            Text(
                if (state.store.isOpen) {
                    "Adicionar à sacola • ${formatBrl(state.toCartLine().totalCents)}"
                } else {
                    "Loja fechada no momento"
                },
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}
