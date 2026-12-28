@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.kuuzeeai.mita

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Opciones del usuario; viven en las mismas preferencias que nombre y tema. */
object Opc {
    var paleta by mutableIntStateOf(0)
    var nota by mutableStateOf(true)
    var columnas by mutableIntStateOf(3)
    var rotar by mutableIntStateOf(2)
    var carrusel by mutableStateOf(true)
    var rotarPortada by mutableStateOf(true)
    var titulo by mutableIntStateOf(0)
    var fondo by mutableIntStateOf(0)
    var colores by mutableStateOf(listOf<Int>())
    private fun p(c: Context) = c.getSharedPreferences("mita_ui", Context.MODE_PRIVATE)
    fun cargar(c: Context) = p(c).let {
        paleta = it.getInt("paleta", 0); nota = it.getBoolean("nota", true); columnas = it.getInt("columnas", 3)
        rotar = it.getInt("rotar", 2); carrusel = it.getBoolean("carrusel", true); fondo = it.getInt("fondo", 0); rotarPortada = it.getBoolean("rotarPortada", true); titulo = it.getInt("titulo", 0)
    }
    fun guardar(c: Context) = p(c).edit().putInt("paleta", paleta).putBoolean("nota", nota).putInt("columnas", columnas)
        .putInt("rotar", rotar).putBoolean("carrusel", carrusel).putInt("fondo", fondo).putBoolean("rotarPortada", rotarPortada).putInt("titulo", titulo).apply()
}

/** Entra desde abajo con retraso según su posición. */
private fun Modifier.aparece(i: Int): Modifier = composed {
    val v = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(i * 60L); v.animateTo(1f, spring(0.75f, Spring.StiffnessLow)) }
    graphicsLayer { alpha = v.value.coerceIn(0f, 1f); translationY = (1f - v.value) * 80f }
}

