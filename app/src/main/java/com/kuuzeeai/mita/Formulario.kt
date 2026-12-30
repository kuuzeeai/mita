@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.kuuzeeai.mita

import android.widget.Toast
import org.json.JSONObject
import org.json.JSONArray
import android.graphics.BitmapFactory
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Formulario(inicial: Anime, existe: Boolean, almacen: Almacen, cerrar: () -> Unit, guardar: (Anime) -> Unit, borrar: () -> Unit) {
    var a by remember { mutableStateOf(inicial) }
    var confirmar by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    val colores = MaterialTheme.colorScheme
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) alcance.launch {
            runCatching { withContext(Dispatchers.IO) { almacen.importar(uri) } }
                .onSuccess { a = a.copy(portada = it) }
                .onFailure { Toast.makeText(ctx, "No se pudo abrir la imagen", Toast.LENGTH_SHORT).show() }
        }
    }
    val elegirFondo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) alcance.launch {
            runCatching { withContext(Dispatchers.IO) { almacen.importar(uri, ancho = 1920) } }
                .onSuccess { a = a.copy(fondo = it) }
                .onFailure { Toast.makeText(ctx, "No se pudo abrir la imagen", Toast.LENGTH_SHORT).show() }
        }
    }
    // "" cerrado, "fondo" o "portada"
    var opciones by remember { mutableStateOf("") }
    // Fotos que trae la ficha
    fun lista(clave: String) = runCatching { JSONObject(a.extra).getJSONArray(clave) }.getOrNull()
        ?.let { g -> (0 until g.length()).map { g.getString(it) }.filter { it.isNotEmpty() } }.orEmpty()
    val galeria = remember(a.extra) { lista("galeria") }
    val portadas = remember(a.extra) { lista("portadas") }
    fun delCelular() = elegirFondo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    Column(Modifier.fillMaxSize().background(colores.background).clickable(null, null) {}.statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(cerrar) { Dibujo(Icono.CERRAR, tam = 18.dp) }
            Text(if (existe) "Editar" else "Nuevo anime", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = colores.onBackground)
            Button(onClick = {
                if (a.nombre.isBlank()) Toast.makeText(ctx, "Falta el nombre", Toast.LENGTH_SHORT).show()
                else guardar(a.copy(nombre = a.nombre.trim()))
            }) { Text("Guardar") }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (existe) BotonActualizar(a, almacen) { a = it }
            Box(
                Modifier.align(Alignment.CenterHorizontally).tocable { if (portadas.isEmpty()) elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else opciones = "portada" }
                    .width(150.dp).aspectRatio(0.68f).clip(MaterialTheme.shapes.extraLarge).background(colores.surfaceContainerHigh),
                Alignment.Center,
            ) {
                if (a.portada.isEmpty()) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Dibujo(Icono.MAS, colores.primary)
                    Text("Portada", color = colores.onSurfaceVariant)
                } else Foto(a, almacen, Modifier.fillMaxSize())
            }
            Box(
                Modifier.fillMaxWidth().tocable { if (galeria.isEmpty()) delCelular() else opciones = "fondo" }
                    // Misma forma que en el detalle, para que el encuadre coincida
                    .aspectRatio(LocalConfiguration.current.screenWidthDp / 360f).clip(MaterialTheme.shapes.extraLarge).background(colores.surfaceContainerHigh)
                    .pointerInput(a.fondo) {
                        if (a.fondo.isEmpty()) return@pointerInput
                        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(almacen.foto(a.fondo).path, o)
                        if (o.outWidth <= 0) return@pointerInput
                        detectDragGestures { cambio, d ->
                            cambio.consume()
                            val escala = maxOf(size.width.toFloat() / o.outWidth, size.height.toFloat() / o.outHeight)
                            val sobraX = o.outWidth * escala - size.width
                            val sobraY = o.outHeight * escala - size.height
                            val (x, y) = posicion(a.extra, a.fondo)
                            a = a.copy(extra = conPosicion(
                                a.extra, a.fondo,
                                if (sobraX > 1f) (x - 2f * d.x / sobraX).coerceIn(-1f, 1f) else x,
                                if (sobraY > 1f) (y - 2f * d.y / sobraY).coerceIn(-1f, 1f) else y,
                            ))
                        }
                    },
                Alignment.Center,
            ) {
                if (a.fondo.isEmpty()) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Dibujo(Icono.MAS, colores.primary)
                    Text("Foto de atrás", color = colores.onSurfaceVariant)
                } else Foto(a, almacen, Modifier.fillMaxSize(), atras = true)
            }
            if (a.fondo.isNotEmpty()) Text("Arrastra la foto para encuadrarla; tócala para cambiarla", style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
            Entrada(a.nombre, "Nombre") { a = a.copy(nombre = it) }
            Entrada(a.sinopsis, "Sinopsis", lineas = 4) { a = a.copy(sinopsis = it) }
            Text("Estado", style = MaterialTheme.typography.titleSmall, color = colores.onBackground)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ESTADOS.forEach { e -> FilterChip(a.estado == e, { a = a.copy(estado = e) }, { Text(e) }) }
            }
            val nota = a.puntos()
            Text(if (nota > 0) "Nota: ${a.nota} ★" else "Sin nota", style = MaterialTheme.typography.titleSmall, color = colores.onBackground)
            Slider(
                nota, { v ->
                    val medio = Math.round(v * 2) / 2f
                    a = a.copy(nota = if (medio == 0f) "" else medio.toString().removeSuffix(".0"))
                },
                valueRange = 0f..10f, steps = 19,
            )
            Entrada(a.generos, "Géneros (separados por coma)") { a = a.copy(generos = it) }
            Entrada(a.estudio, "Estudio") { a = a.copy(estudio = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Entrada(a.anio, "Año", Modifier.weight(1f), numero = true) { a = a.copy(anio = it) }
                Entrada(a.temporadas, "Temporadas", Modifier.weight(1f), numero = true) { a = a.copy(temporadas = it) }
            }
            Entrada(a.episodios, "Episodios", numero = true) { a = a.copy(episodios = it) }
            Entrada(a.notas, "Notas personales", lineas = 2) { a = a.copy(notas = it) }
            if (existe) TextButton({ confirmar = true }, Modifier.align(Alignment.CenterHorizontally)) { Text("Borrar anime", color = Color(0xFFC4284A)) }
        }
    }
    if (opciones.isNotEmpty()) androidx.compose.ui.window.Dialog(
        { opciones = "" }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val esPortada = opciones == "portada"
        val clave = if (esPortada) "portadas" else "galeria"
        // En orden: la 1 queda puesta. Si ya habías elegido, vienen marcadas
        var marcadas by remember(opciones) {
            val todas = if (esPortada) portadas else galeria
            val antes = runCatching { JSONObject(a.extra).has("orden_$clave") }.getOrDefault(false)
            val puesta = if (esPortada) a.portada else a.fondo
            mutableStateOf(if (antes) (listOf(puesta).filter { it in todas } + todas).distinct() else emptyList<String>())
        }
        val scroll = remember(opciones) { androidx.compose.foundation.ScrollState(0) }
        Column(
            Modifier.fillMaxSize().background(colores.background).statusBarsPadding().navigationBarsPadding().padding(16.dp, 0.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ opciones = "" }) { Dibujo(Icono.CERRAR, tam = 18.dp) }
                Text(if (esPortada) "Portadas" else "Fotos de atrás", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = colores.onBackground)
                Button({
                    if (marcadas.isNotEmpty()) a = soloEstas(a, esPortada, marcadas, almacen)
                    opciones = if (esPortada && galeria.isNotEmpty()) "fondo" else ""
                    if (opciones.isEmpty()) Toast.makeText(ctx, "Toca Guardar para confirmar", Toast.LENGTH_SHORT).show()
                }) { Text(if (marcadas.isEmpty()) "Saltar" else "Guardar") }
            }
            Text("Marca en orden las que quieres: la 1 va primero y las sin número se quitan.", style = MaterialTheme.typography.bodySmall, color = colores.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({
                    opciones = ""
                    if (esPortada) elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else delCelular()
                }, Modifier.weight(1f)) { Text("De mi celular") }
                if (runCatching { JSONObject(a.extra).has("fuera") }.getOrDefault(false)) OutlinedButton({
                    a = a.copy(extra = JSONObject(a.extra).apply { remove("fuera"); remove("orden_portadas"); remove("orden_galeria") }.toString())
                    opciones = ""
                    Toast.makeText(ctx, "Toca Actualizar para traerlas de nuevo", Toast.LENGTH_LONG).show()
                }, Modifier.weight(1f)) { Text("Restaurar") }
            }
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Las portadas van de a dos por fila; las fotos de atrás, a lo ancho
            (if (esPortada) portadas else galeria).chunked(if (esPortada) 2 else 1).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fila.forEach { nombre ->
                        val numero = marcadas.indexOf(nombre) + 1
                        Box(Modifier.weight(1f).scale(if (numero > 0) 0.94f else 1f)) {
                        AsyncImage(
                            almacen.foto(nombre), null,
                            Modifier.fillMaxWidth().aspectRatio(if (esPortada) 0.68f else 16 / 9f).clip(MaterialTheme.shapes.large)
                                .border(if (numero > 0) 4.dp else 0.dp, if (numero > 0) colores.primary else Color.Transparent, MaterialTheme.shapes.large)
                                .alpha(if (marcadas.isEmpty() || numero > 0) 1f else 0.4f)
                                .clickable { marcadas = if (numero > 0) marcadas - nombre else marcadas + nombre },
                            contentScale = ContentScale.Crop,
                        )
                        if (numero > 0) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(32.dp).background(colores.primary, androidx.compose.foundation.shape.CircleShape), Alignment.Center) {
                            Text("$numero", color = colores.onPrimary, style = MaterialTheme.typography.titleMedium)
                        }
                        Pill(Modifier.align(Alignment.BottomStart).padding(8.dp), remember(nombre) { etiqueta(a.extra, nombre, esPortada, almacen) })
                        }
                    }
                    if (esPortada && fila.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            }
        }
    }
    if (confirmar) AlertDialog(
        { confirmar = false },
        confirmButton = { TextButton({ confirmar = false; borrar() }) { Text("Borrar") } },
        dismissButton = { TextButton({ confirmar = false }) { Text("Cancelar") } },
        title = { Text("¿Borrar ${inicial.nombre}?") },
    )
}

