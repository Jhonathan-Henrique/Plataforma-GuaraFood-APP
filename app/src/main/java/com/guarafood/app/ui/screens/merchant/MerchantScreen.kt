package com.guarafood.app.ui.screens.merchant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.guarafood.app.R
import com.guarafood.app.data.AppContainer
import com.guarafood.app.notifications.NewOrderAlert
import com.guarafood.app.ui.components.SecondaryText
import com.guarafood.app.ui.navigation.appNavigationItemColors

private enum class MerchantTab(val label: String, val title: String, val icon: Int) {
    ORDERS("Pedidos", "GuaraFood Parceiro", R.drawable.ic_receipt),
    MENU("Meu Cardápio", "Meu Cardápio", R.drawable.ic_cardapio),
    FINANCE("Financeiro", "Financeiro", R.drawable.ic_financeiro),
}

/** Painel do Lojista, com a própria barra de abas. Voltar leva ao Perfil do cliente. */
@Composable
fun MerchantScreen(
    storeId: String,
    onBackClick: () -> Unit,
    viewModel: MerchantViewModel = viewModel(key = storeId) {
        MerchantViewModel(storeId, AppContainer.merchantRepository, AppContainer.orderRepository)
    },
) {
    val store by viewModel.store.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val busyIds by viewModel.busyIds.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MerchantTab.ORDERS) }
    val snackbarHostState = remember { SnackbarHostState() }

    NewOrderAlertsEffect()

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onMessageShown()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { MerchantTopBar(tab.title, store?.name.orEmpty(), onBackClick) },
        bottomBar = { MerchantBottomBar(tab) { tab = it } },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (tab) {
            MerchantTab.ORDERS ->
                MerchantOrdersTab(store, orders, busyIds, viewModel::onOpenChange, viewModel::onOrderAction, modifier)
            MerchantTab.MENU -> {
                val menu by viewModel.menu.collectAsStateWithLifecycle()
                val editor by viewModel.editor.collectAsStateWithLifecycle()
                MerchantMenuTab(
                    items = menu,
                    busyIds = busyIds,
                    onAddClick = viewModel::onAddItemClick,
                    onEditClick = viewModel::onEditItemClick,
                    onAvailableChange = viewModel::onAvailableChange,
                    modifier = modifier,
                )
                editor?.let {
                    MenuItemEditor(it, viewModel::onEditorChange, viewModel::onEditorSave, viewModel::onEditorDismiss)
                }
            }
            MerchantTab.FINANCE -> {
                val pixKey by viewModel.pixKey.collectAsStateWithLifecycle()
                MerchantFinanceTab(store, orders, pixKey, modifier)
            }
        }
    }
}

/** Liga os alertas deste aparelho e, no Android 13 ou mais novo, pede a permissão uma vez a cada visita ao painel. */
@Composable
private fun NewOrderAlertsEffect() {
    val context = LocalContext.current
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        NewOrderAlert.createChannel(context)
        AppContainer.storeAlertsRepository.enable()
        if (hasAsked || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@LaunchedEffect
        hasAsked = true
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            permissionRequest.launch(permission)
        }
    }
}

@Composable
private fun MerchantTopBar(title: String, storeName: String, onBackClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Sair do painel")
                }
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    SecondaryText(storeName)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun MerchantBottomBar(selected: MerchantTab, onTabClick: (MerchantTab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            MerchantTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onTabClick(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { Text(tab.label) },
                    colors = appNavigationItemColors(),
                )
            }
        }
    }
}