@Composable
fun Ajustes(modo: Int, alCambiarTema: (Int) -> Unit, alExportar: (Uri) -> Unit, alImportar: (Uri) -> Unit, alCerrar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var pagina by remember { mutableStateOf("") }
    var origen by remember { mutableFloatStateOf(0.5f) }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { if (it != null) alExportar(it) }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) alImportar(it) }
    BackHandler(pagina == "") { alCerrar() }
    fun cambiar(f: () -> Unit) { f(); Opc.guardar(ctx) }

    AnimatedContent(
        pagina,
        Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {},
        transitionSpec = {
            val o = TransformOrigin(0.5f, origen)
            if (targetState != "") (scaleIn(spring(0.8f, 320f), 0.25f, o) + fadeIn()) togetherWith fadeOut(tween(250))
            else fadeIn(tween(200)) togetherWith (scaleOut(tween(280), 0.25f, o) + fadeOut(tween(280)))
        },
        label = "ajustes",
    ) { p ->
        when (p) {
            "" -> Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 60.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Atras(alCerrar)
                Text("Ajustes", Modifier.padding(vertical = 16.dp).aparece(0), style = MaterialTheme.typography.displaySmallEmphasized, color = c.onBackground)
                val abrir: (String, Float) -> Unit = { d, y -> origen = y; pagina = d }
                Titulo("Copia de seguridad")
                Fila(1, "Copia de seguridad", "Guardar o recuperar todo", R.drawable.ic_nube, MaterialShapes.Cookie9Sided.toShape()) { abrir("copia", it) }
                Titulo("Personalizar")
                Fila(2, "Apariencia", "Tema, paleta y fondo", R.drawable.ic_galeria, MaterialShapes.Sunny.toShape()) { abrir("apariencia", it) }
                Fila(3, "Portadas y fondos", "Columnas, nota y movimiento", R.drawable.ic_play, MaterialShapes.Cookie12Sided.toShape()) { abrir("portadas", it) }
                Titulo("Ayuda")
                Fila(4, "Reportar error", "Se abre GitHub", R.drawable.ic_info, MaterialShapes.Cookie9Sided.toShape()) {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/kuuzeeai/mita/issues/new"))) }
                }
                val version = remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty() }
                Text("思い出 $version", Modifier.align(Alignment.CenterHorizontally), color = c.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            "copia" -> Pagina("Copia de seguridad", "Animes, fotos, perfil y ajustes", R.drawable.ic_nube, MaterialShapes.Cookie9Sided.toShape(), { pagina = "" }) {
                val entrar = rememberEntrar()
                Bloque(0, "Automática") {
                    Text(if (Nube.conectada) "Activada: se guarda sola en tu Google Drive." else "Se guarda sola y vuelve al reinstalar.", color = c.onSurfaceVariant)
                    if (Nube.conectada) {
                        Text(Nube.avance ?: Nube.ultima?.let { "Última copia: $it" } ?: "Aún no hay una copia completa.", color = c.onSurface)
                        Nube.fallo?.let { Text("No se pudo guardar: $it", color = c.error) }
                    }
                    if (!Nube.conectada || Nube.fallo?.startsWith("Google pide") == true) Button(entrar, Modifier.fillMaxWidth().height(52.dp)) { Text("Iniciar sesión con Google") }
                }
                Bloque(1, "Guardar") {
                    Text("Guárdala antes de desinstalar.", color = c.onSurfaceVariant)
                    Button({ exportar.launch("mita-copia.zip") }, Modifier.fillMaxWidth().height(52.dp)) { Text("Exportar") }
                }
                Bloque(2, "Recuperar") {
                    FilledTonalButton({ importar.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth().height(52.dp)) { Text("Importar") }
                }
            }
            "apariencia" -> Pagina("Apariencia", "Tema, paleta y fondo", R.drawable.ic_galeria, MaterialShapes.Sunny.toShape(), { pagina = "" }) {
                Bloque(0, "Tema") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2 to "Sistema", 0 to "Claro", 3 to "Oscuro", 1 to "Negro").forEach { (m, n) ->
                            val oscuro = m == 1 || m == 3
                            val tono = PALETAS[Opc.paleta.coerceIn(PALETAS.indices)].tono.takeIf { it >= 0f } ?: 228f
                            val e = esquemaPaleta(tono, oscuro).let { if (m == 1) it.negroPuro() else it }
                            Vista(Modifier.weight(1f), n, modo == m, e.surface, { alCambiarTema(m) }) {
                                Barra(e.surfaceContainerHighest, 1f, 10)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(e.primary, e.tertiary).forEach { Box(Modifier.size(20.dp).background(it, RoundedCornerShape(8.dp))) }
                                }
                                Barra(e.outline, 0.7f, 6)
                                Spacer(Modifier.weight(1f))
                                Barra(e.primaryContainer, 1f, 14)
                            }
                        }
                    }
                    Nota("Negro apaga los píxeles en pantallas OLED.")
                }
                Bloque(1, "Paleta") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        PALETAS.forEachIndexed { i, p -> Muestra(p, Opc.paleta == i) { cambiar { Opc.paleta = i } } }
                    }
                    Nota("Colores suaves para toda la app.")
                }
                Bloque(2, "Fondo") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Apagado", "Del día", "Portadas", "En vivo").forEachIndexed { i, n ->
                            val a = if (i == 0) c.surface else c.primaryContainer
                            val b = if (i == 0) c.surface else c.tertiaryContainer
                            Vista(Modifier.weight(1f), n, Opc.fondo == i, c.surface, { cambiar { Opc.fondo = i } }) {
                                Box(Modifier.fillMaxSize().background(Brush.linearGradient(if (i == 3) listOf(a, b, a) else listOf(a, b)), RoundedCornerShape(12.dp)))
                            }
                        }
                    }
                    Nota("Colores de tus portadas detrás de la app. No se ve con el tema negro.")
                }
            }
            else -> Pagina("Portadas y fondos", "Cómo se ven tus animes", R.drawable.ic_play, MaterialShapes.Cookie12Sided.toShape(), { pagina = "" }) {
                Bloque(0, "Columnas") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4).forEach { n ->
                            Vista(Modifier.weight(1f), "$n", Opc.columnas == n, c.surface, { cambiar { Opc.columnas = n } }) {
                                repeat(2) {
                                    Row(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                                        repeat(n) { Box(Modifier.weight(1f).fillMaxHeight().background(c.primaryContainer, RoundedCornerShape(6.dp))) }
                                    }
                                }
                            }
                        }
                    }
                }
                Bloque(1, "Portadas") {
                    Interruptor("Mostrar la nota", "La estrella con tu puntuación sobre cada portada.", Opc.nota) { cambiar { Opc.nota = it } }
                    Chips(listOf(0 to "Sin título", 1 to "Dentro", 2 to "Fuera"), Opc.titulo) { cambiar { Opc.titulo = it } }
                    Nota("Dónde va el nombre del anime.")
                }
                Bloque(2, "Foto de atrás") {
                    Chips(listOf(0 to "Nunca", 2 to "2 s", 4 to "4 s", 6 to "6 s"), Opc.rotar) { cambiar { Opc.rotar = it } }
                    Nota("Cada cuánto cambia al abrir un anime.")
                }
                Bloque(2, "Ficha") { Interruptor("Portada que cambia", "La portada de la ficha rota como la foto de atrás.", Opc.rotarPortada) { cambiar { Opc.rotarPortada = it } } }
                Bloque(3, "Inicio") { Interruptor("Carrusel automático", "Los destacados pasan solos cada 2 segundos.", Opc.carrusel) { cambiar { Opc.carrusel = it } } }
            }
        }
    }
}

