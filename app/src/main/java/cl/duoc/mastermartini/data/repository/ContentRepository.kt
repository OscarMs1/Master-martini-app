package cl.duoc.mastermartini.data.repository

import cl.duoc.mastermartini.data.model.Advisory
import cl.duoc.mastermartini.data.model.BusinessType
import cl.duoc.mastermartini.data.model.Difficulty
import cl.duoc.mastermartini.data.model.LearnItem
import cl.duoc.mastermartini.data.model.LearnKind
import cl.duoc.mastermartini.data.remote.ApiClient
import cl.duoc.mastermartini.data.remote.ApiException
import cl.duoc.mastermartini.data.remote.AsesoriaDto
import cl.duoc.mastermartini.data.remote.ContenidoDto
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex

/** Estado de la descarga del contenido: [loaded] indica que ya llegó al menos una respuesta del backend. */
data class ContentStatus(val loading: Boolean = false, val error: String? = null, val loaded: Boolean = false)

/**
 * Contenido de "Aprende" (fichas técnicas, recetas y cursos) y asesorías, desde el backend
 * (GET /api/v1/contenidos y GET /api/v1/asesorias). Se guarda en memoria y se actualiza al iniciar
 * la app y cuando el usuario reintenta. Sin conexión se muestra el error: no hay datos inventados.
 * Solo el teléfono de ventas y las categorías sugeridas por tipo de negocio siguen siendo locales.
 */
class ContentRepository(private val client: ApiClient) {
    private val _learnItems = MutableStateFlow<List<LearnItem>>(emptyList())
    val learnItems: StateFlow<List<LearnItem>> = _learnItems.asStateFlow()

    private val _advisories = MutableStateFlow<List<Advisory>>(emptyList())
    val advisories: StateFlow<List<Advisory>> = _advisories.asStateFlow()

    private val _status = MutableStateFlow(ContentStatus())
    val status: StateFlow<ContentStatus> = _status.asStateFlow()

    private val mutex = Mutex()

    /** Descarga contenidos y asesorías en paralelo. Si una falla se conserva lo anterior y se informa el error. */
    suspend fun refresh() {
        if (!mutex.tryLock()) return // ya hay una actualización en curso
        try {
            _status.update { it.copy(loading = true) }
            coroutineScope {
                val contenidos = async { runCatching { client.llamar { contenidos() } } }
                val asesorias = async { runCatching { client.llamar { asesorias() } } }
                val c = contenidos.await()
                val a = asesorias.await()
                c.getOrNull()?.let { list -> _learnItems.value = list.mapNotNull { it.toLearnItem(client::urlImagen) } }
                a.getOrNull()?.let { list -> _advisories.value = list.filter { it.activa != false }.map { it.toAdvisory() } }
                val error = listOf(c.exceptionOrNull(), a.exceptionOrNull()).firstNotNullOfOrNull { it }
                _status.value = ContentStatus(
                    loading = false,
                    error = error?.let { (it as? ApiException)?.message ?: GENERIC_ERROR },
                    loaded = _status.value.loaded || c.isSuccess,
                )
            }
        } finally {
            mutex.unlock()
        }
    }

    /** Actualiza solo si todavía no hay contenido (por ejemplo, la app partió sin conexión). */
    suspend fun ensureLoaded() {
        if (!_status.value.loaded || _learnItems.value.isEmpty()) refresh()
    }

    fun learnItem(id: String): LearnItem? = _learnItems.value.firstOrNull { it.id == id }

    /**
     * Contenido por slug: primero en memoria y, si no está, se pide al backend (GET /contenidos/{slug}).
     * Lanza [ApiException] (404 si no existe o no está publicado).
     */
    suspend fun item(id: String): LearnItem {
        learnItem(id)?.let { return it }
        val dto = client.llamar { contenido(id) }
        return dto.toLearnItem(client::urlImagen) ?: throw ApiException(404, "Contenido no encontrado")
    }

