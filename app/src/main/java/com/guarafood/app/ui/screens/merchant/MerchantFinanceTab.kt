package com.guarafood.app.ui.screens.merchant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.guarafood.app.data.model.CommissionPolicy
import com.guarafood.app.data.model.FinancialPeriod
import com.guarafood.app.data.model.FinancialSummary
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.financialSummary
import com.guarafood.app.data.model.netCents
import com.guarafood.app.data.model.pendingSummary
import com.guarafood.app.ui.components.EmptyState
import com.guarafood.app.ui.components.LoadingIndicator
import com.guarafood.app.ui.components.SecondaryText
import com.guarafood.app.ui.components.TestPaymentNotice
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.components.formatDate
import com.guarafood.app.ui.components.formatDateTime
import com.guarafood.app.ui.screens.orders.LiveOrders
import com.guarafood.app.ui.screens.orders.OrdersFailedState
import java.util.concurrent.TimeUnit

@Composable
internal fun MerchantFinanceTab(
    store: Store?,
    live: LiveOrders,
    pixKey: String?,
    modifier: Modifier = Modifier,
) {
    var period by rememberSaveable { mutableStateOf(FinancialPeriod.TODAY) }
    val since = period.startMillis(live.nowMillis)
    val sales = live.orders.filter { it.status == OrderStatus.CONCLUIDO && it.createdAtMillis >= since }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        store?.commissionFreeUntilMillis?.takeIf { live.nowMillis < it }?.let { freeUntil ->
            item(key = "comissao-gratis") { FreeCommissionCard(freeUntil, live.nowMillis) }
        }
        item(key = "periodo") { PeriodSwitch(period) { period = it } }
        when {
            live.isLoading -> item(key = "carregando") { LoadingIndicator(Modifier.padding(32.dp)) }
            live.hasFailed -> item(key = "falha") { OrdersFailedState() }
            else -> {
                item(key = "resumo") {
                    SummaryCard(
                        summary = live.orders.financialSummary(since),
                        pending = live.orders.pendingSummary(),
                        isCommissionFree = store?.isCommissionFree(live.nowMillis) == true,
                    )
                }
                item(key = "aviso-teste") { TestPaymentNotice() }
                item(key = "repasse") { PayoutCard(pixKey) }
                item(key = "titulo-vendas") {
                    Text(
                        "Vendas do período",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                if (sales.isEmpty()) {
                    item(key = "sem-vendas") {
                        EmptyState("Nenhuma venda concluída", "Os pedidos entram aqui quando são concluídos.")
                    }
                }
                items(sales, key = { it.id }) { SaleRow(it) }
            }
        }
    }
}

@Composable
private fun PeriodSwitch(selected: FinancialPeriod, onSelect: (FinancialPeriod) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        FinancialPeriod.entries.forEachIndexed { index, period ->
            SegmentedButton(
                selected = period == selected,
                onClick = { onSelect(period) },
                shape = SegmentedButtonDefaults.itemShape(index, FinancialPeriod.entries.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Text(period.label) }
        }
    }
}

@Composable
private fun FreeCommissionCard(freeUntilMillis: Long, nowMillis: Long) {
    val daysLeft = TimeUnit.MILLISECONDS.toDays(freeUntilMillis - nowMillis)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Comissão grátis até ${formatDate(freeUntilMillis)}", style = MaterialTheme.typography.titleMedium)
            Text(
                when (daysLeft) {
                    0L -> "Falta menos de 1 dia. "
                    1L -> "Falta 1 dia. "
                    else -> "Faltam $daysLeft dias. "
                } + "Até lá, você recebe 100% de cada pedido. Depois, a comissão é de $CommissionRule",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private val CommissionRule =
    "${CommissionPolicy.PERCENT}% sobre os itens, mín. ${formatBrl(CommissionPolicy.MIN_CENTS)} por pedido."

@Composable
private fun SummaryCard(summary: FinancialSummary, pending: FinancialSummary, isCommissionFree: Boolean) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.primary, contentColor = colors.onPrimary),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Líquido do Parceiro", style = MaterialTheme.typography.bodyMedium)
            Text(formatBrl(summary.netCents), style = MaterialTheme.typography.headlineMedium)
            HorizontalDivider(color = colors.onPrimary.copy(alpha = 0.4f))
            AmountRow("Vendas Brutas (${summary.orderCount})", formatBrl(summary.grossCents))
            AmountRow("Comissão GuaraFood", "- ${formatBrl(summary.commissionCents)}")
            Text(
                if (isCommissionFree) "Pedidos do período grátis não pagam comissão." else CommissionRule,
                style = MaterialTheme.typography.bodySmall,
            )
            if (pending.orderCount > 0) {
                Text(
                    "Em andamento, fora desta soma: ${formatBrl(pending.grossCents)} (${pending.orderCount})",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun PayoutCard(pixKey: String?) {
    WhiteCard {
        Text("Dados de repasse", style = MaterialTheme.typography.titleMedium)
        AmountRow("Chave Pix", pixKey ?: "Carregando...")
        SecondaryText("O repasse automático ainda não está ativo.")
    }
}

@Composable
private fun SaleRow(order: Order) {
    WhiteCard {
        AmountRow("Pedido #${order.shortCode}", "+ ${formatBrl(order.netCents)}")
        SecondaryText(formatDateTime(order.createdAtMillis))
        val commission =
            if (order.commissionAmount == 0L) "sem comissão" else "- ${formatBrl(order.commissionAmount)} (comissão)"
        SecondaryText("${formatBrl(order.totalCents)} (venda) $commission")
    }
}

@Composable
private fun WhiteCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

@Composable
private fun AmountRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
