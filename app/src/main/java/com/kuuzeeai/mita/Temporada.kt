@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.text.HtmlCompat
import java.net.URLEncoder
import java.util.Calendar

private val GENEROS = mapOf(
    "Action" to "Acción", "Adventure" to "Aventura", "Comedy" to "Comedia", "Fantasy" to "Fantasía", "Horror" to "Terror",
    "Mahou Shoujo" to "Chicas mágicas", "Music" to "Música", "Mystery" to "Misterio", "Psychological" to "Psicológico",
    "Sci-Fi" to "Ciencia ficción", "Slice of Life" to "Vida cotidiana", "Sports" to "Deportes",
    "Supernatural" to "Sobrenatural", "Thriller" to "Suspenso",
)
private val FORMATOS = mapOf("TV" to "Serie", "TV_SHORT" to "Serie corta", "MOVIE" to "Película", "SPECIAL" to "Especial", "OVA" to "OVA", "ONA" to "ONA", "MUSIC" to "Música")
private val EPOCAS = mapOf("WINTER" to "Invierno", "SPRING" to "Primavera", "SUMMER" to "Verano", "FALL" to "Otoño")
private val FUENTES = mapOf("MANGA" to "Manga", "LIGHT_NOVEL" to "Novela ligera", "NOVEL" to "Novela", "WEB_NOVEL" to "Novela web",
    "VISUAL_NOVEL" to "Novela visual", "VIDEO_GAME" to "Videojuego", "ORIGINAL" to "Original", "GAME" to "Juego", "OTHER" to "Otro")
private val RELACIONES = mapOf("SEQUEL" to "Secuela", "PREQUEL" to "Precuela", "SIDE_STORY" to "Historia paralela", "SPIN_OFF" to "Spin-off",
    "ALTERNATIVE" to "Alternativa", "PARENT" to "Historia principal", "SUMMARY" to "Resumen", "CHARACTER" to "Personajes")
private val ROLES = mapOf("MAIN" to "Principal", "SUPPORTING" to "Secundario", "BACKGROUND" to "Fondo")

internal fun anilist(consulta: String, variables: JSONObject = JSONObject()): JSONObject {
    val con = URL("https://graphql.anilist.co").openConnection() as HttpURLConnection
    con.connectTimeout = 10_000
    con.readTimeout = 15_000
    con.doOutput = true
    con.setRequestProperty("Content-Type", "application/json")
    con.outputStream.use { it.write(JSONObject().put("query", consulta).put("variables", variables).toString().toByteArray()) }
    return JSONObject(con.inputStream.use { String(it.readBytes()) }).getJSONObject("data")
}

private fun tmdb(ruta: String): JSONObject {
    val con = URL("https://api.themoviedb.org/3/$ruta&api_key=${BuildConfig.TMDB_KEY}").openConnection()
    con.connectTimeout = 8_000
    con.readTimeout = 8_000
    return JSONObject(con.getInputStream().use { String(it.readBytes()) })
}

private fun JSONArray?.objetos() = if (this == null) emptyList() else List(length()) { getJSONObject(it) }
private fun JSONObject.texto(c: String) = if (isNull(c)) "" else optString(c)

/** Sinopsis en español, fondos, portadas y reparto de TMDB (como Jikai); null si no hay. */
private fun extrasTmdb(titulos: List<String>, pelicula: Boolean): JSONObject? {
    if (BuildConfig.TMDB_KEY.isEmpty()) return null
    val tipo = if (pelicula) "movie" else "tv"
    // TMDB guarda la serie, no cada temporada
    val temporada = Regex("(?i)[ :]+(([0-9]+(st|nd|rd|th) season)|(season [0-9]+)|(part [0-9]+)).*$")
    for (titulo in titulos.map { it.replace(temporada, "") }.distinct()) {
        val d = runCatching {
            val id = tmdb("search/$tipo?language=es-MX&query=" + URLEncoder.encode(titulo, "UTF-8")).getJSONArray("results").objetos()
                .first { o -> o.getJSONArray("genre_ids").let { g -> (0 until g.length()).any { g.getInt(it) == 16 } } }.getInt("id")
            tmdb("$tipo/$id?language=es-MX&append_to_response=images,credits&include_image_language=null,en")
        }.getOrNull()
        if (d != null) return d
    }
    return null
}

