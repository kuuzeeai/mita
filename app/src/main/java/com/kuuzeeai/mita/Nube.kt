package com.kuuzeeai.mita

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.text.DateFormat
import java.util.Date
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** Copia automática en la carpeta privada de la app en Google Drive. */
object Nube {
    private const val API = "https://www.googleapis.com/drive/v3/files"
    private const val SUBIDA = "https://www.googleapis.com/upload/drive/v3/files"
    private const val DATOS = "datos.json"
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val turno = Mutex()

    /** Texto del diálogo mientras se recupera la copia. */
    var aviso by mutableStateOf<String?>(null)
    var conectada by mutableStateOf(false)
    /** Avance de la subida en curso, error del último intento y fecha de la última copia completa. */
    var avance by mutableStateOf<String?>(null)
    var fallo by mutableStateOf<String?>(null)
    var ultima by mutableStateOf<String?>(null)

    val pedido: AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata"))).build()

    // Fuera de la copia de Android: tras reinstalar siempre se recupera antes de subir
    private fun marca(ctx: Context) = File(ctx.noBackupFilesDir, "nube")

    fun cargar(ctx: Context) {
        conectada = marca(ctx).exists()
        fechar(ctx)
    }

    // La marca solo tiene contenido tras una subida completa; su fecha es la de esa copia
    private fun fechar(ctx: Context) {
        val m = marca(ctx)
        ultima = if (m.length() > 0) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(m.lastModified())) else null
    }

    private fun fallar(ctx: Context, texto: String) {
        val nuevo = fallo == null
        fallo = texto
        if (nuevo) Handler(Looper.getMainLooper()).post { Toast.makeText(ctx, "No se guardó la copia en Drive", Toast.LENGTH_LONG).show() }
    }

    /** Sube lo que haya cambiado. Sin red o sin permiso no hace nada: se reintenta en el próximo cambio o apertura. */
    fun subir(ctx: Context) {
        val app = ctx.applicationContext
        if (!marca(app).exists()) return
        alcance.launch {
            turno.withLock {
                var intento = 0
                while (true) {
                    val r = runCatching {
                        val permiso = Tasks.await(Identity.getAuthorizationClient(app).authorize(pedido))
                        if (permiso.hasResolution()) fallar(app, "Google pide iniciar sesión otra vez")
                        else {
                            enviar(app, permiso.accessToken!!)
                            fallo = null
                            fechar(app)
                        }
                    }
                    val e = r.exceptionOrNull() ?: break
                    if (++intento == 5) {
                        fallar(app, if (e is IOException) "sin internet; se reintenta al abrir Mita" else e.message ?: "error desconocido")
                        break
                    }
                    avance = "Sin conexión, reintentando…"
                    delay(10_000L * intento)
                }
                avance = null
                app.stopService(Intent(app, SubidaServicio::class.java))
            }
        }
    }

    private fun enviar(ctx: Context, token: String) {
        val almacen = Almacen(ctx)
        val lista = almacen.leer()
        if (lista.isEmpty()) return // una app vacía nunca pisa la copia buena
        val ajustes = almacen.ajustes()
        val datos = JSONObject().put("animes", File(ctx.filesDir, "animes.json").readText())
            .put("ajustes", ajustes.toString()).toString().toByteArray()
        val huella = MessageDigest.getInstance("SHA-256").digest(datos).joinToString("") { "%02x".format(it) }
        if (marca(ctx).readText() == huella) return
        avance = "Preparando…"
        val remotos = listar(token)
        val avatar = if (ajustes.has("avatar")) ajustes.getString("avatar") else null
        val fotos = (lista.flatMap { it.archivos() } + listOfNotNull(avatar)).distinct()
            .filter { !it.startsWith("https://") && almacen.foto(it).isFile }
        val faltan = fotos.filter { it !in remotos }
        val ya = fotos.size - faltan.size
        // Con muchas fotos se pide seguir trabajando aunque se salga de la app
        if (faltan.size > 20) runCatching { ctx.startForegroundService(Intent(ctx, SubidaServicio::class.java)) }
        avance = "Subiendo foto $ya de ${fotos.size}"
        enParalelo(faltan, { avance = "Subiendo foto ${ya + it} de ${fotos.size}" }) { crear(token, it, almacen.foto(it).readBytes()) }
        avance = "Guardando la lista…"
        // Los datos van al final: así nunca apuntan a fotos que aún no subieron
        val id = remotos[DATOS]
        if (id == null) crear(token, DATOS, datos)
        else pedir(token, "$SUBIDA/$id?uploadType=media", "application/json", datos, "PATCH")
        marca(ctx).writeText(huella)
    }

    /** Primer inicio de sesión: recupera la copia (si hay) y activa la subida. Devuelve si recuperó algo. */
    private fun conectar(ctx: Context, token: String): Boolean {
        val almacen = Almacen(ctx)
        val remotos = listar(token)
        val id = remotos[DATOS]
        if (id != null) {
            val o = JSONObject(String(pedir(token, "$API/$id?alt=media")))
            val fotos = remotos.filterKeys { it != DATOS && !almacen.foto(it).isFile }.toList()
            enParalelo(fotos, { aviso = "$it de ${fotos.size} fotos" }) { (nombre, foto) ->
                val limpio = File(nombre).name
                val temporal = File(ctx.cacheDir, "nube_$limpio")
                temporal.writeBytes(pedir(token, "$API/$foto?alt=media"))
                check(temporal.renameTo(almacen.foto(limpio))) { "No se pudo guardar una foto" }
            }
            almacen.unir(o.getString("animes"), o.getString("ajustes"), almacen.leer())
        }
        marca(ctx).writeText("")
        return id != null
    }

    fun alEntrar(ctx: Activity, token: String) {
        alcance.launch {
            aviso = "Buscando tu copia…"
            val r = runCatching { turno.withLock { conectar(ctx.applicationContext, token) } }
            aviso = null
            ctx.runOnUiThread {
                r.onSuccess {
                    conectada = true
                    fallo = null
                    subir(ctx)
                    Toast.makeText(ctx, if (it) "Copia restaurada" else "Copia automática activada", Toast.LENGTH_LONG).show()
                    if (it) ctx.recreate()
                }.onFailure { error(ctx, it) }
            }
        }
    }

    fun error(ctx: Context, e: Throwable) =
        Toast.makeText(ctx, "No se pudo conectar con Google: ${e.message}", Toast.LENGTH_LONG).show()

    /** Hace seis a la vez; si una falla, se detiene todo. */
    private fun <T> enParalelo(cosas: List<T>, hechas: (Int) -> Unit, hacer: (T) -> Unit) {
        val grupo = Executors.newFixedThreadPool(6)
        try {
            val cola = ExecutorCompletionService<Unit>(grupo)
            cosas.forEach { cola.submit(Callable { hacer(it) }) }
            repeat(cosas.size) {
                try { cola.take().get() } catch (e: ExecutionException) { throw e.cause ?: e }
                hechas(it + 1)
            }
        } finally {
            grupo.shutdownNow()
            grupo.awaitTermination(1, TimeUnit.MINUTES)
        }
    }

    private fun listar(token: String): Map<String, String> {
        val salida = LinkedHashMap<String, String>()
        var pagina = ""
        do {
            val o = JSONObject(String(pedir(token, "$API?spaces=appDataFolder&pageSize=1000&orderBy=modifiedTime%20desc&fields=nextPageToken,files(id,name)$pagina")))
            val a = o.getJSONArray("files")
            for (i in 0 until a.length()) a.getJSONObject(i).let { salida.putIfAbsent(it.getString("name"), it.getString("id")) }
            val sigue = o.optString("nextPageToken")
            pagina = "&pageToken=$sigue"
        } while (sigue.isNotEmpty())
        return salida
    }

    private fun crear(token: String, nombre: String, bytes: ByteArray) {
        val corte = "mita${System.nanoTime()}"
        val meta = JSONObject().put("name", nombre).put("parents", org.json.JSONArray().put("appDataFolder"))
        val cuerpo = "--$corte\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$corte\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray() +
            bytes + "\r\n--$corte--".toByteArray()
        pedir(token, "$SUBIDA?uploadType=multipart", "multipart/related; boundary=$corte", cuerpo)
    }

    private fun pedir(token: String, url: String, tipo: String? = null, cuerpo: ByteArray? = null, metodo: String? = null, vez: Int = 1): ByteArray {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 15_000
        con.readTimeout = 30_000
        con.setRequestProperty("Authorization", "Bearer $token")
        if (cuerpo != null) {
            con.requestMethod = "POST"
            metodo?.let { con.setRequestProperty("X-HTTP-Method-Override", it) }
            con.setRequestProperty("Content-Type", tipo)
            con.doOutput = true
            con.outputStream.use { it.write(cuerpo) }
        }
        val codigo = con.responseCode
        // Google frena cuando van muchas seguidas: se espera y se repite
        if ((codigo == 403 || codigo == 429 || codigo >= 500) && vez < 5) {
            con.errorStream?.close()
            Thread.sleep(1000L shl vez)
            return pedir(token, url, tipo, cuerpo, metodo, vez + 1)
        }
        check(codigo in 200..299) { "Drive respondió $codigo" }
        return con.inputStream.use { it.readBytes() }
    }
}

