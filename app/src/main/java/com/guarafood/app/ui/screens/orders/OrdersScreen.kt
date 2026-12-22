package com.guarafood.app.ui.screens.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.guarafood.app.data.AppContainer
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.ui.components.EmptyState
import com.guarafood.app.ui.components.LoadingIndicator
import com.guarafood.app.ui.components.OrderCard
import com.guarafood.app.ui.components.TestPaymentNotice

@Composable
fun OrdersScreen(
    onLoginClick: () -> Unit,
    onNotice: (String) -> Unit,
    viewModel: OrdersViewModel = viewModel {
        OrdersViewModel(AppContainer.authRepository, AppContainer.orderRepository)
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val busyOrderIds by viewModel.busyOrderIds.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val live = uiState

    LaunchedEffect(message) {
        message?.let {
            onNotice(it)
            viewModel.onMessageShown()
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            "Pedidos",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(16.dp).semantics { heading() },
        )
        when {
            live == null -> {
                EmptyState("Acompanhe seus pedidos", "Entre na sua conta para ver o andamento de cada um.")
                Button(onLoginClick, Modifier.align(Alignment.CenterHorizontally)) { Text("Entrar") }
            }
            live.isLoading -> LoadingIndicator(Modifier.align(Alignment.CenterHorizontally).padding(48.dp))
            live.hasFailed -> OrdersFailedState()
            live.orders.isEmpty() ->
                EmptyState("Você ainda não fez pedidos", "Quando pedir, você acompanha a entrega por aqui.")
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "aviso-teste") { TestPaymentNotice() }
                items(live.orders, key = { it.id }) { order ->
                    OrderCard(
                        order = order,
                        actor = OrderActor.CLIENTE,
                        nowMillis = live.nowMillis,
                        isBusy = order.id in busyOrderIds,
                        onAction = { viewModel.onAction(order, it) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun OrdersFailedState() {
    EmptyState("Não foi possível carregar os pedidos", "Verifique sua internet. O app tenta de novo sozinho.")
}
