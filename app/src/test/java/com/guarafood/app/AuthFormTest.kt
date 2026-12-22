package com.guarafood.app

import com.guarafood.app.data.repository.AuthError
import com.guarafood.app.data.repository.AuthResult
import com.guarafood.app.ui.screens.auth.AuthFormValidator.validate
import com.guarafood.app.ui.screens.auth.AuthFormViewModel
import com.guarafood.app.ui.screens.auth.AuthMode
import com.guarafood.app.ui.screens.auth.GoogleTokenResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
class AuthFormTest {
    private val repository = FakeAuthRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun form(mode: AuthMode, name: String = "", email: String = "", password: String = "") =
        AuthFormViewModel(repository).apply {
            onModeChange(mode)
            onNameChange(name)
            onEmailChange(email)
            onPasswordChange(password)
        }

    @Test
    fun emptyFieldsAreReportedPerMode() {
        val signUp = validate(AuthMode.SIGN_UP, " ", " ", "")
        assertNotNull(signUp.name)
        assertNotNull(signUp.email)
        assertNotNull(signUp.password)

        assertNull(validate(AuthMode.SIGN_IN, "", "", "").name)
        assertNull(validate(AuthMode.RESET_PASSWORD, "", "ana@example.com", "").password)
    }

    @Test
    fun rejectsInvalidEmails() {
        listOf("ana", "ana@", "@example.com", "ana@example", "ana @example.com", "ana@example..com", "a@b@c.com")
            .forEach { assertNotNull(it, validate(AuthMode.SIGN_IN, "", it, "123456").email) }
        listOf("ana@example.com", " ana.silva+food@mail.example.com.br ")
            .forEach { assertNull(it, validate(AuthMode.SIGN_IN, "", it, "123456").email) }
    }

    @Test
    fun rejectsShortPasswords() {
        assertNotNull(validate(AuthMode.SIGN_UP, "Ana", "ana@example.com", "12345").password)
        assertTrue(validate(AuthMode.SIGN_UP, "Ana", "ana@example.com", "123456").isEmpty)
    }

    @Test
    fun invalidFormNeverReachesTheRepository() {
        val viewModel = form(AuthMode.SIGN_IN, email = "ana", password = "123")
        viewModel.onSubmit()
        assertTrue(repository.calls.isEmpty())
        assertNotNull(viewModel.uiState.value.errors.email)
        assertFalse(viewModel.uiState.value.isLoading)

        viewModel.onEmailChange("ana@")
        assertNull(viewModel.uiState.value.errors.email)
    }

    @Test
    fun validFormsCallTheMatchingOperation() {
        form(AuthMode.SIGN_IN, email = " ana@example.com ", password = "123456").onSubmit()
        form(AuthMode.SIGN_UP, name = " Ana ", email = "ana@example.com", password = " 12345").onSubmit()
        assertEquals(listOf("signIn ana@example.com 123456", "signUp Ana ana@example.com  12345"), repository.calls)
    }

    @Test
    fun serverFailureIsShownInPortuguese() {
        repository.nextResult = AuthResult.Failure(AuthError.WRONG_CREDENTIALS)
        val viewModel = form(AuthMode.SIGN_IN, email = "ana@example.com", password = "123456")
        viewModel.onSubmit()
        assertEquals("E-mail ou senha incorretos.", viewModel.uiState.value.failure)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun passwordResetReturnsToSignInWithNotice() {
        val viewModel = form(AuthMode.RESET_PASSWORD, email = "ana@example.com")
        viewModel.onSubmit()
        assertEquals(listOf("reset ana@example.com"), repository.calls)
        assertEquals(AuthMode.SIGN_IN, viewModel.uiState.value.mode)
        assertNotNull(viewModel.uiState.value.info)
    }

    @Test
    fun changingModeOrClosingForgetsThePassword() {
        val viewModel = form(AuthMode.SIGN_IN, email = "ana@example.com", password = "123456")
        viewModel.onModeChange(AuthMode.SIGN_UP)
        assertEquals("", viewModel.uiState.value.password)
        assertEquals("ana@example.com", viewModel.uiState.value.email)

        viewModel.reset()
        assertEquals("", viewModel.uiState.value.email)
    }

    @Test
    fun googleResultsAreHandled() {
        val viewModel = AuthFormViewModel(repository)
        viewModel.onGoogleStart()
        viewModel.onGoogleResult(GoogleTokenResult.Cancelled)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.failure)

        viewModel.onGoogleResult(GoogleTokenResult.Failed(AuthError.GOOGLE_UNAVAILABLE))
        assertEquals(AuthError.GOOGLE_UNAVAILABLE.message, viewModel.uiState.value.failure)

        viewModel.onGoogleResult(GoogleTokenResult.Token("abc"))
        assertEquals(listOf("google abc"), repository.calls)
    }

    @Test
    fun firebaseCodesAreTranslated() {
        assertEquals(AuthError.EMAIL_IN_USE, AuthError.fromFirebaseCode("ERROR_EMAIL_ALREADY_IN_USE"))
        assertEquals(AuthError.WRONG_CREDENTIALS, AuthError.fromFirebaseCode("ERROR_USER_NOT_FOUND"))
        assertEquals(AuthError.WRONG_CREDENTIALS, AuthError.fromFirebaseCode("ERROR_INVALID_CREDENTIAL"))
        assertEquals(AuthError.UNKNOWN, AuthError.fromFirebaseCode("ERROR_NOVO"))
        assertEquals(AuthError.UNKNOWN, AuthError.fromFirebaseCode(null))
    }
}
