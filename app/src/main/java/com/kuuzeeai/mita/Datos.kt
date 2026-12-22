package com.kuuzeeai.mita

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Anime(
    val id: Long, val nombre: String, val sinopsis: String = "", val generos: String = "",
    val estado: String = "Visto", val nota: String = "", val anio: String = "", val estudio: String = "",
    val temporadas: String = "", val episodios: String = "", val notas: String = "", val portada: String = "",
) {
    fun listaGeneros() = generos.split(',').map { it.trim() }.filter { it.isNotEmpty() }
}

val ESTADOS = listOf("Visto", "Viendo", "Pendiente", "Abandonado")

class Almacen(private val ctx: Context) {
    private val archivo = AtomicFile(File(ctx.filesDir, "animes.json"))

    fun leer(): List<Anime> {
        if (!archivo.baseFile.exists()) return emptyList()
        return runCatching {
            val a = JSONArray(String(archivo.readFully()))
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                Anime(
                    o.getLong("id"), o.getString("nombre"), o.optString("sinopsis"), o.optString("generos"),
                    o.optString("estado", "Visto"), o.optString("nota"), o.optString("anio"), o.optString("estudio"),
                    o.optString("temporadas"), o.optString("episodios"), o.optString("notas"), o.optString("portada"),
                )
            }
        }.getOrElse {
            // Archivo dañado: se guarda una copia antes de que otro guardado lo pise
            archivo.baseFile.copyTo(File(ctx.filesDir, "animes.bak"), overwrite = true)
            emptyList()
        }
    }

    fun guardar(lista: List<Anime>) {
        val a = JSONArray()
        lista.forEach {
            a.put(
                JSONObject().put("id", it.id).put("nombre", it.nombre).put("sinopsis", it.sinopsis)
                    .put("generos", it.generos).put("estado", it.estado).put("nota", it.nota).put("anio", it.anio)
                    .put("estudio", it.estudio).put("temporadas", it.temporadas).put("episodios", it.episodios)
                    .put("notas", it.notas).put("portada", it.portada)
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

    /** Copia la imagen elegida, reducida a 600 px de ancho, y devuelve el nombre del archivo. */
    fun importar(uri: Uri): String {
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
            val w = info.size.width
            if (w > 600) d.setTargetSize(600, (info.size.height * 600L / w).toInt().coerceAtLeast(1))
        }
        val nombre = "p_${System.currentTimeMillis()}.jpg"
        foto(nombre).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return nombre
    }
}
