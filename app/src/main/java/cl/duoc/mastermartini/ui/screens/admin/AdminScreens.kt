package cl.duoc.mastermartini.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mastermartini.ui.AppViewModelProvider
import cl.duoc.mastermartini.ui.components.MMCard

/**
 * Protege la navegación directa a las pantallas de administración. El backend vuelve a comprobar el
 * rol ADMINISTRADOR en cada solicitud a las rutas /api/v1/admin.
 */
@Composable
fun AdminGate(isAdmin: Boolean, onBack: () -> Unit, content: @Composable () -> Unit) {
    if (isAdmin) { content(); return }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Acceso restringido", style = MaterialTheme.typography.headlineSmall)
        Text("Ingresa con una cuenta de administración para usar este panel.")
        TextButton(onClick = onBack) { Text("Volver") }
    }
}

/** Barra superior común de las secciones del panel (volver, título y actualizar). */
@Composable
fun AdminTopBar(title: String, onBack: () -> Unit, loading: Boolean, onRefresh: () -> Unit, backLabel: String = "Volver al panel") {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backLabel) }
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        if (loading) CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), strokeWidth = 2.dp)
        else IconButton(onClick = onRefresh) { Icon(Icons.Outlined.Refresh, contentDescription = "Actualizar") }
    }
}

/** Panel de administración: resumen con contadores y acceso a cada sección. */
@Composable
fun AdminHomeScreen(
    onBack: () -> Unit,
    onOpenProducts: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenContent: () -> Unit,
    onOpenAdvisories: () -> Unit,
    vm: AdminHomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AdminTopBar("Panel de administración", onBack, s.loading, vm::refresh, backLabel = "Volver a Mi cuenta")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Los cambios se ven también en la página web.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CounterCard("Pedidos por preparar", s.ordersToPrepare, Modifier.weight(1f), onOpenOrders)
                CounterCard("Solicitudes pendientes", s.pendingRequests, Modifier.weight(1f), onOpenAdvisories)
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            SectionCard(Icons.Outlined.Inventory2, "Productos", "Precios, stock, fotos y destacados del catálogo", onOpenProducts)
            SectionCard(Icons.Outlined.LocalShipping, "Pedidos",
                "Seguimiento de pedidos: ${s.ordersToPrepare} por preparar", onOpenOrders)
            SectionCard(Icons.Outlined.MenuBook, "Aprende",
                "Fichas técnicas, recetas y cursos: ${s.contents} en total" + if (s.drafts > 0) " · ${s.drafts} sin publicar" else "",
                onOpenContent)
            SectionCard(Icons.Outlined.SupportAgent, "Asesorías",
                "${s.activeOffers} ofertas activas · ${s.pendingRequests} solicitudes pendientes", onOpenAdvisories)
        }
    }
}

@Composable
private fun CounterCard(label: String, value: Int, modifier: Modifier, onClick: () -> Unit) {
    MMCard(modifier.semantics(mergeDescendants = true) { contentDescription = "$label: $value" },
        onClick = onClick, container = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.padding(16.dp)) {
            Text(value.toString(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionCard(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    MMCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
