package cl.duoc.mastermartini.data.remote

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * API externa pública TheMealDB (https://www.themealdb.com/api.php): recetas del mundo, gratis y
 * sin clave. La app la usa en Aprende → "Recetas con nuestros productos". Es independiente del
 * backend de Master Martini: no lleva token ni pasa por el gateway.
 */
interface MealDbApi {
    /** Lista resumida (id, nombre y foto) de una categoría, p. ej. "Dessert". */
    @GET("filter.php")
    suspend fun porCategoria(@Query("c") categoria: String): MealsDto

    /** Recetas que usan un ingrediente (en inglés, con "_" en vez de espacios: "Dark_Chocolate"). */
    @GET("filter.php")
    suspend fun porIngrediente(@Query("i") ingrediente: String): MealsDto

    /** Receta completa por id. */
    @GET("lookup.php")
    suspend fun receta(@Query("i") id: String): MealsDto
}

/**
 * TheMealDB responde `{"meals": [ {...} ]}` con campos planos (strIngredient1..20, strMeasure1..20),
 * por eso cada receta se lee como un mapa de texto. `meals` es null cuando no hay resultados.
 */
data class MealsDto(val meals: List<Map<String, String?>>?)

class MealDbClient(baseUrl: String = BASE_URL) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val api: MealDbApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(http)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(MealDbApi::class.java)

    /** Ejecuta la llamada y traduce los errores a un mensaje para el usuario. */
    suspend fun <T> llamar(bloque: suspend MealDbApi.() -> T): T = try {
        api.bloque()
    } catch (e: HttpException) {
        throw ApiException(e.code(), "El servicio de recetas externo no respondió (${e.code()}). Inténtalo más tarde.")
    } catch (e: IOException) {
        throw ApiException(0, "No se pudo conectar con TheMealDB. Revisa tu conexión a internet.")
    } catch (e: com.google.gson.JsonParseException) {
        throw ApiException(0, "El servicio de recetas externo respondió con un formato inesperado.")
    }

    companion object {
        const val BASE_URL = "https://www.themealdb.com/api/json/v1/1/"
    }
}
