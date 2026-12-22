package com.kuuzeeai.mita

import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barra = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barra, barra)
        val almacen = Almacen(applicationContext)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Azul, surface = Fondo, onSurface = Tinta, background = Fondo)) {
                Galeria(almacen)
            }
        }
    }
}

private fun llano(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

@Composable
fun Galeria(almacen: Almacen) {
    var lista by remember { mutableStateOf(almacen.leer()) }
    var buscar by remember { mutableStateOf("") }
    var estado by remember { mutableStateOf("") }
    var genero by remember { mutableStateOf("") }
    var orden by remember { mutableStateOf("Recientes") }
    var editando by remember { mutableStateOf<Anime?>(null) }

    val generos = lista.flatMap { it.listaGeneros() }.distinct().sorted()
    if (genero !in generos) genero = ""
    val q = llano(buscar.trim())
    val ver = lista.filter {
        (q.isEmpty() || q in llano("${it.nombre} ${it.generos} ${it.estudio} ${it.anio}")) &&
            (estado.isEmpty() || it.estado == estado) && (genero.isEmpty() || genero in it.listaGeneros())
    }.let { l ->
        when (orden) {
            "A-Z" -> l.sortedBy { llano(it.nombre) }
            "Mejor nota" -> l.sortedByDescending { it.nota.replace(',', '.').toFloatOrNull() ?: 0f }
            "Año" -> l.sortedByDescending { it.anio.toIntOrNull() ?: 0 }
            else -> l.sortedByDescending { it.id }
        }
    }

    Box(Modifier.fillMaxSize().background(Fondo).systemBarsPadding()) {
        Column {
            Column(Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Mita", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Tinta)
                    Text("  ${lista.size} animes", color = Gris, fontSize = 13.sp, modifier = Modifier.padding(bottom = 5.dp))
                }
                Spacer(Modifier.height(12.dp))
                Campo(buscar, { buscar = it }, "Buscar anime…")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Selector(estado.ifEmpty { "Estado" }, listOf("Todos") + ESTADOS, Modifier.weight(1f)) { estado = if (it == "Todos") "" else it }
                    Selector(genero.ifEmpty { "Género" }, listOf("Todos") + generos, Modifier.weight(1f)) { genero = if (it == "Todos") "" else it }
                    Selector(orden, listOf("Recientes", "A-Z", "Mejor nota", "Año"), Modifier.weight(1f)) { orden = it }
                }
            }
            if (ver.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(if (lista.isEmpty()) "Toca + para agregar tu primer anime" else "Sin resultados", color = Gris)
                }
            } else {
                LazyVerticalGrid(
                    GridCells.Adaptive(150.dp), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(ver, key = { it.id }) { a -> Carta(a, almacen) { editando = a } }
                }
            }
        }
        val circulo = CircleShape
        Box(
            Modifier.align(Alignment.BottomEnd).padding(22.dp).size(64.dp)
                .dropShadow(circulo, Shadow(radius = 18.dp, color = Color(0x551D3FD1)))
                .background(Fondo, circulo).vidrio(circulo)
                .clickable { editando = Anime(System.currentTimeMillis(), "") },
            Alignment.Center,
        ) { Text("+", fontSize = 34.sp, color = Azul) }
    }

    editando?.let { a ->
        Formulario(
            a, lista.any { it.id == a.id }, almacen,
            cerrar = { editando = null },
            guardar = { nuevo ->
                val l = lista.filter { it.id != nuevo.id } + nuevo
                almacen.guardar(l)
                if (a.portada != nuevo.portada && a.portada.isNotEmpty()) almacen.foto(a.portada).delete()
                lista = l
                editando = null
            },
            borrar = {
                val l = lista.filter { it.id != a.id }
                almacen.guardar(l)
                if (a.portada.isNotEmpty()) almacen.foto(a.portada).delete()
                lista = l
                editando = null
            },
        )
    }
}

@Composable
fun Campo(valor: String, cambiar: (String) -> Unit, pista: String, lineas: Int = 1, teclado: KeyboardType = KeyboardType.Text) {
    BasicTextField(
        valor, cambiar, Modifier.fillMaxWidth(), singleLine = lineas == 1, minLines = lineas,
        textStyle = TextStyle(color = Tinta, fontSize = 15.sp),
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        decorationBox = { interior ->
            Box(Modifier.hundido().padding(15.dp, 13.dp)) {
                if (valor.isEmpty()) Text(pista, color = Gris, fontSize = 15.sp)
                interior()
            }
        },
    )
}

