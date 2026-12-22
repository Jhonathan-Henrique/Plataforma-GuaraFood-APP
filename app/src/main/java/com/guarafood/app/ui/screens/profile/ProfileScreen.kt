package com.guarafood.app.ui.screens.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.guarafood.app.R
import com.guarafood.app.data.model.CommissionPolicy
import com.guarafood.app.data.model.User
import com.guarafood.app.data.model.UserRole
import com.guarafood.app.ui.theme.GuaraFoodTheme

enum class ProfileShortcut(val title: String, val subtitle: String) {
    MERCHANT_PANEL("Painel do Lojista", "Pedidos, cardápio e financeiro da sua loja"),
    ORDERS("Meus Pedidos", "Histórico e status da entrega"),
    ADDRESSES("Endereços Salvos", "Onde você recebe seus pedidos"),
    PAYMENTS("Formas de Pagamento", "Pix e cartão de crédito"),
    COUPONS("Cupons", "Descontos das lojas de Guarabira"),
    PARTNER(
        "Seja um Parceiro (Lojista)",
        "${CommissionPolicy.PERCENT}% por pedido, mín. R$ ${CommissionPolicy.MIN_CENTS / 100} • " +
            "${CommissionPolicy.FREE_TRIAL_DAYS} dias grátis",
    ),
}

/** Só é aberta com sessão iniciada; visitantes veem o AuthGateModal. */
@Composable
fun ProfileScreen(user: User, onShortcutClick: (ProfileShortcut) -> Unit, onSignOutClick: () -> Unit) {
    val hidden = if (user.role == UserRole.MERCHANT) ProfileShortcut.PARTNER else ProfileShortcut.MERCHANT_PANEL
    val shortcuts = ProfileShortcut.entries - hidden

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ProfileHeader(user)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            shortcuts.forEachIndexed { index, shortcut ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ShortcutRow(shortcut) { onShortcutClick(shortcut) }
            }
        }
        OutlinedButton(
            onClick = onSignOutClick,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Sair da conta", style = MaterialTheme.typography.titleSmall) }
        GuarabiraPride()
    }
}

@Composable
private fun ProfileHeader(user: User) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(60.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                user.name.take(1).uppercase(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "Olá, ${user.name}",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                user.email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    user.role.label,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun ProfileShortcut.icon(): Painter = when (this) {
    ProfileShortcut.ORDERS -> painterResource(R.drawable.ic_receipt)
    ProfileShortcut.ADDRESSES -> rememberVectorPainter(Icons.Outlined.LocationOn)
    ProfileShortcut.PAYMENTS -> painterResource(R.drawable.ic_card)
    ProfileShortcut.COUPONS -> painterResource(R.drawable.ic_coupon)
    ProfileShortcut.MERCHANT_PANEL, ProfileShortcut.PARTNER -> painterResource(R.drawable.ic_store)
}

@Composable
private fun ShortcutRow(shortcut: ProfileShortcut, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(shortcut.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(shortcut.title, style = MaterialTheme.typography.titleMedium)
            Text(
                shortcut.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Homenagem discreta à cidade. A arte definitiva substitui ic_emblema_guarabira.xml. */
@Composable
private fun GuarabiraPride() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painterResource(R.drawable.ic_emblema_guarabira),
            contentDescription = "Emblema de Frei Damião",
            modifier = Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                .padding(6.dp),
        )
        Text(
            "GuaraFood • Orgulho de Guarabira",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFAFAFA, heightDp = 850)
@Composable
private fun ProfilePreview() {
    GuaraFoodTheme { ProfileScreen(User("1", "Marcelo Silva", "marcelo@example.com"), {}, {}) }
}
