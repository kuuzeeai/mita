@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

val Azul = Color(0xFF1D3FD1)

/** color, versión suave, versión oscura */
val PALETAS = listOf(
    Triple(Azul, Color(0xFFDDE3FF), Color(0xFF0A1A66)),
    Triple(Color(0xFF7B3FD1), Color(0xFFEEDDFF), Color(0xFF2E0A66)),
    Triple(Color(0xFFC2336B), Color(0xFFFFD9E5), Color(0xFF5C0A2B)),
    Triple(Color(0xFFC4561C), Color(0xFFFFDECC), Color(0xFF5A2200)),
    Triple(Color(0xFF1F7A4D), Color(0xFFCDEFDC), Color(0xFF003920)),
    Triple(Color(0xFF00707A), Color(0xFFC8EDF0), Color(0xFF00363B)),
)

private val claro = lightColorScheme(
    primary = Azul, onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FF), onPrimaryContainer = Color(0xFF0A1A66),
    secondaryContainer = Color(0xFFE4E7F5), onSecondaryContainer = Color(0xFF171A24),
    background = Color.White, onBackground = Color(0xFF14161F),
    surface = Color.White, onSurface = Color(0xFF14161F), onSurfaceVariant = Color(0xFF5E6478),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F8FC),
    surfaceContainer = Color(0xFFF2F3F9), surfaceContainerHigh = Color(0xFFECEEF6),
    surfaceContainerHighest = Color(0xFFE6E8F2), outlineVariant = Color(0xFFD5D9E8),
)

private val negro = darkColorScheme(
    primary = Color(0xFFB8C4FF), background = Color.Black, surface = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A), surfaceContainer = Color(0xFF101010),
    surfaceContainerHigh = Color(0xFF181818), surfaceContainerHighest = Color(0xFF222222),
)

@Composable
fun Tema(oscuro: Boolean, paleta: Int, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(colorScheme = PALETAS[paleta.coerceIn(PALETAS.indices)].let { (p, suave, fuerte) ->
        if (oscuro) negro.copy(primary = suave, onPrimary = fuerte, primaryContainer = fuerte, onPrimaryContainer = suave)
        else claro.copy(primary = p, primaryContainer = suave, onPrimaryContainer = fuerte)
    }, motionScheme = MotionScheme.expressive(), content = content)
}

/** Clic con efecto de resorte: la tarjeta se encoge al tocarla. */
fun Modifier.tocable(alTocar: () -> Unit): Modifier = composed {
    val fuente = remember { MutableInteractionSource() }
    val pulsado by fuente.collectIsPressedAsState()
    val escala by animateFloatAsState(if (pulsado) 0.93f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "pulso")
    graphicsLayer { scaleX = escala; scaleY = escala }.clickable(fuente, LocalIndication.current, onClick = alTocar)
}

/** Cristal líquido real, igual que en Jikai. */
@Composable
fun Glass(backdrop: Backdrop, modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(0.dp), content: @Composable () -> Unit) {
    val oscuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val velo = if (oscuro) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f)
    Box(
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { CircleShape },
                effects = {
                    vibrancy()
                    blur(4.dp.toPx())
                    lens(10.dp.toPx(), 18.dp.toPx())
                },
                onDrawSurface = { drawRect(velo) },
            )
            .padding(padding),
    ) { content() }
}

@Composable
fun Pill(modifier: Modifier = Modifier, texto: String) {
    Box(
        modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))
            .border(0.5.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) { Text(texto, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
}

enum class Icono { CASA, LUPA, MARCADOR, PERSONA, MAS, ATRAS, CORAZON, LAPIZ, FILTRO, CERRAR }

@Composable
fun Dibujo(icono: Icono, color: Color = MaterialTheme.colorScheme.onSurface, tam: Dp = 22.dp, lleno: Boolean = false) {
    Canvas(Modifier.size(tam)) {
        val s = size.width
        val linea = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val estilo = if (lleno) androidx.compose.ui.graphics.drawscope.Fill else linea
        fun forma(vararg p: Pair<Float, Float>) = drawPath(
            Path().apply {
                moveTo(p[0].first * s, p[0].second * s)
                p.drop(1).forEach { lineTo(it.first * s, it.second * s) }
                close()
            }, color, style = estilo,
        )
        fun raya(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), linea.width, StrokeCap.Round)
        when (icono) {
            Icono.CASA -> forma(.1f to .45f, .5f to .1f, .9f to .45f, .9f to .9f, .1f to .9f)
            Icono.LUPA -> { drawCircle(color, s * .3f, Offset(s * .42f, s * .42f), style = linea); raya(.65f, .65f, .9f, .9f) }
            Icono.MARCADOR -> forma(.22f to .1f, .78f to .1f, .78f to .9f, .5f to .68f, .22f to .9f)
            Icono.PERSONA -> {
                drawCircle(color, s * .18f, Offset(s * .5f, s * .28f), style = linea)
                drawArc(color, 180f, 180f, false, Offset(s * .15f, s * .6f), Size(s * .7f, s * .6f), style = linea)
            }
            Icono.MAS -> { raya(.5f, .15f, .5f, .85f); raya(.15f, .5f, .85f, .5f) }
            Icono.ATRAS -> { raya(.15f, .5f, .85f, .5f); raya(.15f, .5f, .45f, .2f); raya(.15f, .5f, .45f, .8f) }
            Icono.CORAZON -> drawPath(
                Path().apply {
                    moveTo(.5f * s, .88f * s)
                    cubicTo(-.15f * s, .48f * s, .18f * s, -.02f * s, .5f * s, .3f * s)
                    cubicTo(.82f * s, -.02f * s, 1.15f * s, .48f * s, .5f * s, .88f * s)
                }, color, style = estilo,
            )
            Icono.LAPIZ -> forma(.12f to .88f, .18f to .66f, .68f to .16f, .84f to .32f, .34f to .82f)
            Icono.FILTRO -> { raya(.1f, .28f, .9f, .28f); raya(.24f, .52f, .76f, .52f); raya(.4f, .76f, .6f, .76f) }
            Icono.CERRAR -> { raya(.22f, .22f, .78f, .78f); raya(.78f, .22f, .22f, .78f) }
        }
    }
}

@Composable
fun BotonRedondo(icono: Icono, modifier: Modifier = Modifier, color: Color = Color.White, lleno: Boolean = false, alTocar: () -> Unit) {
    Box(
        modifier.tocable(alTocar).size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)),
        Alignment.Center,
    ) { Dibujo(icono, color, 18.dp, lleno) }
}
