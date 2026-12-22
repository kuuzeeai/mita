@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

@Composable
fun Perfil(lista: List<Anime>, modo: Int, alCambiarTema: (Int) -> Unit, alExportar: (Uri) -> Unit, alImportar: (Uri) -> Unit) {
    val colores = MaterialTheme.colorScheme
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { if (it != null) alExportar(it) }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) alImportar(it) }
    val avance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { avance.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val capitulos = lista.sumOf { if (it.estado == "Visto") maxOf(it.visto, it.episodios.toIntOrNull() ?: 0) else it.visto }
    val notas = lista.map { it.puntos() }.filter { it > 0 }
    val generos = lista.flatMap { it.listaGeneros() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp, 14.dp, 16.dp, 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Perfil", style = MaterialTheme.typography.headlineMediumEmphasized, color = colores.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Dato("Animes", "${(lista.size * avance.value).toInt()}", Modifier.weight(1f))
            Dato("Capítulos", "${(capitulos * avance.value).toInt()}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Estimación con 24 minutos por capítulo
            Dato("Horas aprox.", "${(capitulos * 24 / 60 * avance.value).toInt()}", Modifier.weight(1f))
            Dato("Nota media", if (notas.isEmpty()) "–" else "%.1f".format(notas.average()), Modifier.weight(1f))
        }
        if (generos.isNotEmpty()) Surface(shape = MaterialTheme.shapes.extraLarge, color = colores.surfaceContainer) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tus géneros", style = MaterialTheme.typography.titleMediumEmphasized)
                generos.forEach { (g, n) ->
                    Text("$g · $n", style = MaterialTheme.typography.labelMedium)
                    Box(Modifier.fillMaxWidth(n.toFloat() / generos.first().value * avance.value).height(8.dp).clip(CircleShape).background(colores.primary))
                }
            }
        }
        Text("Apariencia", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Blanco", "Negro", "Sistema").forEachIndexed { i, n -> FilterChip(modo == i, { alCambiarTema(i) }, { Text(n) }, shape = CircleShape) }
        }
        Text("Copia de seguridad", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
        Button({ exportar.launch("mita-copia.zip") }, Modifier.fillMaxWidth(), enabled = lista.isNotEmpty()) { Text("Exportar") }
        OutlinedButton({ importar.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth()) { Text("Importar") }
    }
}

@Composable
private fun Dato(nombre: String, valor: String, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(18.dp)) {
            Text(valor, style = MaterialTheme.typography.headlineMediumEmphasized, color = MaterialTheme.colorScheme.primary)
            Text(nombre, style = MaterialTheme.typography.labelMedium)
        }
    }
}
