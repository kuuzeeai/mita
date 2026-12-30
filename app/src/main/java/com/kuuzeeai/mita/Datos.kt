package com.kuuzeeai.mita

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.nio.ByteBuffer
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class Anime(
    val id: Long, val nombre: String, val sinopsis: String = "", val generos: String = "",
    val estado: String = "Visto", val nota: String = "", val anio: String = "", val estudio: String = "",
    val temporadas: String = "", val episodios: String = "", val notas: String = "", val portada: String = "",
    val visto: Int = 0, val favorito: Boolean = false,
    val fondo: String = "",
    /** JSON con lo pegado desde Jikai: datos, personajes, galería... */
    val extra: String = "",
) {
    /** Todas las imágenes guardadas que usa este anime. */
    fun archivos() = (listOf(portada, fondo) + Regex("p_[0-9]+\\.jpg").findAll(extra).map { it.value }).filter { it.isNotEmpty() }.toSet()

    fun esPelicula() = runCatching {
        val d = JSONObject(extra).getJSONArray("datos")
        (0 until d.length()).map { d.getJSONArray(it) }.any { it.getString(0) == "Formato" && it.getString(1) == "Película" }
    }.getOrDefault(false)

    /** Una película cuenta como uno, aunque la ficha traiga los episodios de la serie. */
    fun capitulos() = if (esPelicula()) 1 else episodios.toIntOrNull() ?: 0

    /** Episodios ya emitidos que todavía no se agregaron a lo guardado. */
    fun nuevos(): Int {
        val tengo = episodios.toIntOrNull() ?: return 0
        val hay = runCatching { JSONObject(extra).optString("hay").toIntOrNull() }.getOrNull() ?: return 0
        return (hay - tengo).coerceAtLeast(0)
    }

    fun idsAniList() = runCatching {
        val o = JSONObject(extra)
        val mas = o.optJSONArray("ids")
        listOf(o.optInt("anilist")) + (0 until (mas?.length() ?: 0)).map { mas!!.getInt(it) }
    }.getOrDefault(emptyList())

    fun listaGeneros() = generos.split(',').map { it.trim() }.filter { it.isNotEmpty() }
}

val ESTADOS = listOf("Visto", "Viendo", "Pendiente", "Abandonado")

class Almacen(private val ctx: Context) {
    private val archivo = AtomicFile(File(ctx.filesDir, "animes.json"))

    fun leer(): List<Anime> {
        if (!archivo.baseFile.exists()) return emptyList()
        return runCatching {
            interpretar(String(archivo.readFully()))
        }.getOrElse {
            // Archivo dañado: se guarda una copia antes de que otro guardado lo pise
            archivo.baseFile.copyTo(File(ctx.filesDir, "animes.bak"), overwrite = true)
            emptyList()
        }
    }

