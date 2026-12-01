package cl.duoc.mastermartini.data.remote

import cl.duoc.mastermartini.data.repository.AssistantRepository
import cl.duoc.mastermartini.data.repository.ChatMessage
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class AssistantRepositoryTest {
    private val server = MockWebServer()
    private lateinit var repo: AssistantRepository

    @Before
    fun setUp() {
        server.start()
        repo = AssistantRepository(ApiClient(server.url("/").toString(), MemoryTokenStorage()))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun json(body: String, code: Int = 200) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    @Test
    fun enviaLaConversacionYGuardaLaRespuesta() = runBlocking {
        server.enqueue(json("""{"respuesta":"Tenemos cobertura de chocolate en /ofertas."}"""))

        val answer = repo.ask("  ¿Qué ofertas hay?  ")

        assertEquals("Tenemos cobertura de chocolate en /ofertas.", answer)
        val req = server.takeRequest()
        assertEquals("/api/v1/asistente", req.path)
        val body = req.body.readUtf8()
        assertTrue(body.contains(""""rol":"user","texto":"¿Qué ofertas hay?""""))
        assertEquals(3, repo.conversation.value.size) // saludo + pregunta + respuesta
    }

    @Test
    fun siFallaQuitaLaPreguntaYExplicaElError() = runBlocking {
        server.enqueue(json("""{"message":"El asistente aún no está configurado."}""", 503))
        try {
            repo.ask("Hola")
            fail("Debía lanzar ApiException")
        } catch (e: ApiException) {
            assertEquals(503, e.status)
            assertTrue(e.message.contains("no está disponible"))
        }
        assertEquals(listOf(AssistantRepository.GREETING), repo.conversation.value)
    }

    @Test
    fun soloEnviaLosUltimos12Mensajes() {
        val history = (1..20).map { ChatMessage(fromUser = it % 2 == 1, text = "m$it") }
        val body = AssistantRepository.bodyFor(history)
        assertEquals(12, body.mensajes.size)
        assertEquals("m9", body.mensajes.first().texto)
        assertEquals("user", body.mensajes.first().rol)
    }
}