@Composable
fun Selector(texto: String, opciones: List<String>, modifier: Modifier, elegir: (String) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(Modifier.fillMaxWidth().relieve().clip(RoundedCornerShape(18.dp)).clickable { abierto = true }.padding(10.dp, 11.dp), Alignment.Center) {
            Text("$texto ▾", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Tinta)
        }
        DropdownMenu(abierto, { abierto = false }) {
            opciones.forEach { o -> DropdownMenuItem({ Text(o) }, { elegir(o); abierto = false }) }
        }
    }
}

@Composable
fun Portada(nombre: String, almacen: Almacen, letra: String, modifier: Modifier) {
    val imagen by produceState<ImageBitmap?>(null, nombre) {
        value = if (nombre.isEmpty()) null else withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(almacen.foto(nombre).path)?.asImageBitmap()
        }
    }
    Box(modifier.aspectRatio(2f / 3f).clip(RoundedCornerShape(16.dp)).background(Color(0xFFE2E4F6)), Alignment.Center) {
        imagen?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: Text(letra, fontSize = 42.sp, color = Azul)
    }
}

@Composable
fun Carta(a: Anime, almacen: Almacen, abrir: () -> Unit) {
    val forma = RoundedCornerShape(22.dp)
    Column(Modifier.relieve(forma).clip(forma).clickable(onClick = abrir).padding(8.dp)) {
        Box {
            Portada(a.portada, almacen, a.nombre.take(1), Modifier.fillMaxWidth())
            Text(
                if (a.nota.isNotEmpty()) "★ ${a.nota}" else a.estado, fontSize = 11.sp, color = Tinta,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).vidrio(CircleShape).padding(9.dp, 3.dp),
            )
        }
        Text(a.nombre, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Tinta, modifier = Modifier.padding(4.dp, 8.dp, 4.dp, 0.dp))
        Text(listOf(a.anio, a.estado).filter { it.isNotEmpty() }.joinToString(" · "), fontSize = 12.sp, color = Gris, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Formulario(inicial: Anime, existe: Boolean, almacen: Almacen, cerrar: () -> Unit, guardar: (Anime) -> Unit, borrar: () -> Unit) {
    var a by remember(inicial.id) { mutableStateOf(inicial) }
    var confirmar by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) alcance.launch {
            runCatching { withContext(Dispatchers.IO) { almacen.importar(uri) } }
                .onSuccess { a = a.copy(portada = it) }
                .onFailure { Toast.makeText(ctx, "No se pudo abrir la imagen", Toast.LENGTH_SHORT).show() }
        }
    }
    ModalBottomSheet(cerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Fondo) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).imePadding().padding(18.dp, 0.dp, 18.dp, 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Portada(a.portada, almacen, "+", Modifier.width(130.dp).align(Alignment.CenterHorizontally).relieve(RoundedCornerShape(16.dp))
                .clickable { elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
            Campo(a.nombre, { a = a.copy(nombre = it) }, "Nombre")
            Campo(a.sinopsis, { a = a.copy(sinopsis = it) }, "Sinopsis", 4)
            Campo(a.generos, { a = a.copy(generos = it) }, "Géneros (separados por coma)")
            Selector(a.estado, ESTADOS, Modifier.fillMaxWidth()) { a = a.copy(estado = it) }
            Par({ Campo(a.nota, { a = a.copy(nota = it) }, "Nota (0-10)", teclado = KeyboardType.Decimal) },
                { Campo(a.anio, { a = a.copy(anio = it) }, "Año", teclado = KeyboardType.Number) })
            Campo(a.estudio, { a = a.copy(estudio = it) }, "Estudio")
            Par({ Campo(a.temporadas, { a = a.copy(temporadas = it) }, "Temporadas", teclado = KeyboardType.Number) },
                { Campo(a.episodios, { a = a.copy(episodios = it) }, "Episodios", teclado = KeyboardType.Number) })
            Campo(a.notas, { a = a.copy(notas = it) }, "Notas personales", 2)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                if (existe) Boton("Borrar", Color(0xFFC4284A), Modifier.weight(1f)) { confirmar = true }
                Boton("Cancelar", Tinta, Modifier.weight(1f), cerrar)
                Boton("Guardar", Azul, Modifier.weight(1f)) {
                    if (a.nombre.isBlank()) Toast.makeText(ctx, "Falta el nombre", Toast.LENGTH_SHORT).show()
                    else guardar(a.copy(nombre = a.nombre.trim()))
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

@Composable
fun Par(uno: @Composable () -> Unit, dos: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) { uno() }
        Box(Modifier.weight(1f)) { dos() }
    }
}

@Composable
fun Boton(texto: String, color: Color, modifier: Modifier, tocar: () -> Unit) {
    Box(modifier.relieve().clip(RoundedCornerShape(18.dp)).clickable(onClick = tocar).padding(vertical = 15.dp), Alignment.Center) {
        Text(texto, color = color, fontWeight = FontWeight.SemiBold)
    }
}
