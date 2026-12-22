package com.guarafood.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.guarafood.app.BuildConfig
import com.guarafood.app.data.repository.AuthRepository
import com.guarafood.app.data.repository.CartRepository
import com.guarafood.app.data.repository.FirebaseAuthRepository
import com.guarafood.app.data.repository.FirebaseStoreAlertsRepository
import com.guarafood.app.data.repository.FirestoreMerchantRepository
import com.guarafood.app.data.repository.FirestoreOrderRepository
import com.guarafood.app.data.repository.FirestoreStoreRepository
import com.guarafood.app.data.repository.InMemoryCartRepository
import com.guarafood.app.data.repository.InMemoryMerchantRepository
import com.guarafood.app.data.repository.InMemoryOrderRepository
import com.guarafood.app.data.repository.MerchantRepository
import com.guarafood.app.data.repository.MockStoreRepository
import com.guarafood.app.data.repository.NoStoreAlertsRepository
import com.guarafood.app.data.repository.OrderRepository
import com.guarafood.app.data.repository.StoreAlertsRepository
import com.guarafood.app.data.repository.StoreRepository
import com.guarafood.app.data.repository.UnconfiguredAuthRepository

/** Usa o Firebase quando há google-services.json no projeto; veja FIREBASE_ENABLED em app/build.gradle.kts. */
object AppContainer {
    /** Igual a REGION, em functions/src/config.ts. */
    private const val FUNCTIONS_REGION = "southamerica-east1"

    private val db: FirebaseFirestore? by lazy {
        if (!BuildConfig.FIREBASE_ENABLED) return@lazy null
        if (BuildConfig.EMULATOR_HOST.isNotEmpty()) connectToEmulators(BuildConfig.EMULATOR_HOST)
        FirebaseFirestore.getInstance()
    }

    val cartRepository: CartRepository = InMemoryCartRepository()

    val authRepository: AuthRepository by lazy {
        db?.let { FirebaseAuthRepository(FirebaseAuth.getInstance(), it) } ?: UnconfiguredAuthRepository()
    }
    val storeRepository: StoreRepository by lazy { db?.let(::FirestoreStoreRepository) ?: MockStoreRepository() }
    val orderRepository: OrderRepository by lazy {
        db?.let { FirestoreOrderRepository(it, FirebaseFunctions.getInstance(FUNCTIONS_REGION)) }
            ?: InMemoryOrderRepository()
    }
    val merchantRepository: MerchantRepository by lazy {
        db?.let(::FirestoreMerchantRepository) ?: InMemoryMerchantRepository()
    }
    val storeAlertsRepository: StoreAlertsRepository by lazy {
        db?.let { FirebaseStoreAlertsRepository(FirebaseMessaging.getInstance(), FirebaseAuth.getInstance(), it) }
            ?: NoStoreAlertsRepository()
    }

    /** Só na versão "local". Precisa vir antes de qualquer uso do Firebase. Portas iguais às do firebase.json. */
    private fun connectToEmulators(host: String) {
        FirebaseAuth.getInstance().useEmulator(host, 9099)
        FirebaseFirestore.getInstance().useEmulator(host, 8080)
        FirebaseFunctions.getInstance(FUNCTIONS_REGION).useEmulator(host, 5001)
    }
}
