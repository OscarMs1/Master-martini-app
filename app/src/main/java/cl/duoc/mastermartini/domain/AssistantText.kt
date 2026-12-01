package cl.duoc.mastermartini.domain

/** Pantallas de la app a las que el asistente puede llevar al usuario. */
enum class AssistantLink(val label: String) {
    CATALOG("Ver catálogo"),
    CLASSES("Ver clases"),
    CART("Ir al carrito"),
    ACCOUNT("Ir a Mi cuenta"),
}

/** Respuesta lista para mostrar: líneas de texto y accesos a pantallas de la app. */
data class AssistantReply(val lines: List<String>, val links: List<AssistantLink>)

/**
 * El asistente es el mismo de la web y menciona rutas del sitio ("/catalogo", "/clases"…).
 * En la app esas rutas se reemplazan por el nombre de la pantalla y se ofrecen como botones.
 */
object AssistantText {
    private val ROUTE = Regex("/(catalogo|ofertas|clases|novedades|nosotros|contacto|carrito|mi-cuenta|login|registro|producto/\\d+)\\b")
    private val BULLET = Regex("^\\s*[-•*]\\s+")
    private val BOLD = Regex("\\*\\*(.+?)\\*\\*")

    fun parse(raw: String): AssistantReply {
        val links = linkedSetOf<AssistantLink>()
        val lines = raw.trim().lines()
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }
            .map { line ->
                val bullet = BULLET.containsMatchIn(line)
                val text = ROUTE.replace(BOLD.replace(line.replace(BULLET, ""), "$1")) { m ->
                    val route = m.groupValues[1]
                    linkFor(route)?.let(links::add)
                    nameFor(route)
                }
                if (bullet) "• $text" else text
            }
        return AssistantReply(lines, links.toList())
    }

    private fun linkFor(route: String): AssistantLink? = when {
        route == "catalogo" || route == "ofertas" || route.startsWith("producto/") -> AssistantLink.CATALOG
        route == "clases" -> AssistantLink.CLASSES
        route == "carrito" -> AssistantLink.CART
        route == "mi-cuenta" || route == "contacto" -> AssistantLink.ACCOUNT
        else -> null
    }

    private fun nameFor(route: String): String = when {
        route == "catalogo" || route.startsWith("producto/") -> "Catálogo"
        route == "ofertas" -> "Catálogo (ofertas)"
        route == "clases" -> "Clases"
        route == "carrito" -> "Carrito"
        route == "mi-cuenta" -> "Mi cuenta"
        route == "contacto" -> "Cuenta → Contacto"
        route == "novedades" -> "Novedades (en la web)"
        route == "nosotros" -> "Nosotros (en la web)"
        else -> "tu cuenta" // login / registro: en la app ya hay sesión
    }
}
