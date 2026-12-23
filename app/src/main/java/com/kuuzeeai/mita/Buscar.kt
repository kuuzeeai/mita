@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kuuzeeai.mita

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

val ORDENES = listOf("Recientes", "A-Z", "Z-A", "Mejor nota", "Año")

/** Vive fuera de la pantalla para no perder la búsqueda al cambiar de pestaña. */
class EstadoBusqueda {
    var texto by mutableStateOf("")
    var orden by mutableStateOf("Recientes")
    var estados by mutableStateOf(setOf<String>())
    var generos by mutableStateOf(setOf<String>())
    var anios by mutableStateOf(setOf<String>())
    var estudios by mutableStateOf(setOf<String>())
    var formatos by mutableStateOf(setOf<String>())
    var soloFavoritos by mutableStateOf(false)
    var teclado by mutableIntStateOf(0)
    val activos get() = estados.size + generos.size + anios.size + estudios.size + formatos.size + if (soloFavoritos) 1 else 0

    fun limpiar() {
        estados = emptySet(); generos = emptySet(); anios = emptySet(); estudios = emptySet(); formatos = emptySet()
        soloFavoritos = false; orden = "Recientes"
    }

    fun pasa(a: Anime) = (estados.isEmpty() || a.estado in estados) &&
        (generos.isEmpty() || a.listaGeneros().any { it in generos }) &&
        (anios.isEmpty() || a.anio in anios) && (estudios.isEmpty() || a.estudio.trim() in estudios) &&
        (!soloFavoritos || a.favorito) &&
        (formatos.isEmpty() || (if (a.esPelicula()) "Películas" else "Series") in formatos)
}

private fun ordenar(l: List<Anime>, orden: String) = when (orden) {
    "A-Z" -> l.sortedBy { normalizeForSearch(it.nombre) }
    "Z-A" -> l.sortedByDescending { normalizeForSearch(it.nombre) }
    "Mejor nota" -> l.sortedByDescending { it.puntos() }
    "Año" -> l.sortedByDescending { it.anio.toIntOrNull() ?: 0 }
    else -> l.sortedByDescending { it.id }
}

