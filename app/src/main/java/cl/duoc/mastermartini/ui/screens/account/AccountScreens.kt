package cl.duoc.mastermartini.ui.screens.account

import cl.duoc.mastermartini.ui.theme.LocalExtraColors
import cl.duoc.mastermartini.data.model.formatClp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import cl.duoc.mastermartini.data.model.ReservationKind
import cl.duoc.mastermartini.domain.AdvisoryStatus
import cl.duoc.mastermartini.domain.OrderStatus
import cl.duoc.mastermartini.ui.components.StatusBadge
import cl.duoc.mastermartini.ui.components.advisoryTone
import cl.duoc.mastermartini.ui.components.orderTone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mastermartini.MasterMartiniApp
import cl.duoc.mastermartini.data.model.BusinessSize
import cl.duoc.mastermartini.data.model.BusinessType
import cl.duoc.mastermartini.data.model.LEARNING_INTERESTS
import cl.duoc.mastermartini.device.ContactHelper
import cl.duoc.mastermartini.device.ProfilePhotoStore
import cl.duoc.mastermartini.device.rememberNotificationPermission
import cl.duoc.mastermartini.ui.AppViewModelProvider
import cl.duoc.mastermartini.ui.components.Avatar
import cl.duoc.mastermartini.ui.components.ChipGroup
import cl.duoc.mastermartini.ui.components.MMCard
import cl.duoc.mastermartini.ui.components.MMDivider
import cl.duoc.mastermartini.ui.components.MMTextField
import cl.duoc.mastermartini.ui.components.Pill
import cl.duoc.mastermartini.ui.components.PrimaryButton
import cl.duoc.mastermartini.ui.components.ScreenTitle
import cl.duoc.mastermartini.ui.components.SegmentedChoice
import cl.duoc.mastermartini.ui.components.shake
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    onEditProfile: () -> Unit,
    onManageAddresses: () -> Unit,
    onOpenCart: () -> Unit,
    onGoToCatalog: () -> Unit,
    onAdminCatalog: () -> Unit,
    onLoggedOut: () -> Unit,
    snackbar: SnackbarHostState,
    vm: AccountViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val askNotifications = rememberNotificationPermission()
    val notifier = remember { (context.applicationContext as MasterMartiniApp).container.notifications }
    var notificationsOn by remember { mutableStateOf(notifier.hasPermission()) }
    var photoVersion by remember { mutableIntStateOf(0) }
    val userId = s.user?.id
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && userId != null) {
            if (ProfilePhotoStore.saveFromGallery(context, userId, uri)) photoVersion++
            else scope.launch { snackbar.showSnackbar("No se pudo abrir la imagen seleccionada") }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null && userId != null) {
            if (ProfilePhotoStore.saveFromCamera(context, userId, bitmap)) photoVersion++
            else scope.launch { snackbar.showSnackbar("No se pudo guardar la fotografía") }
        }
    }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(Unit) { vm.openCart.collect { onOpenCart() } }

    fun toast(msg: String) = scope.launch { snackbar.showSnackbar(msg) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Mi cuenta")
        s.user?.let { u ->
            MMCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val profileImage = remember(u.id, photoVersion) {
                            ProfilePhotoStore.read(context, u.id)
                        }
                        if (profileImage == null) Avatar(u.initials)
                        else Image(
                            bitmap = profileImage.asImageBitmap(),
                            contentDescription = "Fotografía de perfil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(CircleShape),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(u.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (u.isAdmin) "Cuenta de administrador" else "${u.businessType.label} · Negocio ${u.businessSize.label.lowercase()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onEditProfile) {
                            Icon(Icons.Outlined.Edit, "Editar perfil")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { camera.launch(null) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Tomar foto") }
                        OutlinedButton(
                            onClick = {
                                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("Galería") }
                    }
                    Text(
                        "La fotografía se guarda solamente en este dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (s.user?.isAdmin == true) {
            MMCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Herramientas de administración", style = MaterialTheme.typography.titleMedium)
                    Text("Gestiona productos, pedidos, contenido de Aprende y asesorías (los cambios se ven también en la web).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PrimaryButton("Abrir panel de administración", onAdminCatalog)
                }
            }
        }

        if (s.quotes.isNotEmpty()) {
            MMCard(Modifier.animateContentSize()) {
                Column(Modifier.padding(16.dp)) {
                    Pill("Mis pedidos", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary)
                    s.quotes.forEachIndexed { i, q ->
                        if (i > 0) MMDivider()
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${q.code} · ${formatClp(q.total)}",
                                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                                )
                                // Seguimiento del pedido; sin estado y con pago rechazado → "Pago rechazado".
                                val tracking = OrderStatus.from(q.orderStatus)
                                val label = OrderStatus.labelFor(q.orderStatus, q.status)
                                StatusBadge(label, orderTone(tracking, q.status), description = "Estado del pedido: $label")
                            }
                            orderStatusHint(q.orderStatus, q.status)?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(q.itemsSummary, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            Text(
                                listOf(q.address, q.comuna, q.deliveryDate.lowercase()).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { vm.repeatOrder(q.id) },
                                enabled = s.repeatingOrderId == null,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                            ) {
                                Icon(Icons.Outlined.Replay, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (s.repeatingOrderId == q.id) "Cargando…" else "Repetir pedido")
                            }
                        }
                    }
                }
            }
        }

        // Direcciones guardadas (las mismas de la web).
        MMCard(onClick = onManageAddresses) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Place, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Mis direcciones", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (s.addresses.isEmpty()) "Guarda tus locales para pagar más rápido"
                        else s.addresses.joinToString(" · ") { it.label } + " (${s.addresses.size}/5)",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }

        MMCard(Modifier.animateContentSize()) {
            Column(Modifier.padding(16.dp)) {
                Pill("Mis favoritos", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary)
                if (s.favorites.isEmpty()) {
                    Text(
                        "Toca el corazón en el catálogo para guardar productos.",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp),
                    )
                }
                s.favorites.forEachIndexed { i, p ->
                    if (i > 0) MMDivider()
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                formatClp(p.finalPrice) + if (p.stock <= 0) " · sin stock" else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { vm.removeFavorite(p.id) }) {
                            Icon(Icons.Filled.Favorite, "Quitar ${p.name} de favoritos", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (s.favorites.isNotEmpty()) TextButton(onClick = onGoToCatalog) { Text("Ver en el catálogo") }
            }
        }

        MMCard(Modifier.animateContentSize()) {
            Column(Modifier.padding(16.dp)) {
                Pill("Mis reservas", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.primary)
                if (s.reservations.isEmpty()) {
                    Text("Aún no tienes reservas. Revisa Servicios.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                }
                s.reservations.forEachIndexed { i, r ->
                    if (i > 0) MMDivider()
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                (if (r.kind == ReservationKind.ADVISORY) "Asesoría · " else "Clase · ") + r.title,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                listOf(r.dateLabel, r.modality).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (r.kind == ReservationKind.ADVISORY) {
                                val status = AdvisoryStatus.from(r.status)
                                StatusBadge(status?.label ?: r.status.orEmpty(), advisoryTone(status),
                                    description = "Estado de la solicitud: ${status?.label ?: r.status.orEmpty()}")
                            }
                            r.note?.let {
                                Text("Nota del equipo: $it", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (r.canCancel) {
                            TextButton(onClick = { vm.askCancel(r) }) { Text("Cancelar", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }

        // Recurso nativo: llamada y WhatsApp a ventas.
        MMCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Contacto de la empresa", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { if (!ContactHelper.dial(context, s.salesPhone)) toast("No hay app de teléfono") },
                        modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.small,
                    ) {
                        Icon(Icons.Outlined.Call, null); Spacer(Modifier.width(6.dp)); Text("Llamar")
                    }
                    OutlinedButton(
                        onClick = {
                            val ok = ContactHelper.website(context)
                            if (!ok) toast("No hay navegador disponible")
                        },
                        modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.small,
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Chat, null); Spacer(Modifier.width(6.dp)); Text("Sitio web")
                    }
                }
            }
        }

        MMCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                SettingSwitch("Texto grande", s.largeText, vm::setLargeText)
                MMDivider()
                SettingSwitch("Alto contraste", s.highContrast, vm::setHighContrast)
                MMDivider()
                SettingSwitch("Notificaciones", notificationsOn) { wanted ->
                    if (wanted) askNotifications { granted ->
                        notificationsOn = granted
                        if (!granted) toast("Puedes activarlas desde los ajustes del teléfono")
                    } else toast("Desactívalas desde los ajustes del teléfono")
                }
            }
        }

        s.cancelling?.let { r ->
            AlertDialog(
                onDismissRequest = vm::dismissCancel,
                title = { Text("¿Cancelar la solicitud?") },
                text = { Text("${r.title}\n${r.dateLabel}\nEl equipo de Master Martini verá la cancelación.") },
                confirmButton = { TextButton(onClick = vm::confirmCancel) { Text("Sí, cancelar", color = MaterialTheme.colorScheme.error) } },
                dismissButton = { TextButton(onClick = vm::dismissCancel) { Text("Volver") } },
            )
        }

        TextButton(
            onClick = { vm.logout(); onLoggedOut() },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Icon(Icons.AutoMirrored.Outlined.Logout, null)
            Spacer(Modifier.width(6.dp))
            Text("Cerrar sesión")
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Explicación breve del estado del pedido para el cliente. */
private fun orderStatusHint(orderStatus: String?, payment: String): String? = when (OrderStatus.from(orderStatus)) {
    OrderStatus.RECIBIDO -> "Recibimos tu pedido y pronto comenzaremos a prepararlo."
    OrderStatus.EN_PREPARACION -> "Estamos preparando tu pedido."
    OrderStatus.EN_CAMINO -> "Tu pedido va en camino."
    OrderStatus.LISTO_PARA_RETIRO -> "Tu pedido está listo para retirar en tienda."
    OrderStatus.ENTREGADO -> null
    OrderStatus.CANCELADO -> "El pedido fue cancelado."
    null -> if (payment == "RECHAZADO") "El pago no se aprobó: el pedido no se procesó." else null
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                stateDescription = if (checked) "Activado" else "Desactivado"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label == "Notificaciones") {
            Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Seguimiento del pedido con línea de tiempo; el paso actual "late" para llamar la atención. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    vm: EditProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(s.saved) { if (s.saved) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar perfil") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (!s.loaded) return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            MMTextField("Nombre", s.name, {}, Icons.Outlined.Person, readOnly = true)
            MMTextField(
                "Teléfono", s.phone, {}, Icons.Outlined.Phone, keyboardType = KeyboardType.Phone, readOnly = true,
                helper = "Nombre y teléfono son los de tu cuenta Master Martini.",
            )
            ChipGroup(
                label = "Tipo de negocio",
                options = BusinessType.entries,
                isSelected = { it == s.businessType },
                onToggle = vm::onType,
                optionLabel = { it.label },
            )
            SegmentedChoice("Tamaño del negocio", BusinessSize.entries, s.businessSize, vm::onSize, { it.label })
            ChipGroup(
                label = "Intereses",
                options = LEARNING_INTERESTS,
                isSelected = { it in s.interests },
                onToggle = vm::onInterest,
                optionLabel = { it },
                error = s.interestsError,
                multi = true,
            )
            PrimaryButton(
                "Guardar cambios", vm::save, loading = s.saving, icon = Icons.Outlined.Save,
                modifier = Modifier.shake(s.failedAttempts),
            )
        }
    }
}
