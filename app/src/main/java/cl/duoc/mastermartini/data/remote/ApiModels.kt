package cl.duoc.mastermartini.data.remote

/**
 * Objetos que viajan en JSON entre la app y el backend (Spring Boot, rutas /api/v1).
 * Los nombres coinciden con los del backend; Gson los convierte automáticamente.
 */

// ---------- Cuentas ----------

data class LoginBody(val email: String, val password: String)

data class RegistroBody(
    val nombre: String,
    val email: String,
    val password: String,
    val run: String,
    val telefono: String,
    val region: String,
    val comuna: String,
    val direccion: String,
)

data class RefreshBody(val refreshToken: String)

data class UsuarioDto(
    val id: Long,
    val nombre: String,
    val email: String,
    val rol: String,
    val run: String?,
    val telefono: String?,
    val region: String?,
    val comuna: String?,
    val direccion: String?,
)

data class TokenDto(
    val accessToken: String,
    val tokenType: String?,
    val expiresIn: Long,
    val refreshToken: String?,
    val usuario: UsuarioDto,
)

// ---------- Catálogo ----------

data class ProductoDto(
    val id: Long,
    val nombre: String,
    val categoria: String,
    val formato: String,
    val descripcion: String,
    val precio: Long,
    val descuento: Int,
    val stock: Int,
    val imagen: String,
    val destacado: Boolean,
    val retirado: Boolean? = null,
)

data class ProductoBody(
    val nombre: String,
    val categoria: String,
    val formato: String,
    val descripcion: String,
    val precio: Long,
    val descuento: Int,
    val stock: Int,
    val imagen: String,
    val destacado: Boolean,
)

/** Respuesta de la subida de imágenes y videos: ruta relativa del archivo guardado. */
data class ImagenSubidaDto(val url: String)

// ---------- Pedidos ----------

data class PedidoBody(
    val requestKey: String,
    val nombre: String,
    val email: String,
    val run: String,
    val telefono: String,
    val region: String,
    val comuna: String,
    val direccion: String,
    /** "domicilio" o "retiro" */
    val entrega: String,
    /** Pago simulado: "APROBADO" o "RECHAZADO" (proyecto académico, no hay cobro real). */
    val pago: String,
    val items: List<PedidoItemBody>,
)

data class PedidoItemBody(val id: Long, val cantidad: Int)

data class PedidoLineaDto(val productoId: Long, val nombre: String, val cantidad: Int, val precioUnitario: Long?)

data class PedidoDto(
    val id: Long,
    val fecha: String,
    val comuna: String?,
    val direccion: String?,
    val entrega: String?,
    val estado: String,
    val subtotal: Long,
    val descuento: Long,
    val despacho: Long,
    val total: Long,
    val lineas: List<PedidoLineaDto>?,
    /** Seguimiento del pedido (RECIBIDO, EN_PREPARACION…). null si el pago fue RECHAZADO. */
    val estadoPedido: String? = null,
    val actualizado: String? = null,
    // Datos del comprador: llegan en la lista de administración (GET /api/v1/admin/pedidos).
    val nombre: String? = null,
    val email: String? = null,
    val telefono: String? = null,
    val region: String? = null,
)

data class EstadoPedidoBody(val estado: String)

// ---------- Clases e inscripciones ----------

data class ClaseDto(
    val id: Long,
    val titulo: String,
    val descripcion: String?,
    val fecha: String,
    val modalidad: String?,
    val nivel: String?,
    val duracion: String?,
    val lugar: String?,
    val cuposDisponibles: Int,
    val imagen: String? = null,
    /** Productos del catálogo que se usan en la clase (sirve para recomendar clases según el carrito). */
    val productos: List<ClaseProductoDto>? = null,
)

data class ClaseProductoDto(val id: Long, val nombre: String?)

data class InscripcionBody(val claseId: Long)

data class InscripcionDto(
    val id: Long,
    val claseId: Long,
    val titulo: String,
    val modalidad: String?,
    val fechaClase: String?,
)

// ---------- Direcciones guardadas y favoritos (cuenta con sesión iniciada) ----------

data class DireccionBody(
    val etiqueta: String,
    val nombre: String,
    val email: String,
    val run: String,
    val telefono: String,
    val region: String,
    val comuna: String,
    val direccion: String,
)

