package com.kuuzeeai.mita

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Titulo(val id: String, val nombre: String, val anio: String, val imagen: String)

/** Sugerencias de IMDb (no es una API oficial). */
private fun imdb(texto: String): List<Titulo> {
    val q = URLEncoder.encode(texto.lowercase(), "UTF-8").replace("+", "%20")
    val con = URL("https://v3.sg.media-imdb.com/suggestion/x/$q.json").openConnection() as HttpURLConnection
    con.connectTimeout = 10_000
    con.readTimeout = 15_000
    con.setRequestProperty("User-Agent", "Mozilla/5.0")
    val d = JSONObject(con.inputStream.use { String(it.readBytes()) }).optJSONArray("d") ?: return emptyList()
    return (0 until d.length()).map { d.getJSONObject(it) }
        .filter { it.optString("qid") in listOf("tvSeries", "tvMiniSeries", "movie", "tvMovie", "tvSpecial") }
        .map {
            Titulo(it.getString("id"), it.optString("l"), if (it.has("y")) it.optInt("y").toString() else "",
                it.optJSONObject("i")?.optString("imageUrl").orEmpty())
        }
}

@Composable
fun buscarImdb(texto: String): List<Titulo> {
    val estado by produceState("" to emptyList<Titulo>(), texto) {
        if (texto.length < 3) return@produceState
        delay(600)
        value = texto to withContext(Dispatchers.IO) { runCatching { imdb(texto) }.getOrDefault(emptyList()) }
    }
    return if (estado.first == texto) estado.second else emptyList()
}

/** Abre la ficha si AniList conoce el título; si no, la página de IMDb. */
@Composable
fun alTocarImdb(abrir: (Int) -> Unit): (Titulo) -> Unit {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    return { t ->
        alcance.launch {
            val id = withContext(Dispatchers.IO) { runCatching { porNombre(t.nombre).firstOrNull()?.getInt("id") }.getOrNull() }
            if (id != null) abrir(id)
            else runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.imdb.com/title/${t.id}/"))) }
        }
    }
}

fun LazyGridScope.enImdb(titulos: List<Titulo>, lista: List<Anime>, tocar: (Titulo) -> Unit) {
    val mios = lista.map { normalizeForSearch(it.nombre) }.toSet()
    val nuevos = titulos.filter { normalizeForSearch(it.nombre) !in mios }
    if (nuevos.isEmpty()) return
    item(key = "imdb", span = { GridItemSpan(maxLineSpan) }) {
        Text("En IMDb", Modifier.padding(8.dp, 12.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
    }
    items(nuevos, key = { "imdb${it.id}" }) { t ->
        Column(Modifier.tocable { tocar(t) }) {
            AsyncImage(t.imagen, t.nombre, Modifier.fillMaxWidth().aspectRatio(0.66f).clip(MaterialTheme.shapes.large), contentScale = ContentScale.Crop)
            Text(listOf(t.nombre, t.anio).filter { it.isNotEmpty() }.joinToString(" · "), maxLines = 2, minLines = 2,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}
