package com.guarafood.app.data.repository

import com.guarafood.app.data.model.FoodCategory.ACAI
import com.guarafood.app.data.model.FoodCategory.BEBIDAS
import com.guarafood.app.data.model.FoodCategory.LANCHES
import com.guarafood.app.data.model.FoodCategory.PASTEL
import com.guarafood.app.data.model.FoodCategory.PIZZA
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.StoreVideo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Lojas fictícias de Guarabira, usadas quando o app é compilado sem o google-services.json. */
class MockStoreRepository : StoreRepository {

    override fun observeStores(): Flow<List<Store>> = flowOf(stores)

    override fun observeMenuItems(): Flow<List<MenuItem>> = flowOf(menuItems)

    override fun observeVideos(): Flow<List<StoreVideo>> = flowOf(videos)

    override suspend fun fetchStoreMenu(storeId: String): StoreMenu? = stores.find { it.id == storeId }
        ?.let { store -> StoreMenu(store, menuItems.filter { it.storeId == storeId }) }

    private val stores = listOf(
        Store("pizzaria-central", "Pizzaria Central", "Centro", PIZZA, 4.7, 140, 35, 50, isOpen = true, deliveryFeeCents = 600),
        Store("guara-burguer", "Guará Burguer", "Centro", LANCHES, 4.9, 210, 25, 40, isOpen = true),
        Store("acai-do-brejo", "Açaí do Brejo", "Bairro Novo", ACAI, 4.8, 95, 15, 25, isOpen = true, deliveryFeeCents = 400),
        Store("rei-do-pastel", "O Rei do Pastel", "Centro", PASTEL, 4.8, 190, 20, 35, isOpen = true),
        Store("sucos-da-serra", "Sucos da Serra", "Nordeste", BEBIDAS, 4.6, 62, 15, 30, isOpen = false),
    )

    private val burgerOptions = listOf(
        MenuOption("queijo", "Queijo extra", 300),
        MenuOption("bacon", "Bacon", 400),
        MenuOption("ovo", "Ovo", 200),
        MenuOption("sem-cebola", "Sem cebola", 0, maxQuantity = 1),
    )
    private val pastelOptions = listOf(
        MenuOption("queijo-coalho", "Queijo de coalho extra", 300),
        MenuOption("catupiry", "Catupiry", 250),
        MenuOption("sem-azeitona", "Sem azeitona", 0, maxQuantity = 1),
    )
    private val pizzaOptions = listOf(
        MenuOption("borda", "Borda recheada", 800, maxQuantity = 1),
        MenuOption("mussarela", "Mussarela extra", 500),
        MenuOption("sem-cebola", "Sem cebola", 0, maxQuantity = 1),
    )
    private val acaiOptions = listOf(
        MenuOption("leite-ninho", "Leite em pó extra", 200),
        MenuOption("morango", "Morango", 300),
        MenuOption("pacoca", "Paçoca", 150),
        MenuOption("sem-granola", "Sem granola", 0, maxQuantity = 1),
    )
    private val drinkOptions = listOf(
        MenuOption("sem-gelo", "Sem gelo", 0, maxQuantity = 1),
        MenuOption("sem-acucar", "Sem açúcar", 0, maxQuantity = 1),
    )

