@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

/** Plataformas donde AniList dice que se puede ver (nombre y enlace). */
private fun plataformas(a: Anime): List<Pair<String, String>> {
    val id = a.idsAniList().lastOrNull { it > 0 }
    val consulta = if (id != null) "query(\$v:Int){Media(id:\$v){externalLinks{site url type}}}"
        else "query(\$v:String){Media(search:\$v,type:ANIME){externalLinks{site url type}}}"
    val l = anilist(consulta, JSONObject().put("v", id ?: a.nombre)).getJSONObject("Media").getJSONArray("externalLinks")
    return (0 until l.length()).map { l.getJSONObject(it) }.filter { it.optString("type") == "STREAMING" }
        .map { it.getString("site") to it.getString("url") }.distinctBy { it.first }
}

/** Botón de tráiler junto a los de dónde ver. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DondeVer(a: Anime, trailer: String) {
    val ctx = LocalContext.current
    val sitios by produceState<List<Pair<String, String>>?>(null, a.id, a.nombre) {
        value = withContext(Dispatchers.IO) { runCatching { plataformas(a) }.getOrDefault(emptyList()) }
    }
    fun abrir(url: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    Column {
        Text("Dónde ver", style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onBackground)
        var viendo by remember { mutableStateOf(false) }
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (trailer.startsWith("https://")) Chip("Tráiler", true) { viendo = true }
            sitios?.forEach { (nombre, url) -> Chip(nombre) { abrir(url) } }
            if (sitios?.isEmpty() == true) Chip("Buscar en JustWatch") {
                abrir("https://www.justwatch.com/es/buscar?q=" + URLEncoder.encode(a.nombre, "UTF-8"))
            }
        }
        if (viendo) Trailer(trailer) { viendo = false }
    }
}

@Composable
private fun Chip(texto: String, fuerte: Boolean = false, tocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Text(
        texto, Modifier.tocable { tocar() }.clip(CircleShape).background(if (fuerte) c.primary else c.secondaryContainer).padding(14.dp, 7.dp),
        style = MaterialTheme.typography.labelMedium, color = if (fuerte) c.onPrimary else c.onSecondaryContainer,
    )
}