/** Ficha completa de un estreno, con las imágenes todavía en internet. */
private fun ficha(id: Int): Anime {
    val m = anilist(
        "query{Media(id:$id){id format episodes duration season seasonYear source averageScore popularity favourites description bannerImage " +
            "title{romaji english native} coverImage{extraLarge} startDate{year month day} genres studios(isMain:true){nodes{name}} trailer{id site} " +
            "relations{edges{relationType node{type title{romaji english}}}} " +
            "characters(sort:[ROLE,RELEVANCE],perPage:14){edges{role node{name{full} image{large}} voiceActors(language:JAPANESE){name{full}}}}}}",
    ).getJSONObject("Media")
    val t = m.getJSONObject("title")
    val nombre = t.texto("english").ifEmpty { t.texto("romaji") }
    val pelicula = m.texto("format") == "MOVIE"
    val tm = extrasTmdb(listOf(t.texto("english"), t.texto("romaji")).filter { it.isNotEmpty() }, pelicula)
    fun num(c: String) = if (m.isNull(c)) "" else m.getInt(c).toString()
    fun rutas(c: String, max: Int) = tm?.optJSONObject("images")?.optJSONArray(c).objetos().take(max).map { it.getString("file_path") }
    val portada = m.getJSONObject("coverImage").getString("extraLarge")
    val galeria = rutas("backdrops", 10).map { "https://image.tmdb.org/t/p/w780$it" }
    val estudio = m.getJSONObject("studios").getJSONArray("nodes").optJSONObject(0)?.optString("name").orEmpty()
    val inicio = m.optJSONObject("startDate")?.takeIf { !it.isNull("year") }?.let {
        val meses = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic")
        listOf(it.texto("day"), if (it.isNull("month")) "" else meses[it.getInt("month") - 1], it.texto("year")).filter { p -> p.isNotEmpty() }.joinToString(" ")
    }.orEmpty()
    val datos = JSONArray(
        listOf(
            "Formato" to (FORMATOS[m.texto("format")] ?: ""),
            "Episodios" to if (pelicula) "" else num("episodes"),
            "Duración" to num("duration").let { if (it.isEmpty()) "" else "$it min por episodio" },
            "Temporada" to (EPOCAS[m.texto("season")]?.let { "$it ${num("seasonYear")}" } ?: ""),
            "Emisión" to inicio,
            "Estudio" to estudio,
            "Fuente" to m.texto("source").let { FUENTES[it] ?: it },
            "Popularidad" to num("popularity").let { if (it.isEmpty()) "" else "$it usuarios" },
            "Favoritos" to num("favourites"),
        ).filter { it.second.isNotEmpty() }.map { JSONArray().put(it.first).put(it.second) },
    )
    fun persona(n: String, rol: String, voz: String, foto: String) = JSONObject().put("nombre", n).put("rol", rol).put("voz", voz).put("foto", foto)
    val personajes = m.optJSONObject("characters")?.optJSONArray("edges").objetos().map { e ->
        val n = e.getJSONObject("node")
        val voz = e.optJSONArray("voiceActors").objetos().firstOrNull()?.getJSONObject("name")?.texto("full").orEmpty()
        persona(n.getJSONObject("name").texto("full"), ROLES[e.texto("role")] ?: "", if (voz.isEmpty()) "" else "CV: $voz", n.optJSONObject("image")?.texto("large").orEmpty())
    }
    val reparto = tm?.optJSONObject("credits")?.optJSONArray("cast").objetos().filter { !it.isNull("profile_path") }.take(14)
        .map { persona(it.texto("name"), it.texto("character"), "", "https://image.tmdb.org/t/p/w185" + it.getString("profile_path")) }
    val relacionados = m.optJSONObject("relations")?.optJSONArray("edges").objetos()
        .filter { it.getJSONObject("node").texto("type") == "ANIME" }
        .map { e ->
            val r = e.getJSONObject("node").getJSONObject("title")
            "${r.texto("english").ifEmpty { r.texto("romaji") }} (${RELACIONES[e.texto("relationType")] ?: "Relacionado"})"
        }
    val trailer = m.optJSONObject("trailer")?.takeIf { it.texto("site") == "youtube" }?.let { "https://www.youtube.com/watch?v=" + it.texto("id") }.orEmpty()
    val generos = m.getJSONArray("genres").let { g -> (0 until g.length()).map { GENEROS[g.getString(it)] ?: g.getString(it) } }
    val extra = JSONObject().put("anilist", id)
        .put("alt", listOf(t.texto("romaji"), t.texto("native")).filter { it.isNotEmpty() && it != nombre }.joinToString(" · "))
        .put("datos", datos).put("personajes", JSONArray(personajes)).put("reparto", JSONArray(reparto))
        .put("relacionados", JSONArray(relacionados)).put("trailer", trailer)
        .put("portadas", JSONArray(rutas("posters", 8).map { "https://image.tmdb.org/t/p/original$it" } + portada))
        .put("galeria", JSONArray(galeria))
    val sinopsis = tm?.texto("overview").orEmpty()
        .ifBlank { HtmlCompat.fromHtml(m.texto("description"), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim() }
    return Anime(
        System.currentTimeMillis(), nombre, sinopsis = sinopsis, generos = generos.joinToString(", "), estado = "",
        nota = if (m.isNull("averageScore")) "" else (m.getInt("averageScore") / 10.0).toString(),
        anio = num("seasonYear"), estudio = estudio, episodios = num("episodes"), portada = portada,
        fondo = galeria.firstOrNull() ?: m.texto("bannerImage"), extra = extra.toString(),
    )
}

/** Descarga las imágenes para dejar el anime listo en el formulario de agregar. */
private fun descargar(a: Anime, almacen: Almacen): Anime {
    val portada = almacen.bajar(a.portada, 1000)
    val (extra, _) = bajarImagenes(JSONObject(a.extra), almacen)
    // La foto de atrás es la primera de la galería; si no hay galería, el banner
    val primera = JSONObject(extra).getJSONArray("galeria").optString(0)
    val fondo = primera.ifEmpty { if (a.fondo.isEmpty()) "" else runCatching { almacen.bajar(a.fondo, 1920) }.getOrDefault("") }
    return a.copy(id = System.currentTimeMillis(), estado = "Pendiente", portada = portada, fondo = fondo, extra = extra)
}

/** Un estreno abierto: igual que un anime agregado, con Guardar donde va el lápiz. */
@Composable
fun Estreno(id: Int, almacen: Almacen, volver: () -> Unit, agregar: (Anime) -> Unit) {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var intento by remember { mutableIntStateOf(0) }
    var guardando by remember { mutableStateOf(false) }
    val datos by produceState<Result<Anime>?>(null, id, intento) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { serie(id) } }
    }
    BackHandler { volver() }
    val colores = MaterialTheme.colorScheme
    val r = datos
    Box(Modifier.fillMaxSize().background(colores.background).pointerInput(Unit) { detectTapGestures { } }, Alignment.Center) {
        when {
            r == null -> CargaGato()
            r.isFailure -> TextButton({ intento++ }) { Text("No se pudo cargar. Reintentar") }
            else -> {
                val a = r.getOrThrow()
                Detalle(a, almacen, volver, {}, {}, if (guardando) "Guardando…" else "Guardar") {
                    if (!guardando) {
                        guardando = true
                        alcance.launch {
                            withContext(Dispatchers.IO) { runCatching { descargar(a, almacen) } }
                                .onSuccess { agregar(it) }
                                .onFailure { Toast.makeText(ctx, "No se pudo guardar", Toast.LENGTH_SHORT).show() }
                            guardando = false
                        }
                    }
                }
            }
        }
    }
}

