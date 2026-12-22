package com.guarafood.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.guarafood.app.R
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.Store
import com.guarafood.app.ui.theme.TintaAcai
import com.guarafood.app.ui.theme.TintaBebidas
import com.guarafood.app.ui.theme.TintaLanches
import com.guarafood.app.ui.theme.TintaPastel
import com.guarafood.app.ui.theme.TintaPizza

val FoodCategory.tint: Color
    get() = when (this) {
        FoodCategory.LANCHES -> TintaLanches
        FoodCategory.PIZZA -> TintaPizza
        FoodCategory.PASTEL -> TintaPastel
        FoodCategory.ACAI -> TintaAcai
        FoodCategory.BEBIDAS -> TintaBebidas
    }

/** Ocupa o lugar da foto do produto ou da loja enquanto não há upload de imagens. */
@Composable
fun FoodThumbnail(
    category: FoodCategory,
    modifier: Modifier = Modifier,
    emojiSize: TextUnit = 34.sp,
    emoji: String = category.emoji,
) {
    Box(
        modifier = modifier.background(category.tint).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = emoji, fontSize = emojiSize, lineHeight = emojiSize * 1.2f)
    }
}

@Composable
fun AmberBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** Loja sem avaliações aparece como "Novo", e não com nota zero. */
@Composable
fun RatingLabel(
    rating: Double,
    reviewCount: Int,
    modifier: Modifier = Modifier,
    reviewText: String = "($reviewCount)",
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(
            Icons.Filled.Star,
            contentDescription = "Nota",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(17.dp),
        )
        Text(
            if (reviewCount == 0) "Novo" else formatRating(rating),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
        )
        if (reviewCount > 0) {
            Text(
                reviewText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DeliveryTimeLabel(store: Store, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            painterResource(R.drawable.ic_clock),
            contentDescription = "Tempo estimado",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
        Text(
            formatDeliveryTime(store),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun OpenStatusLabel(isOpen: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = if (isOpen) "Aberto" else "Fechado",
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = if (isOpen) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** Cartão de loja. Com [position], funciona como linha do ranking. */
@Composable
fun StoreCard(store: Store, onClick: () -> Unit, modifier: Modifier = Modifier, position: Int? = null) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (position != null) {
                Text(
                    "${position}º",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (position == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FoodThumbnail(store.category, Modifier.size(56.dp).clip(MaterialTheme.shapes.medium), emojiSize = 28.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    store.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RatingLabel(store.rating, store.reviewCount)
                    DeliveryTimeLabel(store)
                }
            }
            OpenStatusLabel(store.isOpen)
        }
    }
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
