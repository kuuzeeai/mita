@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Tarjeta metálica de Jikai: entra girando, flota, brilla y se inclina con el dedo
@Composable
private fun Carnet(nombre: String, desde: String, foto: File?, total: Int) {
    val alcance = rememberCoroutineScope()
    val entrada = remember { Animatable(0f) }
    val arrastre = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, spring(0.6f, Spring.StiffnessVeryLow)) }
    val bucle = rememberInfiniteTransition(label = "carnet")
    val flota by bucle.animateFloat(0f, 1f, infiniteRepeatable(tween(3200), RepeatMode.Reverse), label = "flota")
    val brillo by bucle.animateFloat(-0.5f, 1.5f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "brillo")
    val tinta = Color(0xFF15161A)
    Row(
        Modifier.padding(horizontal = 12.dp, vertical = 16.dp).fillMaxWidth().aspectRatio(1.75f)
            .graphicsLayer {
                val p = entrada.value
                cameraDistance = 14f * density
                rotationY = (1f - p) * -100f + (arrastre.value.x * 0.15f).coerceIn(-35f, 35f)
                rotationX = (-arrastre.value.y * 0.15f).coerceIn(-35f, 35f)
                translationX = arrastre.value.x * 0.25f
                translationY = arrastre.value.y * 0.25f + (flota - 0.5f) * 12f
                alpha = (p * 2f).coerceIn(0f, 1f)
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { alcance.launch { arrastre.animateTo(Offset.Zero, spring(0.4f, Spring.StiffnessLow)) } },
                    onDragCancel = { alcance.launch { arrastre.animateTo(Offset.Zero, spring(0.4f, Spring.StiffnessLow)) } },
                ) { cambio, d ->
                    cambio.consume()
                    alcance.launch { arrastre.snapTo(arrastre.value + d) }
                }
            }
            .clip(RoundedCornerShape(28.dp))
            .drawBehind {
                drawRect(Brush.linearGradient(listOf(Color(0xFFD5D7DD), Color(0xFFF5F6F9), Color(0xFFC8CAD2))))
                val x = size.width * brillo
                drawRect(Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                    startX = x - size.width * 0.25f, endX = x + size.width * 0.25f,
                ))
            }
            .padding(20.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(78.dp).clip(CircleShape).background(Color(0xFF4A4D57)), Alignment.Center) {
            Text(nombre.take(1).uppercase(), color = Color.White, fontSize = 30.sp)
            if (foto != null) AsyncImage(foto, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text("CARNET DE MITA", fontSize = 9.sp, letterSpacing = 1.sp, color = tinta)
            Text(nombre, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Desde $desde", fontSize = 13.sp, color = tinta)
            Text("$total animes", fontSize = 11.sp, color = tinta)
        }
    }
}

@Composable
private fun Dato(valor: String, nombre: String, color: Color, tinta: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(32.dp)).background(color)
            .drawBehind { drawCircle(tinta.copy(alpha = 0.08f), size.height * 0.6f, Offset(size.width, size.height)) }
            .padding(20.dp),
    ) {
        Text(valor, color = tinta, style = MaterialTheme.typography.displaySmallEmphasized, maxLines = 1)
        Text(nombre, color = tinta, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Perfil(
    lista: List<Anime>, modo: Int, almacen: Almacen, alAgregar: () -> Unit,
    alCambiarTema: (Int) -> Unit, alExportar: (Uri) -> Unit, alImportar: (Uri) -> Unit,
) {
    val ctx = LocalContext.current
    val colores = MaterialTheme.colorScheme
    val alcance = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("mita_ui", Context.MODE_PRIVATE) }
    var nombre by remember { mutableStateOf(prefs.getString("nombre", null) ?: "Invitado") }
    var avatar by remember { mutableStateOf(prefs.getString("avatar", null)) }
    var editando by remember { mutableStateOf(false) }
    val desde = remember {
        val t = ctx.packageManager.getPackageInfo(ctx.packageName, 0).firstInstallTime
        SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("es")).format(Date(t))
    }
    val elegirFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) alcance.launch {
            runCatching { withContext(Dispatchers.IO) { almacen.importar(uri, "avatar") } }
                .onSuccess { nueva ->
                    avatar?.let { almacen.foto(it).delete() }
                    avatar = nueva
                    prefs.edit().putString("avatar", nueva).apply()
                }
                .onFailure { Toast.makeText(ctx, "No se pudo abrir la imagen", Toast.LENGTH_SHORT).show() }
        }
    }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { if (it != null) alExportar(it) }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) alImportar(it) }
    val vistos = lista.filter { it.estado == "Visto" }
    val capitulos = vistos.sumOf { it.episodios.toIntOrNull() ?: 0 }
    fun cuenta(e: String) = lista.count { it.estado == e }.toString()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Perfil", Modifier.padding(12.dp), style = MaterialTheme.typography.headlineMediumEmphasized, color = colores.onBackground)
        Carnet(nombre, desde, avatar?.let { almacen.foto(it) }, lista.size)
        val lado = Modifier.padding(horizontal = 12.dp)
        Row(lado, Arrangement.spacedBy(10.dp)) {
            OutlinedButton({ elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f)) { Text("Cambiar foto") }
            OutlinedButton({ editando = true }, Modifier.weight(1f)) { Text("Cambiar nombre") }
        }
        Button(alAgregar, lado.fillMaxWidth().height(56.dp)) {
            Dibujo(Icono.MAS, colores.onPrimary, 18.dp)
            Spacer(Modifier.width(10.dp))
            Text("Agregar anime")
        }
        Row(lado, Arrangement.spacedBy(10.dp)) {
            Dato(cuenta("Visto"), "animes vistos", colores.primaryContainer, colores.onPrimaryContainer, Modifier.weight(1f))
            Dato("$capitulos", "episodios", colores.secondaryContainer, colores.onSecondaryContainer, Modifier.weight(1f))
        }
        Row(lado, Arrangement.spacedBy(10.dp)) {
            Dato(cuenta("Viendo"), "viendo ahora", colores.secondaryContainer, colores.onSecondaryContainer, Modifier.weight(1f))
            Dato(cuenta("Pendiente"), "por ver", colores.primaryContainer, colores.onPrimaryContainer, Modifier.weight(1f))
        }
        Column(lado, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Apariencia", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Blanco", "Negro", "Sistema").forEachIndexed { i, n -> FilterChip(modo == i, { alCambiarTema(i) }, { Text(n) }, shape = CircleShape) }
            }
            Text("Copia de seguridad", style = MaterialTheme.typography.titleMediumEmphasized, color = colores.onBackground)
            Button({ exportar.launch("mita-copia.zip") }, Modifier.fillMaxWidth(), enabled = lista.isNotEmpty()) { Text("Exportar") }
            OutlinedButton({ importar.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth()) { Text("Importar") }
        }
    }
    if (editando) {
        var texto by remember { mutableStateOf(nombre) }
        AlertDialog(
            { editando = false },
            title = { Text("Tu nombre") },
            text = { OutlinedTextField(texto, { texto = it.take(24) }, singleLine = true) },
            confirmButton = {
                TextButton({
                    nombre = texto.trim().ifEmpty { "Invitado" }
                    prefs.edit().putString("nombre", nombre).apply()
                    editando = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton({ editando = false }) { Text("Cancelar") } },
        )
    }
}
