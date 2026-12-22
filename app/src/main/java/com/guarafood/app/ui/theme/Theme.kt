package com.guarafood.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GuaraFoodColors = lightColorScheme(
    primary = Terracota,
    onPrimary = Superficie,
    primaryContainer = TerracotaContainer,
    onPrimaryContainer = Bordo,
    secondary = Ambar,
    onSecondary = Texto,
    secondaryContainer = AmbarContainer,
    onSecondaryContainer = AmbarTexto,
    tertiary = VerdeStatus,
    onTertiary = Superficie,
    tertiaryContainer = VerdeStatusContainer,
    onTertiaryContainer = VerdeStatus,
    background = Fundo,
    onBackground = Texto,
    surface = Superficie,
    onSurface = Texto,
    surfaceVariant = SuperficieCampo,
    onSurfaceVariant = TextoSecundario,
    surfaceContainerLowest = Superficie,
    surfaceContainerLow = Superficie,
    surfaceContainer = Superficie,
    surfaceContainerHigh = SuperficieCampo,
    surfaceContainerHighest = SuperficieCampo,
    outline = ContornoForte,
    outlineVariant = Contorno,
)

private val GuaraFoodShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Tema único claro: a identidade do GuaraFood não segue o modo escuro nem as cores dinâmicas do sistema. */
@Composable
fun GuaraFoodTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GuaraFoodColors,
        shapes = GuaraFoodShapes,
        typography = Typography,
        content = content,
    )
}
