@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import androidx.compose.ui.BiasAlignment
import org.json.JSONObject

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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import androidx.compose.foundation.interaction.collectIsDraggedAsState

/** Encuadre guardado de una foto de atrás (-1..1); centrada si no se ajustó. */
fun posicion(extra: String, archivo: String): Pair<Float, Float> = runCatching {
    val p = JSONObject(extra).getJSONObject("pos").getJSONArray(archivo)
    p.getDouble(0).toFloat() to p.getDouble(1).toFloat()
}.getOrDefault(0f to 0f)

fun Anime.puntos() = nota.replace(',', '.').toFloatOrNull() ?: 0f

/** Portada a tamaño completo; sin imagen muestra la inicial sobre un degradado. */
@Composable
fun Foto(a: Anime, almacen: Almacen, modifier: Modifier, atras: Boolean = false, imagen: String? = null) {
    val archivo = imagen ?: if (atras && a.fondo.isNotEmpty()) a.fondo else a.portada
    val (x, y) = if (atras) posicion(a.extra, archivo) else 0f to 0f
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF5B73E8), Color(0xFFB57BD9)))), Alignment.Center) {
        if (archivo.isEmpty()) Text(a.nombre.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.displayMedium)
        else AsyncImage(almacen.imagen(archivo), a.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(x, y), filterQuality = FilterQuality.High)
    }
}

/** Tarjeta: la portada, con nota y favorito; el título según Ajustes. */
@Composable
fun Poster(a: Anime, almacen: Almacen, modifier: Modifier, abrir: (Anime) -> Unit) {
    ConTitulo(a.nombre, modifier.tocable { abrir(a) }) {
        Foto(a, almacen, Modifier.fillMaxSize())
        if (Opc.nota && a.puntos() > 0) Pill(Modifier.align(Alignment.TopEnd).padding(6.dp), "★ ${a.nota}")
        if (a.favorito) Box(Modifier.align(Alignment.TopStart).padding(8.dp)) { Dibujo(Icono.CORAZON, Color(0xFFFF5C7A), 16.dp, true) }
    }
}

/** Opc.titulo: 0 sin título, 1 dentro de la portada, 2 debajo. */
@Composable
fun ConTitulo(nombre: String, modifier: Modifier, portada: @Composable BoxScope.() -> Unit) {
    Column(modifier) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.66f).clip(MaterialTheme.shapes.large)) {
            portada()
            if (Opc.titulo == 1) Text(
                nombre,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(8.dp, 20.dp, 8.dp, 8.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, color = Color.White,
            )
        }
        if (Opc.titulo == 2) Text(
            nombre, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground,
        )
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
    val n = lista.size
    if (n == 0) return
    // Muchas páginas repetidas: después del último viene otra vez el primero, en ambos sentidos
    val pager = rememberPagerState(initialPage = if (n > 1) n * 500 else 0) { if (n > 1) n * 1000 else 1 }
    val colores = MaterialTheme.colorScheme
    val arrastrando by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pager, arrastrando, Opc.carrusel, n) {
        if (arrastrando) return@LaunchedEffect
        while (n > 1) {
            val aMedias = kotlin.math.abs(pager.currentPageOffsetFraction) > 0.001f
            delay(if (aMedias) 250L else 2000L)
            if (pager.isScrollInProgress) continue
            val quedo = kotlin.math.abs(pager.currentPageOffsetFraction) > 0.001f
            // Si venía a medias y ya se acomodó solo (deslizaste), espera los 2 s completos antes de avanzar
            if (!quedo && (aMedias || !Opc.carrusel)) continue
            try {
                pager.animateScrollToPage(pager.currentPage + if (quedo) 0 else 1, animationSpec = tween(350, easing = FastOutSlowInEasing))
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                // Un toque corta la animación: el bucle sigue y la acomoda
                currentCoroutineContext().ensureActive()
            }
        }
    }
    Box {
        HorizontalPager(pager) { pagina ->
            val a = lista[pagina % n]
            // Recorta: con el paralaje la foto se salía y tapaba parte de la página vecina
            Box(Modifier.fillMaxWidth().height(430.dp).clipToBounds().tocable { abrir(a) }) {
                Foto(a, almacen, Modifier.fillMaxSize().graphicsLayer {
                    // Paralaje: el fondo se mueve más lento que la página
                    translationX = ((pager.currentPage - pagina) + pager.currentPageOffsetFraction) * size.width * 0.4f
                }, atras = true)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to colores.background.copy(alpha = 0.4f), 0.12f to Color.Transparent, 0.65f to Color.Transparent, 1f to colores.background,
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
                val activo = i == pager.currentPage % n
                Box(Modifier.size(if (activo) 14.dp else 5.dp, 5.dp).clip(CircleShape).background(colores.onSurface.copy(alpha = if (activo) 0.9f else 0.3f)))
            }
        }
    }
}

