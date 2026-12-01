package cl.duoc.mastermartini.domain

import cl.duoc.mastermartini.data.model.Product
import java.text.Normalizer

/** Ingrediente de TheMealDB (en inglés, como lo nombra la API). */
data class RecipeIngredient(
    val name: String,
    /** Si es un ingrediente muy común (mantequilla, limón), solo se buscan postres. */
    val dessertsOnly: Boolean = false,
)

/**
 * Relaciona los productos del catálogo Master Martini con ingredientes de TheMealDB, para recomendar
 * recetas que se pueden preparar con lo que vende la tienda. La relación se decide por palabras del
 * nombre del producto, así sigue funcionando si el catálogo cambia en el backend.
 */
object ProductRecipeLinks {
    private class Link(val keywords: List<String>, val ingredients: List<RecipeIngredient>)

    private val LINKS = listOf(
        Link(listOf("chocolate", "cacao", "cobertura"), listOf(RecipeIngredient("Dark Chocolate"), RecipeIngredient("Milk Chocolate"), RecipeIngredient("Cocoa"))),
        Link(listOf("crema para batir", "crema para decoracion", "nata", "chantilly"),
            listOf(RecipeIngredient("Double Cream", true), RecipeIngredient("Whipping Cream"), RecipeIngredient("Heavy Cream", true))),
        Link(listOf("crema culinaria"), listOf(RecipeIngredient("Heavy Cream"), RecipeIngredient("Double Cream"))),
        Link(listOf("hojaldre", "margarina", "mantequilla"), listOf(RecipeIngredient("Puff Pastry"), RecipeIngredient("Butter", true))),
        Link(listOf("croissant"), listOf(RecipeIngredient("Puff Pastry"))),
        Link(listOf("gelato", "helado"), listOf(RecipeIngredient("Ice Cream"), RecipeIngredient("Condensed Milk", true))),
        Link(listOf("pistacho"), listOf(RecipeIngredient("Pistachio"))),
        Link(listOf("avellana"), listOf(RecipeIngredient("Hazlenuts"))),
        Link(listOf("frutos rojos", "frutilla", "frambuesa", "arandano"),
            listOf(RecipeIngredient("Raspberries"), RecipeIngredient("Strawberries"), RecipeIngredient("Blueberries"), RecipeIngredient("Raspberry Jam"))),
        Link(listOf("limon"), listOf(RecipeIngredient("Lemon", true), RecipeIngredient("Lemons", true))),
        Link(listOf("sorbete"), listOf(RecipeIngredient("Raspberries"), RecipeIngredient("Lemon", true))),
        Link(listOf("muffin", "bizcocho", "queque"), listOf(RecipeIngredient("Self-raising Flour", true))),
        Link(listOf("panificacion", "mejorante"), listOf(RecipeIngredient("Yeast"))),
        Link(listOf("avena"), listOf(RecipeIngredient("Oats"))),
    )

    /** Ingredientes de TheMealDB que corresponden a un producto (vacío si no hay relación). */
    fun ingredientsFor(productName: String): List<RecipeIngredient> {
        val name = normalize(productName)
        return LINKS.filter { link -> link.keywords.any { it in name } }
            .flatMap { it.ingredients }
            .distinctBy { it.name }
    }

    /** Productos del catálogo que sirven para una receta, según sus ingredientes (en inglés). */
    fun productsFor(recipeIngredients: List<String>, catalog: List<Product>): List<Product> {
        val inRecipe = recipeIngredients.map { normalize(it) }.toSet()
        return catalog.filter { p -> ingredientsFor(p.name).any { normalize(it.name) in inRecipe } }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").trim()
}
