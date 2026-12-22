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
import java.net.URLEncoder
import java.util.Calendar

private val GENEROS = mapOf(
    "Action" to "Acción", "Adventure" to "Aventura", "Comedy" to "Comedia", "Fantasy" to "Fantasía", "Horror" to "Terror",
    "Music" to "Música", "Mystery" to "Misterio", "Psychological" to "Psicológico", "Sci-Fi" to "Ciencia ficción",
    "Slice of Life" to "Recuentos de la vida", "Sports" to "Deportes", "Supernatural" to "Sobrenatural", "Thriller" to "Suspenso",
)

/** 0 = esta temporada, 1 = la próxima. Se guarda 6 h para no pedir de más. */
private fun pedir(ctx: Context, salto: Int): List<JSONObject> {
    val hoy = Calendar.getInstance()
    val n = hoy.get(Calendar.MONTH) / 3 + salto
    val temporada = listOf("WINTER", "SPRING", "SUMMER", "FALL")[n % 4]
    val anio = hoy.get(Calendar.YEAR) + n / 4
    val cache = File(ctx.cacheDir, "temporada_${temporada}_$anio.json")
    fun leer(t: String) = JSONObject(t).getJSONObject("data").getJSONObject("Page").getJSONArray("media")
        .let { a -> List(a.length()) { a.getJSONObject(it) } }
    if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < 6 * 3_600_000) runCatching { return leer(cache.readText()) }
    return runCatching {
        val consulta = "query{Page(perPage:40){media(season:$temporada,seasonYear:$anio,type:ANIME,sort:POPULARITY_DESC,isAdult:false){" +
            "id format episodes duration averageScore genres title{romaji english} coverImage{extraLarge} bannerImage studios(isMain:true){nodes{name}}}}}"
        val con = URL("https://graphql.anilist.co").openConnection() as HttpURLConnection
        con.connectTimeout = 10_000
        con.readTimeout = 15_000
        con.doOutput = true
        con.setRequestProperty("Content-Type", "application/json")
        con.outputStream.use { it.write(JSONObject().put("query", consulta).toString().toByteArray()) }
        val texto = con.inputStream.use { String(it.readBytes()) }
        leer(texto).also { cache.writeText(texto) }
    }.getOrElse { if (cache.exists()) leer(cache.readText()) else throw it }
}

private fun JSONObject.titulos() = getJSONObject("title").let { t -> listOf("english", "romaji").map { if (t.isNull(it)) "" else t.getString(it) }.filter { it.isNotEmpty() } }

/** Sinopsis en español desde TMDB, como en Jikai; vacía si no hay clave o no se encuentra. */
private fun sinopsis(titulos: List<String>, pelicula: Boolean): String {
    val clave = BuildConfig.TMDB_KEY
    if (clave.isEmpty()) return ""
    val tipo = if (pelicula) "movie" else "tv"
    // TMDB guarda la serie, no cada temporada
    val temporada = Regex("(?i)[ :]+(([0-9]+(st|nd|rd|th) season)|(season [0-9]+)|(part [0-9]+)).*$")
    for (titulo in titulos.map { it.replace(temporada, "") }.distinct()) {
        val texto = runCatching {
            val con = URL("https://api.themoviedb.org/3/search/$tipo?api_key=$clave&language=es-MX&query=" + URLEncoder.encode(titulo, "UTF-8"))
                .openConnection()
            con.connectTimeout = 8_000
            con.readTimeout = 8_000
            val r = JSONObject(con.getInputStream().use { String(it.readBytes()) }).getJSONArray("results")
            (0 until r.length()).map { r.getJSONObject(it) }
                .first { o -> o.getJSONArray("genre_ids").let { g -> (0 until g.length()).any { g.getInt(it) == 16 } } }
                .optString("overview")
        }.getOrDefault("")
        if (texto.isNotBlank()) return texto
    }
    return ""
}

