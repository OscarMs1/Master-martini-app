package cl.duoc.mastermartini.data.remote

import cl.duoc.mastermartini.data.model.Product
import cl.duoc.mastermartini.data.repository.WorldRecipeRepository
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** API externa TheMealDB simulada con MockWebServer (sin internet). */
class WorldRecipeRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repo: WorldRecipeRepository

    @Before
    fun setUp() {
        server.start()
        repo = WorldRecipeRepository(MealDbClient(server.url("/").toString()))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun json(body: String, code: Int = 200) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    @Test
    fun listaPostresOrdenadosYLosGuardaEnMemoria() = runBlocking {
        server.enqueue(json("""{"meals":[
            {"strMeal":"Treacle Tart","strMealThumb":"https://img/t.jpg","idMeal":"52892"},
            {"strMeal":"Apple Frangipan Tart","strMealThumb":"https://img/a.jpg","idMeal":"52768"},
            {"strMeal":"","idMeal":"1"}]}"""))

        val first = repo.desserts()
        val second = repo.desserts()

        assertEquals(listOf("Apple Frangipan Tart", "Treacle Tart"), first.map { it.name })
        assertEquals(first, second)
        assertEquals(1, server.requestCount)
        assertEquals("/filter.php?c=Dessert", server.takeRequest().path)
    }

    @Test
    fun armaIngredientesYPasosDelDetalle() = runBlocking {
        server.enqueue(json("""{"meals":[{"idMeal":"52768","strMeal":"Apple Frangipan Tart","strArea":"British",
            "strCategory":"Dessert","strMealThumb":"https://img/a.jpg",
            "strInstructions":"STEP 1\r\nPreheat the oven.\r\n\r\nSTEP 2\r\nBake for 20 minutes.",
            "strIngredient1":"digestive biscuits","strMeasure1":"175g","strIngredient2":"Butter","strMeasure2":" ",
            "strIngredient3":"","strMeasure3":"","strIngredient4":null,"strMeasure4":null,
            "strYoutube":"https://www.youtube.com/watch?v=rp8Slv4INLk","strSource":""}]}"""))

        val r = repo.detail("52768")

        assertEquals("/lookup.php?i=52768", server.takeRequest().path)
        assertEquals(listOf("175g digestive biscuits", "Butter"), r.ingredients)
        assertEquals(listOf("digestive biscuits", "Butter"), r.ingredientNames)
        assertEquals(listOf("Preheat the oven.", "Bake for 20 minutes."), r.steps)
        assertEquals("British", r.area)
        assertEquals("https://www.youtube.com/watch?v=rp8Slv4INLk", r.youtubeUrl)
        assertNull(r.sourceUrl)
    }

    @Test
    fun traduceAlEspanolYSiFallaMuestraElOriginal() = runBlocking {
        val traducido = WorldRecipeRepository(
            MealDbClient(server.url("/").toString()),
            // Traductor falso: respeta el contexto "Dessert recipe:" como lo haría ML Kit.
            RecipeTranslator { textos ->
                textos.map { if (it.startsWith("Dessert recipe: ")) "Receta de postre: ES:" + it.removePrefix("Dessert recipe: ") else "ES:$it" }
            },
        )
        val receta = """{"meals":[{"idMeal":"1","strMeal":"Lemon tart","strIngredient1":"Lemon","strMeasure1":"2",
            "strInstructions":"Mix.
Bake."}]}"""
        server.enqueue(json(receta))
        val r = traducido.detail("1")
        assertEquals("ES:Lemon tart", r.name)
        assertEquals(listOf("ES:2 Lemon"), r.ingredients)
        assertEquals(listOf("ES:Mix.", "ES:Bake."), r.steps)
        assertEquals(listOf("Lemon"), r.ingredientNames)
        assertTrue(r.translated)
        assertEquals("Lemon tart", r.originalName)

        server.enqueue(json(receta))
        val original = repo.detail("1")
        assertEquals("Lemon tart", original.name)
        assertFalse(original.translated)
    }

    @Test
    fun recomiendaRecetasSegunLosProductosDelCatalogo() = runBlocking {
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest) = when (request.path) {
                "/filter.php?c=Dessert" -> json("""{"meals":[{"idMeal":"10","strMeal":"Choc Pot"},{"idMeal":"20","strMeal":"Lemon Pie"}]}""")
                "/filter.php?i=Dark_Chocolate" -> json("""{"meals":[{"idMeal":"10","strMeal":"Choc Pot"}]}""")
                "/filter.php?i=Lemon" -> json("""{"meals":[{"idMeal":"20","strMeal":"Lemon Pie"},{"idMeal":"30","strMeal":"Lemon Chicken"}]}""")
                else -> json("""{"meals":null}""")
            }
        }
        val catalogo = listOf(
            Product("3", "Cobertura de chocolate", "panaderia", listOf("1 kg"), "", stock = 5),
            Product("15", "Crema de limón", "panaderia", listOf("1 kg"), "", stock = 5),
            Product("9", "Bebida vegetal de soya", "retail", listOf("1 L"), "", stock = 5),
            Product("4", "Base para gelato", "gelateria", listOf("1 kg"), "", stock = 0),
        )

        val grupos = repo.forProducts(catalogo)

        assertEquals(listOf("Cobertura de chocolate", "Crema de limón"), grupos.map { it.product.name })
        assertEquals(listOf("Choc Pot"), grupos[0].recipes.map { it.name })
        // "Lemon" es muy común: solo se recomiendan postres (no "Lemon Chicken").
        assertEquals(listOf("Lemon Pie"), grupos[1].recipes.map { it.name })
    }

    @Test
    fun recetaInexistenteOServicioCaidoDaUnMensajeClaro() = runBlocking {
        server.enqueue(json("""{"meals":null}"""))
        server.enqueue(json("error", 503))
        try { repo.detail("0"); fail() } catch (e: ApiException) { assertEquals(404, e.status) }
        try { repo.desserts(); fail() } catch (e: ApiException) {
            assertEquals("El servicio de recetas externo no respondió (503). Inténtalo más tarde.", e.message)
        }
    }
}