    private fun interpretar(texto: String): List<Anime> {
        val a = JSONArray(texto)
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            Anime(
                o.getLong("id"), o.getString("nombre"), o.optString("sinopsis"), o.optString("generos"),
                o.optString("estado", "Visto"), o.optString("nota"), o.optString("anio"), o.optString("estudio"),
                o.optString("temporadas"), o.optString("episodios"), o.optString("notas"), o.optString("portada"),
                o.optInt("visto"), o.optBoolean("favorito"), o.optString("fondo"), o.optString("extra"),
            )
        }
    }

    fun guardar(lista: List<Anime>) {
        val a = JSONArray()
        lista.forEach {
            a.put(
                JSONObject().put("id", it.id).put("nombre", it.nombre).put("sinopsis", it.sinopsis)
                    .put("generos", it.generos).put("estado", it.estado).put("nota", it.nota).put("anio", it.anio)
                    .put("estudio", it.estudio).put("temporadas", it.temporadas).put("episodios", it.episodios)
                    .put("notas", it.notas).put("portada", it.portada).put("visto", it.visto).put("favorito", it.favorito).put("fondo", it.fondo).put("extra", it.extra)
            )
        }
        val salida = archivo.startWrite()
        try {
            salida.write(a.toString().toByteArray())
            archivo.finishWrite(salida)
        } catch (e: Exception) {
            archivo.failWrite(salida)
            throw e
        }
    }

    fun foto(nombre: String) = File(ctx.filesDir, nombre)

    /** Lo que se le pasa a Coil: la dirección si aún no se ha descargado, o el archivo. */
    fun imagen(nombre: String): Any = if (nombre.startsWith("https://")) nombre else foto(nombre)

    private val patronFoto = Regex("p_[0-9]+\\.jpg")

    /** Borra portadas que ningún anime usa (formularios cancelados). */
    fun limpiar(lista: List<Anime>) {
        if (lista.isEmpty()) return
        val usadas = lista.flatMap { it.archivos() }.toSet()
        ctx.filesDir.listFiles()?.filter { patronFoto.matches(it.name) && it.name !in usadas }?.forEach { it.delete() }
    }

    private val prefs get() = ctx.getSharedPreferences("mita_ui", Context.MODE_PRIVATE)
    private val patronCopia = Regex("(p|avatar)_[0-9]+\\.jpg")

    fun desde() = prefs.getLong("desde", ctx.packageManager.getPackageInfo(ctx.packageName, 0).firstInstallTime)

    fun ajustes(): JSONObject = JSONObject().put("nombre", prefs.getString("nombre", null)).put("avatar", prefs.getString("avatar", null))
        .put("tema", prefs.getInt("tema", 0))
        .put("paleta", prefs.getInt("paleta", 0)).put("columnas", prefs.getInt("columnas", 3)).put("rotar", prefs.getInt("rotar", 2)).put("fondo", prefs.getInt("fondo", 0))
        .put("nota", prefs.getBoolean("nota", true)).put("carrusel", prefs.getBoolean("carrusel", true)).put("desde", desde())

    /** Devuelve cuántas fotos de la lista no estaban en el celular. */
    fun exportar(uri: Uri, lista: List<Anime>, avance: (Int, Int) -> Unit): Int {
        // La lista y la configuración van siempre, aunque aún no se hayan guardado
        guardar(lista)
        val avatar = prefs.getString("avatar", null)
        val ajustes = ajustes()
        val pedidos = (listOf("animes.json") + lista.flatMap { it.archivos() } + listOfNotNull(avatar)).distinct()
        val locales = pedidos.filter { !it.startsWith("https://") }
        val hay = locales.filter { foto(it).isFile }
        ZipOutputStream(ctx.contentResolver.openOutputStream(uri, "wt")!!).use { zip ->
            zip.setLevel(0) // las fotos ya vienen comprimidas: así termina mucho antes
            zip.putNextEntry(ZipEntry("ajustes.json"))
            zip.write(ajustes.toString().toByteArray())
            zip.closeEntry()
            hay.forEachIndexed { i, n ->
                zip.putNextEntry(ZipEntry(n))
                foto(n).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                avance(i + 1, hay.size)
            }
        }
        // Se vuelve a leer entera: si quedó cortada, falla aquí y no se da por guardada
        var leidos = 0
        ZipInputStream(ctx.contentResolver.openInputStream(uri)!!).use { zip ->
            while (zip.nextEntry != null) {
                zip.readBytes()
                leidos++
            }
        }
        check(leidos == hay.size + 1) { "Copia incompleta" }
        return locales.size - hay.size
    }

    /** Une la copia con lo que ya hay (no borra nada) y devuelve la lista resultante. */
    fun restaurar(uri: Uri, actual: List<Anime>): List<Anime> {
        var json: String? = null
        var ajustes: String? = null
        ZipInputStream(ctx.contentResolver.openInputStream(uri)!!).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == "animes.json") json = String(zip.readBytes())
                else if (e.name == "ajustes.json") ajustes = String(zip.readBytes())
                else if (patronCopia.matches(e.name)) foto(e.name).outputStream().use { zip.copyTo(it) }
            }
        }
        return unir(json ?: error("Copia no válida"), ajustes, actual)
    }

    fun unir(json: String, ajustes: String?, actual: List<Anime>): List<Anime> {
        val nuevos = interpretar(json)
        val todos = (actual.associateBy { it.id } + nuevos.associateBy { it.id }).values.toList()
        guardar(todos)
        ajustes?.let {
            val o = JSONObject(it)
            prefs.edit().apply {
                if (o.has("nombre")) putString("nombre", o.getString("nombre"))
                if (o.has("avatar")) putString("avatar", o.getString("avatar"))
                putInt("tema", o.optInt("tema"))
                putInt("paleta", o.optInt("paleta")); putInt("columnas", o.optInt("columnas", 3)); putInt("rotar", o.optInt("rotar", 2)); putInt("fondo", o.optInt("fondo"))
                putBoolean("nota", o.optBoolean("nota", true)); putBoolean("carrusel", o.optBoolean("carrusel", true))
                if (o.has("desde")) putLong("desde", o.getLong("desde"))
            }.commit()
        }
        return todos
    }

    /** Copia la imagen elegida, reducida a 600 px de ancho, y devuelve el nombre del archivo. */
    fun importar(uri: Uri, prefijo: String = "p", ancho: Int = 600): String =
        reducir(ImageDecoder.createSource(ctx.contentResolver, uri), prefijo, ancho)

    /** Descarga una imagen de internet y la deja guardada en el celular. */
    fun bajar(direccion: String, ancho: Int = 780): String {
        require(direccion.startsWith("https://"))
        val con = URL(direccion.replace("/t/p/w780/", "/t/p/original/")).openConnection()
        con.connectTimeout = 10_000
        con.readTimeout = 15_000
        val bytes = con.getInputStream().use { it.readBytes() }
        return reducir(ImageDecoder.createSource(ByteBuffer.wrap(bytes)), "p", ancho)
    }

    private fun reducir(fuente: ImageDecoder.Source, prefijo: String, ancho: Int): String {
        val bmp = ImageDecoder.decodeBitmap(fuente) { d, info, _ ->
            val w = info.size.width
            if (w > ancho) d.setTargetSize(ancho, (info.size.height * ancho.toLong() / w).toInt().coerceAtLeast(1))
        }
        val nombre = "${prefijo}_${System.nanoTime()}.jpg"
        foto(nombre).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 93, it) }
        return nombre
    }
}