/** Convierte la ficha de AniList en un Pendiente de la colección. */
private fun aAnime(m: JSONObject, anio: String, almacen: Almacen): Anime {
    fun num(c: String) = if (m.isNull(c)) "" else m.getInt(c).toString()
    val portada = almacen.bajar(m.getJSONObject("coverImage").getString("extraLarge"), 1000)
    val fondo = if (m.isNull("bannerImage")) "" else runCatching { almacen.bajar(m.getString("bannerImage"), 1920) }.getOrDefault("")
    val datos = JSONArray()
    if (m.optString("format") == "MOVIE") datos.put(JSONArray().put("Formato").put("Película"))
    if (num("duration").isNotEmpty()) datos.put(JSONArray().put("Duración").put("${num("duration")} min por episodio"))
    val generos = m.getJSONArray("genres").let { g -> (0 until g.length()).joinToString(", ") { GENEROS[g.getString(it)] ?: g.getString(it) } }
    return Anime(
        System.currentTimeMillis(), m.titulos().first(), sinopsis = sinopsis(m.titulos(), m.optString("format") == "MOVIE"), generos = generos, estado = "Pendiente", anio = anio,
        nota = if (m.isNull("averageScore")) "" else (m.getInt("averageScore") / 10.0).toString(),
        estudio = m.getJSONObject("studios").getJSONArray("nodes").optJSONObject(0)?.optString("name").orEmpty(),
        episodios = num("episodes"), portada = portada, fondo = fondo,
        extra = JSONObject().put("anilist", m.getInt("id")).put("datos", datos).toString(),
    )
}

/** Estrenos que aún no están en la colección. */
@Composable
fun Temporada(titulo: String, salto: Int, lista: List<Anime>, almacen: Almacen, guardar: (Anime) -> Unit) {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var intento by remember { mutableIntStateOf(0) }
    var guardando by remember { mutableStateOf(setOf<Int>()) }
    val datos by produceState<Result<List<JSONObject>>?>(null, intento) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { pedir(ctx, salto) } }
    }
    val alGuardar by rememberUpdatedState(guardar)
    val mios = remember(lista) { lista.map { normalizeForSearch(it.nombre) }.toSet() }
    val ids = remember(lista) { lista.mapNotNull { a -> runCatching { JSONObject(a.extra).getInt("anilist") }.getOrNull() }.toSet() }
    val colores = MaterialTheme.colorScheme
    Column {
        Text(titulo, Modifier.padding(start = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineSmallEmphasized, color = colores.onBackground)
        val r = datos
        when {
            r == null -> LoadingIndicator(Modifier.padding(start = 12.dp))
            r.isFailure -> TextButton({ intento++ }, Modifier.padding(start = 4.dp)) { Text("No se pudo cargar. Reintentar") }
            else -> LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val nuevos = r.getOrThrow().filter { m -> m.getInt("id") !in ids && m.titulos().none { normalizeForSearch(it) in mios } }
                items(nuevos, key = { it.getInt("id") }) { m ->
                    val id = m.getInt("id")
                    Column(Modifier.width(140.dp)) {
                        AsyncImage(
                            m.getJSONObject("coverImage").getString("extraLarge"), m.titulos().firstOrNull(),
                            Modifier.fillMaxWidth().aspectRatio(0.66f).clip(MaterialTheme.shapes.large), contentScale = ContentScale.Crop,
                        )
                        Text(m.titulos().firstOrNull().orEmpty(), maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge, color = colores.onBackground)
                        FilledTonalButton(
                            {
                                guardando += id
                                alcance.launch {
                                    val anio = (Calendar.getInstance().let { it.get(Calendar.YEAR) + (it.get(Calendar.MONTH) / 3 + salto) / 4 }).toString()
                                    withContext(Dispatchers.IO) { runCatching { aAnime(m, anio, almacen) } }
                                        .onSuccess { alGuardar(it) }
                                        .onFailure { Toast.makeText(ctx, "No se pudo guardar", Toast.LENGTH_SHORT).show() }
                                    guardando -= id
                                }
                            },
                            Modifier.fillMaxWidth(), enabled = id !in guardando,
                        ) { Text(if (id in guardando) "Guardando…" else "Guardar") }
                    }
                }
            }
        }
    }
}
