package cl.duoc.mastermartini

import cl.duoc.mastermartini.data.model.Product
import cl.duoc.mastermartini.domain.ProductRecipeLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductRecipeLinksTest {
    private fun p(id: String, name: String) = Product(id, name, "panaderia", listOf("1 kg"), "", stock = 3)

    @Test
    fun relacionaProductosConIngredientesSinImportarTildes() {
        assertEquals(listOf("Dark Chocolate", "Milk Chocolate", "Cocoa"), ProductRecipeLinks.ingredientsFor("Cobertura de chocolate").map { it.name })
        assertEquals(listOf("Lemon", "Lemons"), ProductRecipeLinks.ingredientsFor("CREMA DE LIMÓN").map { it.name })
        assertTrue(ProductRecipeLinks.ingredientsFor("Bebida vegetal de soya").isEmpty())
    }

    @Test
    fun sugiereLosProductosQueSirvenParaUnaReceta() {
        val catalogo = listOf(p("1", "Margarina para hojaldre"), p("2", "Crema para batir"), p("3", "Pasta de avellana"))
        val sirven = ProductRecipeLinks.productsFor(listOf("puff pastry", "Sugar", "Double Cream"), catalogo)
        assertEquals(listOf("1", "2"), sirven.map { it.id })
    }
}
