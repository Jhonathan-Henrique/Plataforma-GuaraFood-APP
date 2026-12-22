package com.guarafood.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.guarafood.app.data.AppContainer
import com.guarafood.app.data.model.Cart
import com.guarafood.app.ui.components.BottomActionBar
import com.guarafood.app.ui.components.cartBarText
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.screens.auth.AuthFormActions
import com.guarafood.app.ui.screens.auth.AuthFormViewModel
import com.guarafood.app.ui.screens.auth.AuthGateModal
import com.guarafood.app.ui.screens.auth.AuthGateReason
import com.guarafood.app.ui.screens.auth.AuthGateViewModel
import com.guarafood.app.ui.screens.auth.GoogleTokenResult
import com.guarafood.app.ui.screens.auth.clearGoogleAccountChoice
import com.guarafood.app.ui.screens.auth.requestGoogleIdToken
import com.guarafood.app.ui.screens.cart.CartScreen
import com.guarafood.app.ui.screens.cart.CartViewModel
import com.guarafood.app.ui.screens.cart.ConfirmOrderDialog
import com.guarafood.app.ui.screens.home.HomeScreen
import com.guarafood.app.ui.screens.merchant.MerchantScreen
import com.guarafood.app.ui.screens.merchant.StoreOnboardingScreen
import com.guarafood.app.ui.screens.orders.OrdersScreen
import com.guarafood.app.ui.screens.product.MenuItemSheet
import com.guarafood.app.ui.screens.product.MenuItemSheetViewModel
import com.guarafood.app.ui.screens.profile.ProfileScreen
import com.guarafood.app.ui.screens.profile.ProfileShortcut
import com.guarafood.app.ui.screens.search.SearchScreen
import com.guarafood.app.ui.screens.store.StoreScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun GuaraFoodApp(
    isMerchantPanelRequested: Boolean = false,
    onMerchantPanelOpened: () -> Unit = {},
    authGate: AuthGateViewModel = viewModel { AuthGateViewModel(AppContainer.authRepository) },
    authForm: AuthFormViewModel = viewModel { AuthFormViewModel(AppContainer.authRepository) },
    cartViewModel: CartViewModel = viewModel {
        CartViewModel(AppContainer.cartRepository, AppContainer.storeRepository, AppContainer.orderRepository)
    },
    itemSheet: MenuItemSheetViewModel = viewModel {
        MenuItemSheetViewModel(AppContainer.storeRepository, AppContainer.cartRepository)
    },
) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val currentUser by authGate.currentUser.collectAsStateWithLifecycle()
    val gateReason by authGate.gateReason.collectAsStateWithLifecycle()
    val resumeAfterLogin by authGate.resumeAfterLogin.collectAsStateWithLifecycle()
    val authFormState by authForm.uiState.collectAsStateWithLifecycle()
    val cart by cartViewModel.cart.collectAsStateWithLifecycle()
    val checkout by cartViewModel.checkout.collectAsStateWithLifecycle()
    val openItem by itemSheet.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun showNotice(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun signInWithGoogle() {
        authForm.onGoogleStart()
        scope.launch {
            val result = try {
                requestGoogleIdToken(context)
            } catch (e: CancellationException) {
                // Girar a tela, por exemplo, encerra a escolha de conta; o formulário precisa voltar a aceitar toques.
                authForm.onGoogleResult(GoogleTokenResult.Cancelled)
                throw e
            }
            authForm.onGoogleResult(result)
        }
    }

    fun openStore(storeId: String) = navController.navigate(Routes.store(storeId)) { launchSingleTop = true }

    LaunchedEffect(currentUser != null) {
        if (currentUser != null) {
            authForm.reset()
            authGate.onLoggedIn()
        }
    }
    val ownStoreId = currentUser?.storeId
    LaunchedEffect(isMerchantPanelRequested, ownStoreId) {
        if (!isMerchantPanelRequested || ownStoreId == null) return@LaunchedEffect
        navController.currentBackStackEntryFlow.first() // com o app recém-aberto, a navegação pode não estar pronta
        navController.navigate(Routes.MERCHANT) { launchSingleTop = true }
        onMerchantPanelOpened()
    }
    LaunchedEffect(resumeAfterLogin) {
        when (resumeAfterLogin) {
            AuthGateReason.PROFILE -> navController.navigateToTab(BottomTab.PROFILE)
            AuthGateReason.ORDER -> cartViewModel.onCheckoutClick()
            AuthGateReason.ORDER_LIST -> Unit // a tela de pedidos já está aberta
            null -> return@LaunchedEffect
        }
        authGate.onResumed()
    }
    LaunchedEffect(checkout.message, checkout.isOrderPlaced) {
        checkout.message?.let(::showNotice)
        if (checkout.isOrderPlaced) {
            navController.popBackStack(Routes.HOME, inclusive = false)
            navController.navigateToTab(BottomTab.ORDERS)
        }
        cartViewModel.onResultShown()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AppBottomBar(
                currentRoute = currentRoute,
                cart = cart,
                onTabClick = { tab ->
                    if (tab == BottomTab.PROFILE) {
                        authGate.requireLogin(AuthGateReason.PROFILE) { navController.navigateToTab(tab) }
                    } else {
                        navController.navigateToTab(tab)
                    }
                },
                onCartClick = { navController.navigate(Routes.CART) { launchSingleTop = true } },
                isCheckingOut = checkout.isLoading,
                onCheckoutClick = { authGate.requireLogin(AuthGateReason.ORDER, cartViewModel::onCheckoutClick) },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onStoreClick = ::openStore,
                    onSearchClick = { navController.navigateToTab(BottomTab.SEARCH) },
                    onNotificationsClick = { showNotice("Você não tem notificações novas.") },
                    onItemClick = itemSheet::open,
                )
            }
            composable(Routes.SEARCH) { SearchScreen(onStoreClick = ::openStore) }
            composable(Routes.ORDERS) {
                OrdersScreen(
                    onLoginClick = { authGate.requireLogin(AuthGateReason.ORDER_LIST) {} },
                    onNotice = ::showNotice,
                )
            }
            composable(Routes.STORE_ONBOARDING) {
                val user = currentUser
                val storeId = user?.storeId
                LaunchedEffect(user == null, storeId) {
                    if (user == null) {
                        navController.popBackStack()
                    } else if (storeId != null) {
                        navController.navigate(Routes.MERCHANT) {
                            popUpTo(Routes.STORE_ONBOARDING) { inclusive = true }
                        }
                    }
                }
                if (user != null) StoreOnboardingScreen(user.id, onBackClick = { navController.popBackStack() })
            }
            composable(Routes.MERCHANT) {
                val storeId = currentUser?.storeId
                if (storeId == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    MerchantScreen(storeId, onBackClick = { navController.popBackStack() })
                }
            }
            composable(Routes.PROFILE) {
                val user = currentUser
                if (user == null) {
                    // Saiu da conta, ou a sessão expirou com o perfil aberto.
                    LaunchedEffect(Unit) { navController.navigateToTab(BottomTab.HOME) }
                } else {
                    ProfileScreen(
                        user = user,
                        onShortcutClick = { shortcut ->
                            when (shortcut) {
                                ProfileShortcut.ORDERS -> navController.navigateToTab(BottomTab.ORDERS)
                                ProfileShortcut.PARTNER ->
                                    navController.navigate(Routes.STORE_ONBOARDING) { launchSingleTop = true }
                                ProfileShortcut.MERCHANT_PANEL ->
                                    navController.navigate(Routes.MERCHANT) { launchSingleTop = true }
                                else -> showNotice("${shortcut.title}: chega em breve.")
                            }
                        },
                        onSignOutClick = {
                            AppContainer.storeAlertsRepository.disable()
                            authGate.signOut()
                            scope.launch { clearGoogleAccountChoice(context) }
                            showNotice("Você saiu da sua conta.")
                        },
                    )
                }
            }
            composable(Routes.STORE) { entry ->
                StoreScreen(
                    storeId = entry.arguments?.getString(Routes.ARG_STORE_ID).orEmpty(),
                    onBackClick = { navController.popBackStack() },
                    onItemClick = itemSheet::open,
                )
            }
            composable(Routes.CART) {
                CartScreen(
                    cart = cart,
                    onBackClick = { navController.popBackStack() },
                    onBrowseStoresClick = { navController.popBackStack(Routes.HOME, inclusive = false) },
                    onAddMoreClick = { storeId ->
                        val previous = navController.previousBackStackEntry
                        if (previous?.arguments?.getString(Routes.ARG_STORE_ID) == storeId) {
                            navController.popBackStack()
                        } else {
                            openStore(storeId)
                        }
                    },
                    onQuantityChange = cartViewModel::onQuantityChange,
                    onRemoveClick = cartViewModel::onRemoveClick,
                    onDeliveryTypeChange = cartViewModel::onDeliveryTypeChange,
                    addressError = checkout.addressError,
                    onAddressChange = cartViewModel::onAddressChange,
                    onPaymentMethodChange = cartViewModel::onPaymentMethodChange,
                )
            }
        }
    }

    openItem?.let { MenuItemSheet(it, itemSheet) }

    if (checkout.isConfirming) {
        currentUser?.let { user ->
            ConfirmOrderDialog(cart, { cartViewModel.onConfirmOrder(user) }, cartViewModel::onConfirmDismiss)
        }
    }

    gateReason?.let { reason ->
        AuthGateModal(
            reason = reason,
            form = authFormState,
            actions = AuthFormActions(
                onModeChange = authForm::onModeChange,
                onNameChange = authForm::onNameChange,
                onEmailChange = authForm::onEmailChange,
                onPasswordChange = authForm::onPasswordChange,
                onSubmit = authForm::onSubmit,
                onGoogleClick = ::signInWithGoogle,
            ),
            onDismiss = {
                authGate.dismiss()
                authForm.reset()
            },
        )
    }
}

private val RoutesWithCartBar = setOf(Routes.HOME, Routes.SEARCH, Routes.STORE)

@Composable
private fun AppBottomBar(
    currentRoute: String?,
    cart: Cart,
    onTabClick: (BottomTab) -> Unit,
    onCartClick: () -> Unit,
    isCheckingOut: Boolean,
    onCheckoutClick: () -> Unit,
) {
    val hasTabs = BottomTab.entries.any { it.route == currentRoute }
    // Sem as abas embaixo, a barra de ação é que precisa desviar da navegação do sistema.
    val barModifier = if (hasTabs) Modifier else Modifier.navigationBarsPadding()
    Column {
        if (!cart.isEmpty) {
            when (currentRoute) {
                in RoutesWithCartBar -> BottomActionBar(cartBarText(cart), onCartClick, barModifier)
                Routes.CART -> BottomActionBar(
                    if (isCheckingOut) "Falando com a loja..." else "Finalizar pedido • ${formatBrl(cart.totalCents)}",
                    onCheckoutClick,
                    barModifier,
                    enabled = !isCheckingOut,
                )
            }
        }
        if (hasTabs) GuaraFoodBottomBar(currentRoute, onTabClick)
    }
}

private fun NavHostController.navigateToTab(tab: BottomTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
