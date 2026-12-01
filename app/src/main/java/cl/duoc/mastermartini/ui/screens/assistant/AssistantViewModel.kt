package cl.duoc.mastermartini.ui.screens.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.repository.AssistantRepository
import cl.duoc.mastermartini.data.repository.ChatMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantUiState(
    val messages: List<ChatMessage> = listOf(AssistantRepository.GREETING),
    val input: String = "",
    val loading: Boolean = false,
    val error: String? = null,
) {
    /** Preguntas sugeridas solo al empezar la charla. */
    val showSuggestions: Boolean get() = messages.size == 1 && !loading
    val canSend: Boolean get() = input.isNotBlank() && !loading
}

class AssistantViewModel(private val repository: AssistantRepository) : ViewModel() {
    private val form = MutableStateFlow(AssistantUiState())

    val state: StateFlow<AssistantUiState> = combine(form, repository.conversation) { f, messages ->
        f.copy(messages = messages)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AssistantUiState(messages = repository.conversation.value))

    fun onInput(value: String) = form.update { it.copy(input = value.take(AssistantRepository.MAX_TEXT), error = null) }

    fun send(question: String = form.value.input) {
        val text = question.trim()
        if (text.isEmpty() || form.value.loading) return
        form.update { it.copy(input = "", loading = true, error = null) }
        viewModelScope.launch {
            try {
                repository.ask(text)
                form.update { it.copy(loading = false) }
            } catch (e: ApiException) {
                // La pregunta vuelve al campo para reintentar.
                form.update { it.copy(loading = false, error = e.message, input = text) }
            }
        }
    }

    fun reset() {
        repository.reset()
        form.update { AssistantUiState(input = it.input) }
    }

    companion object {
        val SUGGESTIONS = listOf("¿Qué ofertas hay?", "¿Cuándo son las próximas clases?", "¿Qué producto me sirve para un mousse?")
    }
}