data class DireccionDto(
    val id: Long,
    val etiqueta: String?,
    val nombre: String?,
    val telefono: String?,
    val region: String?,
    val comuna: String?,
    val direccion: String?,
)

data class FavoritoDto(val productoId: Long, val fecha: String?)

// Reseñas de productos. El comentario es HTML con formato básico (negrita, cursiva, listas):
// el backend lo limpia antes de guardarlo.
data class ResenasDto(
    val productoId: Long,
    val promedio: Double?,
    val cantidad: Long?,
    val opiniones: List<ResenaDto>?,
)

data class ResenaDto(
    val id: Long,
    val autor: String?,
    val puntuacion: Int,
    val comentario: String?,
    val fecha: String?,
    val mia: Boolean?,
)

data class OpinionBody(val puntuacion: Int, val comentario: String)

// ---------- Contenido de "Aprende" (servicio contenidos) ----------

/** Ficha técnica (TECNICA), receta (RECETA) o curso (CURSO). En un curso, [pasos] son los módulos. */
data class ContenidoDto(
    val id: Long,
    val slug: String,
    val tipo: String,
    val titulo: String,
    val categoria: String,
    val duracion: String? = null,
    val dificultad: String? = null,
    val descripcion: String? = null,
    val pasos: List<String>? = null,
    val ingredientes: List<String>? = null,
    val productosIds: List<Long>? = null,
    val imagenUrl: String? = null,
    val videoUrl: String? = null,
    val fuenteUrl: String? = null,
    val autor: String? = null,
    val nuevo: Boolean? = null,
    val publicado: Boolean? = null,
    val creado: String? = null,
    val actualizado: String? = null,
)

/** Lo que el administrador envía al crear o editar un contenido (slug opcional). */
data class ContenidoBody(
    val slug: String?,
    val tipo: String,
    val titulo: String,
    val categoria: String,
    val duracion: String,
    val dificultad: String,
    val descripcion: String,
    val pasos: List<String>,
    val ingredientes: List<String>,
    val productosIds: List<Long>,
    val imagenUrl: String?,
    val videoUrl: String?,
    val fuenteUrl: String?,
    val autor: String,
    val nuevo: Boolean,
    val publicado: Boolean,
)

// ---------- Asesorías ----------

data class AsesoriaDto(
    val id: Long,
    val titulo: String,
    val descripcion: String? = null,
    /** VIDEOLLAMADA, PRESENCIAL o AMBAS */
    val modalidad: String? = null,
    val duracionMinutos: Int? = null,
    val activa: Boolean? = null,
)

data class AsesoriaBody(
    val titulo: String,
    val descripcion: String,
    val modalidad: String,
    val duracionMinutos: Int,
    val activa: Boolean,
)

/** Solicitud de asesoría: nombre y correo los completa el backend con la cuenta. */
data class SolicitudBody(
    /** yyyy-MM-dd, día hábil */
    val fechaPreferida: String,
    /** MANANA o TARDE */
    val horario: String,
    /** VIDEOLLAMADA o PRESENCIAL */
    val modalidad: String,
    val telefono: String,
    val mensaje: String?,
)

data class SolicitudDto(
    val id: Long,
    val asesoriaId: Long,
    val asesoriaTitulo: String? = null,
    val usuarioId: Long? = null,
    val nombre: String? = null,
    val email: String? = null,
    val telefono: String? = null,
    val fechaPreferida: String? = null,
    val horario: String? = null,
    val modalidad: String? = null,
    val mensaje: String? = null,
    /** PENDIENTE, CONFIRMADA, REALIZADA o CANCELADA */
    val estado: String,
    val notaAdmin: String? = null,
    val creado: String? = null,
    val actualizado: String? = null,
)

data class EstadoSolicitudBody(val estado: String, val notaAdmin: String?)

// ---------- Contacto ----------

data class ContactoBody(val nombre: String, val email: String, val asunto: String, val mensaje: String)

/** Un turno de la conversación con el asistente: rol "user" o "assistant". */
data class AsistenteMensaje(val rol: String, val texto: String)
data class AsistenteBody(val mensajes: List<AsistenteMensaje>)
data class AsistenteDto(val respuesta: String?)

/** Error estándar del backend: {"message": "...", "fields": {"campo": "mensaje"}} */
data class ErrorDto(val message: String?, val fields: Map<String, String>?)
