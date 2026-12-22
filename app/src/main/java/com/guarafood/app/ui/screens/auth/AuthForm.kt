package com.guarafood.app.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.guarafood.app.R
import com.guarafood.app.ui.components.LoadingIndicator

@Composable
internal fun AuthForm(form: AuthFormState, actions: AuthFormActions) {
    val focusManager = LocalFocusManager.current
    val submit = {
        focusManager.clearFocus()
        actions.onSubmit()
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (form.mode != AuthMode.RESET_PASSWORD) ModeSwitch(form.mode, !form.isLoading, actions.onModeChange)
        if (form.mode == AuthMode.SIGN_UP) {
            FormField(
                value = form.name,
                onValueChange = actions.onNameChange,
                label = "Nome",
                error = form.errors.name,
                enabled = !form.isLoading,
                contentType = ContentType.PersonFullName,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            )
        }
        FormField(
            value = form.email,
            onValueChange = actions.onEmailChange,
            label = "E-mail",
            error = form.errors.email,
            enabled = !form.isLoading,
            contentType = ContentType.EmailAddress,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = if (form.mode == AuthMode.RESET_PASSWORD) ImeAction.Done else ImeAction.Next,
            ),
            onDone = submit,
        )
        if (form.mode != AuthMode.RESET_PASSWORD) PasswordField(form, actions.onPasswordChange, submit)
        if (form.mode == AuthMode.SIGN_IN) {
            TextButton(
                onClick = { actions.onModeChange(AuthMode.RESET_PASSWORD) },
                enabled = !form.isLoading,
                modifier = Modifier.align(Alignment.End),
            ) { Text("Esqueci minha senha") }
        }
        Button(
            onClick = submit,
            enabled = !form.isLoading,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (form.isLoading) {
                LoadingIndicator(Modifier.size(22.dp))
            } else {
                Text(submitLabel(form.mode), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (form.mode == AuthMode.RESET_PASSWORD) {
            TextButton(
                onClick = { actions.onModeChange(AuthMode.SIGN_IN) },
                enabled = !form.isLoading,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Voltar para o login") }
        }
    }
}

private fun submitLabel(mode: AuthMode): String = when (mode) {
    AuthMode.SIGN_UP -> "Criar minha conta"
    AuthMode.RESET_PASSWORD -> "Enviar link"
    else -> "Entrar na conta"
}

@Composable
private fun ModeSwitch(selected: AuthMode, enabled: Boolean, onModeChange: (AuthMode) -> Unit) {
    val options = listOf(AuthMode.SIGN_IN to "Entrar", AuthMode.SIGN_UP to "Criar conta")
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { if (mode != selected) onModeChange(mode) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Text(label) }
        }
    }
}

@Composable
private fun PasswordField(form: AuthFormState, onValueChange: (String) -> Unit, onDone: () -> Unit) {
    var isVisible by remember(form.mode) { mutableStateOf(false) }
    FormField(
        value = form.password,
        onValueChange = onValueChange,
        label = "Senha",
        error = form.errors.password,
        enabled = !form.isLoading,
        contentType = if (form.mode == AuthMode.SIGN_UP) ContentType.NewPassword else ContentType.Password,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        onDone = onDone,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { isVisible = !isVisible }) {
                Icon(
                    painterResource(if (isVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                    contentDescription = if (isVisible) "Ocultar senha" else "Mostrar senha",
                )
            }
        },
    )
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    enabled: Boolean,
    contentType: ContentType,
    keyboardOptions: KeyboardOptions,
    onDone: () -> Unit = {},
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        enabled = enabled,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        modifier = Modifier.fillMaxWidth().semantics { this.contentType = contentType },
    )
}
