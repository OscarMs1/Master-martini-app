package cl.duoc.mastermartini.data.repository

import cl.duoc.mastermartini.data.model.Product
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.remote.MealDbClient
import cl.duoc.mastermartini.data.remote.RecipeTranslator
import cl.duoc.mastermartini.domain.ProductRecipeLinks
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Receta de la lista (TheMealDB solo entrega id, nombre y foto en las búsquedas). */
data class WorldRecipe(
    val id: String,
    val name: String,
    val imageUrl: String?,
    /** Nombre original (inglés) cuando [name] es una traducción. */
    val originalName: String? = null,
)

/** Recetas recomendadas para un producto del catálogo. */
data class ProductRecipes(val product: Product, val recipes: List<WorldRecipe>)

data class WorldRecipeDetail(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val category: String?,
    val area: String?,
    /** "200 g de azúcar": cantidad e ingrediente, ya traducidos si se pudo. */
    val ingredients: List<String>,
    /** Nombres originales de los ingredientes (inglés), para relacionarlos con el catálogo. */
    val ingredientNames: List<String>,
    /** Pasos de la preparación (TheMealDB entrega un solo texto; se separa por líneas). */
    val steps: List<String>,
    val youtubeUrl: String?,
    val sourceUrl: String?,
    /** false si el traductor no estuvo disponible y se muestra el texto original en inglés. */
    val translated: Boolean = false,
    val originalName: String? = null,
)

/**
 * Recetas de la API externa TheMealDB, traducidas al español con [translator]:
 * - Recetas relacionadas con los productos que vende Master Martini ([forProducts]).
 * - Todos los postres ([desserts]).
 * Las respuestas se guardan en memoria mientras la app está abierta.
 */
