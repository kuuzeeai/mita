@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.kuuzeeai.mita

import android.widget.Toast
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
    Column(Modifier.fillMaxSize().background(colores.background).clickable(null, null) {}.statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(cerrar) { Dibujo(Icono.CERRAR, tam = 18.dp) }
            Text(if (existe) "Editar" else "Nuevo anime", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleLargeEmphasized, color = colores.onBackground)
            Button({
                if (a.nombre.isBlank()) Toast.makeText(ctx, "Falta el nombre", Toast.LENGTH_SHORT).show()
                else guardar(a.copy(nombre = a.nombre.trim()))
            }) { Text("Guardar") }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp, 0.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).tocable { elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    .width(150.dp).aspectRatio(0.68f).clip(MaterialTheme.shapes.extraLarge).background(colores.surfaceContainerHigh),
                Alignment.Center,
            ) {
                if (a.portada.isEmpty()) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Dibujo(Icono.MAS, colores.primary)
                    Text("Portada", color = colores.onSurfaceVariant)
                } else Foto(a, almacen, Modifier.fillMaxSize())
            }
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Entrada(a.episodios, "Episodios", Modifier.weight(1f), numero = true) { a = a.copy(episodios = it) }
                Entrada(if (a.visto == 0) "" else a.visto.toString(), "Vistos", Modifier.weight(1f), numero = true) {
                    a = a.copy(visto = it.filter(Char::isDigit).take(5).toIntOrNull() ?: 0)
                }
            }
            Entrada(a.notas, "Notas personales", lineas = 2) { a = a.copy(notas = it) }
            if (existe) TextButton({ confirmar = true }, Modifier.align(Alignment.CenterHorizontally)) { Text("Borrar anime", color = Color(0xFFC4284A)) }
        }
    }
    if (confirmar) AlertDialog(
        { confirmar = false },
        confirmButton = { TextButton({ confirmar = false; borrar() }) { Text("Borrar") } },
        dismissButton = { TextButton({ confirmar = false }) { Text("Cancelar") } },
        title = { Text("¿Borrar ${inicial.nombre}?") },
    )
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