@Composable
fun Buscar(lista: List<Anime>, almacen: Almacen, e: EstadoBusqueda, abrir: (Anime) -> Unit, abrirRed: (Int) -> Unit) {
    val foco = LocalFocusManager.current
    var hoja by remember { mutableStateOf(false) }
    val campo = remember { FocusRequester() }
    val control = LocalSoftwareKeyboardController.current
    val rejilla = rememberLazyGridState()
    LaunchedEffect(e.teclado) {
        rejilla.scrollToItem(0)
        delay(350)
        runCatching { campo.requestFocus() }
        control?.show()
    }
    val entradas = remember(lista) { lista.map { SearchEntry(it) } }
    val grupo = entradas.filter { e.pasa(it.anime) }
    val resultado = if (e.texto.isBlank()) SearchResult(ordenar(grupo.map { it.anime }, e.orden), true, 1f)
    else searchAnimes(grupo, e.texto)
    val colores = MaterialTheme.colorScheme
    val consulta = e.texto.trim()
    val red = buscarAniList(consulta)
    val imdb = buscarImdb(consulta)
    val tocarImdb = alTocarImdb(abrirRed)

    LazyVerticalGrid(
        GridCells.Fixed(Opc.columnas), Modifier.fillMaxSize().statusBarsPadding().imePadding(), state = rejilla,
        contentPadding = PaddingValues(8.dp, 8.dp, 8.dp, 110.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "barra", span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                androidx.compose.foundation.text.BasicTextField(
                    value = e.texto,
                    onValueChange = { e.texto = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colores.onSurface),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(colores.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { foco.clearFocus() }),
                    modifier = Modifier.weight(1f).focusRequester(campo),
                    decorationBox = { escribir ->
                        Row(
                            Modifier.height(44.dp).clip(CircleShape).background(colores.surface.copy(alpha = 0.8f))
                                .border(1.dp, colores.outlineVariant, CircleShape).padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Dibujo(Icono.LUPA, colores.onSurfaceVariant, 18.dp)
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.weight(1f)) {
                                if (e.texto.isEmpty()) Text("Buscar anime...", color = colores.onSurfaceVariant)
                                escribir()
                            }
                            if (e.texto.isNotBlank()) Box(Modifier.tocable { e.texto = "" }.padding(6.dp)) { Dibujo(Icono.CERRAR, colores.onSurfaceVariant, 16.dp) }
                        }
                    },
                )
                Surface(
                    onClick = { foco.clearFocus(); hoja = true },
                    shape = RoundedCornerShape(50), color = colores.surface.copy(alpha = 0.7f), contentColor = colores.onSurface,
                    border = BorderStroke(1.dp, colores.outlineVariant), modifier = Modifier.height(44.dp),
                ) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dibujo(Icono.FILTRO, tam = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (e.activos > 0) "Filtros · ${e.activos}" else "Filtros", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item(key = "cuenta", span = { GridItemSpan(maxLineSpan) }) {
            Text(
                when {
                    resultado.animes.isEmpty() -> "Sin resultados"
                    resultado.good -> "${resultado.animes.size} animes"
                    else -> "Sin coincidencia exacta, estos son los más cercanos"
                },
                Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelMedium, color = colores.onSurfaceVariant,
            )
        }
        items(resultado.animes, key = { it.id }) { Poster(it, almacen, Modifier.animateItem().fillMaxWidth(), abrir) }
        if (consulta.length >= 3) enRed(red, lista) { foco.clearFocus(); abrirRed(it) }
        if (consulta.length >= 3) enImdb(imdb, lista) { foco.clearFocus(); tocarImdb(it) }
    }

    if (hoja) ModalBottomSheet({ hoja = false }, containerColor = colores.background) {
        Column(Modifier.fondoVivo().verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Filtros", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.headlineMedium, color = colores.onBackground)
            Grupo("Ordenar", ORDENES, setOf(e.orden)) { e.orden = it }
            Grupo("Formato", listOf("Series", "Películas"), e.formatos) { e.formatos = alternar(e.formatos, it) }
            Grupo("Estado", ESTADOS, e.estados) { e.estados = alternar(e.estados, it) }
            Grupo("Géneros", lista.flatMap { it.listaGeneros() }.distinct().sorted(), e.generos) { e.generos = alternar(e.generos, it) }
            Grupo("Año", lista.map { it.anio }.filter { it.isNotEmpty() }.distinct().sortedDescending(), e.anios) { e.anios = alternar(e.anios, it) }
            Grupo("Estudio", lista.map { it.estudio.trim() }.filter { it.isNotEmpty() }.distinct().sorted(), e.estudios) { e.estudios = alternar(e.estudios, it) }
            Grupo("Favoritos", listOf("Solo favoritos"), if (e.soloFavoritos) setOf("Solo favoritos") else emptySet()) { e.soloFavoritos = !e.soloFavoritos }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ e.limpiar() }, Modifier.weight(1f).height(56.dp)) { Text("Limpiar") }
                Button({ hoja = false }, Modifier.weight(1f).height(56.dp)) { Text("Ver ${resultado.animes.size}") }
            }
        }
    }
}

private fun alternar(s: Set<String>, v: String) = if (v in s) s - v else s + v

@Composable
private fun Grupo(titulo: String, opciones: List<String>, marcadas: Set<String>, tocar: (String) -> Unit) {
    if (opciones.isEmpty()) return
    val c = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = c.surfaceContainerHigh) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                opciones.forEach { o ->
                    val si = o in marcadas
                    Text(
                        o,
                        Modifier.tocable { tocar(o) }.clip(CircleShape).background(if (si) c.primary else c.surfaceContainerHighest)
                            .padding(16.dp, 10.dp),
                        style = MaterialTheme.typography.labelLarge, color = if (si) c.onPrimary else c.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
