package com.kuuzeeai.mita

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

/** Mismas paletas que Gallery; tono < 0 = el azul original de Mita. */
class Paleta(val nombre: String, val tono: Float)
val PALETAS = listOf(
    Paleta("Mita", -1f), Paleta("Orion", 255f), Paleta("Océano", 205f), Paleta("Bosque", 140f),
    Paleta("Atardecer", 20f), Paleta("Rosa", 335f), Paleta("Lavanda", 282f), Paleta("Menta", 168f),
)

fun ColorScheme.negroPuro() = copy(
    background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A), surfaceContainer = Color(0xFF101010),
    surfaceContainerHigh = Color(0xFF181818), surfaceContainerHighest = Color(0xFF222222),
)

private fun hsl(h: Float, s: Float, l: Float): Color = Color.hsl(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))

/** Colores suaves a partir de un tono: pensados para combinar con las miniaturas sin llamar la atención. */
fun esquemaPaleta(h: Float, oscuro: Boolean): ColorScheme =
    if (!oscuro) lightColorScheme(
        primary = hsl(h, .40f, .42f), onPrimary = hsl(h, .2f, .98f),
        primaryContainer = hsl(h, .75f, .90f), onPrimaryContainer = hsl(h, .55f, .16f),
        inversePrimary = hsl(h, .8f, .8f),
        secondary = hsl(h + 15, .22f, .42f), onSecondary = Color.White,
        secondaryContainer = hsl(h + 15, .38f, .89f), onSecondaryContainer = hsl(h + 15, .3f, .15f),
        tertiary = hsl(h + 70, .28f, .40f), onTertiary = Color.White,
        tertiaryContainer = hsl(h + 70, .55f, .88f), onTertiaryContainer = hsl(h + 70, .4f, .14f),
        background = hsl(h, .35f, .975f), onBackground = hsl(h, .2f, .1f),
        surface = hsl(h, .35f, .975f), onSurface = hsl(h, .2f, .1f),
        surfaceVariant = hsl(h, .25f, .90f), onSurfaceVariant = hsl(h, .12f, .30f),
        surfaceTint = hsl(h, .40f, .42f),
        outline = hsl(h, .08f, .46f), outlineVariant = hsl(h, .15f, .80f),
        surfaceBright = hsl(h, .35f, .975f), surfaceDim = hsl(h, .2f, .86f),
        surfaceContainerLowest = Color.White, surfaceContainerLow = hsl(h, .4f, .965f),
        surfaceContainer = hsl(h, .3f, .94f), surfaceContainerHigh = hsl(h, .25f, .92f),
        surfaceContainerHighest = hsl(h, .22f, .90f)
    ) else darkColorScheme(
        primary = hsl(h, .85f, .80f), onPrimary = hsl(h, .5f, .20f),
        primaryContainer = hsl(h, .35f, .30f), onPrimaryContainer = hsl(h, .9f, .90f),
        inversePrimary = hsl(h, .4f, .42f),
        secondary = hsl(h + 15, .35f, .78f), onSecondary = hsl(h + 15, .3f, .20f),
        secondaryContainer = hsl(h + 15, .2f, .28f), onSecondaryContainer = hsl(h + 15, .4f, .90f),
        tertiary = hsl(h + 70, .4f, .78f), onTertiary = hsl(h + 70, .4f, .18f),
        tertiaryContainer = hsl(h + 70, .25f, .28f), onTertiaryContainer = hsl(h + 70, .5f, .90f),
        background = hsl(h, .25f, .08f), onBackground = hsl(h, .2f, .90f),
        surface = hsl(h, .25f, .08f), onSurface = hsl(h, .2f, .90f),
        surfaceVariant = hsl(h, .12f, .25f), onSurfaceVariant = hsl(h, .15f, .78f),
        surfaceTint = hsl(h, .85f, .80f),
        outline = hsl(h, .08f, .58f), outlineVariant = hsl(h, .1f, .30f),
        surfaceBright = hsl(h, .15f, .22f), surfaceDim = hsl(h, .25f, .08f),
        surfaceContainerLowest = hsl(h, .25f, .06f), surfaceContainerLow = hsl(h, .22f, .10f),
        surfaceContainer = hsl(h, .2f, .12f), surfaceContainerHigh = hsl(h, .18f, .16f),
        surfaceContainerHighest = hsl(h, .16f, .20f)
    )

/** Color medio de cuatro portadas según el modo: 1 del día, 2 las últimas, 3 van cambiando. */
@Composable
fun ColoresFondo(lista: List<Anime>, almacen: Almacen) {
    LaunchedEffect(lista, Opc.fondo) {
        var turno = 0
        while (Opc.fondo != 0) {
            val con = lista.filter { it.portada.isNotEmpty() }.sortedByDescending { it.id }
            val elegidas = when (Opc.fondo) {
                1 -> con.shuffled(Random(LocalDate.now().toEpochDay()))
                2 -> con
                else -> con.drop(turno % con.size.coerceAtLeast(1)) + con.take(turno % con.size.coerceAtLeast(1))
            }.take(4)
            Opc.colores = withContext(Dispatchers.IO) {
                elegidas.mapNotNull { a ->
                    BitmapFactory.decodeFile(almacen.foto(a.portada).path, BitmapFactory.Options().apply { inSampleSize = 16 })
                        ?.let { Bitmap.createScaledBitmap(it, 1, 1, true).getPixel(0, 0) }
                }
            }
            if (Opc.fondo != 3) break
            turno++
            delay(5000)
        }
    }
}

/** Manchas suaves de color detrás de todo, como en Gallery. */
@Composable
fun Modifier.fondoVivo(): Modifier {
    val base = MaterialTheme.colorScheme.background
    val oscuro = base.luminance() < 0.5f
    val activo = Opc.fondo != 0 && base != Color.Black
    val origen = Opc.colores.ifEmpty { listOf(0xFFB9B0FF.toInt(), 0xFFFFB0E8.toInt()) }
    val manchas = List(4) { i ->
        animateColorAsState(Color(origen[i % origen.size]).copy(alpha = if (oscuro) 0.22f else 0.30f), tween(900), label = "mancha$i")
    }
    return drawBehind {
        drawRect(base)
        if (activo && size.minDimension > 0f) {
            listOf(Offset(0f, 0f), Offset(size.width, size.height * 0.25f), Offset(0f, size.height * 0.7f), Offset(size.width, size.height))
                .forEachIndexed { i, p ->
                    val c = manchas[i].value
                    drawRect(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), p, size.maxDimension * 0.65f))
                }
        }
    }
}
