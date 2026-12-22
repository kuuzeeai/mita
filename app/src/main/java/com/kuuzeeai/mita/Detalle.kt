@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.kuuzeeai.mita

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun Detalle(a: Anime, almacen: Almacen, volver: () -> Unit, editar: () -> Unit, cambiar: (Anime) -> Unit) {
    val colores = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val latido = remember { Animatable(1f) }
    val alcance = rememberCoroutineScope()
    var abierta by remember(a.id) { mutableStateOf(false) }
    val total = a.episodios.toIntOrNull() ?: 0

    // El clickable vacío evita que los toques pasen a la pantalla de atrás
    Box(Modifier.fillMaxSize().background(colores.background).clickable(null, null) {}) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(460.dp)) {
                Foto(a, almacen, Modifier.fillMaxSize().graphicsLayer { translationY = scroll.value * 0.5f })
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to colores.background)))
                Text(
                    a.nombre, Modifier.align(Alignment.BottomStart).padding(16.dp), color = colores.onBackground,
                    style = MaterialTheme.typography.headlineMediumEmphasized, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
            }
            Column(Modifier.background(colores.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        if (a.puntos() > 0) "★ ${a.nota}" else "", a.estado, a.anio, a.estudio,
                        if (a.temporadas.isNotEmpty()) "${a.temporadas} temporadas" else "",
                        if (total > 0) "$total episodios" else "",
                    ).filter { it.isNotEmpty() }.forEach { Etiqueta(it) }
                }
                if (a.listaGeneros().isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    a.listaGeneros().forEach { Etiqueta(it, true) }
                }
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colores.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Progreso", style = MaterialTheme.typography.titleMediumEmphasized)
                        Text("Capítulo ${a.visto}" + if (total > 0) " de $total" else "", color = colores.onSurfaceVariant)
                        if (total > 0) {
                            val avance by animateFloatAsState((a.visto.toFloat() / total).coerceIn(0f, 1f), spring(dampingRatio = 0.6f), label = "avance")
                            LinearWavyProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth())
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ cambiar(a.copy(visto = a.visto - 1)) }, enabled = a.visto > 0) { Text("−1") }
                            Button(
                                {
                                    val n = a.visto + 1
                                    cambiar(a.copy(visto = n, estado = if (total > 0 && n >= total) "Visto" else "Viendo"))
                                },
                                Modifier.weight(1f), enabled = total == 0 || a.visto < total,
                            ) { Text("+1 capítulo") }
                        }
                    }
                }
                if (a.sinopsis.isNotBlank()) Column(Modifier.animateContentSize().clickable { abierta = !abierta }) {
                    Text("Sinopsis", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
                    Text(a.sinopsis, color = colores.onSurfaceVariant, maxLines = if (abierta) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis)
                    Text(if (abierta) "Ver menos" else "Ver más", color = colores.primary, style = MaterialTheme.typography.labelLarge)
                }
                if (a.notas.isNotBlank()) Column {
                    Text("Mis notas", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
                    Text(a.notas, color = colores.onSurfaceVariant)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), Arrangement.spacedBy(10.dp)) {
            BotonRedondo(Icono.ATRAS, alTocar = volver)
            Spacer(Modifier.weight(1f))
            BotonRedondo(
                Icono.CORAZON, Modifier.graphicsLayer { scaleX = latido.value; scaleY = latido.value },
                color = if (a.favorito) Color(0xFFFF5C7A) else Color.White, lleno = a.favorito,
            ) {
                cambiar(a.copy(favorito = !a.favorito))
                alcance.launch {
                    latido.snapTo(1.5f)
                    latido.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 400f))
                }
            }
            BotonRedondo(Icono.LAPIZ, alTocar = editar)
        }
    }
}

@Composable
private fun Etiqueta(texto: String, destacada: Boolean = false) {
    val colores = MaterialTheme.colorScheme
    Text(
        texto,
        Modifier.clip(CircleShape).background(if (destacada) colores.primaryContainer else colores.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp),
        color = if (destacada) colores.onPrimaryContainer else colores.onSurface, style = MaterialTheme.typography.labelMedium,
    )
}
