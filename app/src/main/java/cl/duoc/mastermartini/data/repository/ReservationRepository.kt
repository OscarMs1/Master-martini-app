package cl.duoc.mastermartini.data.repository

import cl.duoc.mastermartini.data.local.SettingsDataStore
import cl.duoc.mastermartini.data.model.Advisory
import cl.duoc.mastermartini.data.model.Reservation
import cl.duoc.mastermartini.data.model.ReservationKind
import cl.duoc.mastermartini.data.remote.ApiClient
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.remote.InscripcionBody
import cl.duoc.mastermartini.data.remote.SolicitudBody
import cl.duoc.mastermartini.data.remote.SolicitudDto
import cl.duoc.mastermartini.domain.AdvisoryModality
import cl.duoc.mastermartini.domain.AdvisorySlot
import cl.duoc.mastermartini.domain.AdvisoryStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface ReserveResult {
    data object Success : ReserveResult
    data object AlreadyReserved : ReserveResult
    data object NotLogged : ReserveResult
    data class Error(val message: String, val fields: Map<String, String> = emptyMap()) : ReserveResult
}

/** Datos del formulario de solicitud de asesoría (POST /api/v1/asesorias/{id}/solicitudes). */
data class AdvisoryRequest(
    val date: LocalDate,
    val slot: AdvisorySlot,
    val modality: AdvisoryModality,
    val phone: String,
    val message: String,
)

/**
 * "Mis reservas": todo vive en el backend (lo mismo que ve la página web).
 * - Inscripciones a clases (POST /api/v1/inscripciones). No se cancelan desde la app.
 * - Solicitudes de asesoría (POST /api/v1/asesorias/{id}/solicitudes), con su estado; se cancelan
 *   mientras estén PENDIENTE o CONFIRMADA.
 * La tabla Room `reservations` de versiones anteriores ya no se usa (se conserva para no migrar la BD).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReservationRepository(
    private val settings: SettingsDataStore,
    private val client: ApiClient,
) {
    /** Inscripciones y solicitudes del backend, junto al usuario al que pertenecen. */
    private val enrollments = MutableStateFlow<Pair<Long, List<Reservation>>?>(null)
    private val requests = MutableStateFlow<Pair<Long, List<Reservation>>?>(null)

    val reservations: Flow<List<Reservation>> = settings.settings
        .map { it.loggedUserId }
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else combine(enrollments, requests) { classes, advisories ->
                classes?.takeIf { it.first == id }?.second.orEmpty() +
                    advisories?.takeIf { it.first == id }?.second.orEmpty()
            }
        }

    private suspend fun userId(): Long? = settings.settings.first().loggedUserId

    /** Inscripciones a clases y solicitudes de asesoría. */
    suspend fun refresh() {
        refreshEnrollments()
        refreshAdvisoryRequests()
    }

    suspend fun refreshEnrollments() {
        val id = userId() ?: return
        val list = runCatching { client.llamar { misInscripciones() } }.getOrNull() ?: return
        enrollments.value = id to list.map {
            Reservation(
                // Ids negativos para no chocar con los de las solicitudes de asesoría.
                id = -it.id,
                serviceId = ClassRepository.serviceId(it.claseId),
                title = it.titulo,
                dateLabel = ClassRepository.formatFecha(it.fechaClase).orEmpty(),
                modality = it.modalidad.orEmpty(),
                createdAt = 0,
                kind = ReservationKind.CLASS,
            )
        }
    }

    suspend fun refreshAdvisoryRequests() {
        val id = userId() ?: return
        val list = runCatching { client.llamar { misSolicitudes() } }.getOrNull() ?: return
        requests.value = id to list.map { it.toReservation() }
    }

    /** Inscribe al usuario en una clase del backend. */
    suspend fun enroll(serviceId: String): ReserveResult {
        userId() ?: return ReserveResult.NotLogged
        val claseId = ClassRepository.claseId(serviceId) ?: return ReserveResult.Error("Esta actividad no admite inscripción.")
        return try {
            client.llamar { inscribir(InscripcionBody(claseId)) }
            refreshEnrollments()
            ReserveResult.Success
        } catch (e: ApiException) {
            if (e.status == 409 && e.message.contains("inscrit", ignoreCase = true)) ReserveResult.AlreadyReserved
            else ReserveResult.Error(e.message)
        }
    }

    /** Envía la solicitud de asesoría. Nombre y correo los completa el backend con la cuenta. */
    suspend fun requestAdvisory(advisoryId: Long, request: AdvisoryRequest): ReserveResult {
        val id = userId() ?: return ReserveResult.NotLogged
        return try {
            val created = client.llamar {
                solicitarAsesoria(
                    advisoryId,
                    SolicitudBody(
                        fechaPreferida = request.date.toString(),
                        horario = request.slot.name,
                        modalidad = request.modality.name,
                        telefono = request.phone.trim(),
                        mensaje = request.message.trim().ifBlank { null },
                    ),
                )
            }
            val previous = requests.value?.takeIf { it.first == id }?.second.orEmpty()
            requests.value = id to (listOf(created.toReservation()) + previous.filter { it.id != created.id })
            ReserveResult.Success
        } catch (e: ApiException) {
            ReserveResult.Error(e.message, e.fields)
        }
    }

    /** Cancela una solicitud de asesoría propia. Lanza [ApiException] si el backend la rechaza. */
    suspend fun cancel(reservation: Reservation) {
        if (reservation.kind != ReservationKind.ADVISORY || !reservation.canCancel) return
        val id = userId() ?: return
        val updated = client.llamar { cancelarSolicitud(reservation.id) }.toReservation()
        val list = requests.value?.takeIf { it.first == id }?.second.orEmpty()
        requests.value = id to list.map { if (it.id == updated.id) updated else it }
    }

    companion object {
        private val FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", Locale("es", "CL"))

        /** "2026-12-10" + MANANA → "jueves 10 de diciembre de 2026 · Mañana". */
        fun advisoryDateLabel(fecha: String?, horario: String?): String {
            val date = fecha?.let { runCatching { LocalDate.parse(it).format(FECHA) }.getOrDefault(it) }
            val slot = AdvisorySlot.entries.firstOrNull { it.name == horario }?.label?.substringBefore(" (")
            return listOfNotNull(date, slot).joinToString(" · ")
        }

        fun SolicitudDto.toReservation(): Reservation {
            val state = AdvisoryStatus.from(estado)
            return Reservation(
                id = id,
                serviceId = "${Advisory.ADVISORY_PREFIX}$asesoriaId",
                title = asesoriaTitulo ?: "Asesoría técnica",
                dateLabel = advisoryDateLabel(fechaPreferida, horario),
                modality = AdvisoryModality.entries.firstOrNull { it.name == modalidad }?.label ?: modalidad.orEmpty(),
                createdAt = creado?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0,
                kind = ReservationKind.ADVISORY,
                status = estado,
                note = notaAdmin?.takeIf { it.isNotBlank() },
                canCancel = state?.cancellable == true,
            )
        }
    }
}
