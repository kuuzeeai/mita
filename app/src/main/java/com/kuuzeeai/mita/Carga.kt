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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Entrada: el gatito rebota, se escribe 思い出 y todo se desvanece. Menos de 1 s. */
@Composable
fun Bienvenida() {
    var visto by rememberSaveable { mutableStateOf(false) }
    if (visto) return
    val rebote = remember { Animatable(0.3f) }
    val salida = remember { Animatable(1f) }
    var letras by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { rebote.animateTo(1f, spring(0.45f, Spring.StiffnessMediumLow)) }
    LaunchedEffect(Unit) {
        delay(150)
        while (letras < 3) { letras++; delay(110) }
        delay(250)
        salida.animateTo(0f, tween(220))
        visto = true
    }
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().graphicsLayer { alpha = salida.value }.background(c.background).pointerInput(Unit) {},
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.gato), null, Modifier.size(130.dp).graphicsLayer {
            scaleX = rebote.value; scaleY = rebote.value
        }.clip(MaterialTheme.shapes.extraLarge))
        Spacer(Modifier.height(14.dp))
        // Las letras que faltan quedan transparentes para que el texto no se mueva
        Row { "思い出".forEachIndexed { i, l -> Text("$l", Modifier.graphicsLayer { alpha = if (i < letras) 1f else 0f }, color = c.onBackground, fontSize = 30.sp, fontWeight = FontWeight.Bold) } }
    }
}

/** El gatito respirando dentro de un anillo que gira. */
@Composable
fun CargaGato(modifier: Modifier = Modifier) {
    val bucle = rememberInfiniteTransition(label = "gato")
    val giro by bucle.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "giro")
    val aire by bucle.animateFloat(0.88f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "aire")
    val tinta = MaterialTheme.colorScheme.primary
    Box(modifier.size(84.dp), Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(2.dp)) { drawArc(tinta, giro, 100f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)) }
        Image(painterResource(R.drawable.gato), "Cargando", Modifier.size(58.dp).graphicsLayer { scaleX = aire; scaleY = aire }.clip(androidx.compose.foundation.shape.CircleShape))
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
