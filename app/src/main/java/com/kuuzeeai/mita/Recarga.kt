@file:OptIn(ExperimentalMaterial3Api::class)

package com.kuuzeeai.mita

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Deslizar para actualizar: huellas del gatito que aparecen al bajar y caminan mientras carga. */
@Composable
fun RecargaBox(refrescando: Boolean, alRefrescar: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val estado = rememberPullToRefreshState()
    val visible by remember { derivedStateOf { estado.distanceFraction > 0.01f } }
    PullToRefreshBox(
        isRefreshing = refrescando, onRefresh = alRefrescar, modifier = modifier, state = estado,
        indicator = {
            if (visible || refrescando) {
                val bucle = rememberInfiniteTransition(label = "recarga")
                val fase by bucle.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "fase")
                val color = MaterialTheme.colorScheme.onBackground
                val fondo = MaterialTheme.colorScheme.background
                Canvas(Modifier.align(Alignment.TopCenter).statusBarsPadding().fillMaxWidth().height(60.dp)) {
                    val p = estado.distanceFraction.coerceIn(0f, 1.3f)
                    for (i in 0..4) {
                        val a = if (refrescando) (1f - ((fase * 7f - i + 7f) % 7f) / 4f).coerceIn(0f, 1f)
                        else (p * 5f - i).coerceIn(0f, 1f)
                        if (a <= 0f) continue
                        val lado = if (i % 2 == 0) -1f else 1f
                        val c = Offset(size.width / 2 + (i - 2) * 30.dp.toPx(), 28.dp.toPx() + lado * 7.dp.toPx())
                        val tinta = color.copy(alpha = a)
                        rotate(90f + lado * 12f, c) {
                            scale(1f + (1f - a) * 0.25f, c) {
                                drawOval(tinta, c + Offset(-6.dp.toPx(), -1.dp.toPx()), Size(12.dp.toPx(), 10.dp.toPx()))
                                listOf(-8f to -3f, -3f to -8f, 3f to -8f, 8f to -3f).forEach { (x, y) ->
                                    drawCircle(tinta, 2.5f.dp.toPx(), c + Offset(x.dp.toPx(), y.dp.toPx()))
                                }
                            }
                        }
                    }
                }
            }
        },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = estado.distanceFraction.coerceIn(0f, 1.3f) * 52.dp.toPx() }, content = content)
    }
}
