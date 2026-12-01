package cl.duoc.mastermartini.data.repository

import cl.duoc.mastermartini.data.model.Advisory
import cl.duoc.mastermartini.data.remote.ApiClient
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.remote.AsesoriaBody
import cl.duoc.mastermartini.data.remote.ContenidoBody
import cl.duoc.mastermartini.data.remote.ContenidoDto
import cl.duoc.mastermartini.data.remote.EstadoPedidoBody
import cl.duoc.mastermartini.data.remote.EstadoSolicitudBody
import cl.duoc.mastermartini.data.remote.PedidoDto
import cl.duoc.mastermartini.data.remote.PedidoLineaDto
import cl.duoc.mastermartini.data.remote.SolicitudDto
import cl.duoc.mastermartini.domain.AdvisoryStatus
import cl.duoc.mastermartini.domain.OrderStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant

/** Estado de carga de una sección del panel de administración. */
data class AdminStatus(val loading: Boolean = false, val error: String? = null)

// ===================== Pedidos =====================

/** Pedido visto por la administración (GET /api/v1/admin/pedidos). */
data class AdminOrder(
    val id: Long,
    val createdAt: Long,
    val customer: String,
    val email: String,
    val phone: String,
    val region: String,
    val comuna: String,
    val address: String,
    /** "domicilio" o "retiro" */
    val delivery: String?,
    /** Resultado del pago simulado: APROBADO o RECHAZADO. */
    val payment: String,
    val status: OrderStatus?,
    val subtotal: Long,
    val discount: Long,
    val shipping: Long,
    val total: Long,
    val lines: List<PedidoLineaDto>,
) {
    val code: String get() = "PED-%04d".format(id)
    val statusLabel: String get() = OrderStatus.labelFor(status?.name, payment)
    val nextStatuses: List<OrderStatus> get() = OrderStatus.nextFor(status, delivery)

    /** Texto donde se busca: código, cliente, correo, comuna y productos. */
    fun matches(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return listOf(code, id.toString(), customer, email, comuna, phone).any { it.lowercase().contains(q) } ||
            lines.any { it.nombre.lowercase().contains(q) }
    }

    companion object {
        fun from(p: PedidoDto) = AdminOrder(
            id = p.id,
            createdAt = runCatching { Instant.parse(p.fecha).toEpochMilli() }.getOrDefault(0),
            customer = p.nombre.orEmpty(),
            email = p.email.orEmpty(),
            phone = p.telefono.orEmpty(),
            region = p.region.orEmpty(),
            comuna = p.comuna.orEmpty(),
            address = p.direccion.orEmpty(),
            delivery = p.entrega,
            payment = p.estado,
            status = OrderStatus.from(p.estadoPedido),
            subtotal = p.subtotal,
            discount = p.descuento,
            shipping = p.despacho,
            total = p.total,
            lines = p.lineas.orEmpty(),
        )
    }
}

/** Pedidos de todos los clientes y cambio de su estado de seguimiento (solo ADMINISTRADOR). */
class AdminOrderRepository(private val client: ApiClient) {
    private val _orders = MutableStateFlow<List<AdminOrder>>(emptyList())
    val orders: StateFlow<List<AdminOrder>> = _orders.asStateFlow()

    private val _status = MutableStateFlow(AdminStatus())
    val status: StateFlow<AdminStatus> = _status.asStateFlow()

    suspend fun refresh() {
        _status.value = _status.value.copy(loading = true)
        try {
            _orders.value = client.llamar { adminPedidos() }.map(AdminOrder::from).sortedByDescending { it.createdAt }
            _status.value = AdminStatus()
        } catch (e: ApiException) {
            _status.value = AdminStatus(error = e.message)
        }
    }

    /**
     * PATCH /api/v1/admin/pedidos/{id}/estado. Lanza [ApiException]; con 409 (transición inválida,
     * por ejemplo si otro administrador ya lo cambió) se recarga la lista para mostrar el estado real.
     */
    suspend fun changeStatus(order: AdminOrder, status: OrderStatus): AdminOrder {
        try {
            val updated = AdminOrder.from(client.llamar { cambiarEstadoPedido(order.id, EstadoPedidoBody(status.name)) })
            _orders.update { list -> list.map { if (it.id == updated.id) updated else it } }
            return updated
        } catch (e: ApiException) {
            if (e.status == 409) refresh()
            throw e
        }
    }
}