/** Solo mantiene a Mita trabajando (con internet) mientras sube. */
class SubidaServicio : Service() {
    private var despierto: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): android.os.IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("copia", "Copia de seguridad", NotificationManager.IMPORTANCE_LOW))
        val nota = Notification.Builder(this, "copia").setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Guardando la copia en Drive").setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, nota, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(1, nota)
        if (despierto == null) despierto = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mita:copia").apply { acquire(2 * 60 * 60 * 1000L) }
        return START_NOT_STICKY
    }

    // Android limita estos servicios a unas horas al día
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    override fun onDestroy() {
        despierto?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}

/** Devuelve la acción de iniciar sesión con Google. */
@Composable
fun rememberEntrar(): () -> Unit {
    val ctx = LocalContext.current as Activity
    val cliente = remember { Identity.getAuthorizationClient(ctx) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        runCatching { cliente.getAuthorizationResultFromIntent(it.data).accessToken!! }
            .onSuccess { token -> Nube.alEntrar(ctx, token) }
            .onFailure { e -> Nube.error(ctx, e) }
    }
    return {
        cliente.authorize(Nube.pedido)
            .addOnSuccessListener { r ->
                if (r.hasResolution()) permiso.launch(IntentSenderRequest.Builder(r.pendingIntent!!.intentSender).build())
                else Nube.alEntrar(ctx, r.accessToken!!)
            }
            .addOnFailureListener { Nube.error(ctx, it) }
    }
}