/** Reconoce una foto por su contenido, para que Actualizar no la vuelva a traer. */
internal fun huella(archivo: java.io.File) = archivo.readBytes().let { "${it.size}_${it.contentHashCode()}" }

/** Saca de la ficha las fotos no marcadas; el archivo se borra al abrir la app y no entra en la copia. */
private fun soloEstas(a: Anime, esPortada: Boolean, quedan: List<String>, almacen: Almacen): Anime {
    val f = JSONObject(a.extra)
    val clave = if (esPortada) "portadas" else "galeria"
    val vieja = f.getJSONArray(clave).let { l -> (0 until l.length()).map { l.getString(it) } }.filter { it.isNotEmpty() }
    val nueva = quedan.filter { it in vieja }
    if (nueva.isEmpty()) return a
    val fuera = f.optJSONArray("fuera") ?: JSONArray()
    for (n in vieja - quedan.toSet()) {
        runCatching { fuera.put(huella(almacen.foto(n))) }
        // Estas entradas también nombran el archivo y lo dejarían guardado
        f.optJSONObject("fuentes")?.remove(n)
        f.optJSONObject("pos")?.remove(n)
    }
    val extra = f.put(clave, JSONArray(nueva)).put("fuera", fuera).put("orden_$clave", true).toString()
    val elegida = nueva.first()
    return if (esPortada) a.copy(extra = extra, portada = elegida) else a.copy(extra = extra, fondo = elegida)
}