// ===================== Contenido de "Aprende" =====================

/** Contenidos (publicados y borradores) y subida de imágenes y videos (solo ADMINISTRADOR). */
class AdminContentRepository(
    private val client: ApiClient,
    /** Caché pública: se actualiza después de cada cambio para que Aprende lo muestre al tiro. */
    private val publicContent: ContentRepository? = null,
) {
    private val _items = MutableStateFlow<List<ContenidoDto>>(emptyList())
    val items: StateFlow<List<ContenidoDto>> = _items.asStateFlow()

    private val _status = MutableStateFlow(AdminStatus())
    val status: StateFlow<AdminStatus> = _status.asStateFlow()

    suspend fun refresh() {
        _status.value = _status.value.copy(loading = true)
        try {
            _items.value = client.llamar { adminContenidos() }
            _status.value = AdminStatus()
        } catch (e: ApiException) {
            _status.value = AdminStatus(error = e.message)
        }
    }

    fun item(id: Long): ContenidoDto? = _items.value.firstOrNull { it.id == id }

    /** Crea (id null) o actualiza un contenido. Lanza [ApiException] con los errores por campo. */
    suspend fun save(id: Long?, body: ContenidoBody): ContenidoDto {
        val saved = if (id == null) client.llamar { crearContenido(body) } else client.llamar { editarContenido(id, body) }
        _items.update { list -> if (list.any { it.id == saved.id }) list.map { if (it.id == saved.id) saved else it } else listOf(saved) + list }
        publicContent?.refresh()
        return saved
    }

    /** Publica o despublica reenviando el mismo contenido con otro valor de `publicado`. */
    suspend fun setPublished(item: ContenidoDto, published: Boolean): ContenidoDto =
        save(item.id, item.toBody().copy(publicado = published))

    suspend fun delete(id: Long) {
        client.llamar { eliminarContenido(id) }
        _items.update { list -> list.filterNot { it.id == id } }
        publicContent?.refresh()
    }

    /** POST /api/v1/admin/imagenes (la misma subida que usan los productos). Devuelve la ruta guardada. */
    suspend fun uploadImage(jpeg: ByteArray): String {
        val part = MultipartBody.Part.createFormData("archivo", "contenido.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
        return client.llamar { subirImagen(part) }.url
    }

    /**
     * POST /api/v1/admin/videos/archivo (multipart "archivo", mp4 o webm, máximo 60 MB).
     * [body] se lee en streaming desde el archivo elegido, sin cargarlo entero en memoria.
     */
    suspend fun uploadVideo(fileName: String, body: RequestBody): String {
        val length = runCatching { body.contentLength() }.getOrDefault(-1)
        if (length > MAX_VIDEO_BYTES) throw ApiException(413, "El video supera los 60 MB. Elige uno más corto.")
        val part = MultipartBody.Part.createFormData("archivo", fileName, body)
        return client.llamarSubida { subirVideo(part) }.url
    }

    companion object {
        const val MAX_VIDEO_BYTES = 60L * 1024 * 1024
    }
}

/** El mismo contenido listo para reenviarlo con PUT. */
fun ContenidoDto.toBody() = ContenidoBody(
    slug = slug,
    tipo = tipo,
    titulo = titulo,
    categoria = categoria,
    duracion = duracion.orEmpty(),
    dificultad = dificultad ?: "FACIL",
    descripcion = descripcion.orEmpty(),
    pasos = pasos.orEmpty(),
    ingredientes = ingredientes.orEmpty(),
    productosIds = productosIds.orEmpty(),
    imagenUrl = imagenUrl,
    videoUrl = videoUrl,
    fuenteUrl = fuenteUrl,
    autor = autor ?: "Contenido académico",
    nuevo = nuevo == true,
    publicado = publicado != false,
)

// ===================== Asesorías =====================

/** Solicitud de asesoría vista por la administración. */
data class AdminAdvisoryRequest(
    val id: Long,
    val advisoryId: Long,
    val advisoryTitle: String,
    val name: String,
    val email: String,
    val phone: String,
    val preferredDate: String,
    val slot: String?,
    val modality: String?,
    val message: String,
    val status: AdvisoryStatus?,
    val note: String?,
    val createdAt: Long,
) {
    val dateLabel: String get() = ReservationRepository.advisoryDateLabel(preferredDate, slot)
    val nextStatuses: List<AdvisoryStatus> get() = status?.next.orEmpty()

    companion object {
        fun from(s: SolicitudDto) = AdminAdvisoryRequest(
            id = s.id,
            advisoryId = s.asesoriaId,
            advisoryTitle = s.asesoriaTitulo ?: "Asesoría",
            name = s.nombre.orEmpty(),
            email = s.email.orEmpty(),
            phone = s.telefono.orEmpty(),
            preferredDate = s.fechaPreferida.orEmpty(),
            slot = s.horario,
            modality = s.modalidad,
            message = s.mensaje.orEmpty(),
            status = AdvisoryStatus.from(s.estado),
            note = s.notaAdmin?.takeIf { it.isNotBlank() },
            createdAt = s.creado?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0,
        )
    }
}

/** Datos del formulario de oferta de asesoría. */
data class AdvisoryDraft(
    val title: String,
    val description: String,
    val modality: String,
    val durationMinutes: Int,
    val active: Boolean,
)

/** Ofertas de asesoría (CRUD) y bandeja de solicitudes (solo ADMINISTRADOR). */
class AdminAdvisoryRepository(
    private val client: ApiClient,
    private val publicContent: ContentRepository? = null,
) {
    private val _offers = MutableStateFlow<List<Advisory>>(emptyList())
    val offers: StateFlow<List<Advisory>> = _offers.asStateFlow()

    private val _requests = MutableStateFlow<List<AdminAdvisoryRequest>>(emptyList())
    val requests: StateFlow<List<AdminAdvisoryRequest>> = _requests.asStateFlow()

    private val _status = MutableStateFlow(AdminStatus())
    val status: StateFlow<AdminStatus> = _status.asStateFlow()

    /** Ofertas y todas las solicitudes (el filtro por estado se aplica en la pantalla). */
    suspend fun refresh() {
        _status.value = _status.value.copy(loading = true)
        try {
            _offers.value = client.llamar { adminAsesorias() }.map { it.toAdvisory() }
            _requests.value = client.llamar { adminSolicitudes() }.map(AdminAdvisoryRequest::from).sortedByDescending { it.createdAt }
            _status.value = AdminStatus()
        } catch (e: ApiException) {
            _status.value = AdminStatus(error = e.message)
        }
    }

    suspend fun saveOffer(id: Long?, draft: AdvisoryDraft) {
        val body = AsesoriaBody(draft.title.trim(), draft.description.trim(), draft.modality, draft.durationMinutes, draft.active)
        val saved = (if (id == null) client.llamar { crearAsesoria(body) } else client.llamar { editarAsesoria(id, body) }).toAdvisory()
        _offers.update { list -> if (list.any { it.id == saved.id }) list.map { if (it.id == saved.id) saved else it } else list + saved }
        publicContent?.refresh()
    }

    /** Si la asesoría tiene solicitudes, el backend la desactiva en vez de borrarla: se recarga la lista. */
    suspend fun deleteOffer(id: Long) {
        client.llamar { eliminarAsesoria(id) }
        _offers.value = runCatching { client.llamar { adminAsesorias() }.map { it.toAdvisory() } }
            .getOrElse { _offers.value.filterNot { it.id == id } }
        publicContent?.refresh()
    }

    /** PATCH de la solicitud. Con 409 (transición inválida) se recarga la bandeja y se relanza el error. */
    suspend fun changeRequestStatus(request: AdminAdvisoryRequest, status: AdvisoryStatus, note: String?): AdminAdvisoryRequest {
        try {
            val updated = AdminAdvisoryRequest.from(
                client.llamar { cambiarEstadoSolicitud(request.id, EstadoSolicitudBody(status.name, note?.trim()?.ifBlank { null })) }
            )
            _requests.update { list -> list.map { if (it.id == updated.id) updated else it } }
            return updated
        } catch (e: ApiException) {
            if (e.status == 409) refresh()
            throw e
        }
    }
}
