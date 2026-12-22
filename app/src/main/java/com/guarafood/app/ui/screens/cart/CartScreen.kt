package com.guarafood.app.ui.screens.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.CommissionPolicy
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.data.model.PaymentMethod
import com.guarafood.app.data.model.SelectedOption
import com.guarafood.app.data.model.Store
import com.guarafood.app.ui.components.EmptyState
import com.guarafood.app.ui.components.FoodThumbnail
import com.guarafood.app.ui.components.FormTextField
import com.guarafood.app.ui.components.QuantityStepper
import com.guarafood.app.ui.components.SecondaryText
import com.guarafood.app.ui.components.TestPaymentNotice
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.theme.GuaraFoodTheme

/** O botão "Finalizar pedido" fica na barra inferior do app, para os avisos não o cobrirem. */
@Composable
fun CartScreen(
    cart: Cart,
    onBackClick: () -> Unit,
    onBrowseStoresClick: () -> Unit,
    onAddMoreClick: (String) -> Unit,
    onQuantityChange: (String, Int) -> Unit,
    onRemoveClick: (String) -> Unit,
    onDeliveryTypeChange: (DeliveryType) -> Unit,
    addressError: String?,
    onAddressChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Text("Sacola", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        }
        val store = cart.store
        if (cart.isEmpty || store == null) {
            EmptyState("Sua sacola está vazia", "Escolha um lanche e ele aparece aqui.")
            Button(onBrowseStoresClick, Modifier.align(Alignment.CenterHorizontally)) { Text("Ver lojas") }
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "loja") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(store.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onAddMoreClick(store.id) }) { Text("Adicionar mais itens") }
                }
            }
            items(cart.lines, key = { it.key }) { line ->
                CartLineCard(line, { onQuantityChange(line.key, it) }, { onRemoveClick(line.key) })
            }
            item(key = "recebimento") { DeliveryTypeSection(cart.deliveryType, store, onDeliveryTypeChange) }
            if (cart.deliveryType == DeliveryType.ENTREGA) {
                item(key = "endereco") {
                    FormTextField(
                        cart.deliveryAddress,
                        onAddressChange,
                        "Endereço de entrega",
                        Modifier.fillMaxWidth(),
                        error = addressError,
                        hint = "Rua, número, bairro e ponto de referência.",
                        singleLine = false,
                        capitalization = KeyboardCapitalization.Sentences,
                    )
                }
            }
            item(key = "pagamento") { PaymentMethodSection(cart.paymentMethod, onPaymentMethodChange) }
            item(key = "resumo") { Summary(cart) }
        }
    }
}

@Composable
private fun CartLineCard(line: CartLine, onQuantityChange: (Int) -> Unit, onRemoveClick: () -> Unit) {
    SurfaceCard {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FoodThumbnail(
                line.item.category,
                Modifier.size(60.dp).clip(MaterialTheme.shapes.medium),
                emojiSize = 30.sp,
                emoji = line.item.emoji,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(line.item.name, style = MaterialTheme.typography.titleMedium)
                line.options.forEach { selected ->
                    val price = if (selected.totalCents > 0) " (+ ${formatBrl(selected.totalCents)})" else ""
                    val times = if (selected.quantity > 1) "${selected.quantity}x " else ""
                    SecondaryText("$times${selected.option.name}$price")
                }
                if (line.note.isNotEmpty()) SecondaryText("Obs.: ${line.note}")
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatBrl(line.totalCents), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    QuantityStepper(line.quantity, onQuantityChange, line.item.name, 1..Cart.MAX_LINE_QUANTITY)
                }
                TextButton(onRemoveClick, Modifier.align(Alignment.End)) { Text("Remover") }
            }
        }
    }
}

@Composable
private fun DeliveryTypeSection(selected: DeliveryType, store: Store, onChange: (DeliveryType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Como você quer receber?", style = MaterialTheme.typography.titleLarge)
        ChoiceRow(DeliveryType.entries, selected, { it.label }, onChange)
        SecondaryText(
            when (selected) {
                DeliveryType.ENTREGA -> "Entrega em Guarabira, PB • ${store.deliveryMinMinutes}-${store.deliveryMaxMinutes} min"
                DeliveryType.RETIRADA -> "Retire na loja ${store.name}, ${store.neighborhood}"
            },
        )
    }
}

@Composable
private fun PaymentMethodSection(selected: PaymentMethod, onChange: (PaymentMethod) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Forma de pagamento", style = MaterialTheme.typography.titleLarge)
        ChoiceRow(PaymentMethod.entries, selected, { it.label }, onChange)
    }
}

@Composable
private fun <T> ChoiceRow(choices: List<T>, selected: T, label: (T) -> String, onChange: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        choices.forEachIndexed { index, choice ->
            SegmentedButton(
                selected = choice == selected,
                onClick = { onChange(choice) },
                shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Text(label(choice)) }
        }
    }
}

@Composable
private fun Summary(cart: Cart) {
    val commissionCents = remember(cart) { cart.commissionCents(System.currentTimeMillis()) }
    SurfaceCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryRow("Subtotal", formatBrl(cart.subtotalCents))
            SummaryRow("Taxa de entrega", if (cart.deliveryFeeCents > 0) formatBrl(cart.deliveryFeeCents) else "Grátis")
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SummaryRow("Total", formatBrl(cart.totalCents), MaterialTheme.typography.titleLarge)
            SecondaryText(
                if (commissionCents == 0L) {
                    "Transparência: esta loja está no período grátis e não paga comissão ao GuaraFood neste pedido."
                } else {
                    "Transparência: a loja paga ${formatBrl(commissionCents)} de comissão ao GuaraFood neste pedido " +
                        "(${CommissionPolicy.PERCENT}% dos itens, mín. ${formatBrl(CommissionPolicy.MIN_CENTS)}). " +
                        "Você não paga nada a mais por isso."
                },
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, style: TextStyle = MaterialTheme.typography.bodyLarge) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = style)
        Text(value, style = style)
    }
}

@Composable
private fun SurfaceCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) { content() }
}

@Preview(showBackground = true, backgroundColor = 0xFFFAFAFA, heightDp = 800)
@Composable
private fun CartPreview() {
    val store = Store("1", "Guará Burguer", "Centro", FoodCategory.LANCHES, 4.9, 210, 25, 40, isOpen = true)
    val item = MenuItem("1", "1", "X-Guará Especial", "", 1990, FoodCategory.LANCHES)
    val line = CartLine(item, listOf(SelectedOption(MenuOption("b", "Bacon", 400), 2)), "bem passado", 2)
    GuaraFoodTheme { CartScreen(Cart(store, listOf(line)), {}, {}, {}, { _, _ -> }, {}, {}, null, {}, {}) }
}

@Composable
fun ConfirmOrderDialog(cart: Cart, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enviar pedido?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${cart.store?.name.orEmpty()} • ${formatBrl(cart.totalCents)}")
                Text(
                    when (cart.deliveryType) {
                        DeliveryType.ENTREGA -> "Entregar em: ${cart.deliveryAddress}"
                        DeliveryType.RETIRADA -> "Você retira na loja."
                    },
                )
                Text("Pagamento: ${cart.paymentMethod.label}")
                Text("Dá para cancelar só até a loja aceitar.")
                TestPaymentNotice()
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Enviar pedido") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Voltar") } },
    )
}