    fun advisory(serviceId: String): Advisory? {
        val id = Advisory.idFromService(serviceId) ?: return null
        return _advisories.value.firstOrNull { it.id == id }
    }

    fun salesPhone() = "+56226611700"

    fun learnCategoriesFor(type: BusinessType): List<String> = when (type) {
        BusinessType.PASTELERIA -> listOf("Pastelería", "Chocolatería", "Galletas")
        BusinessType.PANADERIA -> listOf("Panadería", "Galletas")
        BusinessType.CHOCOLATERIA -> listOf("Chocolatería", "Pastelería")
        BusinessType.HELADERIA -> listOf("Heladería", "Chocolatería")
        BusinessType.RESTAURANTE -> listOf("Pastelería", "Panadería", "Heladería")
    }

    companion object {
        const val GENERIC_ERROR = "No se pudo cargar el contenido. Inténtalo nuevamente."
    }
}

// ---------- Conversión backend → app ----------

/** TECNICA, RECETA y CURSO del backend; las fichas técnicas son la pestaña "Técnicas" (LearnKind.VIDEO). */
fun learnKindOf(tipo: String?): LearnKind? = when (tipo) {
    "TECNICA" -> LearnKind.VIDEO
    "RECETA" -> LearnKind.RECIPE
    "CURSO" -> LearnKind.COURSE
    else -> null
}

fun LearnKind.apiName(): String = when (this) {
    LearnKind.VIDEO -> "TECNICA"
    LearnKind.RECIPE -> "RECETA"
    LearnKind.COURSE -> "CURSO"
}

fun difficultyOf(dificultad: String?): Difficulty = when (dificultad) {
    "MEDIO" -> Difficulty.MEDIUM
    "AVANZADO" -> Difficulty.HARD
    else -> Difficulty.EASY
}

fun Difficulty.apiName(): String = when (this) {
    Difficulty.EASY -> "FACIL"
    Difficulty.MEDIUM -> "MEDIO"
    Difficulty.HARD -> "AVANZADO"
}

/**
 * Convierte un contenido del backend al modelo de "Aprende". El id de la app es el slug: así se
 * conservan el progreso y los favoritos guardados y las fotos locales de respaldo (FoodPhoto).
 * [url] completa las rutas relativas (/api/v1/imagenes/…) con la dirección del backend.
 * Devuelve null si el tipo es desconocido.
 */
fun ContenidoDto.toLearnItem(url: (String?) -> String?): LearnItem? {
    val kind = learnKindOf(tipo) ?: return null
    @Suppress("USELESS_ELVIS") // Gson puede dejar en null campos no anulables si faltan en el JSON
    val slugOrId = (slug ?: "").ifBlank { id.toString() }
    val steps = pasos.orEmpty().filter { it.isNotBlank() }
    return LearnItem(
        id = slugOrId,
        kind = kind,
        title = titulo,
        category = categoria,
        duration = duracion?.takeIf { it.isNotBlank() }
            ?: if (kind == LearnKind.COURSE) "${steps.size} módulos" else "",
        difficulty = difficultyOf(dificultad),
        description = descripcion.orEmpty(),
        steps = steps,
        productIds = productosIds.orEmpty().map { it.toString() },
        ingredients = ingredientes.orEmpty().filter { it.isNotBlank() },
        sourceUrl = fuenteUrl?.takeIf { it.isNotBlank() },
        author = autor?.takeIf { it.isNotBlank() } ?: "Contenido académico",
        isNew = nuevo == true,
        imageUrl = url(imagenUrl),
        videoUrl = url(videoUrl),
        remoteId = id,
        published = publicado != false,
    )
}

fun AsesoriaDto.toAdvisory() = Advisory(
    id = id,
    title = titulo,
    description = descripcion.orEmpty(),
    modality = modalidad ?: "AMBAS",
    durationMinutes = duracionMinutos ?: 30,
    active = activa != false,
)
