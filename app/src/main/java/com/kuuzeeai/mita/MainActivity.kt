package com.kuuzeeai.mita

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val almacen = Almacen(applicationContext)
        Nube.cargar(applicationContext)
        setContent { App(almacen) }
    }

    override fun onStop() {
        super.onStop()
        Nube.subir(applicationContext)
    }
}

@Composable
fun App(almacen: Almacen) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("mita_ui", Context.MODE_PRIVATE) }
    // 0 claro, 1 negro, 2 sistema, 3 oscuro
    var modo by remember { mutableIntStateOf(prefs.getInt("tema", 0)) }
    val oscuro = modo == 1 || modo == 3 || (modo == 2 && isSystemInDarkTheme())
    var lista by remember { mutableStateOf(almacen.leer().also { almacen.limpiar(it) }) }
    remember { Opc.cargar(ctx) }
    var ajustes by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var detalle by remember { mutableStateOf<Long?>(null) }
    var estreno by remember { mutableStateOf<Int?>(null) }
    var editando by remember { mutableStateOf<Anime?>(null) }
    val busqueda = remember { EstadoBusqueda() }
    val alcance = rememberCoroutineScope()
    val vista = LocalView.current
    SideEffect {
        val c = WindowCompat.getInsetsController((ctx as ComponentActivity).window, vista)
        c.isAppearanceLightStatusBars = !oscuro
        c.isAppearanceLightNavigationBars = !oscuro
    }

    fun persistir(nueva: List<Anime>): Boolean = runCatching { almacen.guardar(nueva) }
        .onSuccess { lista = nueva }
        .onFailure { Toast.makeText(ctx, "No se pudo guardar", Toast.LENGTH_SHORT).show() }
        .isSuccess
    fun cambiar(a: Anime) = persistir(lista.filter { it.id != a.id } + a)
    fun nuevo() { editando = Anime(System.currentTimeMillis(), "") }

    var copiando by remember { mutableStateOf<String?>(null) }
    EnVivo({ lista }) { cambiar(it) }

    // Sube unos segundos después del último cambio (y al abrir, por si quedó algo pendiente)
    LaunchedEffect(lista, Nube.conectada) {
        kotlinx.coroutines.delay(4000)
        Nube.subir(ctx)
    }
    val entrar = rememberEntrar()
    var ofrecer by rememberSaveable { mutableStateOf(!Nube.conectada && lista.isEmpty()) }

    Tema(oscuro, Opc.paleta, modo == 1 || (modo == 2 && oscuro)) {
        ColoresFondo(lista, almacen)
        copiando?.let {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                title = { Text("Guardando copia") },
                text = { Text("$it\nNo cierres la app ni borres sus datos.") },
            )
        }
        Nube.aviso?.let {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                title = { Text("Recuperando copia") },
                text = { Text("$it\nNo cierres la app.") },
            )
        }
        if (ofrecer) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { ofrecer = false },
                confirmButton = { androidx.compose.material3.TextButton({ ofrecer = false; entrar() }) { Text("Iniciar sesión") } },
                dismissButton = { androidx.compose.material3.TextButton({ ofrecer = false }) { Text("Ahora no") } },
                title = { Text("Copia automática") },
                text = { Text("Inicia sesión con Google para guardar tus animes y recuperarlos si reinstalas.") },
            )
        }
        val colores = MaterialTheme.colorScheme
        val backdrop = rememberLayerBackdrop()
        var enSublista by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().fondoVivo()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).fondoVivo()) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it * dir / 4 } + fadeIn(tween(320))) togetherWith
                            (slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it * dir / 4 } + fadeOut(tween(200)))
                    },
                    label = "tab",
                ) { t ->
                    val abrir: (Anime) -> Unit = { detalle = it.id }
                    when (t) {
                        0 -> Inicio(lista, almacen, abrir, { estreno = it }) { tab = 3 }
                        1 -> Buscar(lista, almacen, busqueda, abrir) { estreno = it }
                        2 -> Viendo(lista, almacen, abrir)
                        else -> Perfil(lista, almacen, alAgregar = { nuevo() }, alAjustes = { ajustes = true }, abrir = abrir, atrasLibre = detalle == null && editando == null, alSublista = { enSublista = it })
                    }
                }
            }
            AnimatedVisibility(!enSublista, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
                Row(
                    Modifier.navigationBarsPadding().padding(bottom = 12.dp),
                    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                ) {
                    Glass(backdrop, padding = PaddingValues(5.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                            listOf(Triple(0, "Inicio", Icono.CASA), Triple(2, "Viendo", Icono.MARCADOR), Triple(3, "Perfil", Icono.PERSONA))
                                .forEach { (i, nombre, icono) ->
                                    val activo = tab == i
                                    Row(
                                        Modifier.clip(CircleShape).background(colores.primary.copy(alpha = if (activo) 0.14f else 0f))
                                            .tocable { tab = i }.animateContentSize(spring(dampingRatio = 0.7f, stiffness = 420f))
                                            .height(41.dp).padding(horizontal = 12.dp),
                                        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                                    ) {
                                        Dibujo(icono, if (activo) colores.primary else colores.onSurface)
                                        if (activo) Text(nombre, color = colores.primary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    }
                                }
                        }
                    }
                    Glass(backdrop) {
                        Box(
                            Modifier.tocable { tab = 1; busqueda.teclado++ }.size(51.dp).background(colores.primary.copy(alpha = if (tab == 1) 0.14f else 0f), CircleShape),
                            Alignment.Center,
                        ) { Dibujo(Icono.LUPA, if (tab == 1) colores.primary else colores.onSurface) }
                    }
                }
            }

            AnimatedContent(
                targetState = detalle,
                transitionSpec = { (burbujaEntra() togetherWith burbujaSale()) using null },
                label = "detalle",
            ) { id ->
                val a = lista.firstOrNull { it.id == id }
                if (a != null) Detalle(a, almacen, { detalle = null }, { editando = a }, { cambiar(it) })
            }

            AnimatedContent(
                targetState = estreno,
                transitionSpec = { (burbujaEntra() togetherWith burbujaSale()) using null },
                label = "estreno",
            ) { e ->
                e?.let { id -> Estreno(id, almacen, { estreno = null }, { editando = if (tab == 1) it.copy(estado = "Visto") else it }) }
            }

            AnimatedVisibility(
                ajustes,
                enter = burbujaEntra(),
                exit = burbujaSale(),
            ) {
                Ajustes(
                    modo,
                    alCambiarTema = { modo = it; prefs.edit().putInt("tema", it).apply() },
                    alExportar = { uri ->
                                alcance.launch {
                                    copiando = "Preparando…"
                                    vista.keepScreenOn = true
                                    val r = withContext(Dispatchers.IO) { runCatching { almacen.exportar(uri, lista) { n, t -> copiando = "$n de $t archivos" } } }
                                    vista.keepScreenOn = false
                                    copiando = null
                                    val faltan = r.getOrDefault(0)
                                    val aviso = if (r.isFailure) "No se pudo exportar: ${r.exceptionOrNull()?.message}"
                                        else if (faltan > 0) "Copia guardada y revisada; $faltan fotos ya no estaban en el celular"
                                        else "Copia completa y revisada"
                                    Toast.makeText(ctx, aviso, Toast.LENGTH_LONG).show()
                                }
                            },
                            alImportar = { uri ->
                                alcance.launch {
                                    val r = withContext(Dispatchers.IO) { runCatching { almacen.restaurar(uri, lista) } }
                                    r.onSuccess { lista = it; (ctx as ComponentActivity).recreate() }
                                    Toast.makeText(ctx, if (r.isSuccess) "Copia restaurada" else "No se pudo importar: ${r.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                                }
                            },
                    alCerrar = { ajustes = false },
                )
            }

            var ultimo by remember { mutableStateOf<Anime?>(null) }
            editando?.let { ultimo = it }
            AnimatedVisibility(
                editando != null,
                enter = burbujaEntra(),
                exit = burbujaSale(),
            ) {
                ultimo?.let { a ->
                    key(a.id) {
                        Formulario(
                            a, lista.any { it.id == a.id }, almacen,
                            cerrar = { editando = null },
                            guardar = { n ->
                                if (cambiar(n)) {
                                    estreno = null
                                    (a.archivos() - n.archivos()).forEach { almacen.foto(it).delete() }
                                    editando = null
                                }
                            },
                            borrar = {
                                if (persistir(lista.filter { it.id != a.id })) {
                                    a.archivos().forEach { almacen.foto(it).delete() }
                                    editando = null
                                    detalle = null
                                }
                            },
                        )
                    }
                }
            }
            Bienvenida()
        }
        // El último BackHandler gana: formulario, luego detalle, luego volver a Inicio
        BackHandler(tab != 0 && detalle == null && editando == null) { tab = 0 }
        BackHandler(detalle != null && editando == null) { detalle = null }
        BackHandler(editando != null) { editando = null }
    }
}
