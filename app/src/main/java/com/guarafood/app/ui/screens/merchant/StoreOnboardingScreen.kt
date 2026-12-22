package com.guarafood.app.ui.screens.merchant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.guarafood.app.data.AppContainer
import com.guarafood.app.data.model.CommissionPolicy
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.ui.components.CategoryPicker
import com.guarafood.app.ui.components.FormTextField
import com.guarafood.app.ui.components.LoadingIndicator
import com.guarafood.app.ui.components.SecondaryText
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.theme.GuaraFoodTheme

@Composable
fun StoreOnboardingScreen(
    ownerId: String,
    onBackClick: () -> Unit,
    viewModel: StoreOnboardingViewModel = viewModel { StoreOnboardingViewModel(AppContainer.merchantRepository) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StoreOnboardingContent(uiState, viewModel::onFormChange, { viewModel.onSubmit(ownerId) }, onBackClick)
}

@Composable
private fun StoreOnboardingContent(
    uiState: StoreOnboardingState,
    onFormChange: (StoreForm) -> Unit,
    onSubmit: () -> Unit,
    onBackClick: () -> Unit,
) {
    val form = uiState.form
    val errors = uiState.errors
    val enabled = !uiState.isSaving

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
            }
            Text(
                "Seja um Parceiro",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SecondaryText(
                "${CommissionPolicy.FREE_TRIAL_DAYS} dias sem comissão. Depois, ${CommissionPolicy.PERCENT}% sobre os itens de cada pedido, " +
                    "mín. ${formatBrl(CommissionPolicy.MIN_CENTS)}. Sua loja começa fechada, para você montar o cardápio com calma.",
            )
            FormTextField(
                form.name,
                { onFormChange(form.copy(name = it)) },
                "Nome fantasia",
                Modifier.fillMaxWidth(),
                error = errors.name,
                enabled = enabled,
                capitalization = KeyboardCapitalization.Words,
            )
            Text("Categoria principal", style = MaterialTheme.typography.titleSmall)
            CategoryPicker(form.category, { onFormChange(form.copy(category = it)) }, enabled)
            FormTextField(
                form.address,
                { onFormChange(form.copy(address = it)) },
                "Rua e número, em Guarabira",
                Modifier.fillMaxWidth(),
                error = errors.address,
                enabled = enabled,
                capitalization = KeyboardCapitalization.Words,
            )
            FormTextField(
                form.neighborhood,
                { onFormChange(form.copy(neighborhood = it)) },
                "Bairro",
                Modifier.fillMaxWidth(),
                error = errors.neighborhood,
                enabled = enabled,
                capitalization = KeyboardCapitalization.Words,
            )
            FormTextField(
                form.phone,
                { onFormChange(form.copy(phone = it)) },
                "Telefone com DDD",
                Modifier.fillMaxWidth(),
                error = errors.phone,
                hint = "Fica visível para os clientes.",
                enabled = enabled,
                keyboardType = KeyboardType.Phone,
            )
            Text("Tempo estimado de entrega, em minutos", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FormTextField(
                    form.minMinutes,
                    { onFormChange(form.copy(minMinutes = it)) },
                    "Mínimo",
                    Modifier.weight(1f),
                    error = errors.time,
                    enabled = enabled,
                    keyboardType = KeyboardType.Number,
                )
                FormTextField(
                    form.maxMinutes,
                    { onFormChange(form.copy(maxMinutes = it)) },
                    "Máximo",
                    Modifier.weight(1f),
                    hint = "Passados mais ${OrderStatus.DELAY_GRACE_MINUTES} min, o pedido conta como atrasado.",
                    enabled = enabled,
                    keyboardType = KeyboardType.Number,
                )
            }
            FormTextField(
                form.deliveryFee,
                { onFormChange(form.copy(deliveryFee = it)) },
                "Taxa de entrega (R$)",
                Modifier.fillMaxWidth(),
                error = errors.deliveryFee,
                enabled = enabled,
                keyboardType = KeyboardType.Decimal,
            )
            FormTextField(
                form.pixKey,
                { onFormChange(form.copy(pixKey = it)) },
                "Chave Pix para repasse",
                Modifier.fillMaxWidth(),
                error = errors.pixKey,
                hint = "Só você vê. O repasse automático ainda não está ativo.",
                enabled = enabled,
            )
            uiState.failure?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Button(
                onClick = onSubmit,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).height(52.dp),
            ) {
                if (uiState.isSaving) {
                    LoadingIndicator(Modifier.size(22.dp))
                } else {
                    Text("Criar minha loja", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun StoreOnboardingPreview() {
    GuaraFoodTheme { StoreOnboardingContent(StoreOnboardingState(), {}, {}, {}) }
}
