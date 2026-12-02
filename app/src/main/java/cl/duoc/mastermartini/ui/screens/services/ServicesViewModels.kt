package cl.duoc.mastermartini.ui.screens.services

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.mastermartini.data.local.SettingsDataStore
import cl.duoc.mastermartini.data.model.Advisory
import cl.duoc.mastermartini.data.model.LearnItem
import cl.duoc.mastermartini.data.model.LearnKind
import cl.duoc.mastermartini.data.model.ReservationKind
import cl.duoc.mastermartini.data.model.ServiceItem
import cl.duoc.mastermartini.data.model.ServiceType
import cl.duoc.mastermartini.data.local.LearningState
import cl.duoc.mastermartini.data.repository.AdvisoryRequest
import cl.duoc.mastermartini.data.repository.ClassRepository
import cl.duoc.mastermartini.data.repository.ContentRepository
import cl.duoc.mastermartini.data.repository.ReservationRepository
import cl.duoc.mastermartini.data.repository.ReserveResult
import cl.duoc.mastermartini.data.repository.UserRepository
import cl.duoc.mastermartini.device.NotificationHelper
import cl.duoc.mastermartini.domain.AdvisoryModality
import cl.duoc.mastermartini.domain.AdvisorySlot
import cl.duoc.mastermartini.domain.AdvisoryStatus
import cl.duoc.mastermartini.domain.validation.FieldState
import cl.duoc.mastermartini.domain.validation.ValidationResult
import cl.duoc.mastermartini.domain.validation.Validators
import cl.duoc.mastermartini.ui.screens.catalog.formatDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

// ===================== Listado de servicios =====================

data class ServicesUiState(
    val filter: ServiceType? = null,
    val services: List<ServiceItem> = emptyList(),
    val reservedIds: Set<String> = emptySet(),
    val confirming: ServiceItem? = null,
    val error: String? = null,
    val loading: Boolean = false,
)

/** Cursos (contenidos tipo CURSO) con el avance guardado en el dispositivo. */
internal fun coursesAsServices(items: List<LearnItem>, learning: LearningState): List<ServiceItem> =
    items.filter { it.kind == LearnKind.COURSE }.map { course ->
        ServiceItem(
            id = "curso-${course.id}",
            type = ServiceType.COURSE,
            title = course.title,
            badge = "ONLINE · GRATIS",
            detail = "${course.steps.size} módulos a tu ritmo",
            progress = learning.progress(course.id, course.steps.size),
            learnId = course.id,
            description = course.description,
        )
    }

/** Asesorías activas del backend como tarjetas de Servicios. */
internal fun advisoriesAsServices(advisories: List<Advisory>): List<ServiceItem> = advisories.map { a ->
    val modality = AdvisoryModality.from(a.modality)
    ServiceItem(
        id = a.serviceId,
        type = ServiceType.ADVISORY,
        title = a.title,
        badge = "ASESORÍA",
        detail = "${a.durationMinutes} min · ${modality.label.lowercase(Locale("es", "CL"))}",
        description = a.description,
    )
}

