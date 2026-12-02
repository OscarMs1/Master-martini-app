package cl.duoc.mastermartini.data.remote

import cl.duoc.mastermartini.data.model.Difficulty
import cl.duoc.mastermartini.data.model.LearnKind
import cl.duoc.mastermartini.data.repository.ContentRepository
import cl.duoc.mastermartini.data.repository.toLearnItem
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** Contenido de "Aprende" y asesorías desde el backend (simulado con MockWebServer). */
class ContentRepositoryTest {
    private val server = MockWebServer()
    private lateinit var client: ApiClient
    private lateinit var repo: ContentRepository

    @Before
    fun setUp() {
        server.start()
        client = ApiClient(server.url("/").toString(), MemoryTokenStorage())
        repo = ContentRepository(client)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun json(body: String, code: Int = 200) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    /** Las dos descargas van en paralelo: se responde según la ruta. */
    private fun routes(contenidos: MockResponse, asesorias: MockResponse) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.path!!.startsWith("/api/v1/contenidos") -> contenidos
                request.path!!.startsWith("/api/v1/asesorias") -> asesorias
                else -> MockResponse().setResponseCode(404)
            }
        }
    }

    private val CONTENIDOS = """[
        {"id":1,"slug":"v-templado","tipo":"TECNICA","titulo":"Templado de chocolate paso a paso","categoria":"Chocolatería",
         "duracion":"Lectura · 5 min","dificultad":"FACIL","descripcion":"Ficha de lectura","pasos":["a","b"],"ingredientes":[],
         "productosIds":[3,7],"imagenUrl":null,"videoUrl":"/api/v1/videos/templado.mp4","nuevo":true,"publicado":true},
        {"id":2,"slug":"r-kuchen","tipo":"RECETA","titulo":"Torta decorada","categoria":"Pastelería","dificultad":"MEDIO",
         "descripcion":"Montaje","pasos":["x"],"ingredientes":["crema"],"productosIds":[],"imagenUrl":"https://cdn.cl/torta.png"},
        {"id":3,"slug":"c-hoja","tipo":"CURSO","titulo":"Curso: masas de hoja","categoria":"Panadería","dificultad":"AVANZADO",
         "descripcion":"Curso","pasos":["m1","m2","m3"]},
        {"id":4,"slug":"raro","tipo":"PODCAST","titulo":"Tipo desconocido","categoria":"Otro","descripcion":"x"}
    ]"""

    @Test
    fun descargaContenidosYAsesoriasYLosMapea() = runBlocking {
        routes(
            json(CONTENIDOS),
            json("""[{"id":1,"titulo":"Asesoría técnica con un chef","descripcion":"30 min","modalidad":"AMBAS","duracionMinutos":30,"activa":true},
                     {"id":2,"titulo":"Antigua","modalidad":"PRESENCIAL","duracionMinutos":45,"activa":false}]"""),
        )

        repo.refresh()

        val items = repo.learnItems.value
        assertEquals(listOf("v-templado", "r-kuchen", "c-hoja"), items.map { it.id }) // el tipo desconocido se omite
        val templado = repo.learnItem("v-templado")!!
        assertEquals(LearnKind.VIDEO, templado.kind)
        assertEquals(listOf("3", "7"), templado.productIds)
        assertEquals(server.url("/").toString() + "api/v1/videos/templado.mp4", templado.videoUrl)
        assertEquals(Difficulty.HARD, repo.learnItem("c-hoja")!!.difficulty)
        assertEquals("3 módulos", repo.learnItem("c-hoja")!!.duration)
        // Solo asesorías activas, con su id de servicio.
        assertEquals(listOf(1L), repo.advisories.value.map { it.id })
        assertNotNull(repo.advisory("asesoria-1"))
        assertNull(repo.advisory("asesoria-2"))
        assertTrue(repo.status.value.loaded)
        assertNull(repo.status.value.error)
    }

    @Test
    fun sinConexionMuestraElErrorYNoInventaDatos() = runBlocking {
        server.shutdown() // nadie escucha: equivale a no tener conexión

        repo.refresh()

        assertTrue(repo.learnItems.value.isEmpty())
        assertTrue(repo.advisories.value.isEmpty())
        assertFalse(repo.status.value.loaded)
        assertTrue(repo.status.value.error!!.contains("No se pudo conectar"))
    }

    @Test
    fun siFallaUnaPeticionConservaLoQueYaHabia() = runBlocking {
        routes(json(CONTENIDOS), json("[]"))
        repo.refresh()
        routes(json("""{"message":"Servicio no disponible"}""", 503), json("[]"))

        repo.refresh()

        assertEquals(3, repo.learnItems.value.size)
        assertEquals("Servicio no disponible", repo.status.value.error)
    }

    @Test
    fun buscaPorSlugEnElBackendSiNoEstaEnMemoria() = runBlocking {
        server.enqueue(json("""{"id":9,"slug":"r-nueva","tipo":"RECETA","titulo":"Nueva","categoria":"Galletas","descripcion":"Receta nueva","pasos":["uno"]}"""))

        val item = repo.item("r-nueva")

        assertEquals("r-nueva", item.id)
        assertEquals("/api/v1/contenidos/r-nueva", server.takeRequest().path)
    }

    @Test
    fun contenidoNoPublicadoDa404() = runBlocking {
        server.enqueue(json("""{"message":"Contenido no encontrado"}""", 404))
        try {
            repo.item("borrador")
            fail("Debía lanzar ApiException")
        } catch (e: ApiException) {
            assertEquals(404, e.status)
        }
    }

    @Test
    fun mapeoUsaElSlugComoIdYValoresPorDefecto() {
        val dto = ContenidoDto(
            id = 5, slug = "", tipo = "RECETA", titulo = "Galletas", categoria = "Galletas",
            imagenUrl = "/api/v1/imagenes/g.png", fuenteUrl = " ", autor = null, publicado = false,
        )
        val item = dto.toLearnItem { "https://api.cl" + it }!!
        assertEquals("5", item.id) // sin slug se usa el id numérico
        assertEquals(5L, item.remoteId)
        assertEquals(Difficulty.EASY, item.difficulty)
        assertEquals("Contenido académico", item.author)
        assertEquals("https://api.cl/api/v1/imagenes/g.png", item.imageUrl)
        assertNull(item.sourceUrl)
        assertFalse(item.published)
        assertTrue(item.steps.isEmpty() && item.ingredients.isEmpty() && item.productIds.isEmpty())
    }

    @Test
    fun cadaTipoDelBackendVaASuPestana() {
        fun kindOf(tipo: String) = ContenidoDto(1, "s", tipo, "Titulo", "Cat").toLearnItem { it }?.kind
        assertEquals(LearnKind.VIDEO, kindOf("TECNICA"))
        assertEquals(LearnKind.RECIPE, kindOf("RECETA"))
        assertEquals(LearnKind.COURSE, kindOf("CURSO"))
        assertNull(kindOf("OTRO"))
    }
}