class WorldRecipeRepository(
    private val client: MealDbClient,
    private val translator: RecipeTranslator = RecipeTranslator { null },
) {
    private val mutex = Mutex()
    private var dessertCache: List<WorldRecipe>? = null
    private val byIngredientCache = mutableMapOf<String, List<WorldRecipe>>()
    private val nameCache = mutableMapOf<String, String>()
    private val detailCache = mutableMapOf<String, WorldRecipeDetail>()

    suspend fun desserts(forceRefresh: Boolean = false): List<WorldRecipe> {
        if (forceRefresh) mutex.withLock { dessertCache = null }
        val raw = rawDesserts()
        return translateNames(raw).sortedBy { it.name.lowercase() }
    }

    /** Recetas para cada producto del catálogo con stock; omite los productos sin recetas. */
    suspend fun forProducts(products: List<Product>, perProduct: Int = 8): List<ProductRecipes> = coroutineScope {
        val dessertIds = runCatching { rawDesserts() }.getOrDefault(emptyList()).map { it.id }.toSet()
        val withLinks = products.filter { it.stock > 0 }.map { it to ProductRecipeLinks.ingredientsFor(it.name) }
            .filter { it.second.isNotEmpty() }
        val failures = java.util.concurrent.atomic.AtomicInteger()
        val groups = withLinks.map { (product, ingredients) ->
            async {
                val recipes = ingredients.flatMap { ing ->
                    val found = runCatching { byIngredient(ing.name) }.getOrElse { failures.incrementAndGet(); emptyList() }
                    if (ing.dessertsOnly && dessertIds.isNotEmpty()) found.filter { it.id in dessertIds } else found
                }.distinctBy { it.id }.take(perProduct)
                ProductRecipes(product, recipes)
            }
        }.awaitAll().filter { it.recipes.isNotEmpty() }
        if (groups.isEmpty() && failures.get() > 0) {
            throw ApiException(0, "No se pudo conectar con TheMealDB. Revisa tu conexión a internet.")
        }
        // Una sola traducción para todos los nombres.
        val names = translateNames(groups.flatMap { it.recipes }.distinctBy { it.id }).associateBy { it.id }
        groups.map { g -> g.copy(recipes = g.recipes.map { names[it.id] ?: it }) }
    }

    suspend fun detail(id: String): WorldRecipeDetail {
        mutex.withLock { detailCache[id] }?.let { return it }
        val meal = client.llamar { receta(id) }.meals?.firstOrNull()
            ?: throw ApiException(404, "Esta receta ya no está disponible en TheMealDB.")
        val original = toDetail(meal) ?: throw ApiException(0, "La receta llegó incompleta desde TheMealDB.")
        val texts = listOf(conContexto(original.name)) + original.ingredients + original.steps
        val es = translator.toSpanish(texts)
        val result = if (es == null || es.size != texts.size) original else {
            val nIng = original.ingredients.size
            val name = sinContexto(es[0])
            original.copy(
                name = name,
                originalName = original.name.takeIf { !it.equals(name, ignoreCase = true) },
                ingredients = es.subList(1, 1 + nIng),
                steps = es.subList(1 + nIng, es.size),
                translated = true,
            )
        }
        mutex.withLock { detailCache[id] = result }
        return result
    }

    private suspend fun rawDesserts(): List<WorldRecipe> {
        mutex.withLock { dessertCache }?.let { return it }
        val list = client.llamar { porCategoria(CATEGORY) }.meals.orEmpty().mapNotNull(::toRecipe)
        mutex.withLock { dessertCache = list }
        return list
    }

    private suspend fun byIngredient(name: String): List<WorldRecipe> {
        mutex.withLock { byIngredientCache[name] }?.let { return it }
        val list = client.llamar { porIngrediente(name.replace(' ', '_')) }.meals.orEmpty().mapNotNull(::toRecipe)
        mutex.withLock { byIngredientCache[name] = list }
        return list
    }

    /** Traduce los nombres que aún no están en caché; si no se puede, deja el original. */
    private suspend fun translateNames(recipes: List<WorldRecipe>): List<WorldRecipe> {
        val pending = mutex.withLock { recipes.map { it.name }.distinct().filter { it !in nameCache } }
        if (pending.isNotEmpty()) {
            translator.toSpanish(pending.map(::conContexto))?.takeIf { it.size == pending.size }?.let { es ->
                mutex.withLock { pending.zip(es).forEach { (en, t) -> nameCache[en] = sinContexto(t) } }
            }
        }
        return mutex.withLock {
            recipes.map { r ->
                nameCache[r.name]?.let { es -> r.copy(name = es, originalName = r.name.takeIf { !it.equals(es, ignoreCase = true) }) } ?: r
            }
        }
    }

    companion object {
        const val CATEGORY = "Dessert"

        // Un nombre suelto se traduce mal ("Blackberry Fool" → "Tonto"): se le da contexto de receta
        // y después se quita. Si el traductor no respeta los dos puntos, se usa el texto completo.
        private const val CONTEXTO = "Dessert recipe: "
        internal fun conContexto(nombre: String) = CONTEXTO + nombre
        internal fun sinContexto(traducido: String): String =
            traducido.substringAfter(':', traducido).trim().ifEmpty { traducido.trim() }

        fun toRecipe(m: Map<String, String?>): WorldRecipe? {
            val id = m["idMeal"]?.takeIf(String::isNotBlank) ?: return null
            val name = m["strMeal"]?.trim()?.takeIf(String::isNotBlank) ?: return null
            return WorldRecipe(id, name, m["strMealThumb"]?.takeIf(String::isNotBlank))
        }

        fun toDetail(m: Map<String, String?>): WorldRecipeDetail? {
            val base = toRecipe(m) ?: return null
            val pairs = (1..20).mapNotNull { i ->
                val name = m["strIngredient$i"]?.trim().orEmpty()
                val measure = m["strMeasure$i"]?.trim().orEmpty()
                if (name.isEmpty()) null else name to (if (measure.isEmpty()) name else "$measure $name")
            }
            val steps = m["strInstructions"].orEmpty()
                .split(Regex("\\r?\\n"))
                .map { it.trim() }
                // Algunas recetas numeran los pasos en líneas sueltas ("STEP 1", "1."): se omiten.
                .filter { it.isNotEmpty() && !it.matches(Regex("(?i)(step\\s*)?\\d+[.)]?")) }
            return WorldRecipeDetail(
                id = base.id,
                name = base.name,
                imageUrl = base.imageUrl,
                category = m["strCategory"]?.takeIf(String::isNotBlank),
                area = m["strArea"]?.takeIf(String::isNotBlank),
                ingredients = pairs.map { it.second },
                ingredientNames = pairs.map { it.first },
                steps = steps,
                youtubeUrl = m["strYoutube"]?.takeIf { it.startsWith("https://") },
                sourceUrl = m["strSource"]?.takeIf { it.startsWith("https://") },
            )
        }
    }
}
