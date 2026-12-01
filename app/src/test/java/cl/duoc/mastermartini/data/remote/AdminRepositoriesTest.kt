package cl.duoc.mastermartini.data.remote

import cl.duoc.mastermartini.data.repository.AdminAdvisoryRepository
import cl.duoc.mastermartini.data.repository.AdminContentRepository
import cl.duoc.mastermartini.data.repository.AdminOrder
import cl.duoc.mastermartini.data.repository.AdminOrderRepository
import cl.duoc.mastermartini.data.repository.AdvisoryDraft
import cl.duoc.mastermartini.domain.AdvisoryStatus
import cl.duoc.mastermartini.domain.OrderStatus
import cl.duoc.mastermartini.ui.screens.admin.OrderFilter
import cl.duoc.mastermartini.ui.screens.admin.filterOrders
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** Panel de administración: pedidos, contenidos y asesorías contra un backend simulado. */
class AdminRepositoriesTest {
    private val server = MockWebServer()
    private lateinit var client: ApiClient

    @Before
    fun setUp() {
        server.start()
        client = ApiClient(server.url("/").toString(), MemoryTokenStorage())
    }

    @After
    fun tearDown() = server.shutdown()

    private fun json(body: String, code: Int = 200) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    private fun pedido(id: Long, estadoPedido: String?, pago: String = "APROBADO", entrega: String = "domicilio", fecha: String = "2026-12-01T12:00:00Z") =
        """{"id":$id,"fecha":"$fecha","nombre":"Ana Pérez","email":"ana@correo.cl","telefono":"+56912345678","comuna":"Santiago",
           "direccion":"Calle 123","entrega":"$entrega","estado":"$pago","estadoPedido":${estadoPedido?.let { "\"$it\"" } ?: "null"},
           "subtotal":10000,"descuento":0,"despacho":3990,"total":13990,"lineas":[{"productoId":3,"nombre":"Cobertura","cantidad":2,"precioUnitario":5000}]}"""

    // ----- Pedidos -----

    @Test
    fun pedidosSeOrdenanYCambianDeEstado() = runBlocking {
        val repo = AdminOrderRepository(client)
        server.enqueue(json("[${pedido(1, "RECIBIDO", fecha = "2026-11-30T10:00:00Z")},${pedido(2, null, pago = "RECHAZADO")}]"))
        repo.refresh()
        assertEquals(listOf(2L, 1L), repo.orders.value.map { it.id }) // más recientes primero
        assertEquals("Pago rechazado", repo.orders.value.first().statusLabel)
        assertEquals("/api/v1/admin/pedidos", server.takeRequest().path)

        server.enqueue(json(pedido(1, "EN_PREPARACION", fecha = "2026-11-30T10:00:00Z")))
        val updated = repo.changeStatus(repo.orders.value.first { it.id == 1L }, OrderStatus.EN_PREPARACION)

        assertEquals(OrderStatus.EN_PREPARACION, updated.status)
        val patch = server.takeRequest()
        assertEquals("PATCH", patch.method)
        assertEquals("/api/v1/admin/pedidos/1/estado", patch.path)
        assertEquals("""{"estado":"EN_PREPARACION"}""", patch.body.readUtf8())
        assertEquals(OrderStatus.EN_PREPARACION, repo.orders.value.first { it.id == 1L }.status)
    }

    @Test
    fun transicionInvalidaDa409YRecargaLaLista() = runBlocking {
        val repo = AdminOrderRepository(client)
        server.enqueue(json("[${pedido(1, "RECIBIDO")}]"))
        repo.refresh()
        server.enqueue(json("""{"message":"El pedido ya fue entregado"}""", 409))
        server.enqueue(json("[${pedido(1, "ENTREGADO")}]"))

        try {
            repo.changeStatus(repo.orders.value.first(), OrderStatus.CANCELADO)
            fail("Debía lanzar ApiException")
        } catch (e: ApiException) {
            assertEquals(409, e.status)
            assertEquals("El pedido ya fue entregado", e.message)
        }
        assertEquals(OrderStatus.ENTREGADO, repo.orders.value.first().status)
    }

    @Test
    fun filtroYBusquedaDePedidos() {
        val orders = listOf(
            AdminOrder.from(gson(pedido(1, "RECIBIDO"))),
            AdminOrder.from(gson(pedido(2, null, pago = "RECHAZADO"))),
            AdminOrder.from(gson(pedido(3, "ENTREGADO", entrega = "retiro"))).copy(customer = "Bruno Díaz", comuna = "Ñuñoa"),
        )
        assertEquals(listOf(1L), filterOrders(orders, OrderFilter.RECIBIDO, "").map { it.id })
        assertEquals(listOf(2L), filterOrders(orders, OrderFilter.RECHAZADO, "").map { it.id })
        assertEquals(listOf(3L), filterOrders(orders, OrderFilter.TODOS, "ñuñoa").map { it.id })
        assertEquals(listOf(2L), filterOrders(orders, OrderFilter.TODOS, "PED-0002").map { it.id })
        assertEquals(3, filterOrders(orders, OrderFilter.TODOS, "cobertura").size)
    }

    private fun gson(body: String): PedidoDto = com.google.gson.Gson().fromJson(body, PedidoDto::class.java)

    // ----- Contenidos -----

