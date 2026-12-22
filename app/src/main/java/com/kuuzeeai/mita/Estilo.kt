package com.kuuzeeai.mita

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

val Fondo = Color(0xFFE9ECF3)
val Tinta = Color(0xFF171A24)
val Gris = Color(0xFF6C7288)
val Azul = Color(0xFF1D3FD1)
val Sombra = Color(0xFFC3C9D8)

/** Neumorfismo: relieve hacia afuera. */
fun Modifier.relieve(forma: Shape = RoundedCornerShape(18.dp)) = this
    .dropShadow(forma, Shadow(radius = 10.dp, color = Sombra, offset = DpOffset(5.dp, 5.dp)))
    .dropShadow(forma, Shadow(radius = 10.dp, color = Color.White, offset = DpOffset((-5).dp, (-5).dp)))
    .background(Fondo, forma)

/** Neumorfismo: hundido (campos de texto). */
fun Modifier.hundido(forma: Shape = RoundedCornerShape(16.dp)) = this
    .clip(forma)
    .background(Fondo)
    .innerShadow(forma, Shadow(radius = 8.dp, color = Sombra, offset = DpOffset(4.dp, 4.dp)))
    .innerShadow(forma, Shadow(radius = 8.dp, color = Color.White, offset = DpOffset((-4).dp, (-4).dp)))

/** Vidrio líquido: translúcido con brillo y borde claro. */
fun Modifier.vidrio(forma: Shape) = this
    .clip(forma)
    .background(Brush.linearGradient(listOf(Color(0xE6FFFFFF), Color(0x80FFFFFF), Color(0xB3DCE4FF))))
    .border(1.5.dp, Brush.linearGradient(listOf(Color.White, Color(0x33FFFFFF), Color.White)), forma)
