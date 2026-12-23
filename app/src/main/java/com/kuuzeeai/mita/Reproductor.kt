package com.kuuzeeai.mita

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val ORIGEN = "https://com.kuuzeeai.mita"

private fun pagina(video: String) = """
<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="referrer" content="strict-origin-when-cross-origin">
<body style="margin:0;background:#000"><div id="v"></div>
<script src="https://www.youtube.com/iframe_api"></script>
<script>
var p;
function onYouTubeIframeAPIReady(){p=new YT.Player('v',{width:'100%',height:'100%',videoId:'$video',
 playerVars:{controls:1,fs:0,playsinline:1,autoplay:1,rel:0,origin:'$ORIGEN'},
 events:{onReady:function(){p.playVideo()}}})}
</script>
<style>html,body{margin:0;height:100%;overflow:hidden}iframe{position:fixed;left:0;top:0;width:100vw;height:100vh;border:0}</style>
"""

/** Tráiler dentro de la app, con los controles de YouTube. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Trailer(url: String) {
    val id = Uri.parse(url).getQueryParameter("v").orEmpty().filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    val ctx = LocalContext.current
    run {
        val web = remember {
            WebView(ctx).apply {
                // Sin alto fijo el video queda en 0 px: se oye pero no se ve
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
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
        Box(Modifier.fillMaxSize().background(Color.Black).displayCutoutPadding()) {
            AndroidView({ web }, Modifier.fillMaxSize())
        }
    }
}

/** Pantalla del tráiler: siempre en horizontal y sin las barras del sistema. */
class TrailerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        Opc.cargar(this)
        val url = intent.getStringExtra("url").orEmpty()
        setContent { Tema(true, Opc.paleta, true) { Trailer(url) } }
    }
}
