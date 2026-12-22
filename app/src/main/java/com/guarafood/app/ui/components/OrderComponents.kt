package com.guarafood.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.guarafood.app.R
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.MenuItem

/** Preço atual e, em promoção, o preço cheio riscado ao lado. */
@Composable
fun PriceLabel(item: MenuItem, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            formatBrl(item.currentPriceCents),
            style = MaterialTheme.typography.titleMedium,
            color = if (item.promoPriceCents != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (item.promoPriceCents != null) {
            Text(
                formatBrl(item.priceCents),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough,
            )
        }
    }
}

/** [subject] completa a descrição lida pelo leitor de tela, como em "Aumentar Bacon". */
@Composable
fun QuantityStepper(
    quantity: Int,
    onQuantityChange: (Int) -> Unit,
    subject: String,
    range: IntRange,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StepperButton(quantity > range.first, { onQuantityChange(quantity - 1) }) {
            Icon(painterResource(R.drawable.ic_remove), "Diminuir $subject", Modifier.size(18.dp))
        }
        Text(
            "$quantity",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp),
        )
        StepperButton(quantity < range.last, { onQuantityChange(quantity + 1) }) {
            Icon(Icons.Filled.Add, "Aumentar $subject", Modifier.size(18.dp))
        }
    }
}

@Composable
private fun StepperButton(enabled: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(36.dp),
        colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant,
        ),
        content = icon,
    )
}

/** Barra fixa com a ação principal da tela. Quem chama aplica o recuo da barra de navegação do sistema. */
@Composable
fun BottomActionBar(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = MaterialTheme.shapes.medium,
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).heightIn(min = 52.dp),
        ) {
            Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

fun cartBarText(cart: Cart): String {
    val items = if (cart.itemCount == 1) "1 item" else "${cart.itemCount} itens"
    return "Ver sacola • $items • ${formatBrl(cart.subtotalCents)}"
}
