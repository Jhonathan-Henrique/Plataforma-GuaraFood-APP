package com.guarafood.app.ui.screens.auth

import androidx.lifecycle.ViewModel
import com.guarafood.app.data.model.User
import com.guarafood.app.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AuthGateReason(val title: String, val message: String) {
    PROFILE("Entre para ver seu perfil", "Acesse sua conta para ver pedidos, cupons e endereços salvos."),
    ORDER_LIST("Entre para ver seus pedidos", "Acompanhe o preparo e a entrega em tempo real."),
    ORDER("Falta pouco para pedir!", "Entre na sua conta para finalizar seu pedido e acompanhar a entrega."),
}

class AuthGateViewModel(private val authRepository: AuthRepository) : ViewModel() {

    val currentUser: StateFlow<User?> = authRepository.currentUserFlow

    private val _gateReason = MutableStateFlow<AuthGateReason?>(null)

    /** Não nulo enquanto o AuthGateModal deve ficar visível. */
    val gateReason: StateFlow<AuthGateReason?> = _gateReason.asStateFlow()

    private val _resumeAfterLogin = MutableStateFlow<AuthGateReason?>(null)

    /** O que a pessoa tentava fazer quando o login foi pedido, para retomar assim que ela entrar. */
    val resumeAfterLogin: StateFlow<AuthGateReason?> = _resumeAfterLogin.asStateFlow()

    /** Executa [action] se houver sessão; caso contrário, abre o modal de login. */
    fun requireLogin(reason: AuthGateReason, action: () -> Unit) {
        if (currentUser.value != null) action() else _gateReason.value = reason
    }

    fun onLoggedIn() {
        _resumeAfterLogin.value = _gateReason.value
        _gateReason.value = null
    }

    fun onResumed() {
        _resumeAfterLogin.value = null
    }

    fun dismiss() {
        _gateReason.value = null
    }

    fun signOut() = authRepository.signOut()
}
