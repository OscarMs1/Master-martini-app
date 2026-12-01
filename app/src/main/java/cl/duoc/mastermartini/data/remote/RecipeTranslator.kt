package cl.duoc.mastermartini.data.remote

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Traduce textos al español. Devuelve null si no se pudo (la pantalla muestra el original). */
fun interface RecipeTranslator {
    suspend fun toSpanish(texts: List<String>): List<String>?
}

/**
 * Traducción inglés → español en el propio teléfono con ML Kit (gratis, sin clave ni límite diario).
 * La primera vez descarga el modelo de idioma (~30 MB); después funciona sin internet.
 */
class MlKitRecipeTranslator : RecipeTranslator {
    private val translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.SPANISH)
            .build()
    )
    private val mutex = Mutex()
    private var modelReady = false

    override suspend fun toSpanish(texts: List<String>): List<String>? = try {
        mutex.withLock {
            if (!modelReady) {
                translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                modelReady = true
            }
        }
        texts.map { if (it.isBlank()) it else translator.translate(it).await() }
    } catch (e: Exception) {
        null
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