/** "TMDB · 1000 px". Las fotos de atrás siempre son de TMDB. */
private fun etiqueta(extra: String, archivo: String, esPortada: Boolean, almacen: Almacen): String {
    val fuente = if (!esPortada) "TMDB" else runCatching { JSONObject(extra).getJSONObject("fuentes").getString(archivo) }.getOrDefault("")
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(almacen.foto(archivo).path, o)
    return listOf(fuente, if (o.outWidth > 0) "${o.outWidth} px" else "").filter { it.isNotEmpty() }.joinToString(" · ")
}

private fun conPosicion(extra: String, archivo: String, x: Float, y: Float): String {
    val f = runCatching { JSONObject(extra) }.getOrElse { JSONObject() }
    val pos = f.optJSONObject("pos") ?: JSONObject()
    pos.put(archivo, JSONArray().put(x.toDouble()).put(y.toDouble()))
    return f.put("pos", pos).toString()
}

/** Cambia cada dirección de imagen por el archivo descargado. Devuelve la ficha y cuántas fallaron. */
internal fun bajarImagenes(f: JSONObject, almacen: Almacen): Pair<String, Int> {
    var fallos = 0
    fun bajar(u: String, ancho: Int = 780) = if (u.isEmpty()) "" else runCatching { almacen.bajar(u, ancho) }.getOrElse { fallos++; "" }
    f.optJSONArray("galeria")?.let { g -> for (i in 0 until g.length()) g.put(i, bajar(g.getString(i), 1920)) }
    f.optJSONArray("portadas")?.let { g ->
        // Se anota de dónde salió cada una antes de cambiar la dirección por el archivo
        val fuentes = JSONObject()
        for (i in 0 until g.length()) {
            val u = g.getString(i)
            val archivo = bajar(u, 1000)
            g.put(i, archivo)
            if (archivo.isNotEmpty()) fuentes.put(archivo, if ("tmdb.org" in u) "TMDB" else "AniList")
        }
        f.put("fuentes", fuentes)
    }
    for (clave in listOf("personajes", "reparto")) f.optJSONArray(clave)?.let { l ->
        for (i in 0 until l.length()) l.getJSONObject(i).let { it.put("foto", bajar(it.optString("foto"))) }
    }
    return f.toString() to fallos
}

@Composable
private fun Entrada(
    valor: String, nombre: String, modifier: Modifier = Modifier.fillMaxWidth(),
    lineas: Int = 1, numero: Boolean = false, cambiar: (String) -> Unit,
) {
    OutlinedTextField(
        valor, cambiar, modifier, label = { Text(nombre) }, singleLine = lineas == 1, minLines = lineas,
        keyboardOptions = KeyboardOptions(keyboardType = if (numero) KeyboardType.Number else KeyboardType.Text),
        shape = MaterialTheme.shapes.large,
    )
}
