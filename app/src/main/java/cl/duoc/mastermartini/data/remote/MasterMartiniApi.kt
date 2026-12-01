package cl.duoc.mastermartini.data.remote

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Rutas del backend que usa la app. Es la misma API que usa la página web (documentada en
 * Swagger: /swagger-ui.html). El token JWT lo agrega [ApiClient] automáticamente.
 */
interface MasterMartiniApi {
    // Cuentas. La app usa /auth/token (no /auth/login): recibe el refreshToken en el JSON,
    // porque no usa cookies como la web.
    @POST("api/v1/auth/token")
    suspend fun login(@Body body: LoginBody): TokenDto

    @POST("api/v1/auth/registro")
    suspend fun registro(@Body body: RegistroBody): UsuarioDto

    @GET("api/v1/auth/me")
    suspend fun yo(): UsuarioDto

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body body: RefreshBody)

    // Catálogo
    @GET("api/v1/productos")
    suspend fun productos(): List<ProductoDto>

    @POST("api/v1/productos")
    suspend fun crearProducto(@Body body: ProductoBody): ProductoDto

    @PUT("api/v1/productos/{id}")
    suspend fun editarProducto(@Path("id") id: Long, @Body body: ProductoBody): ProductoDto

    @DELETE("api/v1/productos/{id}")
    suspend fun eliminarProducto(@Path("id") id: Long)

    @Multipart
    @POST("api/v1/admin/imagenes")
    suspend fun subirImagen(@Part archivo: MultipartBody.Part): ImagenSubidaDto

    // Pedidos
    @POST("api/v1/pedidos")
    suspend fun crearPedido(@Body body: PedidoBody): PedidoDto

    @GET("api/v1/pedidos/mis-pedidos")
    suspend fun misPedidos(): List<PedidoDto>

    // Clases
    @GET("api/v1/clases")
    suspend fun clases(): List<ClaseDto>

    @POST("api/v1/inscripciones")
    suspend fun inscribir(@Body body: InscripcionBody): InscripcionDto

    @GET("api/v1/inscripciones/mis-inscripciones")
    suspend fun misInscripciones(): List<InscripcionDto>

    // Direcciones guardadas (máximo 5 por cuenta, las mismas de la web)
    @GET("api/v1/direcciones")
    suspend fun direcciones(): List<DireccionDto>

    @POST("api/v1/direcciones")
    suspend fun guardarDireccion(@Body body: DireccionBody)

    @DELETE("api/v1/direcciones/{id}")
    suspend fun borrarDireccion(@Path("id") id: Long)

    // Favoritos
    @GET("api/v1/favoritos")
    suspend fun favoritos(): List<FavoritoDto>

    @POST("api/v1/favoritos/{id}")
    suspend fun agregarFavorito(@Path("id") productoId: Long)

    @DELETE("api/v1/favoritos/{id}")
    suspend fun quitarFavorito(@Path("id") productoId: Long)

    // Reseñas de productos (las mismas de la ficha en la web). Una por cliente y producto.
    @GET("api/v1/resenas/producto/{id}")
    suspend fun resenas(@Path("id") productoId: Long): ResenasDto

    @POST("api/v1/resenas/producto/{id}")
    suspend fun opinar(@Path("id") productoId: Long, @Body body: OpinionBody)

    @DELETE("api/v1/resenas/{id}")
    suspend fun borrarResena(@Path("id") id: Long)

    // Pedidos: administración (seguimiento del pedido)
    @GET("api/v1/admin/pedidos")
    suspend fun adminPedidos(): List<PedidoDto>

    @PATCH("api/v1/admin/pedidos/{id}/estado")
    suspend fun cambiarEstadoPedido(@Path("id") id: Long, @Body body: EstadoPedidoBody): PedidoDto

    // Contenido de "Aprende" (fichas técnicas, recetas y cursos). Público: solo publicados.
    @GET("api/v1/contenidos")
    suspend fun contenidos(@Query("tipo") tipo: String? = null): List<ContenidoDto>

    @GET("api/v1/contenidos/{idOSlug}")
    suspend fun contenido(@Path("idOSlug") idOSlug: String): ContenidoDto

    @GET("api/v1/admin/contenidos")
    suspend fun adminContenidos(): List<ContenidoDto>

    @POST("api/v1/admin/contenidos")
    suspend fun crearContenido(@Body body: ContenidoBody): ContenidoDto

    @PUT("api/v1/admin/contenidos/{id}")
    suspend fun editarContenido(@Path("id") id: Long, @Body body: ContenidoBody): ContenidoDto

    @DELETE("api/v1/admin/contenidos/{id}")
    suspend fun eliminarContenido(@Path("id") id: Long)

    /** Video local (mp4/webm, máximo 60 MB) cuando el backend no usa S3. */
    @Multipart
    @POST("api/v1/admin/videos/archivo")
    suspend fun subirVideo(@Part archivo: MultipartBody.Part): ImagenSubidaDto

    // Asesorías
    @GET("api/v1/asesorias")
    suspend fun asesorias(): List<AsesoriaDto>

    @POST("api/v1/asesorias/{id}/solicitudes")
    suspend fun solicitarAsesoria(@Path("id") asesoriaId: Long, @Body body: SolicitudBody): SolicitudDto

    @GET("api/v1/asesorias/mis-solicitudes")
    suspend fun misSolicitudes(): List<SolicitudDto>

    @POST("api/v1/asesorias/solicitudes/{id}/cancelar")
    suspend fun cancelarSolicitud(@Path("id") id: Long): SolicitudDto

    @GET("api/v1/admin/asesorias")
    suspend fun adminAsesorias(): List<AsesoriaDto>

    @POST("api/v1/admin/asesorias")
    suspend fun crearAsesoria(@Body body: AsesoriaBody): AsesoriaDto

    @PUT("api/v1/admin/asesorias/{id}")
    suspend fun editarAsesoria(@Path("id") id: Long, @Body body: AsesoriaBody): AsesoriaDto

    @DELETE("api/v1/admin/asesorias/{id}")
    suspend fun eliminarAsesoria(@Path("id") id: Long)

    @GET("api/v1/admin/asesorias/solicitudes")
    suspend fun adminSolicitudes(@Query("estado") estado: String? = null): List<SolicitudDto>

    @PATCH("api/v1/admin/asesorias/solicitudes/{id}")
    suspend fun cambiarEstadoSolicitud(@Path("id") id: Long, @Body body: EstadoSolicitudBody): SolicitudDto

    // Contacto
    @POST("api/v1/contactos")
    suspend fun contacto(@Body body: ContactoBody)

    // Asistente virtual "Martini" (el mismo chatbot de la web). Público: no exige sesión.
    @POST("api/v1/asistente")
    suspend fun asistente(@Body body: AsistenteBody): AsistenteDto
}