    @Test
    fun creaContenidoYPublicaDespublica() = runBlocking {
        val repo = AdminContentRepository(client)
        val body = ContenidoBody(
            slug = null, tipo = "RECETA", titulo = "Kuchen de manzana", categoria = "Pastelería", duracion = "1 h",
            dificultad = "FACIL", descripcion = "Receta de prueba", pasos = listOf("Mezclar"), ingredientes = listOf("Harina"),
            productosIds = listOf(3), imagenUrl = null, videoUrl = null, fuenteUrl = null, autor = "Chef", nuevo = true, publicado = false,
        )
        server.enqueue(json("""{"id":20,"slug":"kuchen-de-manzana","tipo":"RECETA","titulo":"Kuchen de manzana","categoria":"Pastelería","descripcion":"Receta de prueba","pasos":["Mezclar"],"productosIds":[3],"publicado":false}""", 201))

        val saved = repo.save(null, body)

        assertEquals("kuchen-de-manzana", saved.slug)
        val post = server.takeRequest()
        assertEquals("POST", post.method)
        assertEquals("/api/v1/admin/contenidos", post.path)
        val sent = post.body.readUtf8()
        assertTrue(sent.contains(""""productosIds":[3]""") && sent.contains(""""publicado":false"""))

        server.enqueue(json("""{"id":20,"slug":"kuchen-de-manzana","tipo":"RECETA","titulo":"Kuchen de manzana","categoria":"Pastelería","descripcion":"Receta de prueba","pasos":["Mezclar"],"publicado":true}"""))
        repo.setPublished(saved, true)
        val put = server.takeRequest()
        assertEquals("PUT", put.method)
        assertEquals("/api/v1/admin/contenidos/20", put.path)
        assertTrue(put.body.readUtf8().contains(""""publicado":true"""))
        assertEquals(true, repo.items.value.single().publicado)
    }

    @Test
    fun subeVideoComoMultipartArchivo() = runBlocking {
        val repo = AdminContentRepository(client)
        server.enqueue(json("""{"url":"/api/v1/videos/abc.mp4"}"""))

        val url = repo.uploadVideo("clase.mp4", ByteArray(1024).toRequestBody("video/mp4".toMediaType()))

        assertEquals("/api/v1/videos/abc.mp4", url)
        val req = server.takeRequest()
        assertEquals("/api/v1/admin/videos/archivo", req.path)
        assertTrue(req.getHeader("Content-Type")!!.startsWith("multipart/form-data"))
        assertTrue(req.body.readUtf8().contains("""name="archivo"; filename="clase.mp4""""))
    }

    @Test
    fun rechazaVideosDeMasDe60MbSinEnviarlos() = runBlocking {
        val repo = AdminContentRepository(client)
        val enorme = object : okhttp3.RequestBody() {
            override fun contentType() = "video/mp4".toMediaType()
            override fun contentLength() = AdminContentRepository.MAX_VIDEO_BYTES + 1
            override fun writeTo(sink: okio.BufferedSink) = fail("No debía enviarse")
        }
        try {
            repo.uploadVideo("grande.mp4", enorme)
            fail("Debía lanzar ApiException")
        } catch (e: ApiException) {
            assertEquals(413, e.status)
        }
        assertEquals(0, server.requestCount)
    }

    // ----- Asesorías -----

    @Test
    fun bandejaDeSolicitudesConfirmaConNota() = runBlocking {
        val repo = AdminAdvisoryRepository(client)
        server.enqueue(json("""[{"id":1,"titulo":"Asesoría técnica","modalidad":"AMBAS","duracionMinutos":30,"activa":true}]"""))
        server.enqueue(json("""[{"id":10,"asesoriaId":1,"asesoriaTitulo":"Asesoría técnica","nombre":"Ana","estado":"PENDIENTE","fechaPreferida":"2026-12-10","horario":"TARDE"}]"""))
        repo.refresh()
        assertEquals(AdvisoryStatus.PENDIENTE, repo.requests.value.single().status)
        server.takeRequest(); server.takeRequest()

        server.enqueue(json("""{"id":10,"asesoriaId":1,"asesoriaTitulo":"Asesoría técnica","nombre":"Ana","estado":"CONFIRMADA","notaAdmin":"Te llamamos el martes"}"""))
        repo.changeRequestStatus(repo.requests.value.single(), AdvisoryStatus.CONFIRMADA, " Te llamamos el martes ")

        val patch = server.takeRequest()
        assertEquals("PATCH", patch.method)
        assertEquals("/api/v1/admin/asesorias/solicitudes/10", patch.path)
        assertEquals("""{"estado":"CONFIRMADA","notaAdmin":"Te llamamos el martes"}""", patch.body.readUtf8())
        assertEquals(AdvisoryStatus.CONFIRMADA, repo.requests.value.single().status)
        assertEquals(listOf(AdvisoryStatus.REALIZADA, AdvisoryStatus.CANCELADA), repo.requests.value.single().nextStatuses)
    }

    @Test
    fun eliminarAsesoriaConSolicitudesLaDejaInactiva() = runBlocking {
        val repo = AdminAdvisoryRepository(client)
        server.enqueue(json("""{"id":3,"titulo":"Nueva asesoría","descripcion":"Descripción larga","modalidad":"PRESENCIAL","duracionMinutos":45,"activa":true}""", 201))
        repo.saveOffer(null, AdvisoryDraft(" Nueva asesoría ", "Descripción larga", "PRESENCIAL", 45, true))
        val post = server.takeRequest()
        assertEquals("/api/v1/admin/asesorias", post.path)
        assertTrue(post.body.readUtf8().contains(""""titulo":"Nueva asesoría""""))

        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(json("""[{"id":3,"titulo":"Nueva asesoría","modalidad":"PRESENCIAL","duracionMinutos":45,"activa":false}]"""))
        repo.deleteOffer(3)

        assertEquals("DELETE", server.takeRequest().method)
        assertEquals(false, repo.offers.value.single().active)
        assertNull(repo.offers.value.firstOrNull { it.active })
    }
}
