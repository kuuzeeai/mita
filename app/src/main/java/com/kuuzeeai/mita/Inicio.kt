@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

fun Anime.puntos() = nota.replace(',', '.').toFloatOrNull() ?: 0f

/** Portada a tamaño completo; sin imagen muestra la inicial sobre un degradado. */
@Composable
fun Foto(a: Anime, almacen: Almacen, modifier: Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF5B73E8), Color(0xFFB57BD9)))), Alignment.Center) {
        if (a.portada.isEmpty()) Text(a.nombre.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.displayMedium)
        else AsyncImage(almacen.foto(a.portada), a.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Tarjeta estilo Jikai: título dentro de la portada. */
@Composable
fun Poster(a: Anime, almacen: Almacen, modifier: Modifier, abrir: (Anime) -> Unit) {
    Box(modifier.tocable { abrir(a) }.aspectRatio(0.66f).clip(MaterialTheme.shapes.large)) {
        Foto(a, almacen, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f))))
        if (a.puntos() > 0) Pill(Modifier.align(Alignment.TopEnd).padding(6.dp), "★ ${a.nota}")
        if (a.favorito) Box(Modifier.align(Alignment.TopStart).padding(8.dp)) { Dibujo(Icono.CORAZON, Color(0xFFFF5C7A), 16.dp, true) }
        Column(Modifier.align(Alignment.BottomStart).padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(a.nombre, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val info = if (a.estado == "Viendo") "Cap ${a.visto}" + (if (a.episodios.isNotEmpty()) " / ${a.episodios}" else "") else a.anio.ifEmpty { a.estado }
            Pill(texto = info)
        }
    }
}

@Composable
private fun Aparecer(orden: Int, content: @Composable () -> Unit) {
    val avance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(orden * 70L)
        avance.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
    }
    Box(Modifier.graphicsLayer { alpha = avance.value; translationY = (1f - avance.value) * 60f }) { content() }
}

@Composable
private fun Carrusel(lista: List<Anime>, almacen: Almacen, abrir: (Anime) -> Unit) {
    val pager = rememberPagerState { lista.size }
    val colores = MaterialTheme.colorScheme
    LaunchedEffect(pager.settledPage, lista.size) {
        if (lista.size < 2) return@LaunchedEffect
        delay(3000)
        pager.animateScrollToPage((pager.currentPage + 1) % lista.size, animationSpec = tween(350, easing = FastOutSlowInEasing))
    }
    Box {
        HorizontalPager(pager) { pagina ->
            val a = lista.getOrNull(pagina) ?: return@HorizontalPager
            Box(Modifier.fillMaxWidth().height(430.dp).tocable { abrir(a) }) {
                Foto(a, almacen, Modifier.fillMaxSize().graphicsLayer {
                    // Paralaje: el fondo se mueve más lento que la página
                    translationX = ((pager.currentPage - pagina) + pager.currentPageOffsetFraction) * size.width * 0.4f
                })
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to colores.background.copy(alpha = 0.75f), 0.18f to Color.Transparent, 0.5f to Color.Transparent, 1f to colores.background,
                )))
                Row(Modifier.align(Alignment.BottomStart).padding(12.dp, 0.dp, 12.dp, 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Foto(a, almacen, Modifier.width(112.dp).aspectRatio(0.68f).clip(MaterialTheme.shapes.large))
                    Column(Modifier.weight(1f).align(Alignment.Bottom), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(a.nombre, style = MaterialTheme.typography.titleLargeEmphasized, color = colores.onBackground, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (a.puntos() > 0) Pill(texto = "★ ${a.nota}")
                            Pill(texto = listOf(a.estado, a.anio).filter { it.isNotEmpty() }.joinToString(" · "))
                        }
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 6.dp), Arrangement.spacedBy(4.dp)) {
            repeat(lista.size) { i ->
                val activo = i == pager.currentPage
                Box(Modifier.size(if (activo) 14.dp else 5.dp, 5.dp).clip(CircleShape).background(colores.onSurface.copy(alpha = if (activo) 0.9f else 0.3f)))
            }
        }
    }
}

@Composable
fun Inicio(lista: List<Anime>, almacen: Almacen, abrir: (Anime) -> Unit, nuevo: () -> Unit) {
    if (lista.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Tu colección está vacía", style = MaterialTheme.typography.headlineSmallEmphasized, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(16.dp))
            Button(nuevo) { Text("Agregar mi primer anime") }
        }
        return
    }
    val destacados = lista.sortedWith(compareByDescending<Anime> { it.favorito }.thenByDescending { it.puntos() }.thenByDescending { it.id }).take(5)
    val secciones = listOf(
        "Viendo ahora" to lista.filter { it.estado == "Viendo" },
        "Favoritos" to lista.filter { it.favorito },
        "Agregados hace poco" to lista.sortedByDescending { it.id }.take(15),
        "Mejor puntuados" to lista.filter { it.puntos() > 0 }.sortedByDescending { it.puntos() }.take(15),
        "Pendientes" to lista.filter { it.estado == "Pendiente" },
    ) + lista.flatMap { it.listaGeneros() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(4)
        .map { (g, _) -> g to lista.filter { g in it.listaGeneros() } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item(key = "carrusel") { Carrusel(destacados, almacen, abrir) }
        val visibles = secciones.filter { it.second.isNotEmpty() }
        items(visibles.size, key = { visibles[it].first }) { i ->
            val (nombre, animes) = visibles[i]
            Aparecer(i.coerceAtMost(3)) {
                Column {
                    Text(nombre, Modifier.padding(start = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineSmallEmphasized, color = MaterialTheme.colorScheme.onBackground)
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(animes, key = { it.id }) { Poster(it, almacen, Modifier.width(140.dp), abrir) }
                    }
                }
            }
        }
    }
}

@Composable
fun Biblioteca(lista: List<Anime>, almacen: Almacen, abrir: (Anime) -> Unit) {
    var estado by rememberSaveable { mutableStateOf("Todos") }
    val ver = lista.filter { estado == "Todos" || it.estado == estado }.sortedByDescending { it.id }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Mi lista", Modifier.padding(16.dp, 14.dp), style = MaterialTheme.typography.headlineMediumEmphasized, color = MaterialTheme.colorScheme.onBackground)
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Todos") + ESTADOS) { e ->
                val n = if (e == "Todos") lista.size else lista.count { it.estado == e }
                FilterChip(estado == e, { estado = e }, { Text("$e  $n") }, shape = CircleShape)
            }
        }
        LazyVerticalGrid(
            GridCells.Fixed(3), Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 110.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (ver.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Nada por aquí todavía", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(ver, key = { it.id }) { Poster(it, almacen, Modifier.animateItem().fillMaxWidth(), abrir) }
        }
    }
}
