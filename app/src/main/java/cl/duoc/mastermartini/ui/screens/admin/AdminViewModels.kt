package cl.duoc.mastermartini.ui.screens.admin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.mastermartini.data.model.Advisory
import cl.duoc.mastermartini.data.model.Difficulty
import cl.duoc.mastermartini.data.model.LearnKind
import cl.duoc.mastermartini.data.model.Product
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.remote.ContenidoBody
import cl.duoc.mastermartini.data.remote.ContenidoDto
import cl.duoc.mastermartini.data.repository.AdminAdvisoryRepository
import cl.duoc.mastermartini.data.repository.AdminAdvisoryRequest
import cl.duoc.mastermartini.data.repository.AdminContentRepository
import cl.duoc.mastermartini.data.repository.AdminOrder
import cl.duoc.mastermartini.data.repository.AdminOrderRepository
import cl.duoc.mastermartini.data.repository.AdvisoryDraft
import cl.duoc.mastermartini.data.repository.ProductRepository
import cl.duoc.mastermartini.data.repository.apiName
import cl.duoc.mastermartini.data.repository.difficultyOf
import cl.duoc.mastermartini.data.repository.learnKindOf
import cl.duoc.mastermartini.domain.AdvisoryModality
import cl.duoc.mastermartini.domain.AdvisoryStatus
import cl.duoc.mastermartini.domain.OrderStatus
import cl.duoc.mastermartini.domain.validation.FieldState
import cl.duoc.mastermartini.domain.validation.ValidationResult
import cl.duoc.mastermartini.domain.validation.Validators
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.RequestBody

// ===================== Resumen del panel =====================

data class AdminHomeUiState(
    /** Pedidos recibidos o en preparación (trabajo pendiente). */
    val ordersToPrepare: Int = 0,
    val pendingRequests: Int = 0,
    val contents: Int = 0,
    val drafts: Int = 0,
    val activeOffers: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
)

