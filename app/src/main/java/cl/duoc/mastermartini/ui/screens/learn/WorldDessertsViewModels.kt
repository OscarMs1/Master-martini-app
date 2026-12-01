package cl.duoc.mastermartini.ui.screens.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.mastermartini.data.model.Product
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.repository.ProductRecipes
import cl.duoc.mastermartini.data.repository.ProductRepository
import cl.duoc.mastermartini.data.repository.WorldRecipe
import cl.duoc.mastermartini.data.repository.WorldRecipeDetail
import cl.duoc.mastermartini.data.repository.WorldRecipeRepository
import cl.duoc.mastermartini.domain.ProductRecipeLinks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RecipeMode(val label: String) { PRODUCTS("Por producto"), ALL("Todos los postres") }

/** Receta de la lista; [product] es el producto del catálogo con el que se relaciona. */
data class RecipeCard(val recipe: WorldRecipe, val product: String? = null)

data class WorldDessertsUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val mode: RecipeMode = RecipeMode.PRODUCTS,
    val groups: List<ProductRecipes> = emptyList(),
    val desserts: List<WorldRecipe> = emptyList(),
    /** Producto elegido en los chips (null = todos). */
    val productId: String? = null,
    val query: String = "",
) {
    val visible: List<RecipeCard>
        get() {
            val cards = when (mode) {
                RecipeMode.ALL -> desserts.map { RecipeCard(it) }
                RecipeMode.PRODUCTS -> {
                    val chosen = groups.filter { productId == null || it.product.id == productId }
                    // Se intercalan los productos para que la lista "Todos" sea variada.
                    val seen = mutableSetOf<String>()
                    val max = chosen.maxOfOrNull { it.recipes.size } ?: 0
                    (0 until max).flatMap { i -> chosen.mapNotNull { g -> g.recipes.getOrNull(i)?.let { RecipeCard(it, g.product.name) } } }
                        .filter { seen.add(it.recipe.id) }
                }
            }
            val q = query.trim()
            return if (q.isEmpty()) cards else cards.filter {
                it.recipe.name.contains(q, ignoreCase = true) || it.product?.contains(q, ignoreCase = true) == true
            }
        }
}

/**
 * Recetas de TheMealDB (API externa) recomendadas según los productos que vende Master Martini,
 * más la lista completa de postres. Todo traducido al español en el dispositivo.
 */
class WorldDessertsViewModel(
    private val recipes: WorldRecipeRepository,
    private val products: ProductRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(WorldDessertsUiState())
    val state: StateFlow<WorldDessertsUiState> = _state.asStateFlow()

    init { load(false) }

    fun retry() = load(true)

    fun onQuery(value: String) = _state.update { it.copy(query = value.take(40)) }

    fun onMode(mode: RecipeMode) = _state.update { it.copy(mode = mode) }

    fun onProduct(id: String?) = _state.update { it.copy(productId = id) }

    private fun load(force: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                if (products.products.value.isEmpty()) products.refresh()
                val groups = recipes.forProducts(products.products.value)
                _state.update { it.copy(groups = groups) }
                val desserts = recipes.desserts(force)
                _state.update { it.copy(loading = false, desserts = desserts) }
            } catch (e: ApiException) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}

data class WorldDessertUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val recipe: WorldRecipeDetail? = null,
    /** Productos del catálogo que sirven para esta receta. */
    val products: List<Product> = emptyList(),
)

class WorldDessertDetailViewModel(
    savedState: SavedStateHandle,
    private val recipes: WorldRecipeRepository,
    private val catalog: ProductRepository,
) : ViewModel() {
    private val id: String = checkNotNull(savedState["id"])
    private val detail = MutableStateFlow(WorldDessertUiState())
    private val _state = MutableStateFlow(WorldDessertUiState())
    val state: StateFlow<WorldDessertUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(detail, catalog.products) { d, list ->
                d.copy(products = d.recipe?.let { ProductRecipeLinks.productsFor(it.ingredientNames, list) }.orEmpty())
            }.collect { _state.value = it }
        }
        retry()
    }

    fun retry() {
        viewModelScope.launch {
            detail.update { it.copy(loading = true, error = null) }
            try {
                if (catalog.products.first().isEmpty()) launch { catalog.refresh() }
                detail.update { it.copy(loading = false, recipe = recipes.detail(id)) }
            } catch (e: ApiException) {
                detail.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}
