package com.guarafood.app

import com.guarafood.app.data.model.User
import com.guarafood.app.ui.screens.auth.AuthGateReason
import com.guarafood.app.ui.screens.auth.AuthGateViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthGateViewModelTest {
    private val ana = User("1", "Ana", "ana@example.com")

    @Test
    fun visitorSeesGateInsteadOfAction() {
        val viewModel = AuthGateViewModel(FakeAuthRepository())
        var ran = false
        viewModel.requireLogin(AuthGateReason.ORDER) { ran = true }
        assertFalse(ran)
        assertEquals(AuthGateReason.ORDER, viewModel.gateReason.value)

        viewModel.dismiss()
        assertNull(viewModel.gateReason.value)
    }

    @Test
    fun loggedUserRunsActionWithoutGate() {
        val viewModel = AuthGateViewModel(FakeAuthRepository(ana))
        var ran = false
        viewModel.requireLogin(AuthGateReason.PROFILE) { ran = true }
        assertTrue(ran)
        assertNull(viewModel.gateReason.value)
    }

    @Test
    fun loginClosesGateAndResumesWhatWasRequested() {
        val viewModel = AuthGateViewModel(FakeAuthRepository())
        viewModel.requireLogin(AuthGateReason.PROFILE) {}
        viewModel.onLoggedIn()
        assertNull(viewModel.gateReason.value)
        assertEquals(AuthGateReason.PROFILE, viewModel.resumeAfterLogin.value)

        viewModel.onResumed()
        assertNull(viewModel.resumeAfterLogin.value)
    }

    @Test
    fun restoredSessionHasNothingToResume() {
        val viewModel = AuthGateViewModel(FakeAuthRepository(ana))
        viewModel.onLoggedIn()
        assertNull(viewModel.resumeAfterLogin.value)
    }

    @Test
    fun signOutReturnsToVisitor() {
        val viewModel = AuthGateViewModel(FakeAuthRepository(ana))
        viewModel.signOut()
        assertNull(viewModel.currentUser.value)
    }
}
