@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.mita

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.sin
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
private fun Carnet(
    nombre: String, desde: String, foto: File?, total: Int,
    alFoto: () -> Unit, alNombre: () -> Unit, alAjustes: () -> Unit,
) {
    val alcance = rememberCoroutineScope()
    val entrada = remember { Animatable(0f) }
    val arrastre = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, spring(0.6f, Spring.StiffnessVeryLow)) }
    val bucle = rememberInfiniteTransition(label = "carnet")
    val flota by bucle.animateFloat(0f, 1f, infiniteRepeatable(tween(3200), RepeatMode.Reverse), label = "flota")
    val brillo by bucle.animateFloat(-0.5f, 1.5f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "brillo")
    val tinta = Color(0xFF15161A)
    Box(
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
                val x0 = size.width * 0.86f
                val tira = Path().apply {
                    moveTo(size.width, 0f)
                    var y = 0f
                    while (y <= size.height) {
                        lineTo(x0 + sin(y / size.height * 6f * PI.toFloat()) * size.width * 0.018f, y)
                        y += 4f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(tira, Color(0xFFA9ABB3))
                drawIntoCanvas { lienzo ->
                    val pincel = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = 0xFF6B6D75.toInt()
                        textSize = size.width * 0.05f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        letterSpacing = 0.12f
                    }
                    val c = lienzo.nativeCanvas
                    c.save()
                    c.translate(size.width * 0.93f, 0f)
                    c.rotate(90f)
                    c.drawText("思い出   思い出   思い出   思い出   思い出", pincel.textSize * 0.8f, pincel.textSize * 0.35f, pincel)
                    c.restore()
                }
            },
    ) {
        Box(
            Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 54.dp).size(40.dp).clip(CircleShape).clickable(onClick = alAjustes),
            Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_ajustes), "Ajustes", Modifier.size(20.dp), tint = Color(0xFF3B3D45)) }
        Row(
            Modifier.fillMaxSize().padding(start = 20.dp, end = 54.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
        ) {
            Box(Modifier.size(78.dp).clip(CircleShape).background(Color(0xFF4A4D57)).clickable(onClick = alFoto), Alignment.Center) {
                Text(nombre.take(1).uppercase(), color = Color.White, fontSize = 30.sp)
                if (foto != null) AsyncImage(foto, "Cambiar foto", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f).clickable(onClick = alNombre)) {
                Text(nombre, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Desde $desde", fontSize = 13.sp, color = tinta)
                Text("$total animes", fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = tinta)
            }
        }
    }
}

/** Minutos por capítulo según la ficha de Jikai; 24 si no la tiene. */
private fun minutos(a: Anime): Int {
    val t = runCatching {
        val d = JSONObject(a.extra).getJSONArray("datos")
        (0 until d.length()).map { d.getJSONArray(it) }.first { it.getString(0).startsWith("Dura") }.getString(1)
    }.getOrDefault("")
    val h = Regex("(\\d+) *h").find(t)?.groupValues?.get(1)?.toInt() ?: 0
    val m = Regex("(\\d+) *m").find(t)?.groupValues?.get(1)?.toInt() ?: 0
    return (h * 60 + m).takeIf { it > 0 } ?: 24
}

