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
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colores.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            "Estado" to a.estado, "Nota" to if (a.puntos() > 0) "★ ${a.nota}" else "", "Año" to a.anio,
                            "Estudio" to a.estudio, "Temporadas" to a.temporadas, "Episodios" to a.episodios,
                        ).filter { it.second.isNotBlank() }.forEach { (nombre, valor) ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(nombre, Modifier.weight(1f), color = colores.onSurfaceVariant)
                                Text(valor, color = colores.onSurface, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
                if (a.listaGeneros().isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    a.listaGeneros().forEach { Etiqueta(it) }
                }
                if (a.sinopsis.isNotBlank()) Column {
                    Text("Sinopsis", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
                    Text(a.sinopsis, color = colores.onSurfaceVariant)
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
private fun Etiqueta(texto: String) {
    val colores = MaterialTheme.colorScheme
    Text(
        texto, Modifier.clip(CircleShape).background(colores.primaryContainer).padding(horizontal = 12.dp, vertical = 6.dp),
        color = colores.onPrimaryContainer, style = MaterialTheme.typography.labelMedium,
    )
}
