package cl.duoc.mastermartini.device

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import cl.duoc.mastermartini.ui.screens.admin.PickedVideo
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source

/** Prepara el video elegido en la galería para subirlo al backend sin cargarlo entero en memoria. */
object VideoUploadStore {
    /** Devuelve null si no se pudo leer el archivo. */
    fun from(context: Context, uri: Uri): PickedVideo? = try {
        val resolver = context.contentResolver
        var name = "video.mp4"
        var size = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { i -> c.getString(i)?.let { name = it } }
                c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { i -> if (!c.isNull(i)) size = c.getLong(i) }
            }
        }
        // El backend acepta mp4 y webm.
        val type = resolver.getType(uri) ?: if (name.endsWith(".webm", true)) "video/webm" else "video/mp4"
        val body = object : RequestBody() {
            override fun contentType(): MediaType? = type.toMediaTypeOrNull()
            override fun contentLength(): Long = size
            // Se abre de nuevo en cada intento (por ejemplo, si OkHttp reintenta tras renovar el token).
            override fun writeTo(sink: BufferedSink) {
                resolver.openInputStream(uri)?.use { input -> sink.writeAll(input.source()) }
                    ?: throw java.io.IOException("No se pudo abrir el video")
            }
        }
        PickedVideo(name, size, body)
    } catch (_: Exception) {
        null
    }
}
