package com.guarafood.app.ui.screens.merchant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.guarafood.app.data.model.FinancialPeriod
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderAction
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.financialSummary
import com.guarafood.app.ui.components.EmptyState
import com.guarafood.app.ui.components.LoadingIndicator
import com.guarafood.app.ui.components.OpenStatusLabel
import com.guarafood.app.ui.components.OrderCard
import com.guarafood.app.ui.components.SecondaryText
import com.guarafood.app.ui.components.TestPaymentNotice
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.screens.orders.LiveOrders
import com.guarafood.app.ui.screens.orders.OrdersFailedState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MerchantOrdersTab(
    store: Store?,
    live: LiveOrders,
    busyIds: Set<String>,
    onOpenChange: (Boolean) -> Unit,
    onOrderAction: (Order, OrderAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var queue by rememberSaveable { mutableStateOf(OrderQueue.NEW) }

    Column(modifier.fillMaxSize()) {
        store?.let { StoreStatusCard(it, live, isBusy = it.id in busyIds, onOpenChange) }
        // Abas fixas: um pedido novo precisa aparecer no contador, seja qual for a aba aberta.
        PrimaryTabRow(selectedTabIndex = queue.ordinal, containerColor = MaterialTheme.colorScheme.background) {
            OrderQueue.entries.forEach { entry ->
                QueueTab(entry, entry.of(live.orders).size, entry == queue) { queue = entry }
            }
        }
        val visibleOrders = queue.of(live.orders)
        when {
            live.isLoading -> LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).padding(48.dp))
            live.hasFailed -> OrdersFailedState()
            visibleOrders.isEmpty() -> EmptyState(
                "Nenhum pedido aqui",
                if (store?.isOpen == false) {
                    "Sua loja está fechada. Abra a loja para receber pedidos."
                } else {
                    "Os pedidos novos aparecem aqui sozinhos."
                },
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "aviso-teste") { TestPaymentNotice() }
                items(visibleOrders, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        actor = OrderActor.LOJA,
                        nowMillis = live.nowMillis,
                        isBusy = order.id in busyIds,
                        onAction = { onOrderAction(order, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueTab(queue: OrderQueue, count: Int, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Tab(
        selected = isSelected,
        onClick = onClick,
        unselectedContentColor = colors.onSurfaceVariant,
    ) {
        Column(
            Modifier.height(76.dp).padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Text(queue.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
            // Pedido novo se destaca mesmo com outra aba aberta.
            val isHighlighted = isSelected || (queue == OrderQueue.NEW && count > 0)
            Badge(
                containerColor = if (isHighlighted) colors.primary else colors.outlineVariant,
                contentColor = if (isHighlighted) colors.onPrimary else colors.onSurface,
            ) { Text("$count") }
        }
    }
}

@Composable
private fun StoreStatusCard(store: Store, live: LiveOrders, isBusy: Boolean, onOpenChange: (Boolean) -> Unit) {
    val today = live.orders.financialSummary(FinancialPeriod.TODAY.startMillis(live.nowMillis))
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SecondaryText("Concluídos hoje: ${today.orderCount}")
                Text(formatBrl(today.grossCents), style = MaterialTheme.typography.titleLarge)
                SecondaryText("Líquido: ${formatBrl(today.netCents)}")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(
                    checked = store.isOpen,
                    onCheckedChange = onOpenChange,
                    enabled = !isBusy,
                    modifier = Modifier.semantics { contentDescription = "Loja aberta" },
                )
                OpenStatusLabel(store.isOpen)
            }
        }
    }
}
