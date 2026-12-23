@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

private data class Emision(val id: Int, val nombre: String, val portada: String, val episodio: Int, val hora: Long, val popular: Int)

private fun hoyCero() = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}

/** Episodios que salen en los próximos 7 días según AniList; se guarda 3 h. */
private fun semana(ctx: Context): List<Emision> {
    val desde = hoyCero().timeInMillis / 1000
    val cache = File(ctx.cacheDir, "calendario_$desde.json")
    fun leer(t: String) = JSONArray(t).let { l ->
        List(l.length()) { l.getJSONObject(it) }.mapNotNull { o ->
            val m = o.getJSONObject("media")
            if (m.optBoolean("isAdult") || m.optString("countryOfOrigin") != "JP") return@mapNotNull null
            val t2 = m.getJSONObject("title")
            val nombre = listOf("english", "romaji").firstOrNull { !t2.isNull(it) }?.let { t2.getString(it) }.orEmpty()
            Emision(m.getInt("id"), nombre, m.getJSONObject("coverImage").getString("extraLarge"),
                o.getInt("episode"), o.getLong("airingAt"), m.optInt("popularity"))
        }
    }
    if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < 3 * 3_600_000) runCatching { return leer(cache.readText()) }
    return runCatching {
        val todo = JSONArray()
        var pagina = 1
        do {
            val p = anilist(
                "query(\$p:Int,\$a:Int,\$b:Int){Page(page:\$p,perPage:50){pageInfo{hasNextPage}airingSchedules(airingAt_greater:\$a,airingAt_lesser:\$b,sort:TIME)" +
                    "{airingAt episode media{id isAdult popularity countryOfOrigin title{romaji english} coverImage{extraLarge}}}}}",
                JSONObject().put("p", pagina).put("a", desde - 1).put("b", desde + 7 * 86_400),
            ).getJSONObject("Page")
            val l = p.getJSONArray("airingSchedules")
            for (i in 0 until l.length()) todo.put(l.getJSONObject(i))
        } while (p.getJSONObject("pageInfo").getBoolean("hasNextPage") && ++pagina <= 6)
        leer(todo.toString()).also { cache.writeText(todo.toString()) }
    }.getOrElse { if (cache.exists()) leer(cache.readText()) else throw it }
}

/** Da por vencido lo guardado para volver a pedirlo (si no hay red, se sigue usando). */
internal fun vencerEstrenos(ctx: Context) {
    ctx.cacheDir.listFiles()?.filter { it.name.startsWith("calendario_") || it.name.startsWith("temporada_") }?.forEach { it.setLastModified(0) }
}

/** Calendario semanal: solo el nombre del día, y debajo las portadas de ese día. */
@Composable
fun Calendario(lista: List<Anime>, abrir: (Anime) -> Unit, estreno: (Int) -> Unit) {
    val ctx = LocalContext.current
    val colores = MaterialTheme.colorScheme
    var intento by remember { mutableIntStateOf(0) }
    var dia by remember { mutableIntStateOf(0) }
    val datos by produceState<Result<List<Emision>>?>(null, intento) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { semana(ctx) } }
    }
    val nombres = remember {
        val c = hoyCero()
        List(7) { i ->
            val n = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")[c.get(Calendar.DAY_OF_WEEK) - 1]
            c.add(Calendar.DAY_OF_MONTH, 1)
            if (i == 0) "Hoy" else n
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Calendario semanal", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = colores.onBackground)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            nombres.forEachIndexed { i, nombre ->
                val activo = dia == i
                Column(
                    Modifier.weight(1f).tocable { dia = i }.padding(vertical = 4.dp),
                    Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally,
                ) {
                    Text(nombre, color = if (activo) colores.primary else colores.onSurfaceVariant, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Box(Modifier.size(14.dp, 3.dp).clip(CircleShape).background(if (activo) colores.primary else Color.Transparent))
                }
            }
        }
        val r = datos
        when {
            r == null -> Fantasmas()
            r.isFailure -> TextButton({ intento++ }, Modifier.padding(start = 4.dp)) { Text("No se pudo cargar. Reintentar") }
            else -> {
                val inicio = hoyCero().apply { add(Calendar.DAY_OF_MONTH, dia) }
                val desde = inicio.timeInMillis / 1000
                val hasta = inicio.apply { add(Calendar.DAY_OF_MONTH, 1) }.timeInMillis / 1000
                val delDia = r.getOrThrow().filter { it.hora >= desde && it.hora < hasta }.sortedByDescending { it.popular }.distinctBy { it.id }
                if (delDia.isEmpty()) Text("Nada este día", Modifier.padding(start = 12.dp), color = colores.onSurfaceVariant)
                else key(dia) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(delDia, key = { it.id }) { e ->
                            val mio = lista.firstOrNull { e.id in it.idsAniList() }
                            ConTitulo(e.nombre, Modifier.width(140.dp).tocable { if (mio != null) abrir(mio) else estreno(e.id) }) {
                                AsyncImage(e.portada, e.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Pill(Modifier.align(Alignment.TopStart).padding(6.dp), "Ep ${e.episodio}")
                            }
                        }
                    }
                }
            }
        }
    }
}
