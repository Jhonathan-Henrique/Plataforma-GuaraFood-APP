package com.guarafood.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderAction
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.model.OrderItem
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.actionsFor

/** Cartão usado pelo cliente e pela loja; [actor] define os botões, sempre conforme [OrderStatus]. */
@Composable
fun OrderCard(
    order: Order,
    actor: OrderActor,
    nowMillis: Long,
    isBusy: Boolean,
    onAction: (OrderAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var actionToConfirm by remember { mutableStateOf<OrderAction?>(null) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pedido #${order.shortCode}", style = MaterialTheme.typography.titleMedium)
                SecondaryText(formatElapsed(order.createdAtMillis, nowMillis), Modifier.weight(1f))
            }
            OrderStatusBadge(order.status)
            Text(
                if (actor == OrderActor.LOJA) "Cliente: ${order.customerName}" else order.storeName,
                style = MaterialTheme.typography.titleSmall,
            )
            order.items.forEach { OrderItemLines(it) }
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Total: ${formatBrl(order.totalCents)} • ${order.paymentMethod.label}",
                style = MaterialTheme.typography.titleMedium,
            )
            SecondaryText(
                when (order.deliveryType) {
                    DeliveryType.ENTREGA -> "Entrega: ${order.deliveryAddress}"
                    DeliveryType.RETIRADA -> "Retirada na loja"
                },
            )
            if (!order.status.isFinal) SecondaryText("Previsto até ${formatTime(order.estimatedDeliveryAtMillis)}")
            OrderActions(order.actionsFor(actor), isBusy) { action ->
                if (action.needsConfirmation) actionToConfirm = action else onAction(action)
            }
        }
    }

    actionToConfirm?.let { action ->
        AlertDialog(
            onDismissRequest = { actionToConfirm = null },
            title = { Text("${action.label}?") },
            text = { Text(confirmationText(order, action, actor)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        actionToConfirm = null
                        onAction(action)
                    },
                ) { Text("Sim, continuar") }
            },
            dismissButton = { TextButton(onClick = { actionToConfirm = null }) { Text("Voltar") } },
        )
    }
}

private fun confirmationText(order: Order, action: OrderAction, actor: OrderActor): String {
    val code = "#${order.shortCode}"
    return when {
        action.next == OrderStatus.ESTORNO_PENDENTE_LOJA -> "A loja vai analisar o estorno do pedido $code."
        action.next == OrderStatus.CANCELADO -> "O pedido $code será cancelado. Isso não pode ser desfeito."
        order.status == OrderStatus.ESTORNO_PENDENTE_LOJA ->
            "O estorno do pedido $code será negado e o pedido ficará como concluído. Isso não pode ser desfeito."
        actor == OrderActor.CLIENTE -> "Confirme só se o pedido $code já está com você. Isso não pode ser desfeito."
        else -> "O pedido $code será concluído. Isso não pode ser desfeito."
    }
}

@Composable
private fun OrderItemLines(item: OrderItem) {
    Column {
        Text("${item.quantity}x ${item.name}", style = MaterialTheme.typography.bodyLarge)
        item.options.forEach { SecondaryText("+ ${if (it.quantity > 1) "${it.quantity}x " else ""}${it.name}") }
        if (item.note.isNotEmpty()) SecondaryText("Obs.: ${item.note}")
    }
}

@Composable
private fun OrderActions(actions: List<OrderAction>, isBusy: Boolean, onClick: (OrderAction) -> Unit) {
    if (actions.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        actions.forEachIndexed { index, action ->
            val modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            val label = @Composable { Text(action.label, textAlign = TextAlign.Center) }
            // A ação principal é a última; um cancelamento sozinho não merece tanto destaque.
            if (index == actions.lastIndex && action.next != OrderStatus.CANCELADO) {
                Button({ onClick(action) }, modifier, enabled = !isBusy, shape = MaterialTheme.shapes.medium) { label() }
            } else {
                OutlinedButton({ onClick(action) }, modifier, enabled = !isBusy, shape = MaterialTheme.shapes.medium) {
                    label()
                }
            }
        }
    }
}

@Composable
private fun OrderStatusBadge(status: OrderStatus) {
    val colors = MaterialTheme.colorScheme
    val (background, content) = when (status) {
        OrderStatus.AGUARDANDO_PAGAMENTO -> colors.surfaceVariant to colors.onSurfaceVariant
        OrderStatus.PAGO_AGUARDANDO_LOJA -> colors.primaryContainer to colors.onPrimaryContainer
        OrderStatus.EM_PREPARO, OrderStatus.DESPACHADO -> colors.secondaryContainer to colors.onSecondaryContainer
        OrderStatus.ATRASADO, OrderStatus.ESTORNO_PENDENTE_LOJA -> colors.errorContainer to colors.onErrorContainer
        OrderStatus.CONCLUIDO -> colors.tertiaryContainer to colors.onTertiaryContainer
        OrderStatus.CANCELADO -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    Surface(shape = MaterialTheme.shapes.small, color = background, contentColor = content) {
        Text(
            status.label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/** Sai quando um provedor real for ligado em functions/src/config.ts. */
@Composable
fun TestPaymentNotice(modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            "Pagamento em modo de teste: nenhum valor é cobrado ou repassado.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
fun SecondaryText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