@Composable
private fun Dato(valor: String, nombre: String, color: Color, tinta: Color, modifier: Modifier, turno: Int) {
    val total = valor.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
    val cuenta = remember { Animatable(0f) }
    val entra = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(turno * 80L)
        entra.animateTo(1f, spring(0.55f, Spring.StiffnessLow))
    }
    LaunchedEffect(total) { cuenta.animateTo(total.toFloat(), tween(900, delayMillis = turno * 80, easing = FastOutSlowInEasing)) }
    Column(
        modifier.graphicsLayer {
            alpha = entra.value.coerceIn(0f, 1f)
            scaleX = 0.7f + 0.3f * entra.value
            scaleY = 0.7f + 0.3f * entra.value
        }.clip(RoundedCornerShape(32.dp)).background(color)
            .drawBehind { drawCircle(tinta.copy(alpha = 0.08f), size.height * 0.6f, Offset(size.width, size.height)) }
            .padding(20.dp),
    ) {
        Text("${cuenta.value.toInt()}" + valor.drop(total.toString().length), color = tinta, style = MaterialTheme.typography.displaySmallEmphasized, maxLines = 1)
        Text(nombre, color = tinta, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Perfil(
    lista: List<Anime>, almacen: Almacen, alAgregar: () -> Unit, alAjustes: () -> Unit,
    abrir: (Anime) -> Unit, atrasLibre: Boolean, alSublista: (Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val colores = MaterialTheme.colorScheme
    val alcance = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("mita_ui", Context.MODE_PRIVATE) }
    var nombre by remember { mutableStateOf(prefs.getString("nombre", null) ?: "Invitado") }
    var avatar by remember { mutableStateOf(prefs.getString("avatar", null)) }
    var editando by remember { mutableStateOf(false) }
    val desde = remember {
        val t = almacen.desde()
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
    val contados = lista.filter { it.estado == "Visto" || it.estado == "Viendo" }
    val capitulos = contados.sumOf { it.capitulos() }
    val horas = contados.sumOf { it.capitulos() * minutos(it) } / 60
    fun cuenta(e: String) = lista.count { it.estado == e }.toString()

    var verVistos by rememberSaveable { mutableStateOf(false) }
    var cual by rememberSaveable { mutableStateOf("Visto") }
    // Con una lista abierta se oculta la barra de navegación
    androidx.compose.runtime.DisposableEffect(verVistos) {
        alSublista(verVistos)
        onDispose { alSublista(false) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(bottom = 180.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val lado = Modifier.padding(horizontal = 12.dp)
            run {
                Carnet(
                    nombre, desde, avatar?.let { almacen.foto(it) }, lista.size,
                    alFoto = { elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    alNombre = { editando = true },
                    alAjustes = alAjustes,
                )
                Dato("$horas h", "horas vistas · ${"%.1f".format(horas / 24f)} días", colores.primaryContainer, colores.onPrimaryContainer, lado.fillMaxWidth().tocable { }, 0)
                Dato("${lista.count { it.nuevos() > 0 }}", "con episodios nuevos", colores.secondaryContainer, colores.onSecondaryContainer, lado.fillMaxWidth().tocable { cual = "Nuevos"; verVistos = true }, 5)
                Row(lado, Arrangement.spacedBy(10.dp)) {
                    Dato(cuenta("Visto"), "vistos", colores.secondaryContainer, colores.onSecondaryContainer, Modifier.weight(1f).tocable { cual = "Visto"; verVistos = true }, 1)
                    Dato("$capitulos", "episodios", colores.secondaryContainer, colores.onSecondaryContainer, Modifier.weight(1f).tocable { }, 2)
                }
                Row(lado, Arrangement.spacedBy(10.dp)) {
                    Dato(cuenta("Viendo"), "viendo", colores.primaryContainer, colores.onPrimaryContainer, Modifier.weight(1f).tocable { cual = "Viendo"; verVistos = true }, 3)
                    Dato(cuenta("Pendiente"), "pendientes", colores.primaryContainer, colores.onPrimaryContainer, Modifier.weight(1f).tocable { cual = "Pendiente"; verVistos = true }, 4)
                }
            }
        }
        FloatingActionButton(
            alAgregar, Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 84.dp),
            shape = CircleShape, containerColor = colores.primary,
        ) { Dibujo(Icono.MAS, colores.onPrimary, 22.dp) }
        androidx.compose.animation.AnimatedVisibility(verVistos, enter = burbujaEntra(), exit = burbujaSale()) {
            BackHandler(atrasLibre) { verVistos = false }
            Box(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) { detectTapGestures { } }) {
                Vistos(lista, cual, almacen, abrir) { verVistos = false }
            }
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

/** Todo lo marcado con un estado. */
@Composable
private fun Vistos(lista: List<Anime>, estado: String, almacen: Almacen, abrir: (Anime) -> Unit, volver: () -> Unit) {
    val deNuevos = estado == "Nuevos"
    val vistos = lista.filter { if (deNuevos) it.nuevos() > 0 else it.estado == estado }.sortedByDescending { it.id }
    val colores = MaterialTheme.colorScheme
    LazyVerticalGrid(
        GridCells.Fixed(Opc.columnas), Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 110.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "titulo", span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BotonRedondo(Icono.ATRAS, alTocar = volver)
            }
        }
        items(vistos, key = { it.id }) {
            Column {
                Poster(it, almacen, Modifier.fillMaxWidth(), abrir)
                if (deNuevos) {
                    Text("Tienes ${it.episodios}", color = colores.onBackground, style = MaterialTheme.typography.bodySmall)
                    Text(if (it.nuevos() == 1) "1 nuevo" else "${it.nuevos()} nuevos", color = colores.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
