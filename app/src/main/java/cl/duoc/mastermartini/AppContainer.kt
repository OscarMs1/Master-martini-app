package cl.duoc.mastermartini

import android.content.Context
import cl.duoc.mastermartini.data.local.AppDatabase
import cl.duoc.mastermartini.data.local.RegionCatalog
import cl.duoc.mastermartini.data.local.SettingsDataStore
import cl.duoc.mastermartini.data.remote.ApiClient
import cl.duoc.mastermartini.data.remote.MealDbClient
import cl.duoc.mastermartini.data.remote.MlKitRecipeTranslator
import cl.duoc.mastermartini.data.remote.TokenStore
import cl.duoc.mastermartini.data.repository.AddressRepository
import cl.duoc.mastermartini.data.repository.AdminAdvisoryRepository
import cl.duoc.mastermartini.data.repository.AdminContentRepository
import cl.duoc.mastermartini.data.repository.AdminOrderRepository
import cl.duoc.mastermartini.data.repository.AssistantRepository
import cl.duoc.mastermartini.data.repository.ClassRepository
import cl.duoc.mastermartini.data.repository.FavoriteRepository
import cl.duoc.mastermartini.data.repository.ContentRepository
import cl.duoc.mastermartini.data.repository.ProductRepository
import cl.duoc.mastermartini.data.repository.QuoteRepository
import cl.duoc.mastermartini.data.repository.ReservationRepository
import cl.duoc.mastermartini.data.repository.ReviewRepository
import cl.duoc.mastermartini.data.repository.WorldRecipeRepository
import cl.duoc.mastermartini.data.repository.UserRepository
import cl.duoc.mastermartini.device.ContactHelper
import cl.duoc.mastermartini.device.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Inyección de dependencias manual: crea una sola vez cada repositorio
 * y los comparte con los ViewModels (ver ui/AppViewModelProvider).
 *
 * La app se conecta al backend de Master Martini en [BuildConfig.API_BASE_URL]
 * (por defecto http://10.0.2.2:8095/, que es el PC visto desde el emulador de Android).
 */
class AppContainer(context: Context) {
    private val db = AppDatabase.get(context)
    /** Tareas que no dependen de una pantalla (cerrar la sesión vencida, actualizar el perfil). */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsDataStore(context)
    val regions = RegionCatalog.load(context)

    private val tokens = TokenStore(context)
    val api = ApiClient(BuildConfig.API_BASE_URL, tokens, onSessionExpired = {
        appScope.launch { users.onSessionExpired() }
    })

    /** Contenido de "Aprende", cursos y asesorías (servicio contenidos del backend, caché en memoria). */
    val content = ContentRepository(api)
    val users: UserRepository = UserRepository(db.userDao(), settings, api, tokens)
    val products = ProductRepository(api)
    val classes = ClassRepository(api)
    val quotes = QuoteRepository(db.quoteDao(), settings, api)
    val reservations = ReservationRepository(settings, api)
    val addresses = AddressRepository(api)
    val favorites = FavoriteRepository(api)
    val reviews = ReviewRepository(api)
    /** Asistente virtual "Martini" (el chatbot de la web, en el backend). */
    val assistant = AssistantRepository(api)
    /** API externa pública (TheMealDB) con traducción al español en el dispositivo (ML Kit). */
    val worldRecipes = WorldRecipeRepository(MealDbClient(), MlKitRecipeTranslator())

    // Panel de administración (el backend exige el rol ADMINISTRADOR en cada ruta /admin).
    val adminOrders = AdminOrderRepository(api)
    val adminContent = AdminContentRepository(api, content)
    val adminAdvisories = AdminAdvisoryRepository(api, content)

    val notifications = NotificationHelper(context)
    val contact = ContactHelper

    init {
        // Contenido y asesorías se descargan al iniciar; las pantallas permiten reintentar.
        appScope.launch { content.refresh() }
        appScope.launch {
            // Sesión guardada por una versión anterior de la app (sin token): se pide iniciar sesión de nuevo.
            if (users.hasBrokenSession()) users.logout() else users.refreshProfile()
        }
        // Direcciones y favoritos pertenecen a la cuenta: se cargan al iniciar sesión y se borran al salir.
        appScope.launch {
            users.currentUser.map { it?.id }.distinctUntilChanged().collect { id ->
                if (id == null) { addresses.clear(); favorites.clear() }
                else { launch { addresses.refresh() }; launch { favorites.refresh() } }
            }
        }
    }
}
