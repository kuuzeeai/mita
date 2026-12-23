@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.kuuzeeai.mita

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import kotlinx.coroutines.delay

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler as BackHandlerFoto
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import coil3.compose.AsyncImage
import org.json.JSONObject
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
fun Detalle(a: Anime, almacen: Almacen, volver: () -> Unit, editar: () -> Unit, cambiar: (Anime) -> Unit, textoGuardar: String = "", guardar: (() -> Unit)? = null) {
    val colores = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    val latido = remember { Animatable(1f) }
    val alcance = rememberCoroutineScope()
    val ficha = remember(a.extra) { runCatching { JSONObject(a.extra) }.getOrNull() }
    var grande by remember(a.id) { mutableStateOf<String?>(null) }
    BackHandlerFoto(grande != null) { grande = null }
    // La foto elegida primero y luego las de la galería, cada 2 segundos
    val fotos = remember(a.fondo, a.extra, a.portada) {
        val g = ficha?.optJSONArray("galeria")
        (listOf(a.fondo) + (0 until (g?.length() ?: 0)).map { g!!.getString(it) })
            .filter { it.isNotEmpty() }.distinct().ifEmpty { listOf(a.portada) }
    }
    var turno by remember(fotos) { mutableIntStateOf(0) }
    LaunchedEffect(fotos, Opc.rotar) {
        while (fotos.size > 1 && Opc.rotar > 0) {
            delay(Opc.rotar * 1000L)
            turno = (turno + 1) % fotos.size
        }
    }

    val portadas = remember(a.portada, a.extra) {
        val p = ficha?.optJSONArray("portadas")
        (listOf(a.portada) + (0 until (p?.length() ?: 0)).map { p!!.getString(it) }).filter { it.isNotEmpty() }.distinct()
    }
    var cara by remember(portadas) { mutableIntStateOf(0) }
    LaunchedEffect(portadas, Opc.rotarPortada, Opc.rotar) {
        if (!Opc.rotarPortada) cara = 0
        while (Opc.rotarPortada && portadas.size > 1) {
            delay((if (Opc.rotar > 0) Opc.rotar else 2) * 1000L)
            cara = (cara + 1) % portadas.size
        }
    }

    // El clickable vacío evita que los toques pasen a la pantalla de atrás
    Box(Modifier.fillMaxSize().background(colores.background).clickable(null, null) {}) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(440.dp)) {
                // Recortado: la foto se mueve al deslizar sin salirse del degradado
                Box(Modifier.fillMaxWidth().height(360.dp).clipToBounds()) {
                    Crossfade(fotos[turno % fotos.size], Modifier.fillMaxSize().graphicsLayer { translationY = scroll.value * 0.5f }, tween(600), label = "fondo") {
                        Foto(a, almacen, Modifier.fillMaxSize(), atras = true, imagen = it)
                    }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.7f to Color.Transparent, 1f to colores.background)))
                }
                Row(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Crossfade(portadas.getOrElse(cara) { a.portada }, Modifier.width(130.dp).aspectRatio(0.68f).clip(MaterialTheme.shapes.large), tween(600), label = "portada") {
                        Foto(a, almacen, Modifier.fillMaxSize(), imagen = it)
                    }
                    Column(Modifier.weight(1f).align(Alignment.Bottom)) {
                        Text(a.nombre, color = colores.onBackground, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        val alt = ficha?.optString("alt").orEmpty()
                        if (alt.isNotEmpty()) Text(alt, color = colores.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                    }
                }
            }
            Column(Modifier.background(colores.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colores.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            "Estado" to a.estado, "Nota" to if (a.puntos() > 0) "★ ${a.nota}" else "", "Año" to a.anio,
                            "Estudio" to a.estudio, "Próximo episodio" to proximoEpisodio(a.extra), "Temporadas" to a.temporadas, "Episodios" to (if (a.esPelicula()) "" else a.episodios), "Formato" to (if (a.esPelicula()) "Película" else ""),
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
                DondeVer(a, ficha?.optString("trailer").orEmpty())
                if (a.sinopsis.isNotBlank()) Column {
                    Text("Sinopsis", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
                    var abierta by remember(a.id) { mutableStateOf(false) }
                    var larga by remember(a.id) { mutableStateOf(false) }
                    Text(
                        a.sinopsis, color = colores.onSurfaceVariant, overflow = TextOverflow.Ellipsis,
                        maxLines = if (abierta) Int.MAX_VALUE else 5,
                        onTextLayout = { if (!abierta) larga = it.hasVisualOverflow },
                    )
                    if (larga) TextButton({ abierta = !abierta }, contentPadding = PaddingValues(0.dp)) { Text(if (abierta) "Ver menos" else "Ver más") }
                }
                if (a.notas.isNotBlank()) Column {
                    Text("Mis notas", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
                    Text(a.notas, color = colores.onSurfaceVariant)
                }
                if (ficha != null) Extras(ficha, almacen, guardar != null) { grande = it }
                Spacer(Modifier.height(24.dp))
            }
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), Arrangement.spacedBy(10.dp)) {
            BotonRedondo(Icono.ATRAS, alTocar = volver)
            Spacer(Modifier.weight(1f))
            if (guardar != null) Surface(onClick = guardar, shape = CircleShape, color = Color.Black.copy(alpha = 0.4f), contentColor = Color.White) {
                Text(textoGuardar, Modifier.padding(20.dp, 10.dp), style = MaterialTheme.typography.titleSmall)
            } else {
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
        grande?.let { nombre ->
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { grande = null }, Alignment.Center) {
                AsyncImage(almacen.imagen(nombre), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            }
        }
    }
}

@Composable
private fun Extras(f: JSONObject, almacen: Almacen, conRelacionados: Boolean, ver: (String) -> Unit) {
    val colores = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    @Composable fun titulo(t: String) = Text(t, style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
    fun textos(k: String) = f.optJSONArray(k)?.let { l -> (0 until l.length()).map { l.getString(it) } }.orEmpty()

    val galeria = textos("galeria").filter { it.isNotEmpty() }
    if (galeria.isNotEmpty()) {
        titulo("Galería")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(galeria) {
                AsyncImage(almacen.imagen(it), null, Modifier.height(140.dp).aspectRatio(16 / 9f).clip(MaterialTheme.shapes.medium).clickable { ver(it) }, contentScale = ContentScale.Crop)
            }
        }
    }
    for ((clave, nombre) in listOf("personajes" to "Personajes y voces", "reparto" to "Reparto")) {
        val l = f.optJSONArray(clave) ?: continue
        if (l.length() == 0) continue
        titulo(nombre)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(l.length()) { i ->
                val p = l.getJSONObject(i)
                // Igual que en Jikai: foto redonda y textos centrados
                Column(Modifier.width(92.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                    Box(Modifier.size(80.dp).clip(CircleShape).background(colores.surfaceContainerHigh)) {
                        val foto = p.optString("foto")
                        if (foto.isNotEmpty()) AsyncImage(almacen.imagen(foto), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    listOf(
                        Triple(p.optString("nombre"), MaterialTheme.typography.labelMedium, colores.onBackground),
                        Triple(p.optString("rol"), MaterialTheme.typography.labelSmall, colores.onSurfaceVariant),
                        Triple(p.optString("voz"), MaterialTheme.typography.labelSmall, colores.primary),
                    ).filter { it.first.isNotEmpty() }.forEach { (texto, estilo, color) ->
                        Text(texto, style = estilo, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
    val datos = f.optJSONArray("datos")
    if (datos != null && datos.length() > 0) {
        titulo("Información")
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colores.surfaceContainerHigh).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (i in 0 until datos.length()) {
                val par = datos.getJSONArray(i)
                // Lo que ya sale en la tarjeta de arriba no se repite
                if (par.getString(0) in listOf("Estado", "Temporadas", "Episodios", "Estudio")) continue
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(par.getString(0), color = colores.onSurfaceVariant)
                    Text(if (par.getString(0) == "Emisión") corta(par.getString(1)) else par.getString(1), Modifier.weight(1f), color = colores.onSurface, textAlign = TextAlign.End)
                }
            }
        }
    }
    val relacionados = textos("relacionados")
    if (conRelacionados && relacionados.isNotEmpty()) {
        titulo("Relacionados")
        relacionados.forEach { Text(it, color = colores.onSurfaceVariant) }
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

/** "7 abr 2013 – 28 sept 2013" → "abr – sept 2013", para que quepa en una línea. */
private fun corta(t: String): String {
    val s = t.replace(Regex("\\b\\d{1,2} (?=\\p{L}+\\.? \\d{4})"), "")
    val p = s.split(" – ")
    val anio = p[0].takeLast(4)
    return if (p.size == 2 && p[1].endsWith(anio)) "${p[0].dropLast(4).trim()} – ${p[1]}" else s
}
