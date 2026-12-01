package cl.duoc.mastermartini.ui.screens.services

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import cl.duoc.mastermartini.domain.AdvisoryModality
import cl.duoc.mastermartini.domain.AdvisorySlot
import cl.duoc.mastermartini.ui.components.EmptyState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mastermartini.data.model.ServiceItem
import cl.duoc.mastermartini.data.model.ServiceType
import cl.duoc.mastermartini.device.rememberNotificationPermission
import cl.duoc.mastermartini.domain.validation.Validators
import cl.duoc.mastermartini.ui.AppViewModelProvider
import cl.duoc.mastermartini.ui.components.ChipGroup
import cl.duoc.mastermartini.ui.components.DateField
import cl.duoc.mastermartini.ui.components.MMCard
import cl.duoc.mastermartini.ui.components.MMTextField
import cl.duoc.mastermartini.ui.components.Pill
import cl.duoc.mastermartini.ui.components.PrimaryButton
import cl.duoc.mastermartini.ui.components.ScreenTitle
import cl.duoc.mastermartini.ui.components.SegmentedChoice
import cl.duoc.mastermartini.ui.components.shake
import cl.duoc.mastermartini.ui.theme.LocalExtraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesScreen(
    onBookAdvisory: (String) -> Unit,
    onOpenCourse: (String) -> Unit,
    snackbar: SnackbarHostState,
    vm: ServicesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val askNotifications = rememberNotificationPermission()
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Servicios", Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        val tabs: List<ServiceType?> = listOf(null) + ServiceType.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            tabs.forEachIndexed { i, t ->
                SegmentedButton(
                    selected = s.filter == t,
                    onClick = { vm.onFilter(t) },
                    shape = SegmentedButtonDefaults.itemShape(i, tabs.size),
                    icon = {},
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.surface,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) { Text(t?.label ?: "Todos", maxLines = 1, style = MaterialTheme.typography.labelMedium) }
            }
        }
        PullToRefreshBox(isRefreshing = s.loading, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            s.error?.let { message ->
                item(key = "error") {
                    MMCard(container = MaterialTheme.colorScheme.errorContainer) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            TextButton(onClick = vm::refresh, enabled = !s.loading) { Text("Reintentar") }
                        }
                    }
                }
            }
            if (s.services.isEmpty() && !s.loading && s.error == null) {
                item(key = "empty") { EmptyState("No hay servicios disponibles por ahora.") }
            }
            items(s.services, key = { it.id }) { item ->
                ServiceCard(
                    item = item,
                    reserved = item.id in s.reservedIds,
                    modifier = Modifier.animateItem(),
                    onEnroll = { vm.askEnroll(item) },
                    onBook = { onBookAdvisory(item.id) },
                    onCourse = { item.learnId?.let(onOpenCourse) },
                )
            }
        }
        }
    }

    s.confirming?.let { item ->
        AlertDialog(
            onDismissRequest = vm::dismissEnroll,
            icon = { Icon(Icons.Outlined.EventAvailable, null) },
            title = { Text("¿Inscribirte?") },
            text = { Text("${item.title}\n${item.dateLabel}\n${item.detail}") },
            confirmButton = { Button(onClick = { askNotifications { vm.confirmEnroll() } }) { Text("Confirmar") } },
            dismissButton = { TextButton(onClick = vm::dismissEnroll) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ServiceCard(
    item: ServiceItem,
    reserved: Boolean,
    modifier: Modifier,
    onEnroll: () -> Unit,
    onBook: () -> Unit,
    onCourse: () -> Unit,
) {
    val extra = LocalExtraColors.current
    MMCard(modifier) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (item.type) {
                    ServiceType.EVENT -> Pill(item.badge, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                    ServiceType.ADVISORY -> Pill(item.badge, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)
                    ServiceType.COURSE -> Pill(item.badge, extra.successContainer, extra.success)
                }
                Spacer(Modifier.weight(1f))
                val side = when {
                    // Los cupos vienen del backend y ya descuentan la inscripción propia.
                    item.type == ServiceType.EVENT -> "${item.availableSeats} cupos disponibles"
                    item.hasCertificate -> "Con certificado"
                    else -> null
                }
                side?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull(item.dateLabel, item.detail).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.type == ServiceType.ADVISORY && !item.description.isNullOrBlank()) {
                Text(item.description, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
            }
            when (item.type) {
                ServiceType.EVENT ->
                    if (reserved) {
                        OutlinedButton(
                            onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Icon(Icons.Filled.CheckCircle, null, tint = extra.success)
                            Spacer(Modifier.width(6.dp))
                            Text("Inscrita/o", color = extra.success)
                        }
                    } else {
                        Button(
                            onClick = onEnroll, enabled = item.availableSeats > 0,
                            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                        ) {
                            Text(if (item.availableSeats > 0) "Inscribirme" else "Sin cupos")
                        }
                    }
                ServiceType.ADVISORY -> {
                    if (reserved) {
                        Text(
                            "Tienes una solicitud vigente: revisa su estado en Mi cuenta → Mis reservas.",
                            style = MaterialTheme.typography.bodySmall, color = extra.success,
                        )
                    }
                    OutlinedButton(
                        onClick = onBook, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    ) { Text(if (reserved) "Solicitar otra asesoría" else "Solicitar asesoría") }
                }
                ServiceType.COURSE -> {
                    val target = item.progress ?: 0f
                    // La barra se "llena" con animación al aparecer la tarjeta.
                    var started by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { started = true }
                    val progress by animateFloatAsState(if (started) target else 0f, tween(900), label = "courseProgress")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.weight(1f).height(8.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("${(progress * 100).toInt()} %", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onCourse, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    ) { Text(if (target > 0f) "Continuar curso" else "Comenzar curso") }
                }
            }
        }
    }
}

/** Formulario de solicitud de asesoría técnica (se envía al backend y aparece en Mis reservas). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingScreen(
    onBack: () -> Unit,
    vm: BookingViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val askNotifications = rememberNotificationPermission()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Solicitar asesoría") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val advisory = s.advisory
        if (advisory == null) {
            Column(Modifier.padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (s.loadingAdvisory) CircularProgressIndicator()
                else {
                    Text(s.loadError ?: "Esta asesoría ya no está disponible.", style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = vm::loadAdvisory) { Text("Reintentar") }
                }
            }
            return@Scaffold
        }
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(advisory.title, style = MaterialTheme.typography.titleLarge)
            if (advisory.description.isNotBlank()) {
                Text(advisory.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "${advisory.durationMinutes} min · ${AdvisoryModality.from(advisory.modality).label}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DateField(
                label = "Fecha preferida (lunes a viernes)",
                valueLabel = s.dateLabel,
                selectedMillis = s.dateMillis,
                error = s.dateError,
                onDateSelected = vm::onDate,
                isSelectable = { Validators.advisoryDate(it).isValid },
                helper = "Lunes a viernes, desde mañana y hasta 90 días",
            )
            SegmentedChoice(
                label = "Horario",
                options = AdvisorySlot.entries,
                selected = s.slot,
                onSelect = vm::onSlot,
                optionLabel = { it.label.substringBefore(" (") },
                error = s.slotError,
            )
            if (s.modalities.size > 1) {
                SegmentedChoice(
                    label = "Modalidad",
                    options = s.modalities,
                    selected = s.modality,
                    onSelect = vm::onModality,
                    optionLabel = { if (it == AdvisoryModality.PRESENCIAL) "Presencial" else it.label },
                    error = s.modalityError,
                )
            } else s.modality?.let {
                Text("Modalidad: ${it.label}", style = MaterialTheme.typography.bodyMedium)
            }
            MMTextField(
                "Teléfono de contacto", s.phone, vm::onPhone, Icons.Outlined.Phone,
                keyboardType = KeyboardType.Phone, placeholder = "+56 9 1234 5678", onFocusLost = vm::onPhoneBlur,
            )
            ChipGroup(
                label = "Tema",
                options = ADVISORY_TOPICS,
                isSelected = { it == s.topic },
                onToggle = vm::onTopic,
                optionLabel = { it },
                error = s.topicError,
            )
            MMTextField(
                "Mensaje (opcional)", s.description, vm::onDescription, Icons.Outlined.Description,
                singleLine = false, minLines = 3, imeAction = ImeAction.Default,
                helper = (if (s.modality == AdvisoryModality.PRESENCIAL) "Indica la dirección de tu local. " else "") +
                    "${s.description.value.length}/900",
                onFocusLost = vm::onDescriptionBlur,
            )
            s.submitError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton(
                "Enviar solicitud",
                onClick = { askNotifications { vm.submit() } },
                loading = s.loading,
                icon = Icons.Outlined.EventAvailable,
                modifier = Modifier.shake(s.failedAttempts),
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (s.confirmed) {
        AlertDialog(
            onDismissRequest = onBack,
            icon = { Icon(Icons.Filled.CheckCircle, null, tint = LocalExtraColors.current.success) },
            title = { Text("Solicitud enviada") },
            text = {
                Text(
                    "${s.dateLabel} · ${s.slot?.label?.substringBefore(" (")} · ${s.modality?.label}.\n" +
                        "Quedó pendiente de confirmación. Revisa su estado en Mi cuenta → Mis reservas." +
                        if (s.notified) "" else "\n(Activa las notificaciones para recibir recordatorios.)"
                )
            },
            confirmButton = { TextButton(onClick = onBack) { Text("Listo") } },
        )
    }
}