    private val menuItems = listOf(
        MenuItem("x-guara", "guara-burguer", "X-Guará Especial", "Pão brioche, blend 150 g, muito queijo, bacon crocante e molho da casa", 1990, LANCHES, 320, "Hambúrgueres", promoPriceCents = 1790, options = burgerOptions),
        MenuItem("x-salada", "guara-burguer", "X-Salada", "Pão, blend 120 g, queijo, alface, tomate e maionese verde", 1500, LANCHES, 85, "Hambúrgueres", options = burgerOptions),
        MenuItem("combo-guara", "guara-burguer", "Super Combo Guará", "X-Burguer, batata frita média e refrigerante", 2800, LANCHES, 180, "Combos", options = burgerOptions),
        MenuItem("combo-casal", "guara-burguer", "Combo Casal", "Dois X-Guará, batata grande e dois refrigerantes", 5490, LANCHES, 64, "Combos", promoPriceCents = 4990, options = burgerOptions),
        MenuItem("batata-suprema", "guara-burguer", "Batata Suprema", "Batata frita com cheddar e bacon", 1400, LANCHES, 74, "Porções", emoji = "🍟"),
        MenuItem("refri-lata", "guara-burguer", "Refrigerante lata", "350 ml, bem gelado", 600, BEBIDAS, 88),
        MenuItem("pastel-carne", "rei-do-pastel", "Pastel de Carne", "Carne moída temperada e massa crocante", 900, PASTEL, 275, "Pastéis", options = pastelOptions),
        MenuItem("pastel-guarabira", "rei-do-pastel", "Pastel de Guarabira", "Carne, queijo de coalho e catupiry", 1200, PASTEL, 160, "Pastéis", options = pastelOptions),
        MenuItem("combo-pastel", "rei-do-pastel", "Combo Pastel e Caldo", "Dois pastéis de carne e caldo de cana 400 ml", 2300, PASTEL, 70, "Combos", promoPriceCents = 1990, options = pastelOptions),
        MenuItem("caldo-cana", "rei-do-pastel", "Caldo de cana", "400 ml, moído na hora", 700, BEBIDAS, 96, options = drinkOptions.take(1)),
        MenuItem("acai-copo", "acai-do-brejo", "Açaí no Copo 500 ml", "Com leite em pó, granola e banana", 1500, ACAI, 240, "Copos", options = acaiOptions),
        MenuItem("acai-barca", "acai-do-brejo", "Barca de Açaí", "Serve duas pessoas, com cinco acompanhamentos", 3490, ACAI, 58, "Barcas", promoPriceCents = 2990, options = acaiOptions),
        MenuItem("pizza-sertaneja", "pizzaria-central", "Pizza Sertaneja", "Carne de sol, queijo de coalho e cebola roxa", 4590, PIZZA, 205, "Pizzas", options = pizzaOptions),
        MenuItem("pizza-calabresa", "pizzaria-central", "Pizza de Calabresa", "Calabresa fatiada, cebola e orégano", 3990, PIZZA, 132, "Pizzas", promoPriceCents = 3490, options = pizzaOptions),
        MenuItem("refri-2l", "pizzaria-central", "Refrigerante 2 litros", "Garrafa bem gelada", 1200, BEBIDAS, 90),
        MenuItem("suco-caja", "sucos-da-serra", "Suco de Cajá", "500 ml, feito com a polpa da fruta", 800, BEBIDAS, 110, "Sucos", options = drinkOptions),
        MenuItem("suco-acerola", "sucos-da-serra", "Suco de Acerola", "500 ml, com ou sem açúcar", 750, BEBIDAS, 47, "Sucos", options = drinkOptions),
    )

    private val videos = listOf(
        StoreVideo("v-x-guara", "guara-burguer", "x-guara", "Montando o X-Guará"),
        StoreVideo("v-combo", "guara-burguer", "combo-guara", "Combo saindo"),
        StoreVideo("v-batata", "guara-burguer", "batata-suprema", "Cheddar na batata"),
        StoreVideo("v-pastel", "rei-do-pastel", "pastel-carne", "Pastel na fritura"),
        StoreVideo("v-guarabira", "rei-do-pastel", "pastel-guarabira", "Recheio caprichado"),
        StoreVideo("v-caldo", "rei-do-pastel", "caldo-cana", "Cana moída na hora"),
        StoreVideo("v-acai", "acai-do-brejo", "acai-copo", "Camadas do açaí"),
        StoreVideo("v-barca", "acai-do-brejo", "acai-barca", "Montando a barca"),
        StoreVideo("v-sertaneja", "pizzaria-central", "pizza-sertaneja", "Sertaneja no forno"),
        StoreVideo("v-calabresa", "pizzaria-central", "pizza-calabresa", "Primeira fatia"),
        StoreVideo("v-caja", "sucos-da-serra", "suco-caja", "Suco de cajá"),
    )
}
