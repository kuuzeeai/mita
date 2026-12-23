package com.kuuzeeai.mita

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Entrada de 1,5 s: el gatito salta girando, cae, se menea, 思い出 brinca letra por letra y todo se agranda al irse. */
@Composable
fun Bienvenida() {
    var visto by rememberSaveable { mutableStateOf(false) }
    if (visto) return
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(1500f, tween(1500, easing = LinearEasing))
        visto = true
    }
    val c = MaterialTheme.colorScheme
    // Avance 0..1 de un tramo, en milisegundos
    fun tramo(de: Int, hasta: Int) = ((t.value - de) / (hasta - de)).coerceIn(0f, 1f)
    Column(
        Modifier.fillMaxSize().graphicsLayer { alpha = 1f - tramo(1250, 1500) }.background(c.background).pointerInput(Unit) {},
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.gato), null, Modifier.size(130.dp).graphicsLayer {
            val sube = FastOutSlowInEasing.transform(tramo(0, 450))
            val salto = sin(tramo(450, 750) * PI).toFloat()
            val golpe = sin(tramo(750, 900) * PI).toFloat()
            translationY = (1f - sube) * 320.dp.toPx() - salto * 45.dp.toPx()
            rotationZ = (1f - sube) * -200f + (sin(tramo(850, 1250) * 4 * PI) * 12 * (1f - tramo(850, 1250))).toFloat()
            val crece = 0.4f + 0.6f * sube + tramo(1250, 1500) * 0.6f
            scaleX = crece * (1f + golpe * 0.18f)
            scaleY = crece * (1f - golpe * 0.18f)
            transformOrigin = TransformOrigin(0.5f, 0.9f)
        }.clip(MaterialTheme.shapes.extraLarge))
        Spacer(Modifier.height(18.dp))
        Row {
            "思い出".forEachIndexed { i, l ->
                Text("$l", Modifier.graphicsLayer {
                    val p = tramo(450 + i * 130, 800 + i * 130)
                    alpha = (p * 3f).coerceAtMost(1f)
                    translationY = (1f - p) * 30.dp.toPx() - sin(p * PI).toFloat() * 18.dp.toPx()
                    scaleX = 0.5f + 0.5f * p; scaleY = 0.5f + 0.5f * p
                }, color = c.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** El gatito da saltitos: se aplasta al caer, se estira al subir y ladea la cabeza a cada lado. */
@Composable
fun CargaGato(modifier: Modifier = Modifier) {
    val bucle = rememberInfiniteTransition(label = "gato")
    // Dos saltos por vuelta, uno hacia cada lado
    val t by bucle.animateFloat(0f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "salto")
    val sombra = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f)
    fun alto() = sin((t % 1f) * PI).toFloat()
    Box(modifier.size(100.dp, 120.dp), Alignment.BottomCenter) {
        Canvas(Modifier.size(52.dp, 8.dp)) {
            val k = 1f - alto() * 0.45f
            drawOval(sombra, Offset(size.width * (1 - k) / 2, 0f), Size(size.width * k, size.height))
        }
        Image(painterResource(R.drawable.gato), "Cargando", Modifier.padding(bottom = 6.dp).size(68.dp).graphicsLayer {
            val h = alto()
            val aplaste = (1f - h * 4f).coerceAtLeast(0f)
            translationY = -h * 34.dp.toPx()
            rotationZ = h * if (t < 1f) 16f else -16f
            scaleX = 1f + aplaste * 0.18f - h * 0.05f
            scaleY = 1f - aplaste * 0.18f + h * 0.05f
            transformOrigin = TransformOrigin(0.5f, 1f)
        }.clip(androidx.compose.foundation.shape.CircleShape))
    }
}

/** Portadas fantasma con un brillo que pasa, mientras llega una sección. */
@Composable
fun Fantasmas() {
    val bucle = rememberInfiniteTransition(label = "brillo")
    val x by bucle.animateFloat(-1f, 2f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "x")
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 12.dp), Arrangement.spacedBy(8.dp)) {
        repeat(3) {
            val forma = MaterialTheme.shapes.large
            Box(Modifier.width(140.dp).aspectRatio(0.66f).clip(forma).background(c.surfaceContainerHigh).drawWithBrillo(x, c.surfaceBright.copy(alpha = 0.7f)))
        }
    }
}

private fun Modifier.drawWithBrillo(x: Float, luz: androidx.compose.ui.graphics.Color) = drawBehind {
    val centro = size.width * x
    drawRect(Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, luz, androidx.compose.ui.graphics.Color.Transparent),
        start = androidx.compose.ui.geometry.Offset(centro - size.width, 0f), end = androidx.compose.ui.geometry.Offset(centro, size.height / 3)))
}
