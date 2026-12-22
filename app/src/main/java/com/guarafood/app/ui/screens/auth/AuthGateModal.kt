package com.guarafood.app.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.guarafood.app.R
import com.guarafood.app.ui.components.LoadingIndicator
import com.guarafood.app.ui.theme.GuaraFoodTheme

class AuthFormActions(
    val onModeChange: (AuthMode) -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onEmailChange: (String) -> Unit = {},
    val onPasswordChange: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onGoogleClick: () -> Unit = {},
)

/** Começa pelas opções de login e se expande para o formulário escolhido. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthGateModal(reason: AuthGateReason, form: AuthFormState, actions: AuthFormActions, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        AuthGateContent(reason, form, actions, onDismiss)
    }
}

@Composable
private fun AuthGateContent(
    reason: AuthGateReason,
    form: AuthFormState,
    actions: AuthFormActions,
    onDismiss: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
            Icon(Icons.Filled.Close, contentDescription = "Fechar")
        }
        AuthHeader(reason, form.mode)
        Spacer(Modifier.height(20.dp))
        form.info?.let { Notice(it, isError = false) }
        form.failure?.let { Notice(it, isError = true) }
        if (form.mode == AuthMode.OPTIONS) {
            LoginOptions(form.isLoading, actions)
        } else {
            AuthForm(form, actions)
            if (form.mode != AuthMode.RESET_PASSWORD) {
                OrDivider()
                GoogleButton(!form.isLoading, actions.onGoogleClick)
            }
        }
    }
}

@Composable
private fun AuthHeader(reason: AuthGateReason, mode: AuthMode) {
    val (title, message) = when (mode) {
        AuthMode.OPTIONS -> reason.title to reason.message
        AuthMode.SIGN_IN -> "Entrar" to "Use o e-mail e a senha da sua conta."
        AuthMode.SIGN_UP -> "Criar conta" to "É grátis e leva menos de um minuto."
        AuthMode.RESET_PASSWORD -> "Esqueceu a senha?" to "Enviaremos um link para você criar uma nova."
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            "GuaraFood • Guarabira",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
    Spacer(Modifier.height(14.dp))
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(6.dp))
    Text(
        message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun LoginOptions(isLoading: Boolean, actions: AuthFormActions) {
    GoogleButton(!isLoading, actions.onGoogleClick)
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = { actions.onModeChange(AuthMode.SIGN_IN) },
        enabled = !isLoading,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("Entrar com E-mail e Senha", style = MaterialTheme.typography.titleMedium)
    }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Text("Ainda não tem conta?", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { actions.onModeChange(AuthMode.SIGN_UP) }, enabled = !isLoading) {
            Text("Criar conta rápida")
        }
    }
    if (isLoading) LoadingIndicator(Modifier.size(24.dp))
}

@Composable
private fun GoogleButton(enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_google),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text("Entrar com o Google", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun OrDivider() {
    Row(
        Modifier.padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            "ou continue com",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Lido em voz alta pelo leitor de tela assim que aparece. */
@Composable
private fun Notice(text: String, isError: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isError) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (isError) colors.onErrorContainer else colors.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun AuthOptionsPreview() {
    GuaraFoodTheme { AuthGateContent(AuthGateReason.ORDER, AuthFormState(), AuthFormActions(), {}) }
}

@Preview(showBackground = true)
@Composable
private fun AuthSignUpPreview() {
    GuaraFoodTheme {
        AuthGateContent(AuthGateReason.PROFILE, AuthFormState(mode = AuthMode.SIGN_UP), AuthFormActions(), {})
    }
}
