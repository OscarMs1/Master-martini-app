package cl.duoc.mastermartini.data.repository

import cl.duoc.mastermartini.data.remote.ApiClient
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.remote.AsistenteBody
import cl.duoc.mastermartini.data.remote.AsistenteMensaje
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Mensaje del chat con el asistente. */
data class ChatMessage(val fromUser: Boolean, val text: String)

/**
 * Asistente virtual "Martini": el mismo chatbot de la página web (backend → API de Claude).
 * La conversación se guarda en memoria mientras la app está abierta, como en la web.
 */
class AssistantRepository(private val client: ApiClient) {
    private val _conversation = MutableStateFlow(listOf(GREETING))
    val conversation: StateFlow<List<ChatMessage>> = _conversation.asStateFlow()

    /**
     * Envía la pregunta junto con los últimos turnos y agrega la respuesta.
     * Si falla, la pregunta se quita del historial y se lanza [ApiException] con un mensaje para el usuario.
     */
    suspend fun ask(question: String): String {
        val clean = question.trim().take(MAX_TEXT)
        require(clean.isNotEmpty())
        val history = _conversation.value + ChatMessage(fromUser = true, text = clean)
        _conversation.value = history
        val answer = try {
            client.llamar { asistente(bodyFor(history)) }.respuesta?.trim()
        } catch (e: ApiException) {
            _conversation.value = history.dropLast(1)
            throw ApiException(e.status, friendlyError(e))
        }
        if (answer.isNullOrEmpty()) {
            _conversation.value = history.dropLast(1)
            throw ApiException(0, "Martini no alcanzó a responder. Inténtalo de nuevo.")
        }
        _conversation.value = history + ChatMessage(fromUser = false, text = answer)
        return answer
    }

    fun reset() {
        _conversation.value = listOf(GREETING)
    }

    companion object {
        const val MAX_TEXT = 1200
        /** El backend acepta como máximo 12 mensajes por consulta. */
        const val HISTORY = 12

        val GREETING = ChatMessage(
            fromUser = false,
            text = "¡Ciao! Soy Martini, el asistente de Master Martini. ¿Buscas un producto, una clase o ayuda con tu compra?",
        )

        /** Últimos turnos en el formato del backend (el saludo inicial lo descarta el backend). */
        fun bodyFor(history: List<ChatMessage>) = AsistenteBody(
            history.takeLast(HISTORY).map { AsistenteMensaje(if (it.fromUser) "user" else "assistant", it.text.take(MAX_TEXT)) },
        )

        fun friendlyError(e: ApiException): String = when (e.status) {
            503 -> "Martini no está disponible por ahora. Puedes escribirnos desde Cuenta → Contacto."
            429 -> e.message
            0 -> "No se pudo conectar con el asistente. Revisa tu conexión e inténtalo de nuevo."
            else -> e.message.ifBlank { "No pude responder. Inténtalo de nuevo." }
        }
    }
}