class AdminHomeViewModel(
    private val orders: AdminOrderRepository,
    private val content: AdminContentRepository,
    private val advisories: AdminAdvisoryRepository,
) : ViewModel() {
    private val statuses = combine(orders.status, content.status, advisories.status) { a, b, c ->
        (a.loading || b.loading || c.loading) to listOfNotNull(a.error, b.error, c.error).firstOrNull()
    }

    val state: StateFlow<AdminHomeUiState> = combine(
        orders.orders, content.items, advisories.requests, advisories.offers, statuses,
    ) { o, c, r, offers, (loading, error) ->
        AdminHomeUiState(
            ordersToPrepare = o.count { it.status == OrderStatus.RECIBIDO || it.status == OrderStatus.EN_PREPARACION },
            pendingRequests = r.count { it.status == AdvisoryStatus.PENDIENTE },
            contents = c.size,
            drafts = c.count { it.publicado == false },
            activeOffers = offers.count { it.active },
            loading = loading,
            error = error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminHomeUiState(loading = true))

    init { refresh() }

    fun refresh() {
        viewModelScope.launch { orders.refresh() }
        viewModelScope.launch { content.refresh() }
        viewModelScope.launch { advisories.refresh() }
    }
}

// ===================== Pedidos =====================

/** Filtros de la lista de pedidos: todos, por estado de seguimiento o con pago rechazado. */
enum class OrderFilter(val label: String, val status: OrderStatus? = null) {
    TODOS("Todos"),
    RECIBIDO("Recibidos", OrderStatus.RECIBIDO),
    EN_PREPARACION("En preparación", OrderStatus.EN_PREPARACION),
    EN_CAMINO("En camino", OrderStatus.EN_CAMINO),
    LISTO_PARA_RETIRO("Para retiro", OrderStatus.LISTO_PARA_RETIRO),
    ENTREGADO("Entregados", OrderStatus.ENTREGADO),
    CANCELADO("Cancelados", OrderStatus.CANCELADO),
    RECHAZADO("Pago rechazado"),
}

/** Aplica el filtro de estado y la búsqueda de texto (código, cliente, correo, comuna o producto). */
internal fun filterOrders(orders: List<AdminOrder>, filter: OrderFilter, query: String): List<AdminOrder> =
    orders.filter { o ->
        when (filter) {
            OrderFilter.TODOS -> true
            OrderFilter.RECHAZADO -> o.status == null && o.payment == "RECHAZADO"
            else -> o.status == filter.status
        } && o.matches(query)
    }

data class AdminOrdersUiState(
    val orders: List<AdminOrder> = emptyList(),
    val total: Int = 0,
    val filter: OrderFilter = OrderFilter.TODOS,
    val query: String = "",
    val selected: AdminOrder? = null,
    /** Cambio a CANCELADO esperando confirmación. */
    val confirmCancel: AdminOrder? = null,
    val updating: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
)

class AdminOrdersViewModel(private val repo: AdminOrderRepository) : ViewModel() {
    private val ui = MutableStateFlow(AdminOrdersUiState())

    val state: StateFlow<AdminOrdersUiState> = combine(ui, repo.orders, repo.status) { u, list, status ->
        u.copy(
            orders = filterOrders(list, u.filter, u.query),
            total = list.size,
            // El detalle abierto se mantiene al día con la lista.
            selected = u.selected?.let { sel -> list.firstOrNull { it.id == sel.id } ?: sel },
            loading = status.loading,
            error = status.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminOrdersUiState(loading = true))

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init { refresh() }

    fun refresh() { viewModelScope.launch { repo.refresh() } }
    fun onFilter(f: OrderFilter) = ui.update { it.copy(filter = f) }
    fun onQuery(q: String) = ui.update { it.copy(query = q) }
    fun open(order: AdminOrder) = ui.update { it.copy(selected = order) }
    fun close() = ui.update { it.copy(selected = null) }
    fun dismissCancel() = ui.update { it.copy(confirmCancel = null) }

    /** Cancelar pide confirmación; el resto de las transiciones se aplica al tiro. */
    fun changeStatus(order: AdminOrder, status: OrderStatus) {
        if (status == OrderStatus.CANCELADO && ui.value.confirmCancel == null) {
            ui.update { it.copy(confirmCancel = order) }
            return
        }
        ui.update { it.copy(confirmCancel = null, updating = true) }
        viewModelScope.launch {
            val msg = try {
                val updated = repo.changeStatus(order, status)
                "${updated.code}: ${updated.statusLabel}"
            } catch (e: ApiException) {
                // 409: el pedido ya cambió (por ejemplo, otro administrador). La lista se recargó.
                if (e.status == 409) "No se pudo cambiar: ${e.message}" else e.message
            }
            ui.update { it.copy(updating = false) }
            _messages.send(msg)
        }
    }
}

// ===================== Contenido de "Aprende" =====================

data class AdminContentUiState(
    val items: List<ContenidoDto> = emptyList(),
    val kind: LearnKind? = null,
    val query: String = "",
    val deleting: ContenidoDto? = null,
    val busyId: Long? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

class AdminContentListViewModel(private val repo: AdminContentRepository) : ViewModel() {
    private val ui = MutableStateFlow(AdminContentUiState())

    val state: StateFlow<AdminContentUiState> = combine(ui, repo.items, repo.status) { u, list, status ->
        val q = u.query.trim().lowercase()
        u.copy(
            items = list.filter { c ->
                (u.kind == null || learnKindOf(c.tipo) == u.kind) &&
                    (q.isEmpty() || c.titulo.lowercase().contains(q) || c.categoria.lowercase().contains(q) ||
                        (c.slug ?: "").contains(q))
            },
            loading = status.loading,
            error = status.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminContentUiState(loading = true))

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init { refresh() }

    fun refresh() { viewModelScope.launch { repo.refresh() } }
    fun onKind(kind: LearnKind?) = ui.update { it.copy(kind = kind) }
    fun onQuery(q: String) = ui.update { it.copy(query = q) }
    fun askDelete(item: ContenidoDto) = ui.update { it.copy(deleting = item) }
    fun dismissDelete() = ui.update { it.copy(deleting = null) }

    fun togglePublished(item: ContenidoDto) {
        if (ui.value.busyId != null) return
        ui.update { it.copy(busyId = item.id) }
        viewModelScope.launch {
            val published = item.publicado == false
            val msg = try {
                repo.setPublished(item, published)
                if (published) "«${item.titulo}» publicado" else "«${item.titulo}» quedó como borrador"
            } catch (e: ApiException) { e.message }
            ui.update { it.copy(busyId = null) }
            _messages.send(msg)
        }
    }

    fun confirmDelete() {
        val item = ui.value.deleting ?: return
        ui.update { it.copy(deleting = null, busyId = item.id) }
        viewModelScope.launch {
            val msg = try { repo.delete(item.id); "Contenido eliminado" } catch (e: ApiException) { e.message }
            ui.update { it.copy(busyId = null) }
            _messages.send(msg)
        }
    }
}

/** Reglas del formulario de contenido (las mismas que valida el backend). */
object ContentRules {
    val title: (String) -> ValidationResult = { Validators.length(it, 3, 120, "Ingresa el título") }
    val category: (String) -> ValidationResult = { Validators.length(it, 2, 40, "Ingresa la categoría") }
    val description: (String) -> ValidationResult = { Validators.length(it, 10, 2000, "Ingresa una descripción") }
    val duration: (String) -> ValidationResult = { Validators.optionalText(it.trim(), 40) }
    val author: (String) -> ValidationResult = { Validators.optionalText(it.trim(), 80) }
    fun steps(values: List<String>, kind: LearnKind) =
        Validators.items(values, 1, 20, 600, if (kind == LearnKind.COURSE) "módulos" else "pasos")
    fun ingredients(values: List<String>) = Validators.items(values, 0, 40, 200, "ingredientes")
}

/** Video elegido en la galería, listo para subirse en streaming. */
data class PickedVideo(val fileName: String, val sizeBytes: Long, val body: RequestBody)

data class ContentFormState(
    val id: Long? = null,
    val loaded: Boolean = false,
    val kind: LearnKind = LearnKind.RECIPE,
    val title: FieldState = FieldState(),
    val slug: FieldState = FieldState(),
    val category: FieldState = FieldState(),
    val duration: FieldState = FieldState(),
    val difficulty: Difficulty = Difficulty.EASY,
    val description: FieldState = FieldState(),
    val steps: List<String> = listOf(""),
    val stepsError: String? = null,
    val ingredients: List<String> = emptyList(),
    val ingredientsError: String? = null,
    val productIds: Set<Long> = emptySet(),
    /** Ruta guardada en el backend (/api/v1/imagenes/…) o URL https. */
    val imageUrl: String? = null,
    /** Foto nueva elegida (JPEG); se sube al guardar. */
    val newImage: ByteArray? = null,
    val videoUrl: FieldState = FieldState(),
    val uploadingVideo: Boolean = false,
    val sourceUrl: FieldState = FieldState(),
    val author: FieldState = FieldState("Contenido académico"),
    val isNew: Boolean = false,
    val published: Boolean = true,
    val saving: Boolean = false,
    val failedAttempts: Int = 0,
    val formError: String? = null,
    val saved: Boolean = false,
) {
    // ByteArray no compara por contenido: se usa la identidad para no recomponer de más.
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

class AdminContentEditViewModel(
    savedState: SavedStateHandle,
    private val repo: AdminContentRepository,
    private val products: ProductRepository,
) : ViewModel() {
    private val editingId = savedState.get<String>("id")?.toLongOrNull()

    private val _state = MutableStateFlow(ContentFormState(id = editingId, loaded = editingId == null))
    val state: StateFlow<ContentFormState> = _state.asStateFlow()

    /** Catálogo real para elegir los productos relacionados. */
    val catalog: StateFlow<List<Product>> = products.products

    init {
        if (products.products.value.isEmpty()) viewModelScope.launch { products.refresh() }
        if (editingId != null) viewModelScope.launch {
            if (repo.item(editingId) == null) repo.refresh()
            val dto = repo.item(editingId)
            _state.value = if (dto == null) ContentFormState(id = editingId, loaded = true, formError = "No se encontró el contenido.")
            else fromDto(dto)
        }
    }

    private fun fromDto(d: ContenidoDto) = ContentFormState(
        id = d.id,
        loaded = true,
        kind = learnKindOf(d.tipo) ?: LearnKind.RECIPE,
        title = FieldState(d.titulo, touched = true),
        slug = FieldState(d.slug ?: "", touched = true),
        category = FieldState(d.categoria, touched = true),
        duration = FieldState(d.duracion.orEmpty(), touched = true),
        difficulty = difficultyOf(d.dificultad),
        description = FieldState(d.descripcion.orEmpty(), touched = true),
        steps = d.pasos.orEmpty().ifEmpty { listOf("") },
        ingredients = d.ingredientes.orEmpty(),
        productIds = d.productosIds.orEmpty().toSet(),
        imageUrl = d.imagenUrl,
        videoUrl = FieldState(d.videoUrl.orEmpty(), touched = true),
        sourceUrl = FieldState(d.fuenteUrl.orEmpty(), touched = true),
        author = FieldState(d.autor ?: "Contenido académico", touched = true),
        isNew = d.nuevo == true,
        published = d.publicado != false,
    )

    fun onKind(k: LearnKind) = _state.update { it.copy(kind = k, stepsError = null) }
    fun onTitle(v: String) = _state.update { it.copy(title = it.title.update(v, ContentRules.title)) }
    fun onSlug(v: String) = _state.update { it.copy(slug = it.slug.update(v.lowercase(), Validators::slug).copy(touched = true)) }
    fun onCategory(v: String) = _state.update { it.copy(category = it.category.update(v, ContentRules.category)) }
    fun onDuration(v: String) = _state.update { it.copy(duration = it.duration.update(v, ContentRules.duration).copy(touched = true)) }
    fun onDifficulty(d: Difficulty) = _state.update { it.copy(difficulty = d) }
    fun onDescription(v: String) = _state.update { it.copy(description = it.description.update(v, ContentRules.description)) }
    fun onSourceUrl(v: String) = _state.update { it.copy(sourceUrl = it.sourceUrl.update(v.trim(), Validators::mediaUrl).copy(touched = true)) }
    fun onVideoUrl(v: String) = _state.update { it.copy(videoUrl = it.videoUrl.update(v.trim(), Validators::mediaUrl).copy(touched = true)) }
    fun onAuthor(v: String) = _state.update { it.copy(author = it.author.update(v, ContentRules.author)) }
    fun onNew(v: Boolean) = _state.update { it.copy(isNew = v) }
    fun onPublished(v: Boolean) = _state.update { it.copy(published = v) }
    fun blur(field: String) = _state.update {
        when (field) {
            "title" -> it.copy(title = it.title.touch(ContentRules.title))
            "category" -> it.copy(category = it.category.touch(ContentRules.category))
            "description" -> it.copy(description = it.description.touch(ContentRules.description))
            else -> it
        }
    }

    // Pasos (o módulos) e ingredientes editables
    fun onStep(i: Int, v: String) = _state.update { it.copy(steps = it.steps.mapIndexed { j, s -> if (j == i) v.take(600) else s }, stepsError = null) }
    fun addStep() = _state.update { if (it.steps.size >= 20) it else it.copy(steps = it.steps + "") }
    fun removeStep(i: Int) = _state.update { it.copy(steps = it.steps.filterIndexed { j, _ -> j != i }.ifEmpty { listOf("") }) }
    fun moveStep(i: Int, delta: Int) = _state.update {
        val j = i + delta
        if (j !in it.steps.indices) it else it.copy(steps = it.steps.toMutableList().apply { add(j, removeAt(i)) })
    }
    fun onIngredient(i: Int, v: String) = _state.update { it.copy(ingredients = it.ingredients.mapIndexed { j, s -> if (j == i) v.take(200) else s }, ingredientsError = null) }
    fun addIngredient() = _state.update { if (it.ingredients.size >= 40) it else it.copy(ingredients = it.ingredients + "") }
    fun removeIngredient(i: Int) = _state.update { it.copy(ingredients = it.ingredients.filterIndexed { j, _ -> j != i }) }

    fun toggleProduct(id: Long) = _state.update {
        it.copy(productIds = if (id in it.productIds) it.productIds - id else it.productIds + id)
    }

    fun onImage(jpeg: ByteArray?) = _state.update {
        if (jpeg == null) it.copy(formError = "No se pudo leer la imagen elegida") else it.copy(newImage = jpeg, formError = null)
    }
    fun removeImage() = _state.update { it.copy(newImage = null, imageUrl = null) }

    /** Sube el video elegido en la galería (máx. 60 MB) y deja su ruta en el formulario. */
    fun uploadVideo(video: PickedVideo?) {
        if (video == null) { _state.update { it.copy(formError = "No se pudo leer el video elegido") }; return }
        if (video.sizeBytes > AdminContentRepository.MAX_VIDEO_BYTES) {
            _state.update { it.copy(formError = "El video pesa ${video.sizeBytes / (1024 * 1024)} MB: el máximo es 60 MB.") }
            return
        }
        _state.update { it.copy(uploadingVideo = true, formError = null) }
        viewModelScope.launch {
            try {
                val url = repo.uploadVideo(video.fileName, video.body)
                _state.update { it.copy(uploadingVideo = false, videoUrl = FieldState(url, touched = true)) }
            } catch (e: ApiException) {
                _state.update { it.copy(uploadingVideo = false, formError = "No se pudo subir el video: ${e.message}") }
            }
        }
    }

    fun removeVideo() = _state.update { it.copy(videoUrl = FieldState(touched = true)) }

    fun save() {
        val s = _state.value
        if (s.saving || s.uploadingVideo) return
        val steps = s.steps.map { it.trim() }.filter { it.isNotEmpty() }
        val ingredients = s.ingredients.map { it.trim() }.filter { it.isNotEmpty() }
        val v = s.copy(
            title = s.title.touch(ContentRules.title),
            slug = s.slug.touch(Validators::slug),
            category = s.category.touch(ContentRules.category),
            duration = s.duration.touch(ContentRules.duration),
            description = s.description.touch(ContentRules.description),
            stepsError = ContentRules.steps(s.steps, s.kind).error,
            ingredientsError = ContentRules.ingredients(s.ingredients).error,
            videoUrl = s.videoUrl.touch(Validators::mediaUrl),
            sourceUrl = s.sourceUrl.touch(Validators::mediaUrl),
            author = s.author.touch(ContentRules.author),
            formError = null,
        )
        val invalid = listOf(v.title, v.slug, v.category, v.duration, v.description, v.videoUrl, v.sourceUrl, v.author).any { it.error != null } ||
            v.stepsError != null || v.ingredientsError != null
        if (invalid) {
            _state.value = v.copy(failedAttempts = s.failedAttempts + 1, formError = "Revisa los campos marcados.")
            return
        }
        _state.value = v.copy(saving = true)
        viewModelScope.launch {
            try {
                val image = v.newImage?.let { repo.uploadImage(it) } ?: v.imageUrl
                val body = ContenidoBody(
                    slug = v.slug.value.trim().ifBlank { null },
                    tipo = v.kind.apiName(),
                    titulo = v.title.value.trim(),
                    categoria = v.category.value.trim(),
                    duracion = v.duration.value.trim(),
                    dificultad = v.difficulty.apiName(),
                    descripcion = v.description.value.trim(),
                    pasos = steps,
                    ingredientes = ingredients,
                    productosIds = v.productIds.toList().sorted(),
                    imagenUrl = image,
                    videoUrl = v.videoUrl.value.trim().ifBlank { null },
                    fuenteUrl = v.sourceUrl.value.trim().ifBlank { null },
                    autor = v.author.value.trim().ifBlank { "Contenido académico" },
                    nuevo = v.isNew,
                    publicado = v.published,
                )
                repo.save(v.id, body)
                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: ApiException) {
                // Errores por campo del backend junto a cada campo.
                fun FieldState.withApi(key: String) = e.fields[key]?.let { copy(error = it, touched = true) } ?: this
                _state.update {
                    it.copy(
                        saving = false,
                        failedAttempts = it.failedAttempts + 1,
                        title = it.title.withApi("titulo"),
                        slug = it.slug.withApi("slug"),
                        category = it.category.withApi("categoria"),
                        duration = it.duration.withApi("duracion"),
                        description = it.description.withApi("descripcion"),
                        videoUrl = it.videoUrl.withApi("videoUrl"),
                        sourceUrl = it.sourceUrl.withApi("fuenteUrl"),
                        stepsError = e.fields["pasos"] ?: it.stepsError,
                        ingredientsError = e.fields["ingredientes"] ?: it.ingredientsError,
                        formError = e.message,
                    )
                }
            }
        }
    }
}

// ===================== Asesorías =====================

enum class AdvisoryTab(val label: String) { REQUESTS("Solicitudes"), OFFERS("Ofertas") }

/** Cambio de estado de una solicitud esperando confirmación (con nota opcional). */
data class RequestAction(val request: AdminAdvisoryRequest, val target: AdvisoryStatus, val note: FieldState = FieldState())

data class OfferForm(
    val id: Long? = null,
    val title: FieldState = FieldState(),
    val description: FieldState = FieldState(),
    val modality: AdvisoryModality = AdvisoryModality.AMBAS,
    val duration: FieldState = FieldState("30"),
    val active: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
)

data class AdminAdvisoryUiState(
    val tab: AdvisoryTab = AdvisoryTab.REQUESTS,
    val statusFilter: AdvisoryStatus? = AdvisoryStatus.PENDIENTE,
    val requests: List<AdminAdvisoryRequest> = emptyList(),
    val offers: List<Advisory> = emptyList(),
    val action: RequestAction? = null,
    val form: OfferForm? = null,
    val deleting: Advisory? = null,
    val updating: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
)

object OfferRules {
    val title: (String) -> ValidationResult = { Validators.length(it, 3, 120, "Ingresa el nombre de la asesoría") }
    val description: (String) -> ValidationResult = { Validators.length(it, 10, 1000, "Describe la asesoría") }
    val duration: (String) -> ValidationResult = { Validators.intRange(it, 15, 480, "Ingresa la duración en minutos") }
    val note: (String) -> ValidationResult = { Validators.optionalText(it, 500) }
}

class AdminAdvisoryViewModel(private val repo: AdminAdvisoryRepository) : ViewModel() {
    private val ui = MutableStateFlow(AdminAdvisoryUiState())

    val state: StateFlow<AdminAdvisoryUiState> = combine(ui, repo.requests, repo.offers, repo.status) { u, req, offers, status ->
        u.copy(
            requests = req.filter { u.statusFilter == null || it.status == u.statusFilter },
            offers = offers,
            loading = status.loading,
            error = status.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminAdvisoryUiState(loading = true))

    /** Cuántas solicitudes hay en cada estado (para los chips de filtro). */
    val counts: StateFlow<Map<AdvisoryStatus?, Int>> = combine(repo.requests, ui) { req, _ ->
        mapOf<AdvisoryStatus?, Int>(null to req.size) + AdvisoryStatus.entries.associateWith { s -> req.count { it.status == s } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init { refresh() }

    fun refresh() { viewModelScope.launch { repo.refresh() } }
    fun onTab(t: AdvisoryTab) = ui.update { it.copy(tab = t) }
    fun onStatusFilter(s: AdvisoryStatus?) = ui.update { it.copy(statusFilter = s) }

    // ----- Solicitudes -----
    fun askAction(request: AdminAdvisoryRequest, target: AdvisoryStatus) =
        ui.update { it.copy(action = RequestAction(request, target, FieldState(request.note.orEmpty()))) }
    fun onActionNote(v: String) = ui.update { u -> u.copy(action = u.action?.let { a -> a.copy(note = a.note.update(v, OfferRules.note).copy(touched = true)) }) }
    fun dismissAction() = ui.update { it.copy(action = null) }

    fun confirmAction() {
        val a = ui.value.action ?: return
        if (OfferRules.note(a.note.value).error != null) return
        ui.update { it.copy(action = null, updating = true) }
        viewModelScope.launch {
            val msg = try {
                repo.changeRequestStatus(a.request, a.target, a.note.value)
                "Solicitud de ${a.request.name.ifBlank { "cliente" }}: ${a.target.label.lowercase()}"
            } catch (e: ApiException) {
                if (e.status == 409) "No se pudo cambiar: ${e.message}" else e.message
            }
            ui.update { it.copy(updating = false) }
            _messages.send(msg)
        }
    }

    // ----- Ofertas -----
    fun newOffer() = ui.update { it.copy(form = OfferForm()) }
    fun editOffer(a: Advisory) = ui.update {
        it.copy(
            form = OfferForm(
                id = a.id,
                title = FieldState(a.title, touched = true),
                description = FieldState(a.description, touched = true),
                modality = AdvisoryModality.from(a.modality),
                duration = FieldState(a.durationMinutes.toString(), touched = true),
                active = a.active,
            ),
        )
    }
    fun closeForm() = ui.update { it.copy(form = null) }
    private fun form(change: (OfferForm) -> OfferForm) = ui.update { u -> u.copy(form = u.form?.let(change)) }
    fun onOfferTitle(v: String) = form { it.copy(title = it.title.update(v, OfferRules.title)) }
    fun onOfferDescription(v: String) = form { it.copy(description = it.description.update(v, OfferRules.description)) }
    fun onOfferDuration(v: String) = form { it.copy(duration = it.duration.update(v.filter(Char::isDigit).take(3), OfferRules.duration)) }
    fun onOfferModality(m: AdvisoryModality) = form { it.copy(modality = m) }
    fun onOfferActive(v: Boolean) = form { it.copy(active = v) }

    fun saveOffer() {
        val f = ui.value.form ?: return
        if (f.saving) return
        val v = f.copy(
            title = f.title.touch(OfferRules.title),
            description = f.description.touch(OfferRules.description),
            duration = f.duration.touch(OfferRules.duration),
            error = null,
        )
        if (listOf(v.title, v.description, v.duration).any { it.error != null }) { form { v }; return }
        form { v.copy(saving = true) }
        viewModelScope.launch {
            try {
                repo.saveOffer(v.id, AdvisoryDraft(v.title.value, v.description.value, v.modality.name, v.duration.value.toInt(), v.active))
                ui.update { it.copy(form = null) }
                _messages.send(if (v.id == null) "Asesoría creada" else "Asesoría actualizada")
            } catch (e: ApiException) {
                form { it.copy(saving = false, error = e.message) }
            }
        }
    }

    fun askDelete(a: Advisory) = ui.update { it.copy(deleting = a) }
    fun dismissDelete() = ui.update { it.copy(deleting = null) }
    fun confirmDelete() {
        val a = ui.value.deleting ?: return
        ui.update { it.copy(deleting = null) }
        viewModelScope.launch {
            val msg = try {
                repo.deleteOffer(a.id)
                if (repo.offers.value.any { it.id == a.id }) "La asesoría tiene solicitudes: quedó desactivada" else "Asesoría eliminada"
            } catch (e: ApiException) { e.message }
            _messages.send(msg)
        }
    }
}