@Composable
private fun Atras(alTocar: () -> Unit) {
    FilledTonalIconButton(alTocar, Modifier.size(52.dp)) { Icon(painterResource(R.drawable.ic_atras), "Volver") }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, Modifier.padding(start = 8.dp, top = 8.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Fila(i: Int, titulo: String, resumen: String, icono: Int, forma: Shape, alTocar: (Float) -> Unit) {
    val c = MaterialTheme.colorScheme
    val alto = LocalView.current.height.coerceAtLeast(1)
    var y by remember { mutableFloatStateOf(0.5f) }
    Surface(
        shape = RoundedCornerShape(32.dp), color = c.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().aparece(i).onGloballyPositioned { y = ((it.positionInRoot().y + it.size.height / 2) / alto).coerceIn(0f, 1f) }.tocable { alTocar(y) },
    ) {
        Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(c.secondaryContainer, forma), Alignment.Center) {
                Icon(painterResource(icono), null, Modifier.size(26.dp), tint = c.onSecondaryContainer)
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleLargeEmphasized)
                Text(resumen, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

/** Cabecera con degradado e icono que gira al entrar, como en Gallery. */
@Composable
private fun Pagina(titulo: String, subtitulo: String, icono: Int, forma: Shape, alCerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    BackHandler { alCerrar() }
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, spring(0.7f, Spring.StiffnessLow)) }
    Column(Modifier.fillMaxSize().fondoVivo().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.primaryContainer, Color.Transparent)))) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(90.dp, (-30).dp).size(260.dp).graphicsLayer {
                    val p = entrada.value
                    rotationZ = (1f - p) * -50f; scaleX = 0.5f + 0.5f * p; scaleY = scaleX
                }.background(c.primary.copy(alpha = 0.12f), forma),
            )
            Column(Modifier.statusBarsPadding().padding(24.dp, 12.dp, 24.dp, 28.dp)) {
                Atras(alCerrar)
                Spacer(Modifier.height(28.dp))
                Box(
                    Modifier.size(84.dp).graphicsLayer {
                        val e = 0.3f + 0.7f * entrada.value
                        scaleX = e; scaleY = e; rotationZ = (1f - entrada.value) * 40f
                    }.background(c.primary, forma),
                    Alignment.Center,
                ) { Icon(painterResource(icono), null, Modifier.size(40.dp), tint = c.onPrimary) }
                Spacer(Modifier.height(20.dp))
                Text(titulo, Modifier.aparece(1), style = MaterialTheme.typography.displaySmall, color = c.onBackground)
                Text(subtitulo, Modifier.aparece(2), color = c.onSurfaceVariant)
            }
        }
        Column(Modifier.padding(16.dp, 4.dp, 16.dp, 64.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = contenido)
    }
}

@Composable
private fun Bloque(i: Int, titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.aparece(i + 3), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Titulo(titulo)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = contenido)
        }
    }
}

@Composable
private fun Chips(opciones: List<Pair<Int, String>>, actual: Int, elegir: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opciones.forEach { (v, n) -> FilterChip(actual == v, { elegir(v) }, { Text(n) }, shape = CircleShape) }
    }
}

@Composable
private fun Nota(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Interruptor(texto: String, detalle: String, activo: Boolean, cambiar: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(activo, cambiar, thumbContent = if (activo) {
            { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(SwitchDefaults.IconSize)) }
        } else null)
    }
    Nota(detalle)
}

/** Miniatura de una opción; la elegida lleva borde grueso. */
@Composable
private fun Vista(modifier: Modifier, nombre: String, elegida: Boolean, fondo: Color, alTocar: () -> Unit, dibujo: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier.tocable(alTocar), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            Modifier.fillMaxWidth().height(110.dp), shape = RoundedCornerShape(20.dp), color = fondo,
            border = BorderStroke(if (elegida) 3.dp else 1.dp, if (elegida) c.primary else c.outlineVariant),
        ) { Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = dibujo) }
        Text(nombre, style = MaterialTheme.typography.labelMedium, color = if (elegida) c.primary else c.onSurface, maxLines = 1)
    }
}

@Composable
private fun Barra(color: Color, ancho: Float, alto: Int) {
    Box(Modifier.fillMaxWidth(ancho).height(alto.dp).background(color, CircleShape))
}

/** Círculo de tres colores; el elegido lleva una marca. */
@Composable
private fun Muestra(p: Paleta, elegida: Boolean, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val e = esquemaPaleta(if (p.tono < 0f) 228f else p.tono, false)
    Column(Modifier.tocable(alTocar).padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(64.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(e.primaryContainer, 180f, 180f, true)
                drawArc(e.primary, 90f, 90f, true)
                drawArc(e.tertiaryContainer, 0f, 90f, true)
            }
            if (elegida) Box(Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.75f), CircleShape), Alignment.Center) {
                Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp), tint = Color.White)
            }
        }
        Text(p.nombre, style = MaterialTheme.typography.labelMedium, color = if (elegida) c.primary else c.onSurface, maxLines = 1)
    }
}
