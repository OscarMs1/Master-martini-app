package cl.duoc.mastermartini.ui.screens.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.mastermartini.data.local.LearningState
import cl.duoc.mastermartini.data.local.SettingsDataStore
import cl.duoc.mastermartini.data.model.LearnItem
import cl.duoc.mastermartini.data.model.LearnKind
import cl.duoc.mastermartini.data.model.Product
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.repository.ContentRepository
import cl.duoc.mastermartini.data.repository.ProductRepository
import cl.duoc.mastermartini.domain.validation.LearnFilters
import java.text.Normalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LearnUiState(
    val query: String = "",
    val kind: LearnKind = LearnKind.VIDEO,
    val category: String? = null,
    val favoritesOnly: Boolean = false,
    val categories: List<String> = emptyList(),
    val items: List<LearnItem> = emptyList(),
    val suggestions: List<LearnItem> = emptyList(),
    val loading: Boolean = false,
    /** Mensaje si no se pudo descargar el contenido (sin conexión, servidor caído…). */
    val error: String? = null,
    /** true cuando todavía no hay nada que mostrar porque no llegó respuesta del backend. */
    val empty: Boolean = false,
)

class LearnViewModel(
    savedState: SavedStateHandle,
    private val content: ContentRepository,
    private val settings: SettingsDataStore,
) : ViewModel() {
    private val initialKind = savedState.get<String>("tab")
        ?.let { requested -> LearnKind.entries.firstOrNull { it.name == requested } }
        ?: LearnKind.VIDEO

    // La categoría pedida se valida cuando llega el contenido (puede no estar descargado todavía).
    private val filters = MutableStateFlow(
        LearnUiState(kind = initialKind, category = savedState.get<String>("category")),
    )

    val state: StateFlow<LearnUiState> = combine(filters, settings.learning, content.learnItems, content.status) { filter, learning, all, status ->
        val categories = LearnFilters.categories(all, filter.kind)
        val validCategory = filter.category?.takeIf { all.isEmpty() || it in categories }
        val results = LearnFilters.filter(
            all, filter.kind, validCategory, filter.query,
            learning.favorites, filter.favoritesOnly,
        )
        val suggestions = if (!filter.favoritesOnly && results.size < 3 &&
            (validCategory != null || filter.query.isNotBlank())) {
            all.filter { it.kind == filter.kind && it.id !in results.map(LearnItem::id) }.take(3)
        } else emptyList()
        filter.copy(
            category = validCategory,
            categories = categories,
            items = results,
            suggestions = suggestions,
            loading = status.loading,
            error = status.error,
            empty = all.isEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnUiState(kind = initialKind, loading = true))

    init { viewModelScope.launch { content.ensureLoaded() } }

    /** Deslizar hacia abajo o "Reintentar": vuelve a pedir el contenido al backend. */
    fun refresh() {
        viewModelScope.launch { content.refresh() }
    }

    fun onQuery(q: String) = filters.update { it.copy(query = q) }
    fun onKind(kind: LearnKind) = filters.update { it.copy(kind = kind, category = null) }
    fun onCategory(category: String?) = filters.update { it.copy(category = category) }
    fun toggleFavorites() = filters.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun clearFilters() = filters.update { it.copy(query = "", category = null, favoritesOnly = false) }
}

/** Normalización de búsqueda compartida con el catálogo. */
internal fun String.normalized(): String = Normalizer
    .normalize(lowercase().trim(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}"), "")

data class LearnDetailUiState(
    val item: LearnItem? = null,
    val products: List<Product> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

class LearnDetailViewModel(
    savedState: SavedStateHandle,
    private val content: ContentRepository,
    products: ProductRepository,
    private val settings: SettingsDataStore,
) : ViewModel() {
    private val id = savedState.get<String>("id").orEmpty()
    /** Contenido pedido directamente al backend si no estaba en memoria. */
    private val fetched = MutableStateFlow<LearnItem?>(null)
    private val loading = MutableStateFlow(true)
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<LearnDetailUiState> = combine(
        content.learnItems, fetched, products.products, loading, error,
    ) { items, remote, catalog, isLoading, message ->
        val item = items.firstOrNull { it.id == id } ?: remote
        LearnDetailUiState(
            item = item,
            // Productos relacionados: ids reales del catálogo del backend.
            products = item?.productIds?.mapNotNull { pid -> catalog.firstOrNull { it.id == pid } }.orEmpty(),
            loading = isLoading && item == null,
            error = message.takeIf { item == null },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnDetailUiState())

    init {
        load()
        if (products.products.value.isEmpty()) viewModelScope.launch { products.refresh() }
    }

    fun load() {
        viewModelScope.launch {
            loading.value = true
            error.value = null
            try {
                fetched.value = content.item(id)
            } catch (e: ApiException) {
                error.value = if (e.status == 404) "Este contenido ya no está disponible." else e.message
            }
            loading.value = false
        }
    }

    val learning = settings.learning.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), LearningState(),
    )

    private val current: LearnItem? get() = state.value.item

    fun favorite() {
        current?.let { item -> viewModelScope.launch { settings.toggleLearning(item.id) } }
    }

    fun module(index: Int) {
        current?.let { item ->
            if (index in item.steps.indices) {
                viewModelScope.launch { settings.toggleLearning("${item.id}:$index", true) }
            }
        }
    }
}
