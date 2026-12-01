package cl.duoc.mastermartini.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mastermartini.data.model.Advisory
import cl.duoc.mastermartini.data.repository.AdminAdvisoryRequest
import cl.duoc.mastermartini.domain.AdvisoryModality
import cl.duoc.mastermartini.domain.AdvisorySlot
import cl.duoc.mastermartini.domain.AdvisoryStatus
import cl.duoc.mastermartini.ui.AppViewModelProvider
import cl.duoc.mastermartini.ui.components.EmptyState
import cl.duoc.mastermartini.ui.components.FieldMessage
import cl.duoc.mastermartini.ui.components.MMCard
import cl.duoc.mastermartini.ui.components.StatusBadge
import cl.duoc.mastermartini.ui.components.StatusTone
import cl.duoc.mastermartini.ui.components.advisoryTone

/** Asesorías: bandeja de solicitudes (confirmar, marcar realizada, cancelar) y ofertas (CRUD). */
@Composable
fun AdminAdvisoryScreen(
    onBack: () -> Unit,
    vm: AdminAdvisoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val counts by vm.counts.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AdminTopBar("Asesorías", onBack, s.loading || s.updating, vm::refresh)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                AdvisoryTab.entries.forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = s.tab == t,
                        onClick = { vm.onTab(t) },
                        shape = SegmentedButtonDefaults.itemShape(i, AdvisoryTab.entries.size),
                    ) { Text(t.label) }
                }
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) }
            when (s.tab) {
                AdvisoryTab.REQUESTS -> RequestsTab(s, counts, vm)
                AdvisoryTab.OFFERS -> OffersTab(s, vm)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    s.action?.let { a ->
        AlertDialog(
            onDismissRequest = vm::dismissAction,
            title = { Text(actionTitle(a.target)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${a.request.name} · ${a.request.advisoryTitle}\n${a.request.dateLabel}")
                    OutlinedTextField(
                        value = a.note.value,
                        onValueChange = vm::onActionNote,
                        label = { Text("Nota para el cliente (opcional)") },
                        placeholder = { Text(if (a.target == AdvisoryStatus.CONFIRMADA) "Ej: Te llamamos el martes a las 10:00" else "") },
                        minLines = 2,
                        isError = a.note.error != null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FieldMessage(a.note.error, "${a.note.value.length}/500")
                }
            },
            confirmButton = {
                TextButton(onClick = vm::confirmAction, enabled = a.note.error == null) {
                    Text(
                        actionTitle(a.target),
                        color = if (a.target == AdvisoryStatus.CANCELADA) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            },
            dismissButton = { TextButton(onClick = vm::dismissAction) { Text("Volver") } },
        )
    }
    s.form?.let { OfferDialog(it, vm) }
    s.deleting?.let { a ->
        AlertDialog(
            onDismissRequest = vm::dismissDelete,
            title = { Text("Eliminar asesoría") },
            text = { Text("¿Eliminar «${a.title}»? Si ya tiene solicitudes, quedará desactivada en vez de borrarse.") },
            confirmButton = { TextButton(onClick = vm::confirmDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = vm::dismissDelete) { Text("Cancelar") } },
        )
    }
}

private fun actionTitle(target: AdvisoryStatus) = when (target) {
    AdvisoryStatus.CONFIRMADA -> "Confirmar"
    AdvisoryStatus.REALIZADA -> "Marcar realizada"
    AdvisoryStatus.CANCELADA -> "Cancelar solicitud"
    AdvisoryStatus.PENDIENTE -> "Dejar pendiente"
}

@Composable
private fun RequestsTab(s: AdminAdvisoryUiState, counts: Map<AdvisoryStatus?, Int>, vm: AdminAdvisoryViewModel) {
    val filters: List<AdvisoryStatus?> = listOf(AdvisoryStatus.PENDIENTE, AdvisoryStatus.CONFIRMADA, null, AdvisoryStatus.REALIZADA, AdvisoryStatus.CANCELADA)
    LazyRow(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filters) { f ->
            FilterChip(
                selected = s.statusFilter == f,
                onClick = { vm.onStatusFilter(f) },
                label = { Text("${f?.label ?: "Todas"} (${counts[f] ?: 0})") },
            )
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (s.requests.isEmpty() && !s.loading) item { EmptyState("No hay solicitudes en este estado.") }
        items(s.requests, key = { it.id }) { r -> RequestCard(r, enabled = !s.updating) { target -> vm.askAction(r, target) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RequestCard(r: AdminAdvisoryRequest, enabled: Boolean, onAction: (AdvisoryStatus) -> Unit) {
    MMCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.advisoryTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusBadge(r.status?.label ?: "—", advisoryTone(r.status))
            }
            Text(r.dateLabel, style = MaterialTheme.typography.bodyMedium)
            Text(
                listOfNotNull(
                    AdvisoryModality.entries.firstOrNull { it.name == r.modality }?.label,
                    AdvisorySlot.entries.firstOrNull { it.name == r.slot }?.label,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(listOf(r.name, r.email, r.phone).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            if (r.message.isNotBlank()) Text("“${r.message}”", style = MaterialTheme.typography.bodyMedium)
            r.note?.let { Text("Nota: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            if (r.createdAt > 0) {
                Text("Recibida el ${formatMillis(r.createdAt)}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Solo las transiciones válidas: PENDIENTE → CONFIRMADA → REALIZADA, o CANCELADA.
            if (r.nextStatuses.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.nextStatuses.forEach { st ->
                        if (st == AdvisoryStatus.CANCELADA) {
                            OutlinedButton(onClick = { onAction(st) }, enabled = enabled) {
                                Text("Cancelar", color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            Button(onClick = { onAction(st) }, enabled = enabled) { Text(actionTitle(st)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OffersTab(s: AdminAdvisoryUiState, vm: AdminAdvisoryViewModel) {
    LazyColumn(
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Button(onClick = vm::newOffer, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("  Nueva asesoría")
            }
        }
        if (s.offers.isEmpty() && !s.loading) item { EmptyState("Aún no hay asesorías.") }
        items(s.offers, key = { it.id }) { a -> OfferCard(a, onEdit = { vm.editOffer(a) }, onDelete = { vm.askDelete(a) }) }
    }
}

@Composable
private fun OfferCard(a: Advisory, onEdit: () -> Unit, onDelete: () -> Unit) {
    MMCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusBadge(if (a.active) "Activa" else "Inactiva", if (a.active) StatusTone.SUCCESS else StatusTone.NEUTRAL)
            }
            Text("${a.durationMinutes} min · ${AdvisoryModality.from(a.modality).label}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (a.description.isNotBlank()) Text(a.description, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
            Row {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = null)
                    Text(" Editar")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar ${a.title}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun OfferDialog(f: OfferForm, vm: AdminAdvisoryViewModel) {
    AlertDialog(
        onDismissRequest = { if (!f.saving) vm.closeForm() },
        title = { Text(if (f.id == null) "Nueva asesoría" else "Editar asesoría") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = f.title.value, onValueChange = vm::onOfferTitle, label = { Text("Nombre") },
                    singleLine = true, isError = f.title.showError, modifier = Modifier.fillMaxWidth(),
                )
                FieldMessage(f.title.error.takeIf { f.title.showError })
                OutlinedTextField(
                    value = f.description.value, onValueChange = vm::onOfferDescription, label = { Text("Descripción") },
                    minLines = 3, isError = f.description.showError, modifier = Modifier.fillMaxWidth(),
                )
                FieldMessage(f.description.error.takeIf { f.description.showError }, "${f.description.value.length}/1000")
                Text("Modalidad", style = MaterialTheme.typography.labelLarge)
                AdvisoryModality.entries.forEach { m ->
                    FilterChip(selected = f.modality == m, onClick = { vm.onOfferModality(m) }, label = { Text(m.label) })
                }
                OutlinedTextField(
                    value = f.duration.value, onValueChange = vm::onOfferDuration, label = { Text("Duración (minutos)") },
                    singleLine = true, isError = f.duration.showError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                FieldMessage(f.duration.error.takeIf { f.duration.showError })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = f.active, onCheckedChange = vm::onOfferActive)
                    Text("  Activa (visible para los clientes)")
                }
                f.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button(onClick = vm::saveOffer, enabled = !f.saving) { Text(if (f.saving) "Guardando…" else "Guardar") } },
        dismissButton = { TextButton(onClick = vm::closeForm, enabled = !f.saving) { Text("Cancelar") } },
    )
}
