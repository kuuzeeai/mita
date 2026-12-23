@file:OptIn(ExperimentalMaterial3Api::class)

package com.kuuzeeai.mita

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import org.json.JSONArray

private const val ORIGEN = "https://com.kuuzeeai.mita"

private fun pagina(video: String) = """
<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="referrer" content="strict-origin-when-cross-origin">
<body style="margin:0;background:#000"><div id="v"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var p, listo=false;
function onYouTubeIframeAPIReady(){p=new YT.Player('v',{width:'100%',height:'100%',videoId:'$video',
 playerVars:{controls:0,playsinline:1,autoplay:1,rel:0,origin:'$ORIGEN'},
 events:{onReady:function(){listo=true;p.playVideo()}}})}
function estado(){return listo?[p.getCurrentTime(),p.getDuration(),p.getPlayerState()]:[0,0,-1]}
</script>
<style>html,body,iframe{width:100%;height:100%;overflow:hidden}</style>
"""

private fun reloj(s: Float) = "%02d:%02d".format(s.toInt() / 60, s.toInt() % 60)

/** Tráiler dentro de la app, con la barra del reproductor de Gallery. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Trailer(url: String, cerrar: () -> Unit) {
    val id = Uri.parse(url).getQueryParameter("v").orEmpty().filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    val ctx = LocalContext.current
    Dialog(cerrar, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val web = remember {
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = WebChromeClient()
                setBackgroundColor(android.graphics.Color.BLACK)
                loadDataWithBaseURL(ORIGEN, pagina(id), "text/html", "utf-8", null)
            }
        }
        val dueno = LocalLifecycleOwner.current
        DisposableEffect(dueno) {
            val obs = LifecycleEventObserver { _, ev ->
                if (ev == Lifecycle.Event.ON_PAUSE) web.onPause()
                if (ev == Lifecycle.Event.ON_RESUME) web.onResume()
            }
            dueno.lifecycle.addObserver(obs)
            onDispose { dueno.lifecycle.removeObserver(obs); web.destroy() }
        }
        var posicion by remember { mutableFloatStateOf(0f) }
        var duracion by remember { mutableFloatStateOf(0f) }
        var jugando by remember { mutableStateOf(false) }
        var arrastrando by remember { mutableStateOf(false) }
        LaunchedEffect(web) {
            while (true) {
                web.evaluateJavascript("typeof estado=='function'?estado():null") { r ->
                    runCatching {
                        val a = JSONArray(r)
                        if (!arrastrando) posicion = a.getDouble(0).toFloat()
                        duracion = a.getDouble(1).toFloat()
                        jugando = a.getInt(2) == 1
                    }
                }
                delay(300)
            }
        }
        val colores = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView({ web }, Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(16f / 9f))
            BotonRedondo(Icono.ATRAS, Modifier.statusBarsPadding().padding(12.dp), alTocar = cerrar)
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally,
            ) {
                TextButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) { Text("Abrir en YouTube", color = Color.White) }
                Surface(shape = CircleShape, color = colores.secondaryContainer, contentColor = colores.onSecondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        IconButton({ web.evaluateJavascript(if (jugando) "p.pauseVideo()" else "p.playVideo()", null) }, Modifier.size(40.dp)) {
                            val tinta = colores.onSecondaryContainer
                            Canvas(Modifier.size(16.dp)) {
                                if (jugando) {
                                    val w = size.width / 3
                                    drawRect(tinta, Offset.Zero, Size(w, size.height))
                                    drawRect(tinta, Offset(w * 2, 0f), Size(w, size.height))
                                } else drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, size.height / 2); lineTo(0f, size.height); close() }, tinta)
                            }
                        }
                        Text(reloj(posicion), style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = posicion.coerceIn(0f, maxOf(duracion, 1f)),
                            onValueChange = { arrastrando = true; posicion = it },
                            onValueChangeFinished = { web.evaluateJavascript("p.seekTo($posicion,true)", null); arrastrando = false },
                            valueRange = 0f..maxOf(duracion, 1f),
                            modifier = Modifier.weight(1f),
                        )
                        Text(reloj(duracion), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