/** 0 = esta temporada, 1 = la próxima. Se guarda 6 h para no pedir de más. */
private fun pedir(ctx: Context, salto: Int): List<JSONObject> {
    val hoy = Calendar.getInstance()
    val n = hoy.get(Calendar.MONTH) / 3 + salto
    val temporada = listOf("WINTER", "SPRING", "SUMMER", "FALL")[n % 4]
    val anio = hoy.get(Calendar.YEAR) + n / 4
    val cache = File(ctx.cacheDir, "temporada_todo_${temporada}_$anio.json")
    fun leer(t: String) = JSONObject(t).getJSONObject("data").getJSONObject("Page").getJSONArray("media")
        .let { a -> List(a.length()) { a.getJSONObject(it) } }
    if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < 6 * 3_600_000) runCatching { return leer(cache.readText()) }
    return runCatching {
        val todos = JSONArray()
        var pagina = 1
        do {
            val consulta = "query{Page(page:$pagina,perPage:50){pageInfo{hasNextPage} " +
                "media(season:$temporada,seasonYear:$anio,type:ANIME,sort:POPULARITY_DESC,isAdult:false){" +
                "id format title{romaji english} coverImage{extraLarge} relations{edges{relationType node{id format}}}}}}"
            val con = URL("https://graphql.anilist.co").openConnection() as HttpURLConnection
            con.connectTimeout = 10_000
            con.readTimeout = 15_000
            con.doOutput = true
            con.setRequestProperty("Content-Type", "application/json")
            con.outputStream.use { it.write(JSONObject().put("query", consulta).toString().toByteArray()) }
            val page = JSONObject(con.inputStream.use { String(it.readBytes()) }).getJSONObject("data").getJSONObject("Page")
            val media = page.getJSONArray("media")
            for (i in 0 until media.length()) todos.put(media.getJSONObject(i))
            val hayMas = page.getJSONObject("pageInfo").getBoolean("hasNextPage")
        } while (hayMas && pagina++ < 10)
        val texto = JSONObject().put("data", JSONObject().put("Page", JSONObject().put("media", todos))).toString()
        leer(texto).also { cache.writeText(texto) }
    }.getOrElse { if (cache.exists()) leer(cache.readText()) else throw it }
}