class ServicesViewModel(
    private val content: ContentRepository,
    private val classes: ClassRepository,
    private val reservations: ReservationRepository,
    private val notifications: NotificationHelper,
    private val settings: SettingsDataStore,
) : ViewModel() {

    init { refresh() }

    fun refresh() {
        viewModelScope.launch { classes.refresh() }
        viewModelScope.launch { reservations.refresh() }
        viewModelScope.launch { content.refresh() }
    }

    private val filter = MutableStateFlow<ServiceType?>(null)
    private val confirming = MutableStateFlow<ServiceItem?>(null)

    private val remoteClasses = combine(classes.classes, classes.error, ::Pair)
    private val contentState = combine(content.learnItems, content.advisories, content.status, ::Triple)

    val state: StateFlow<ServicesUiState> =
        combine(filter, confirming, reservations.reservations, settings.learning, combine(remoteClasses, contentState, ::Pair)) {
                f, c, res, learning, (classPair, contentTriple) ->
            val (remote, classError) = classPair
            val (items, advisories, status) = contentTriple
            // Eventos = clases; cursos = contenidos tipo CURSO; asesorías = ofertas activas. Todo del backend.
            val all = remote + coursesAsServices(items, learning) + advisoriesAsServices(advisories)
            ServicesUiState(
                filter = f,
                services = all.filter { f == null || it.type == f },
                // Una asesoría cuenta como reservada solo mientras su solicitud siga vigente.
                reservedIds = res.filter {
                    it.kind == ReservationKind.CLASS || AdvisoryStatus.from(it.status)?.cancellable == true
                }.map { it.serviceId }.toSet(),
                confirming = c,
                error = classError ?: status.error,
                loading = status.loading,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ServicesUiState())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun onFilter(type: ServiceType?) { filter.value = type }
    fun askEnroll(item: ServiceItem) { confirming.value = item }
    fun dismissEnroll() { confirming.value = null }

    fun confirmEnroll() {
        val item = confirming.value ?: return
        confirming.value = null
        viewModelScope.launch {
            val result = reservations.enroll(item.id)
            val msg = when (result) {
                ReserveResult.Success -> {
                    classes.refresh() // los cupos cambiaron
                    notifications.show("Inscripción confirmada", "${item.title} · ${item.dateLabel}.")
                    "Inscripción confirmada. La verás en Mi cuenta y en la página web."
                }
                ReserveResult.AlreadyReserved -> "Ya estabas inscrita/o en esta clase"
                ReserveResult.NotLogged -> "Inicia sesión para inscribirte"
                is ReserveResult.Error -> result.message
            }
            _messages.send(msg)
        }
    }
}

// ===================== Formulario de solicitud de asesoría =====================

val ADVISORY_TOPICS = listOf("Formulación", "Costos y rendimiento", "Uso de equipos", "Nuevos productos", "Conservación")

data class BookingUiState(
    val advisory: Advisory? = null,
    val loadingAdvisory: Boolean = true,
    val loadError: String? = null,
    val dateMillis: Long? = null,
    val dateError: String? = null,
    val slot: AdvisorySlot? = null,
    val slotError: String? = null,
    val modalities: List<AdvisoryModality> = emptyList(),
    val modality: AdvisoryModality? = null,
    val modalityError: String? = null,
    val phone: FieldState = FieldState(),
    val topic: String? = null,
    val topicError: String? = null,
    val description: FieldState = FieldState(),
    val loading: Boolean = false,
    val submitError: String? = null,
    val failedAttempts: Int = 0,
    val confirmed: Boolean = false,
    val notified: Boolean = false,
) {
    val dateLabel: String get() = dateMillis?.let(::formatDate).orEmpty()
}

class BookingViewModel(
    savedState: SavedStateHandle,
    private val content: ContentRepository,
    private val users: UserRepository,
    private val reservations: ReservationRepository,
    private val notifications: NotificationHelper,
) : ViewModel() {
    private val serviceId = savedState.get<String>("id").orEmpty()

    private val _state = MutableStateFlow(BookingUiState())
    val state: StateFlow<BookingUiState> = _state.asStateFlow()

    /** Mensaje opcional (el backend acepta hasta 1000 caracteres incluido el tema). */
    private val descRule: (String) -> ValidationResult = { d -> Validators.optionalText(d, 900) }

    init {
        loadAdvisory()
        viewModelScope.launch {
            // El teléfono de la cuenta se propone; el usuario puede cambiarlo para esta solicitud.
            val phone = users.currentUser.filterNotNull().first().phone
            _state.update { if (it.phone.value.isBlank()) it.copy(phone = FieldState(phone).update(phone, Validators::phone)) else it }
        }
    }

    fun loadAdvisory() {
        viewModelScope.launch {
            _state.update { it.copy(loadingAdvisory = true, loadError = null) }
            content.advisory(serviceId) ?: content.refresh()
            val advisory = content.advisory(serviceId)
            val choices = AdvisoryModality.choicesFor(advisory?.modality)
            _state.update {
                it.copy(
                    advisory = advisory,
                    loadingAdvisory = false,
                    loadError = if (advisory == null) content.status.value.error ?: "Esta asesoría ya no está disponible." else null,
                    modalities = choices,
                    // Si la oferta tiene una sola modalidad, queda elegida.
                    modality = it.modality?.takeIf { m -> m in choices } ?: choices.singleOrNull(),
                )
            }
        }
    }

    fun onDate(m: Long?) = _state.update { it.copy(dateMillis = m, dateError = Validators.advisoryDate(m).error) }
    fun onSlot(s: AdvisorySlot) = _state.update { it.copy(slot = s, slotError = null) }
    fun onModality(m: AdvisoryModality) = _state.update { it.copy(modality = m, modalityError = null) }
    fun onPhone(v: String) = _state.update { it.copy(phone = it.phone.update(v, Validators::phone)) }
    fun onPhoneBlur() = _state.update { it.copy(phone = it.phone.touch(Validators::phone)) }
    fun onTopic(t: String) = _state.update { it.copy(topic = t, topicError = null) }
    fun onDescription(v: String) = _state.update { it.copy(description = it.description.update(v, descRule)) }
    fun onDescriptionBlur() = _state.update { it.copy(description = it.description.touch(descRule)) }

    fun submit() {
        val s = _state.value
        if (s.loading) return
        val v = s.copy(
            dateError = Validators.advisoryDate(s.dateMillis).error,
            slotError = Validators.selected(s.slot, "Elige mañana o tarde").error,
            modalityError = Validators.selected(s.modality, "Elige la modalidad").error,
            phone = s.phone.touch(Validators::phone),
            topicError = Validators.selected(s.topic, "Elige un tema").error,
            description = s.description.touch(descRule),
            submitError = null,
        )
        val invalid = listOf(v.dateError, v.slotError, v.modalityError, v.phone.error, v.topicError, v.description.error).any { it != null }
        if (invalid) {
            _state.value = v.copy(failedAttempts = s.failedAttempts + 1)
            return
        }
        val advisory = s.advisory ?: return
        _state.value = v.copy(loading = true)
        viewModelScope.launch {
            val date = Instant.ofEpochMilli(v.dateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
            val message = "Tema: ${v.topic}." + v.description.value.trim().let { if (it.isBlank()) "" else "\n$it" }
            val result = reservations.requestAdvisory(
                advisory.id,
                AdvisoryRequest(date, v.slot!!, v.modality!!, v.phone.value, message),
            )
            when (result) {
                ReserveResult.Success -> {
                    val notified = notifications.show(
                        "Solicitud de asesoría enviada",
                        "${v.dateLabel} · ${v.slot.label}. El equipo de Master Martini te contactará para confirmar.",
                    )
                    _state.update { it.copy(loading = false, confirmed = true, notified = notified) }
                }
                is ReserveResult.Error -> _state.update {
                    it.copy(
                        loading = false,
                        failedAttempts = it.failedAttempts + 1,
                        // Errores por campo del backend junto al campo que corresponde.
                        dateError = result.fields["fechaPreferida"] ?: it.dateError,
                        phone = result.fields["telefono"]?.let { e -> it.phone.copy(error = e, touched = true) } ?: it.phone,
                        modalityError = result.fields["modalidad"] ?: it.modalityError,
                        submitError = result.message,
                    )
                }
                else -> _state.update { it.copy(loading = false, submitError = "Inicia sesión para solicitar una asesoría.") }
            }
        }
    }
}
