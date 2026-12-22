package com.guarafood.app.ui.screens.store

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.guarafood.app.R
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.theme.Bordo

/** Simula a reprodução dos vídeos em tela cheia; o player de verdade entra com o upload dos arquivos. */
@Composable
fun StoryPlayer(
    stories: List<MenuStory>,
    initialIndex: Int,
    onClose: () -> Unit,
    onItemClick: (String) -> Unit,
) {
    var index by rememberSaveable { mutableIntStateOf(initialIndex) }
    var progress by rememberSaveable { mutableFloatStateOf(0f) }
    var isPlaying by rememberSaveable { mutableStateOf(true) }
    val story = stories.getOrNull(index) ?: return

    fun goTo(newIndex: Int) {
        index = newIndex.coerceIn(stories.indices)
        progress = 0f
        isPlaying = true
    }

    LaunchedEffect(index, isPlaying) {
        var lastFrame = withFrameNanos { it }
        while (isPlaying && progress < 1f) {
            withFrameNanos { now ->
                // O limite evita um salto quando o app volta do segundo plano.
                val elapsedSeconds = ((now - lastFrame) / 1e9f).coerceAtMost(0.1f)
                progress = (progress + elapsedSeconds / story.video.durationSeconds).coerceAtMost(1f)
                lastFrame = now
            }
        }
        if (progress >= 1f) {
            if (index < stories.lastIndex) goTo(index + 1) else isPlaying = false
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        LightSystemBarIcons()
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Bordo, Color.Black)))) {
                Text(
                    story.item.emoji,
                    fontSize = 150.sp,
                    lineHeight = 180.sp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            scaleX = 1f + progress * 0.25f
                            scaleY = 1f + progress * 0.25f
                        }
                        .clearAndSetSemantics { },
                )
                Row(Modifier.fillMaxSize()) {
                    TapZone("Vídeo anterior", Modifier.weight(1f)) { goTo(index - 1) }
                    TapZone("Próximo vídeo", Modifier.weight(1f)) {
                        if (index < stories.lastIndex) goTo(index + 1) else onClose()
                    }
                }
                Column(Modifier.fillMaxWidth().systemBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    ProgressBars(stories.size, index, { progress })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(story.video.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                if (!isPlaying && progress >= 1f) progress = 0f
                                isPlaying = !isPlaying
                            },
                        ) {
                            if (isPlaying) {
                                Icon(painterResource(R.drawable.ic_pause), contentDescription = "Pausar")
                            } else {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Reproduzir")
                            }
                        }
                        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Fechar vídeo") }
                    }
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().systemBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(story.item.name, style = MaterialTheme.typography.headlineSmall)
                    Text(formatBrl(story.item.currentPriceCents), style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = { onItemClick(story.item.id) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(52.dp),
                    ) {
                        Text("Ver item / Adicionar", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun TapZone(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.fillMaxHeight().clickable(interactionSource = null, indication = null, onClickLabel = label, onClick = onClick))
}

@Composable
private fun ProgressBars(count: Int, currentIndex: Int, currentProgress: () -> Float) {
    Row(Modifier.clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { position ->
            LinearProgressIndicator(
                progress = {
                    when {
                        position < currentIndex -> 1f
                        position == currentIndex -> currentProgress()
                        else -> 0f
                    }
                },
                modifier = Modifier.weight(1f).height(3.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.35f),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/** O player é escuro, ao contrário do resto do app, e precisa de ícones claros na barra de status. */
@Composable
private fun LightSystemBarIcons() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }
}