private fun JSONObject.titulos() = getJSONObject("title").let { t -> listOf("english", "romaji").map { t.texto(it) }.filter { it.isNotEmpty() } }

/** Todos los estrenos de la temporada; los que ya tienes abren tu ficha. */
@Composable
fun Temporada(titulo: String, salto: Int, lista: List<Anime>, abrirMio: (Anime) -> Unit, abrir: (Int) -> Unit) {
    val ctx = LocalContext.current
    var intento by remember { mutableIntStateOf(0) }
    val datos by produceState<Result<List<JSONObject>>?>(null, intento) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { pedir(ctx, salto) } }
    }
    val colores = MaterialTheme.colorScheme
    Column {
        Text(titulo, Modifier.padding(start = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = colores.onBackground)
        val r = datos
        when {
            r == null -> Fantasmas()
            r.isFailure -> TextButton({ intento++ }, Modifier.padding(start = 4.dp)) { Text("No se pudo cargar. Reintentar") }
            else -> LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(r.getOrThrow().distinctBy { it.getInt("id") }, key = { it.getInt("id") }) { m ->
                    val id = m.getInt("id")
                    val alTocar = {
                        val suyos = m.anteriores() + id
                        val nombres = m.titulos().map { normalizeForSearch(it) }
                        val mio = lista.firstOrNull { a -> a.idsAniList().any { it in suyos } || normalizeForSearch(a.nombre) in nombres }
                        if (mio != null) abrirMio(mio) else abrir(id)
                    }
                    ConTitulo(m.titulos().firstOrNull().orEmpty(), Modifier.width(140.dp).tocable { alTocar() }) {
                        AsyncImage(
                            m.getJSONObject("coverImage").getString("extraLarge"), m.titulos().firstOrNull(),
                            Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
        }
    }
}

internal fun porNombre(texto: String) = anilist(
    "query(\$s:String){Page(perPage:18){media(search:\$s,type:ANIME,isAdult:false,sort:SEARCH_MATCH){id title{romaji english} coverImage{extraLarge} relations{edges{relationType node{id format}}}}}}",
    JSONObject().put("s", texto),
).getJSONObject("Page").getJSONArray("media").objetos()

/** Busca en AniList; si no sale nada (nombre en español), TMDB da el nombre en inglés. */
private fun buscarEnRed(texto: String): List<JSONObject> {
    val directos = porNombre(texto)
    if (directos.isNotEmpty() || BuildConfig.TMDB_KEY.isEmpty()) return directos
    for (tipo in listOf("tv", "movie")) {
        val hallado = tmdb("search/$tipo?language=en-US&query=" + URLEncoder.encode(texto, "UTF-8")).getJSONArray("results").objetos()
            .firstOrNull { o -> o.getJSONArray("genre_ids").let { g -> (0 until g.length()).any { g.getInt(it) == 16 } } } ?: continue
        return porNombre(hallado.texto("name").ifEmpty { hallado.texto("title") })
    }
    return emptyList()
}

/** Resultados de internet que aún no están en la colección, debajo de los propios. */
fun LazyGridScope.enRed(estado: Result<List<JSONObject>>?, lista: List<Anime>, abrir: (Int) -> Unit) {
    val mios = lista.map { normalizeForSearch(it.nombre) }.toSet()
    val ids = lista.flatMap { it.idsAniList() }.toSet()
    val nuevos = estado?.getOrNull()?.filter { m -> m.getInt("id") !in ids && m.anteriores().none { it in ids } && m.titulos().none { normalizeForSearch(it) in mios } }
    val hallados = nuevos.orEmpty().map { it.getInt("id") }.toSet()
    val juntos = nuevos?.filter { m -> m.anteriores().none { it in hallados } }
    item(key = "red", span = { GridItemSpan(maxLineSpan) }) {
        Text(
            when {
                estado == null -> "Buscando en AniList…"
                estado.isFailure -> "No se pudo buscar en AniList"
                nuevos.isNullOrEmpty() -> "Nada nuevo en AniList"
                else -> "Agregar desde AniList"
            },
            Modifier.padding(8.dp, 12.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground,
        )
    }
    items(juntos.orEmpty(), key = { "red${it.getInt("id")}" }) { m ->
        Column(Modifier.tocable { abrir(m.getInt("id")) }) {
            AsyncImage(
                m.getJSONObject("coverImage").getString("extraLarge"), m.titulos().firstOrNull(),
                Modifier.fillMaxWidth().aspectRatio(0.66f).clip(MaterialTheme.shapes.large), contentScale = ContentScale.Crop,
            )
            Text(m.titulos().firstOrNull().orEmpty(), maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

/** Espera a que dejes de escribir antes de pedir. */
@Composable
fun buscarAniList(texto: String): Result<List<JSONObject>>? {
    val estado by produceState<Pair<String, Result<List<JSONObject>>>?>(null, texto) {
        if (texto.length < 3) return@produceState
        delay(600)
        value = texto to withContext(Dispatchers.IO) { runCatching { buscarEnRed(texto) } }
    }
    return estado?.takeIf { it.first == texto }?.second
}

/** Todas las temporadas de la serie (precuelas y secuelas), de la primera a la última. */
private fun cadena(id: Int): List<JSONObject> {
    val series = setOf("TV", "TV_SHORT", "ONA")
    val vistas = mutableMapOf<Int, JSONObject>()
    var faltan = listOf(id)
    var vueltas = 0
    while (faltan.isNotEmpty() && vueltas++ < 8) {
        anilist(
            "query(\$i:[Int]){Page(perPage:50){media(id_in:\$i){id format status episodes nextAiringEpisode{episode airingAt} coverImage{extraLarge} " +
                "title{romaji english} startDate{year month} relations{edges{relationType node{id format}}}}}}",
            JSONObject().put("i", JSONArray(faltan.take(50))),
        ).getJSONObject("Page").getJSONArray("media").objetos().forEach { vistas[it.getInt("id")] = it }
        faltan = vistas.values.flatMap { it.getJSONObject("relations").getJSONArray("edges").objetos() }
            .filter { it.texto("relationType") in listOf("PREQUEL", "SEQUEL") && it.getJSONObject("node").texto("format") in series }
            .map { it.getJSONObject("node").getInt("id") }.filter { it !in vistas }.distinct()
    }
    return vistas.values.filter { it.texto("status") != "NOT_YET_RELEASED" && (it.getInt("id") == id || it.texto("format") in series) }
        .sortedBy { m -> m.getJSONObject("startDate").let { it.optInt("year") * 100 + it.optInt("month") } }
}

/** Trae temporadas nuevas, galería y portadas sin tocar nota, notas, estado ni las fotos elegidas. */
private fun actualizar(a: Anime, almacen: Almacen): Anime {
    val viejo = runCatching { JSONObject(a.extra) }.getOrElse { JSONObject() }
    val id = viejo.optInt("anilist").takeIf { it > 0 } ?: porNombre(a.nombre).let { r ->
        (r.firstOrNull { m -> m.titulos().any { normalizeForSearch(it) == normalizeForSearch(a.nombre) } } ?: r.first()).getInt("id")
    }
    val todas = if (a.esPelicula()) emptyList() else cadena(id)
    val aparte = almacen.leer().filter { it.id != a.id }.flatMap { it.idsAniList() }.toSet()
    val temporadas = if (todas.any { it.getInt("id") in aparte }) emptyList() else todas
    val nueva = ficha(temporadas.firstOrNull()?.getInt("id") ?: id)
    val remoto = JSONObject(nueva.extra)
    // La portada de cada temporada también se puede elegir
    val portadas = remoto.getJSONArray("portadas")
    temporadas.drop(1).forEach { portadas.put(it.getJSONObject("coverImage").getString("extraLarge")) }
    val (bajado, fallos) = bajarImagenes(remoto, almacen)
    check(fallos == 0)
    val extra = JSONObject(a.extra.ifBlank { "{}" })
    val recibido = JSONObject(bajado)
    // Las que quitaste no vuelven
    val fuera = extra.optJSONArray("fuera")?.let { l -> (0 until l.length()).map { l.getString(it) }.toSet() }.orEmpty()
    if (fuera.isNotEmpty()) for (c in listOf("galeria", "portadas")) {
        val l = recibido.getJSONArray(c)
        val (quitadas, quedan) = (0 until l.length()).map { l.getString(it) }.filter { it.isNotEmpty() }
            .partition { huella(almacen.foto(it)) in fuera }
        quitadas.forEach { recibido.optJSONObject("fuentes")?.remove(it) }
        recibido.put(c, JSONArray(quedan))
    }
    // Se conserva el orden que elegiste; las nuevas van al final
    for (c in listOf("galeria", "portadas")) if (extra.has("orden_$c")) {
        val vieja = extra.getJSONArray(c).let { l -> (0 until l.length()).mapNotNull { runCatching { huella(almacen.foto(l.getString(it))) }.getOrNull() } }
        val l = recibido.getJSONArray(c)
        recibido.put(c, JSONArray((0 until l.length()).map { l.getString(it) }.filter { it.isNotEmpty() }
            .sortedBy { n -> vieja.indexOf(huella(almacen.foto(n))).let { if (it < 0) Int.MAX_VALUE else it } }))
    }
    // La portada puesta apunta a su copia recién bajada, para que no salga repetida
    val puesta = runCatching { huella(almacen.foto(a.portada)) }.getOrNull()
    val portada = recibido.getJSONArray("portadas").let { l -> (0 until l.length()).map { l.getString(it) } }
        .firstOrNull { it.isNotEmpty() && huella(almacen.foto(it)) == puesta } ?: a.portada
    for (c in listOf("galeria", "portadas", "personajes", "reparto", "relacionados")) {
        if (recibido.getJSONArray(c).length() > 0) extra.put(c, recibido.getJSONArray(c))
    }
    recibido.optJSONObject("fuentes")?.let { extra.put("fuentes", it) }
    if (!extra.has("datos")) extra.put("datos", recibido.getJSONArray("datos"))
    if (!extra.has("trailer")) extra.put("trailer", recibido.optString("trailer"))
    extra.put("anilist", id).put("ids", JSONArray(temporadas.map { it.getInt("id") }))

    val contado = contar(a.copy(extra = extra.toString()), temporadas)
    val conteo = JSONObject(contado.extra)

    // Si la foto de atrás es una de la galería recién bajada, se usa esa para que no salga repetida
    var fondo = a.fondo
    if (fondo.isNotEmpty()) {
        val actual = almacen.foto(fondo).takeIf { it.exists() }?.readBytes()
        val galeria = extra.optJSONArray("galeria")
        val igual = (0 until (galeria?.length() ?: 0)).map { galeria!!.getString(it) }
            .firstOrNull { actual != null && almacen.foto(it).readBytes().contentEquals(actual) }
        if (igual != null) {
            extra.optJSONObject("pos")?.let { p -> p.optJSONArray(fondo)?.let { p.put(igual, it) } }
            fondo = igual
        }
    }
    return a.copy(
        episodios = contado.episodios, temporadas = contado.temporadas,
        sinopsis = a.sinopsis.ifBlank { nueva.sinopsis }, fondo = fondo, portada = portada,
        extra = extra.put("datos", conteo.getJSONArray("datos")).put("proximo", conteo.opt("proximo")).put("auto", conteo.opt("auto")).toString(),
    )
}

@Composable
fun BotonActualizar(a: Anime, almacen: Almacen, cambiar: (Anime) -> Unit) {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var ocupado by remember(a.id) { mutableStateOf(false) }
    val ahora by rememberUpdatedState(a)
    FilledTonalButton(
        {
            ocupado = true
            val antes = ahora
            alcance.launch {
                withContext(Dispatchers.IO) { runCatching { actualizar(antes, almacen) } }
                    .onSuccess { n ->
                        // Se respeta lo que se haya cambiado mientras descargaba
                        cambiar(ahora.copy(episodios = n.episodios, temporadas = n.temporadas, sinopsis = n.sinopsis, fondo = n.fondo, extra = n.extra, portada = if (ahora.portada == antes.portada) n.portada else ahora.portada))
                        val mas = (n.episodios.toIntOrNull() ?: 0) - (antes.episodios.toIntOrNull() ?: 0)
                        Toast.makeText(ctx, if (mas > 0) "Actualizado: $mas episodios más" else "Actualizado", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { Toast.makeText(ctx, "No se pudo actualizar", Toast.LENGTH_SHORT).show() }
                ocupado = false
            }
        },
        Modifier.fillMaxWidth().height(52.dp), enabled = !ocupado,
    ) { Text(if (ocupado) "Actualizando…" else "Actualizar") }
}

/** Pone los capítulos ya emitidos, las temporadas y la fecha del próximo. */
private fun contar(a: Anime, temporadas: List<JSONObject>): Anime {
    if (temporadas.isEmpty()) return a.copy(extra = a.extra.ifBlank { "{\"datos\":[]}" })
    val extra = JSONObject(a.extra.ifBlank { "{}" })
    val total = temporadas.sumOf { m ->
        val sigue = m.optJSONObject("nextAiringEpisode")
        if (sigue != null) (sigue.getInt("episode") - 1).coerceAtLeast(0) else if (m.isNull("episodes")) 0 else m.getInt("episodes")
    }
    val numero = temporadas.count { m -> m.titulos().none { Regex("(?i)part [2-9]|cour [2-9]").containsMatchIn(it) } }
    val enEmision = temporadas.any { it.texto("status") == "RELEASING" }
    // En emisión manda lo ya emitido; si no, nunca se baja la cuenta que estaba puesta
    // Si la cantidad no es la que puso la app la última vez, se editó a mano y se respeta (vaciarla vuelve a lo automático)
    val datos = extra.optJSONArray("datos") ?: JSONArray()
    val anterior = extra.optString("auto").ifEmpty {
        (0 until datos.length()).map { datos.getJSONArray(it) }.firstOrNull { it.getString(0) == "Episodios" }?.getString(1).orEmpty()
    }
    val aMano = a.episodios.isNotBlank() && anterior.isNotEmpty() && a.episodios != anterior
    val calculado = (if (enEmision) total else maxOf(total, a.episodios.toIntOrNull() ?: 0)).let { if (it == 0) "" else it.toString() }
    val episodios = if (aMano) a.episodios else calculado
    extra.put("auto", if (aMano) anterior else calculado)
    val cuantas = maxOf(numero, a.temporadas.toIntOrNull() ?: 0).let { if (it == 0) "" else it.toString() }
    for (i in 0 until datos.length()) datos.getJSONArray(i).let { par ->
        if (par.getString(0) == "Episodios") par.put(1, episodios)
        if (par.getString(0) == "Temporadas") par.put(1, cuantas)
    }
    val proximo = temporadas.firstNotNullOfOrNull { it.optJSONObject("nextAiringEpisode") }
    extra.put("datos", datos).put("proximo", proximo).put("ids", JSONArray(temporadas.map { it.getInt("id") }))
    return a.copy(episodios = episodios, temporadas = cuantas, extra = extra.toString())
}

/** Series guardadas con temporada en emisión (o que la tenían): devuelve cómo dejar cada una. */
private fun enEmision(lista: List<Anime>): List<Pair<Long, List<JSONObject>>> {
    val series = lista.filter { !it.esPelicula() && it.idsAniList().any { id -> id > 0 } }
    val activos = series.flatMap { it.idsAniList() }.filter { it > 0 }.distinct().chunked(50).flatMap { grupo ->
        anilist(
            "query(\$i:[Int]){Page(perPage:50){media(id_in:\$i){id status relations{edges{relationType node{status}}}}}}",
            JSONObject().put("i", JSONArray(grupo)),
        ).getJSONObject("Page").getJSONArray("media").objetos().filter { m ->
            m.texto("status") == "RELEASING" || m.getJSONObject("relations").getJSONArray("edges").objetos()
                .any { it.texto("relationType") == "SEQUEL" && it.getJSONObject("node").texto("status") == "RELEASING" }
        }.map { it.getInt("id") }
    }.toSet()
    return series.filter { a -> series.none { o -> o.id != a.id && o.idsAniList().any { it > 0 && it in a.idsAniList() } } }.filter { a -> a.idsAniList().any { it in activos } || runCatching { JSONObject(a.extra).has("proximo") }.getOrDefault(false) }
        .map { a -> a.id to cadena(a.idsAniList().first { it > 0 }) }
}

/** Al abrir la app (como mucho cada 3 horas) pone al día lo que está en emisión. */
@Composable
fun EnVivo(lista: () -> List<Anime>, cambiar: (Anime) -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        val prefs = ctx.getSharedPreferences("mita_ui", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("vivo", 0) < 3 * 3_600_000) return@LaunchedEffect
        val actual = lista()
        val cambios = withContext(Dispatchers.IO) { runCatching { enEmision(actual) } }.getOrNull() ?: return@LaunchedEffect
        var nuevos = 0
        for ((id, temporadas) in cambios) {
            val a = lista().firstOrNull { it.id == id } ?: continue
            // No se agregan solos: se anota cuántos hay y lo guardado queda igual hasta tocar Actualizar
            val al = contar(a.copy(episodios = ""), temporadas)
            val extra = JSONObject(al.extra).put("hay", al.episodios)
            val n = if (a.episodios.isBlank()) al.copy(extra = extra.toString()) else {
                extra.put("auto", a.episodios)
                extra.optJSONArray("datos")?.let { d ->
                    for (i in 0 until d.length()) d.getJSONArray(i).let { par ->
                        if (par.getString(0) == "Episodios") par.put(1, a.episodios)
                        if (par.getString(0) == "Temporadas") par.put(1, a.temporadas)
                    }
                }
                a.copy(extra = extra.toString())
            }
            if (n != a) cambiar(n)
            nuevos += (n.nuevos() - a.nuevos()).coerceAtLeast(0)
        }
        prefs.edit().putLong("vivo", System.currentTimeMillis()).apply()
        if (nuevos > 0) Toast.makeText(ctx, "$nuevos episodios nuevos", Toast.LENGTH_SHORT).show()
    }
}

/** "Ep 5 · 28 dic", o vacío si no hay uno por venir. */
fun proximoEpisodio(extra: String): String = runCatching {
    val p = JSONObject(extra).getJSONObject("proximo")
    val fecha = p.getLong("airingAt") * 1000
    check(fecha > System.currentTimeMillis())
    "Ep ${p.getInt("episode")} · " + SimpleDateFormat("d MMM", Locale.forLanguageTag("es")).format(Date(fecha))
}.getOrDefault("")

/** Temporadas y secuelas anteriores de un resultado. */
private fun JSONObject.anteriores() = optJSONObject("relations")?.optJSONArray("edges").objetos()
    .filter { it.texto("relationType") == "PREQUEL" && it.getJSONObject("node").texto("format") in listOf("TV", "TV_SHORT", "ONA") }
    .map { it.getJSONObject("node").getInt("id") }

/** La serie entera en una sola tarjeta, como en Jikai: datos de la primera, portada de la última. */
private fun serie(id: Int): Anime {
    val sola = ficha(id)
    if (sola.esPelicula()) return sola
    val temporadas = cadena(id)
    if (temporadas.size < 2) return contar(sola, temporadas)
    val primera = temporadas.first().getInt("id")
    val base = if (primera == id) sola else ficha(primera)
    val extra = JSONObject(base.extra)
    val portadas = extra.getJSONArray("portadas")
    temporadas.drop(1).forEach { portadas.put(it.getJSONObject("coverImage").getString("extraLarge")) }
    val ultima = temporadas.last().getJSONObject("coverImage").getString("extraLarge")
    return contar(base.copy(portada = ultima, extra = extra.toString()), temporadas)
}
