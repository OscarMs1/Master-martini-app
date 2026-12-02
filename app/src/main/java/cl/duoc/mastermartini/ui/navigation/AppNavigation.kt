package cl.duoc.mastermartini.ui.navigation

import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.mastermartini.MasterMartiniApp

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cl.duoc.mastermartini.ui.screens.account.AccountScreen
import cl.duoc.mastermartini.ui.screens.account.AddressesScreen
import cl.duoc.mastermartini.ui.screens.account.EditProfileScreen
import cl.duoc.mastermartini.ui.screens.auth.LoginScreen
import cl.duoc.mastermartini.ui.screens.auth.RegisterScreen
import cl.duoc.mastermartini.ui.screens.catalog.AdminCatalogScreen
import cl.duoc.mastermartini.ui.screens.catalog.CatalogScreen
import cl.duoc.mastermartini.ui.screens.catalog.ProductReviewsScreen
import cl.duoc.mastermartini.ui.screens.catalog.QuoteFormScreen
import cl.duoc.mastermartini.ui.screens.home.HomeScreen
import cl.duoc.mastermartini.ui.screens.learn.LearnDetailScreen
import cl.duoc.mastermartini.ui.screens.learn.LearnScreen
import cl.duoc.mastermartini.ui.screens.learn.WorldDessertDetailScreen
import cl.duoc.mastermartini.ui.screens.learn.WorldDessertsScreen
import cl.duoc.mastermartini.domain.AssistantLink
import cl.duoc.mastermartini.ui.screens.assistant.AssistantScreen
import cl.duoc.mastermartini.ui.screens.services.BookingScreen
import cl.duoc.mastermartini.ui.screens.services.ServicesScreen
import cl.duoc.mastermartini.ui.screens.admin.AdminAdvisoryScreen
import cl.duoc.mastermartini.ui.screens.admin.AdminContentEditScreen
import cl.duoc.mastermartini.ui.screens.admin.AdminContentScreen
import cl.duoc.mastermartini.ui.screens.admin.AdminGate
import cl.duoc.mastermartini.ui.screens.admin.AdminHomeScreen
import cl.duoc.mastermartini.ui.screens.admin.AdminOrdersScreen
import kotlinx.coroutines.flow.map

/** Todas las rutas de la app en un solo lugar. */
object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val LEARN = "learn?tab={tab}&category={category}"
    const val CATALOG = "catalog"
    const val SERVICES = "services"
    const val ACCOUNT = "account"
    const val LEARN_DETAIL = "learn/detail/{id}"
    const val QUOTE = "quote"
    const val BOOKING = "booking/{id}"
    const val EDIT_PROFILE = "profile/edit"
    const val ADMIN_CATALOG = "catalog/admin"
    const val ADDRESSES = "account/addresses"
    const val REVIEWS = "catalog/product/{id}/reviews"
    const val WORLD_DESSERTS = "learn/world"
    const val WORLD_DESSERT = "learn/world/{id}"
    const val ASSISTANT = "assistant"
    // Panel de administración (solo cuentas ADMINISTRADOR)
    const val ADMIN = "admin"
    const val ADMIN_ORDERS = "admin/orders"
    const val ADMIN_CONTENT = "admin/content"
    const val ADMIN_CONTENT_EDIT = "admin/content/edit?id={id}"
    const val ADMIN_ADVISORIES = "admin/advisories"

    fun learn(tab: String? = null, category: String? = null): String = buildString {
        append("learn")
        if (tab != null || category != null) {
            append("?tab=${tab ?: "RECIPE"}")
            if (category != null) append("&category=${Uri.encode(category)}")
        }
    }
    fun learnDetail(id: String) = "learn/detail/$id"
    fun booking(id: String) = "booking/$id"
    fun worldDessert(id: String) = "learn/world/${Uri.encode(id)}"
    fun reviews(productId: String) = "catalog/product/${Uri.encode(productId)}/reviews"
    fun adminContentEdit(id: Long?) = if (id == null) "admin/content/edit" else "admin/content/edit?id=$id"
}

private data class Tab(val route: String, val navRoute: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val TABS = listOf(
    Tab(Routes.HOME, Routes.HOME, "Inicio", Icons.Outlined.Home, Icons.Filled.Home),
    Tab(Routes.LEARN, Routes.learn(), "Aprende", Icons.Outlined.MenuBook, Icons.Filled.MenuBook),
    Tab(Routes.CATALOG, Routes.CATALOG, "Catálogo", Icons.Outlined.ShoppingBag, Icons.Filled.ShoppingBag),
    Tab(Routes.ACCOUNT, Routes.ACCOUNT, "Cuenta", Icons.Outlined.Person, Icons.Filled.Person),
)

// ---------- Transiciones entre pantallas ----------
private const val DURATION = 320
private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushEnter(): EnterTransition =
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(DURATION)) + fadeIn(tween(DURATION))
private fun AnimatedContentTransitionScope<NavBackStackEntry>.pushExit(): ExitTransition =
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(DURATION), targetOffset = { it / 4 }) + fadeOut(tween(DURATION))
private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnter(): EnterTransition =
    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(DURATION), initialOffset = { it / 4 }) + fadeIn(tween(DURATION))