@Composable
fun Inicio(lista: List<Anime>, almacen: Almacen, abrir: (Anime) -> Unit, estreno: (Int) -> Unit, irPerfil: () -> Unit) {
    if (lista.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text("Tu colección está vacía", style = MaterialTheme.typography.headlineSmallEmphasized, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(16.dp))
            Button(irPerfil) { Text("Agregar desde Perfil") }
        }
        return
    }
    // Seis distintos cada día: la fecha local es la semilla del sorteo
    val ahora = System.currentTimeMillis()
    val dia = (ahora + java.util.TimeZone.getDefault().getOffset(ahora)) / 86_400_000
    val destacados = lista.sortedBy { it.id }.shuffled(kotlin.random.Random(dia)).take(6)
    val secciones = listOf(
        "Favoritos" to lista.filter { it.favorito },
        "Agregados hace poco" to lista.sortedByDescending { it.id }.take(15),
        "Mejor puntuados" to lista.filter { it.puntos() > 0 }.sortedByDescending { it.puntos() }.take(15),
        "Pendientes" to lista.filter { it.estado == "Pendiente" },
    ) + lista.flatMap { it.listaGeneros() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(10)
        .map { (g, _) -> g to lista.filter { g in it.listaGeneros() } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val alcance = rememberCoroutineScope()
    var refrescando by remember { mutableStateOf(false) }
    var vuelta by remember { mutableIntStateOf(0) }
    val refrescar: () -> Unit = {
        alcance.launch {
            refrescando = true
            vencerEstrenos(ctx)
            vuelta++
            delay(1800)
            refrescando = false
        }
    }
    RecargaBox(refrescando, refrescar, Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item(key = "carrusel") { Carrusel(destacados, almacen, abrir) }
        item(key = "calendario") { key(vuelta) { Calendario(lista, abrir, estreno) } }
        val viendo = lista.filter { it.estado == "Viendo" }
        if (viendo.isNotEmpty()) item(key = "viendo") {
            Column {
                Text("Viendo ahora", Modifier.padding(start = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.onBackground)
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(viendo, key = { it.id }) { Poster(it, almacen, Modifier.width(140.dp), abrir) }
                }
            }
        }
        item(key = "temporada0") { key(vuelta) { Temporada("Esta temporada", 0, lista, abrir, estreno) } }
        item(key = "temporada1") { key(vuelta) { Temporada("Próxima temporada", 1, lista, abrir, estreno) } }
        val visibles = secciones.filter { it.second.isNotEmpty() }
        items(visibles.size, key = { visibles[it].first }) { i ->
            val (nombre, animes) = visibles[i]
            Aparecer(i.coerceAtMost(3)) {
                Column {
                    Text(nombre, Modifier.padding(start = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.onBackground)
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(animes, key = { it.id }) { Poster(it, almacen, Modifier.width(140.dp), abrir) }
                    }
                }
            }
        }
    }
    }
}

/** Lo que estoy viendo y lo que quiero ver. */
@Composable
fun Viendo(lista: List<Anime>, almacen: Almacen, abrir: (Anime) -> Unit) {
    val grupos = listOf("Estoy viendo" to "Viendo", "Por ver" to "Pendiente")
        .map { (titulo, estado) -> titulo to lista.filter { it.estado == estado }.sortedByDescending { it.id } }
        .filter { it.second.isNotEmpty() }
    LazyVerticalGrid(
        GridCells.Fixed(Opc.columnas), Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(12.dp, 14.dp, 12.dp, 110.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (grupos.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Text("Marca un anime como Viendo o Pendiente y aparecerá aquí", Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        grupos.forEach { (titulo, animes) ->
            if (titulo != "Estoy viendo") item(key = titulo, span = { GridItemSpan(maxLineSpan) }) {
                Text(titulo, style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.onBackground)
            }
            items(animes, key = { it.id }) { Poster(it, almacen, Modifier.animateItem().fillMaxWidth(), abrir) }
        }
    }
}
