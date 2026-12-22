@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.kuuzeeai.mita

import android.content.ClipboardManager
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
    var bajando by remember { mutableStateOf("") }
    val elegirFondo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) alcance.launch {
            runCatching { withContext(Dispatchers.IO) { almacen.importar(uri, ancho = 1920) } }
                .onSuccess { a = a.copy(fondo = it) }
                .onFailure { Toast.makeText(ctx, "No se pudo abrir la imagen", Toast.LENGTH_SHORT).show() }
        }
    }
    // "" cerrado, "fondo" o "portada"
    var opciones by remember { mutableStateOf("") }
    // Fotos que llegaron con la ficha de Jikai
    fun lista(clave: String) = runCatching { JSONObject(a.extra).getJSONArray(clave) }.getOrNull()
        ?.let { g -> (0 until g.length()).map { g.getString(it) }.filter { it.isNotEmpty() } }.orEmpty()
    val galeria = remember(a.extra) { lista("galeria") }
    val portadas = remember(a.extra) { lista("portadas") }
    fun delCelular() = elegirFondo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun pegar() {
        val texto = ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        val ficha = runCatching { JSONObject(texto) }.getOrNull()?.takeIf { it.optString("app") == "jikai" }
        if (ficha == null) {
            Toast.makeText(ctx, "Primero toca \"Copiar para Mita\" en Jikai", Toast.LENGTH_LONG).show()
            return
        }
        val pos = runCatching { JSONObject(a.extra).optJSONObject("pos") }.getOrNull()
        a = conFicha(a, ficha)
        if (pos != null) ficha.put("pos", pos)
        alcance.launch {
            bajando = "Descargando imágenes…"
            val (extra, fallos) = withContext(Dispatchers.IO) { bajarImagenes(ficha, almacen) }
            a = a.copy(extra = extra)
            // Si aún no hay portada, se pone la primera que llegó (se puede cambiar tocándola)
            if (a.portada.isEmpty()) a = a.copy(portada = lista("portadas").firstOrNull().orEmpty())
            bajando = ""
            if (fallos > 0) Toast.makeText(ctx, "$fallos imágenes no se pudieron descargar", Toast.LENGTH_LONG).show()
        }
    }
    Column(Modifier.fillMaxSize().background(colores.background).clickable(null, null) {}.statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(cerrar) { Dibujo(Icono.CERRAR, tam = 18.dp) }
            Text(if (existe) "Editar" else "Nuevo anime", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = colores.onBackground)
            Button(enabled = bajando.isEmpty(), onClick = {
                if (a.nombre.isBlank()) Toast.makeText(ctx, "Falta el nombre", Toast.LENGTH_SHORT).show()
                else guardar(a.copy(nombre = a.nombre.trim()))
            }) { Text("Guardar") }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton({ pegar() }, Modifier.fillMaxWidth(), enabled = bajando.isEmpty()) { Text(bajando.ifEmpty { "Pegar de Jikai" }) }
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
    if (opciones.isNotEmpty()) ModalBottomSheet({ opciones = "" }) {
        val esPortada = opciones == "portada"
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (esPortada) "Portada" else "Foto de atrás", style = MaterialTheme.typography.titleLargeEmphasized)
            OutlinedButton({
                opciones = ""
                if (esPortada) elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else delCelular()
            }, Modifier.fillMaxWidth()) { Text("Elegir de mi celular") }
            // Las portadas van de a dos por fila; las fotos de atrás, a lo ancho
            (if (esPortada) portadas else galeria).chunked(if (esPortada) 2 else 1).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fila.forEach { nombre ->
                        Box(Modifier.weight(1f)) {
                        AsyncImage(
                            almacen.foto(nombre), null,
                            Modifier.fillMaxWidth().aspectRatio(if (esPortada) 0.68f else 16 / 9f).clip(MaterialTheme.shapes.large)
                                .clickable { a = if (esPortada) a.copy(portada = nombre) else a.copy(fondo = nombre); opciones = "" },
                            contentScale = ContentScale.Crop,
                        )
                        Pill(Modifier.align(Alignment.BottomStart).padding(8.dp), remember(nombre) { etiqueta(a.extra, nombre, esPortada, almacen) })
                        }
                    }
                    if (esPortada && fila.size == 1) Spacer(Modifier.weight(1f))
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

/** Rellena los campos con la ficha copiada en Jikai (las fotos principales las eliges tú). */
private fun conFicha(a: Anime, f: JSONObject): Anime {
    val datos = f.optJSONArray("datos")
    val mapa = (0 until (datos?.length() ?: 0)).associate { datos!!.getJSONArray(it).let { p -> p.getString(0) to p.getString(1) } }
    val generos = f.optJSONArray("generos")
    return a.copy(
        nombre = f.optString("nombre"), sinopsis = f.optString("sinopsis"), nota = f.optString("nota"),
        generos = (0 until (generos?.length() ?: 0)).joinToString(", ") { generos!!.getString(it) },
        anio = Regex("(19|20)[0-9]{2}").find(mapa["Emisión"] ?: mapa["Temporada"] ?: "")?.value.orEmpty(),
        estudio = mapa["Estudio"].orEmpty(), temporadas = mapa["Temporadas"].orEmpty(), episodios = mapa["Episodios"].orEmpty(),
    )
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
