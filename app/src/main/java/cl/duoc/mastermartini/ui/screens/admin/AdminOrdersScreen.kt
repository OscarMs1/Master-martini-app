package cl.duoc.mastermartini.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mastermartini.data.model.formatClp
import cl.duoc.mastermartini.data.repository.AdminOrder
import cl.duoc.mastermartini.domain.OrderStatus
import cl.duoc.mastermartini.ui.AppViewModelProvider
import cl.duoc.mastermartini.ui.components.EmptyState
import cl.duoc.mastermartini.ui.components.MMCard
import cl.duoc.mastermartini.ui.components.MMDivider
import cl.duoc.mastermartini.ui.components.StatusBadge
import cl.duoc.mastermartini.ui.components.orderTone
import cl.duoc.mastermartini.ui.screens.learn.SearchField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FECHA = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("es", "CL"))

internal fun formatMillis(millis: Long): String = if (millis <= 0) "" else FECHA.format(Date(millis))

/** Pedidos de todos los clientes: filtro por estado, búsqueda, detalle y cambio de estado. */
@Composable
fun AdminOrdersScreen(
    onBack: () -> Unit,
    vm: AdminOrdersViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AdminTopBar("Pedidos", onBack, s.loading || s.updating, vm::refresh)
            SearchField(s.query, vm::onQuery, "Buscar por código, cliente o comuna", Modifier.padding(horizontal = 18.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(OrderFilter.entries) { f ->
                    FilterChip(selected = s.filter == f, onClick = { vm.onFilter(f) }, label = { Text(f.label) })
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Text(
                        "${s.orders.size} de ${s.total} pedidos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                s.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
                if (s.orders.isEmpty() && !s.loading) item { EmptyState("No hay pedidos con estos filtros.") }
                items(s.orders, key = { it.id }) { order -> OrderRow(order) { vm.open(order) } }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    s.selected?.let { order ->
        OrderDetailDialog(order, s.updating, onDismiss = vm::close, onChange = { vm.changeStatus(order, it) })
    }
    s.confirmCancel?.let { order ->
        AlertDialog(
            onDismissRequest = vm::dismissCancel,
            title = { Text("¿Cancelar ${order.code}?") },
            text = { Text("El pedido de ${order.customer.ifBlank { "este cliente" }} quedará cancelado. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { vm.changeStatus(order, OrderStatus.CANCELADO) }) {
                    Text("Cancelar pedido", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = vm::dismissCancel) { Text("Volver") } },
        )
    }
}

@Composable
private fun OrderRow(order: AdminOrder, onClick: () -> Unit) {
    MMCard(onClick = onClick) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${order.code} · ${formatClp(order.total)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusBadge(order.statusLabel, orderTone(order.status, order.payment))
            }
            Text(
                listOf(order.customer, order.comuna, if (order.delivery == "retiro") "Retiro" else "Despacho")
                    .filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(formatMillis(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderDetailDialog(order: AdminOrder, updating: Boolean, onDismiss: () -> Unit, onChange: (OrderStatus) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(order.code) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(order.statusLabel, orderTone(order.status, order.payment))
                Text(formatMillis(order.createdAt), style = MaterialTheme.typography.bodySmall)
                Text("Cliente", style = MaterialTheme.typography.labelLarge)
                Text(listOf(order.customer, order.email, order.phone).filter { it.isNotBlank() }.joinToString("\n"))
                Text(if (order.delivery == "retiro") "Retiro en tienda" else "Despacho a domicilio", style = MaterialTheme.typography.labelLarge)
                if (order.delivery != "retiro") {
                    Text(listOf(order.address, order.comuna, order.region).filter { it.isNotBlank() }.joinToString(", "))
                }
                Text("Productos", style = MaterialTheme.typography.labelLarge)
                order.lines.forEach { l ->
                    Text("• ${l.nombre} x${l.cantidad}" + (l.precioUnitario?.let { " · ${formatClp(it)} c/u" } ?: ""))
                }
                MMDivider()
                Text("Subtotal ${formatClp(order.subtotal)} · Descuento ${formatClp(order.discount)} · Despacho ${formatClp(order.shipping)}",
                    style = MaterialTheme.typography.bodySmall)
                Text("Total ${formatClp(order.total)} · Pago ${order.payment.lowercase()}", style = MaterialTheme.typography.titleSmall)
                val next = order.nextStatuses
                if (next.isEmpty()) {
                    Text(
                        if (order.status == null) "Pago rechazado: este pedido no tiene seguimiento."
                        else "Estado final: ya no se puede cambiar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("Cambiar estado a", style = MaterialTheme.typography.labelLarge)
                    // Solo transiciones válidas según el contrato (hacia adelante o cancelar).
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        next.forEach { st ->
                            if (st == OrderStatus.CANCELADO) {
                                OutlinedButton(onClick = { onChange(st) }, enabled = !updating) {
                                    Text("Cancelar pedido", color = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                Button(onClick = { onChange(st) }, enabled = !updating) { Text(st.label) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        modifier = Modifier.fillMaxWidth(),
    )
}
