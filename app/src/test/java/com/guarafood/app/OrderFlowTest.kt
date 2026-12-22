package com.guarafood.app

import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.PaymentMethod
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.User
import com.guarafood.app.data.model.actionsFor
import com.guarafood.app.data.repository.InMemoryCartRepository
import com.guarafood.app.data.repository.InMemoryMerchantRepository
import com.guarafood.app.data.repository.InMemoryOrderRepository
import com.guarafood.app.data.repository.MockStoreRepository
import com.guarafood.app.data.repository.OrderRepository
import com.guarafood.app.data.repository.StoreMenu
import com.guarafood.app.data.repository.StoreRepository
import com.guarafood.app.ui.screens.cart.CartViewModel
import com.guarafood.app.ui.screens.merchant.MenuItemForm
import com.guarafood.app.ui.screens.merchant.MerchantViewModel
import com.guarafood.app.ui.screens.merchant.OrderQueue
import com.guarafood.app.ui.screens.merchant.StoreForm
import com.guarafood.app.ui.screens.merchant.StoreOnboardingViewModel
import com.guarafood.app.ui.screens.orders.OrdersViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrderFlowTest {
    private val ana = User("ana", "Ana", "ana@example.com")
    private val store =
        Store("s", "Loja", "Centro", FoodCategory.LANCHES, 0.0, 0, 20, 40, isOpen = true, deliveryFeeCents = 500)
    private val burger = MenuItem("x", "s", "X-Guará", "", 2_000, FoodCategory.LANCHES)
    private val cart = InMemoryCartRepository()
    private val orders = InMemoryOrderRepository()
    private var menu: StoreMenu? = StoreMenu(store, listOf(burger))
    private val stores = object : StoreRepository by MockStoreRepository() {
        override suspend fun fetchStoreMenu(storeId: String) = menu
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun cartViewModel(): CartViewModel {
        cart.add(store, CartLine(burger))
        return CartViewModel(cart, stores, orders)
    }

    private suspend fun customerOrders(): List<Order> = orders.observeCustomerOrders("ana").first()

    @Test
    fun deliveryNeedsAnAddress() = runTest {
        val viewModel = cartViewModel()
        viewModel.onCheckoutClick()
        assertNotNull(viewModel.checkout.value.addressError)
        assertFalse(viewModel.checkout.value.isConfirming)

        viewModel.onDeliveryTypeChange(DeliveryType.RETIRADA)
        viewModel.onCheckoutClick()
        assertTrue(viewModel.checkout.value.isConfirming)
    }

    @Test
    fun confirmedOrderIsSavedOnceAndEmptiesTheCart() = runTest {
        val viewModel = cartViewModel()
        viewModel.onAddressChange("Rua A, 1")
        viewModel.onConfirmOrder(ana) // sem passar pela conferência
        assertTrue(customerOrders().isEmpty())

        viewModel.onCheckoutClick()
        viewModel.onConfirmOrder(ana)
        viewModel.onConfirmOrder(ana)
        val order = customerOrders().single()
        assertEquals(2_500L, order.totalCents)
        assertEquals(200L, order.commissionAmount)
        assertEquals("Rua A, 1", order.deliveryAddress)
        assertTrue(viewModel.checkout.value.isOrderPlaced)
        assertTrue(cart.cart.value.isEmpty)
    }

    @Test
    fun changedPriceStopsCheckoutAndUpdatesTheCart() = runTest {
        val viewModel = cartViewModel()
        viewModel.onAddressChange("Rua A, 1")
        menu = StoreMenu(store, listOf(burger.copy(priceCents = 2_300, orderCount = 5)))
        viewModel.onCheckoutClick()
        assertFalse(viewModel.checkout.value.isConfirming)
        assertNotNull(viewModel.checkout.value.message)
        assertEquals(2_300L, cart.cart.value.subtotalCents)

        viewModel.onCheckoutClick()
        assertTrue(viewModel.checkout.value.isConfirming)
    }

    @Test
    fun closedStoreDoesNotReceiveOrders() = runTest {
        val viewModel = cartViewModel()
        viewModel.onAddressChange("Rua A, 1")
        menu = StoreMenu(store.copy(isOpen = false), listOf(burger))
        viewModel.onCheckoutClick()
        assertEquals("A loja está fechada no momento.", viewModel.checkout.value.message)
        assertFalse(cart.cart.value.isEmpty)
    }

    @Test
    fun orderMovesBetweenCustomerAndStore() = runTest {
        val checkout = cartViewModel()
        checkout.onAddressChange("Rua A, 1")
        checkout.onCheckoutClick()
        checkout.onConfirmOrder(ana)

        val merchant = MerchantViewModel("s", InMemoryMerchantRepository(), orders)
        val customer = OrdersViewModel(FakeAuthRepository(ana), orders)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { merchant.orders.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { customer.uiState.collect {} }

        listOf("Aceitar", "Despachar").forEach { label ->
            val order = merchant.orders.value.orders.single()
            merchant.onOrderAction(order, order.actionsFor(OrderActor.LOJA).single { it.label == label })
        }
        val dispatched = checkNotNull(customer.uiState.value).orders.single()
        assertEquals(OrderStatus.DESPACHADO, dispatched.status)

        customer.onAction(dispatched, dispatched.actionsFor(OrderActor.CLIENTE).single())
        assertEquals(1, OrderQueue.DONE.of(merchant.orders.value.orders).size)
        assertNull(customer.message.value)
        assertTrue(customer.busyOrderIds.value.isEmpty())
    }

    @Test
    fun visitorHasNoOrderList() = runTest {
        val viewModel = OrdersViewModel(FakeAuthRepository(), orders)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertNull(viewModel.uiState.value)
    }

    @Test
    fun storeSeesTheOrderOnlyAfterPayment() = runTest {
        val checkout = cartViewModel()
        checkout.onAddressChange("Rua A, 1")
        checkout.onCheckoutClick()
        checkout.onConfirmOrder(ana)
        val unpaid = customerOrders().single().copy(id = "nao-pago", status = OrderStatus.AGUARDANDO_PAGAMENTO)
        val repository = InMemoryOrderRepository(customerOrders() + unpaid)

        val merchant = MerchantViewModel("s", InMemoryMerchantRepository(), repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { merchant.orders.collect {} }
        assertEquals(1, merchant.orders.value.orders.size)
        assertEquals(2, repository.observeCustomerOrders("ana").first().size)
    }

    @Test
    fun customerIsToldWhenTheServerChargesADifferentTotal() = runTest {
        cart.add(store, CartLine(burger))
        val server = object : OrderRepository by orders {
            override suspend fun placeOrder(cart: Cart, customer: User): Long {
                assertEquals(PaymentMethod.CREDIT_CARD, cart.paymentMethod)
                return cart.totalCents + 300
            }
        }
        val viewModel = CartViewModel(cart, stores, server)
        viewModel.onAddressChange("Rua A, 1")
        viewModel.onPaymentMethodChange(PaymentMethod.CREDIT_CARD)
        viewModel.onCheckoutClick()
        viewModel.onConfirmOrder(ana)
        assertTrue(viewModel.checkout.value.isOrderPlaced)
        assertTrue(checkNotNull(viewModel.checkout.value.message).contains("28,00"))
    }

    @Test
    fun everyStatusHasExactlyOneQueue() = runTest {
        val checkout = cartViewModel()
        checkout.onAddressChange("Rua A, 1")
        checkout.onCheckoutClick()
        checkout.onConfirmOrder(ana)
        val base = customerOrders().single()
        (OrderStatus.entries - OrderStatus.AGUARDANDO_PAGAMENTO).forEach { status ->
            assertEquals("$status", 1, OrderQueue.entries.sumOf { it.of(listOf(base.copy(status = status))).size })
        }
    }

    @Test
    fun merchantCreatesStoreAndManagesMenu() = runTest {
        val repository = InMemoryMerchantRepository()
        val onboarding = StoreOnboardingViewModel(repository)
        onboarding.onSubmit("leo")
        assertNotNull(onboarding.uiState.value.errors.name)

        onboarding.onFormChange(
            StoreForm("Loja", FoodCategory.PIZZA, "Rua A, 1", "Centro", "83999990000", "20", "40", "5", "leo@example.com"),
        )
        assertTrue(onboarding.uiState.value.errors.isEmpty)
        onboarding.onSubmit("leo")
        assertEquals("leo@example.com", repository.observePixKey("loja-leo").first())

        val merchant = MerchantViewModel("loja-leo", repository, orders)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { merchant.store.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { merchant.menu.collect {} }
        merchant.onOpenChange(true)
        assertTrue(checkNotNull(merchant.store.value).isOpen)

        merchant.onAddItemClick()
        assertEquals(FoodCategory.PIZZA, merchant.editor.value?.form?.category)
        merchant.onEditorSave()
        assertNotNull(merchant.editor.value?.errors?.price)
        merchant.onEditorChange(MenuItemForm(name = "Calabresa", category = FoodCategory.PIZZA, price = "39,90"))
        merchant.onEditorSave()
        assertNull(merchant.editor.value)

        val item = checkNotNull(merchant.menu.value).single()
        merchant.onEditItemClick(item)
        merchant.onEditorChange(MenuItemForm(item).copy(promoPrice = "34,90"))
        merchant.onEditorSave()
        merchant.onAvailableChange(checkNotNull(merchant.menu.value).single(), false)
        val updated = checkNotNull(merchant.menu.value).single()
        assertEquals(3_490L, updated.currentPriceCents)
        assertFalse(updated.isAvailable)
    }
}