private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExit(): ExitTransition =
    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(DURATION)) + fadeOut(tween(DURATION))

@Composable
fun AppNavigation(isLogged: Boolean, navController: NavHostController = rememberNavController()) {
    val snackbar = remember { SnackbarHostState() }
    // Se fija al iniciar: login/logout después navegan explícitamente (no recrean el grafo).
    val startDestination = remember { if (isLogged) Routes.HOME else Routes.LOGIN }
    val backStack by navController.currentBackStackEntryAsState()
    val currentDestination = backStack?.destination
    val showBottomBar = currentDestination?.route in (TABS.map { it.route } + Routes.SERVICES)
    // Botón del asistente en las pestañas; en Catálogo no, para no tapar la barra del carrito.
    val showAssistant = showBottomBar && currentDestination?.route != Routes.CATALOG

    // Si la sesión termina sola (refresh token vencido o revocado), se vuelve al login.
    androidx.compose.runtime.LaunchedEffect(isLogged) {
        val route = navController.currentDestination?.route
        if (!isLogged && route != null && route != Routes.LOGIN && route != Routes.REGISTER) {
            navController.navigate(Routes.LOGIN) { popUpTo(navController.graph.id) { inclusive = true } }
        }
    }

    // Navegar entre pestañas sin apilar pantallas y conservando su estado.
    fun goToTab(route: String) = navController.navigate(route) {
        // Inicio siempre queda en la base de la pila después del login.
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    fun goHomeClearingAuth() = navController.navigate(Routes.HOME) {
        popUpTo(navController.graph.id) { inclusive = true }
    }

    Scaffold(
        // Los insets (barra de estado) los maneja cada pantalla; así no se duplican
        // en las pantallas de detalle que tienen su propio TopAppBar.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            AnimatedVisibility(visible = showAssistant, enter = fadeIn(), exit = fadeOut()) {
                // Botón pequeño y de color suave: está disponible sin tapar el contenido.
                SmallFloatingActionButton(
                    onClick = { navController.navigate(Routes.ASSISTANT) },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp, pressedElevation = 6.dp),
                ) { Icon(Icons.Outlined.SupportAgent, contentDescription = "Pregúntale a Martini, el asistente virtual") }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                Column {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f), tonalElevation = 0.dp) {
                    TABS.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        val scale by animateFloatAsState(if (selected) 1.15f else 1f, label = "tabIcon")
                        NavigationBarItem(
                            selected = selected,
                            onClick = { goToTab(tab.navRoute) },
                            icon = {
                                Icon(
                                    if (selected) tab.selectedIcon else tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.scale(scale),
                                )
                            },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    }
                }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(250)) },
            exitTransition = { fadeOut(tween(200)) },
        ) {
            // ----- Autenticación -----
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoggedIn = ::goHomeClearingAuth,
                    onGoToRegister = { navController.navigate(Routes.REGISTER) },
                )
            }
            composable(
                Routes.REGISTER,
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                RegisterScreen(
                    onRegistered = ::goHomeClearingAuth,
                    onGoToLogin = {
                        if (!navController.popBackStack(Routes.LOGIN, inclusive = false)) {
                            navController.navigate(Routes.LOGIN) { popUpTo(Routes.REGISTER) { inclusive = true } }
                        }
                    },
                )
            }

            // ----- Pestañas -----
            composable(Routes.HOME) { TabFrame {
                HomeScreen(
                    onOpenContent = { navController.navigate(Routes.learnDetail(it)) },
                    onSeeAllRecipes = { goToTab(Routes.learn("RECIPE")) },
                    onExploreCategory = { category -> goToTab(Routes.learn("RECIPE", category)) },
                    onOpenServices = { goToTab(Routes.SERVICES) },
                )
            } }
            composable(
                Routes.LEARN,
                arguments = listOf(
                    navArgument("tab") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("category") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { TabFrame {
                LearnScreen(
                    onOpenContent = { navController.navigate(Routes.learnDetail(it)) },
                    onOpenWorldDesserts = { navController.navigate(Routes.WORLD_DESSERTS) },
                )
            } }
            composable(Routes.CATALOG) { TabFrame {
                CatalogScreen(
                    onSendQuote = { navController.navigate(Routes.QUOTE) },
                    onOpenReviews = { navController.navigate(Routes.reviews(it)) },
                )
            } }
            composable(Routes.SERVICES) { TabFrame {
                ServicesScreen(
                    onBookAdvisory = { navController.navigate(Routes.booking(it)) },
                    onOpenCourse = { navController.navigate(Routes.learnDetail(it)) },
                    snackbar = snackbar,
                )
            } }
            composable(Routes.ACCOUNT) { TabFrame {
                AccountScreen(
                    onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                    onManageAddresses = { navController.navigate(Routes.ADDRESSES) },
                    onOpenCart = { navController.navigate(Routes.QUOTE) },
                    onGoToCatalog = { goToTab(Routes.CATALOG) },
                    onAdminCatalog = { navController.navigate(Routes.ADMIN) },
                    onLoggedOut = {
                        navController.navigate(Routes.LOGIN) { popUpTo(navController.graph.id) { inclusive = true } }
                    },
                    snackbar = snackbar,
                )
            } }

            // ----- Pantallas de detalle / formularios -----
            composable(
                Routes.LEARN_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                LearnDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCatalog = { goToTab(Routes.CATALOG) },
                )
            }
            composable(
                Routes.QUOTE,
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                QuoteFormScreen(
                    onBack = { navController.popBackStack() },
                    onDone = { navController.popBackStack() },
                )
            }
            composable(
                Routes.BOOKING,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                BookingScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ADMIN_CATALOG) {
                val context = LocalContext.current
                val container = (context.applicationContext as MasterMartiniApp).container
                val loggedUser by container.users.currentUser.collectAsStateWithLifecycle(initialValue = null)
                AdminCatalogScreen(
                    repository = container.products,
                    isAdmin = loggedUser?.isAdmin == true,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                Routes.ADMIN,
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                AdminOnly(onBack = { navController.popBackStack() }) {
                    AdminHomeScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProducts = { navController.navigate(Routes.ADMIN_CATALOG) },
                        onOpenOrders = { navController.navigate(Routes.ADMIN_ORDERS) },
                        onOpenContent = { navController.navigate(Routes.ADMIN_CONTENT) },
                        onOpenAdvisories = { navController.navigate(Routes.ADMIN_ADVISORIES) },
                    )
                }
            }
            composable(Routes.ADMIN_ORDERS) {
                AdminOnly(onBack = { navController.popBackStack() }) {
                    AdminOrdersScreen(onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.ADMIN_CONTENT) {
                AdminOnly(onBack = { navController.popBackStack() }) {
                    AdminContentScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate(Routes.adminContentEdit(id)) },
                    )
                }
            }
            composable(
                Routes.ADMIN_CONTENT_EDIT,
                arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                AdminOnly(onBack = { navController.popBackStack() }) {
                    AdminContentEditScreen(onBack = { navController.popBackStack() })
                }
            }
            composable(Routes.ADMIN_ADVISORIES) {
                AdminOnly(onBack = { navController.popBackStack() }) {
                    AdminAdvisoryScreen(onBack = { navController.popBackStack() })
                }
            }
            composable(
                Routes.EDIT_PROFILE,
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                EditProfileScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.ADDRESSES,
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                AddressesScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.REVIEWS,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                ProductReviewsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.WORLD_DESSERTS,
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                WorldDessertsScreen(
                    onBack = { navController.popBackStack() },
                    onOpen = { navController.navigate(Routes.worldDessert(it)) },
                )
            }
            composable(
                Routes.WORLD_DESSERT,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                WorldDessertDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCatalog = { goToTab(Routes.CATALOG) },
                )
            }
            composable(
                Routes.ASSISTANT,
                enterTransition = { pushEnter() }, exitTransition = { pushExit() },
                popEnterTransition = { popEnter() }, popExitTransition = { popExit() },
            ) {
                AssistantScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLink = { link ->
                        when (link) {
                            AssistantLink.CATALOG -> goToTab(Routes.CATALOG)
                            AssistantLink.CLASSES -> goToTab(Routes.SERVICES)
                            AssistantLink.ACCOUNT -> goToTab(Routes.ACCOUNT)
                            AssistantLink.CART -> navController.navigate(Routes.QUOTE)
                        }
                    },
                )
            }
        }
    }
}

/**
 * Solo muestra [content] a cuentas ADMINISTRADOR (protege la navegación directa).
 * Mientras se lee la sesión no se muestra nada, para no parpadear con "Acceso restringido".
 */
@Composable
private fun AdminOnly(onBack: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val users = remember(context) { (context.applicationContext as MasterMartiniApp).container.users }
    val isAdmin by remember(users) { users.currentUser.map { it?.isAdmin == true } }
        .collectAsStateWithLifecycle(initialValue = null)
    when (isAdmin) {
        null -> Box(Modifier.fillMaxWidth())
        else -> AdminGate(isAdmin == true, onBack, content)
    }
}

/** Las pestañas no tienen TopAppBar: respetan la barra de estado con este marco. */
@Composable
private fun TabFrame(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().statusBarsPadding(), contentAlignment = Alignment.TopCenter) { Box(Modifier.widthIn(max = 840.dp).fillMaxWidth()) { content() } }
}
