package cl.duoc.mastermartini.ui.screens.admin

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mastermartini.MasterMartiniApp
import cl.duoc.mastermartini.data.model.Difficulty
import cl.duoc.mastermartini.data.model.LearnKind
import cl.duoc.mastermartini.data.remote.ContenidoDto
import cl.duoc.mastermartini.data.repository.learnKindOf
import cl.duoc.mastermartini.device.CatalogPhotoStore
import cl.duoc.mastermartini.device.VideoUploadStore
import cl.duoc.mastermartini.ui.AppViewModelProvider
import cl.duoc.mastermartini.ui.components.EmptyState
import cl.duoc.mastermartini.ui.components.FieldMessage
import cl.duoc.mastermartini.ui.components.MMCard
import cl.duoc.mastermartini.ui.components.MMTextField
import cl.duoc.mastermartini.ui.components.PrimaryButton
import cl.duoc.mastermartini.ui.components.SegmentedChoice
import cl.duoc.mastermartini.ui.components.StatusBadge
import cl.duoc.mastermartini.ui.components.StatusTone
import cl.duoc.mastermartini.ui.components.shake
import cl.duoc.mastermartini.ui.screens.learn.SearchField
import coil.compose.AsyncImage

// ===================== Lista =====================

/** Contenidos de "Aprende" (incluidos los no publicados): publicar, editar, eliminar y crear. */
@Composable
fun AdminContentScreen(
    onBack: () -> Unit,
    onEdit: (Long?) -> Unit,
    vm: AdminContentListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AdminTopBar("Aprende", onBack, s.loading, vm::refresh)
            SearchField(s.query, vm::onQuery, "Buscar por título, categoría o slug", Modifier.padding(horizontal = 18.dp))
            val kinds: List<LearnKind?> = listOf(null) + LearnKind.entries
            LazyRow(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(kinds) { k ->
                    FilterChip(selected = s.kind == k, onClick = { vm.onKind(k) }, label = { Text(k?.label ?: "Todos") })
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Button(onClick = { onEdit(null) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("  Nuevo contenido")
                    }
                }
                s.error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
                if (s.items.isEmpty() && !s.loading) item { EmptyState("No hay contenidos con estos filtros.") }
                items(s.items, key = { it.id }) { item ->
                    ContentRow(
                        item, busy = s.busyId == item.id,
                        onToggle = { vm.togglePublished(item) },
                        onEdit = { onEdit(item.id) },
                        onDelete = { vm.askDelete(item) },
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    s.deleting?.let { item ->
        AlertDialog(
            onDismissRequest = vm::dismissDelete,
            title = { Text("Eliminar contenido") },
            text = { Text("¿Eliminar «${item.titulo}»? Dejará de verse en la app y en la web. Si solo quieres ocultarlo, despublícalo.") },
            confirmButton = { TextButton(onClick = vm::confirmDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = vm::dismissDelete) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ContentRow(item: ContenidoDto, busy: Boolean, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val published = item.publicado != false
    MMCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(learnKindOf(item.tipo)?.label?.dropLast(1)?.uppercase() ?: item.tipo, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (item.videoUrl != null) StatusBadge("Video", StatusTone.NEUTRAL, description = "Tiene video")
                StatusBadge(if (published) "Publicado" else "Borrador", if (published) StatusTone.SUCCESS else StatusTone.NEUTRAL)
            }
            Text(item.titulo, style = MaterialTheme.typography.titleSmall)
            Text(listOfNotNull(item.categoria, item.duracion?.takeIf { it.isNotBlank() }, item.slug).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).semantics(mergeDescendants = true) {
                        role = Role.Switch
                        stateDescription = if (published) "Publicado" else "No publicado"
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Switch(checked = published, onCheckedChange = { onToggle() })
                    Text("  Visible en la app", style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Editar ${item.titulo}") }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar ${item.titulo}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

// ===================== Formulario =====================

/** Crear o editar un contenido con validación por campo (mismas reglas que el backend). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminContentEditScreen(
    onBack: () -> Unit,
    vm: AdminContentEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(s.saved) { if (s.saved) onBack() }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.onImage(CatalogPhotoStore.toJpeg(context, uri))
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) vm.onImage(CatalogPhotoStore.fromBitmap(bitmap))
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.uploadVideo(VideoUploadStore.from(context, uri))
    }
    var productQuery by remember { mutableStateOf("") }
    val api = remember(context) { (context.applicationContext as MasterMartiniApp).container.api }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver sin guardar") }
            Text(if (s.id == null) "Nuevo contenido" else "Editar contenido", style = MaterialTheme.typography.titleLarge)
        }
        if (!s.loaded) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SegmentedChoice("Tipo", LearnKind.entries, s.kind, vm::onKind, { it.label })
            MMTextField("Título", s.title, vm::onTitle, Icons.Outlined.Title, onFocusLost = { vm.blur("title") },
                helper = "${s.title.value.length}/120")
            MMTextField("Identificador (slug, opcional)", s.slug, vm::onSlug, Icons.Outlined.Link,
                placeholder = "ej: r-kuchen", helper = "Si lo dejas vacío, se genera desde el título.")
            MMTextField("Categoría", s.category, vm::onCategory, Icons.Outlined.Category, onFocusLost = { vm.blur("category") },
                placeholder = "Pastelería, Panadería, Chocolatería…")
            MMTextField("Duración (opcional)", s.duration, vm::onDuration, Icons.Outlined.Schedule,
                placeholder = if (s.kind == LearnKind.VIDEO) "Lectura · 5 min" else "45 min")
            SegmentedChoice("Dificultad", Difficulty.entries, s.difficulty, vm::onDifficulty, { it.label })
            MMTextField("Descripción", s.description, vm::onDescription, Icons.Outlined.Description,
                singleLine = false, minLines = 3, imeAction = ImeAction.Default, onFocusLost = { vm.blur("description") },
                helper = "${s.description.value.length}/2000")

            // Pasos o módulos
            EditableList(
                title = if (s.kind == LearnKind.COURSE) "Módulos del curso" else "Pasos",
                itemLabel = if (s.kind == LearnKind.COURSE) "Módulo" else "Paso",
                values = s.steps, error = s.stepsError, max = 20,
                onChange = vm::onStep, onAdd = vm::addStep, onRemove = vm::removeStep, onMove = vm::moveStep,
            )
            if (s.kind == LearnKind.RECIPE || s.ingredients.isNotEmpty()) {
                EditableList(
                    title = "Ingredientes", itemLabel = "Ingrediente",
                    values = s.ingredients, error = s.ingredientsError, max = 40,
                    onChange = vm::onIngredient, onAdd = vm::addIngredient, onRemove = vm::removeIngredient, onMove = null,
                )
            }

            // Productos relacionados del catálogo real
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Productos relacionados (${s.productIds.size})", style = MaterialTheme.typography.labelLarge)
                SearchField(productQuery, { productQuery = it }, "Buscar en el catálogo")
                // Los elegidos siempre se ven; el resto se filtra por la búsqueda.
                val shown = catalog.mapNotNull { p -> p.remoteId?.let { id -> id to p } }.filter { (id, p) ->
                    id in s.productIds || productQuery.isBlank() || p.name.contains(productQuery.trim(), true)
                }.take(30)
                if (catalog.isEmpty()) Text("Cargando catálogo…", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.forEach { (id, p) ->
                        FilterChip(
                            selected = id in s.productIds,
                            onClick = { vm.toggleProduct(id) },
                            label = { Text(p.name) },
                        )
                    }
                }
            }

            // Imagen
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Imagen", style = MaterialTheme.typography.labelLarge)
                val preview = remember(s.newImage) { s.newImage?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } }
                val current = api.urlImagen(s.imageUrl)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val shape = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp))
                    when {
                        preview != null -> Image(preview.asImageBitmap(), "Nueva imagen del contenido", shape, contentScale = ContentScale.Crop)
                        current != null -> AsyncImage(current, "Imagen actual del contenido", shape, contentScale = ContentScale.Crop)
                        else -> Icon(Icons.Outlined.Image, contentDescription = "Sin imagen: se usará la foto de la app", modifier = Modifier.size(56.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text("Galería")
                        }
                        OutlinedButton(onClick = { camera.launch(null) }) { Text("Tomar foto") }
                        if (preview != null || current != null) TextButton(onClick = vm::removeImage) { Text("Quitar imagen") }
                    }
                }
                Text("La imagen se sube al guardar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Video
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Video (opcional)", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        enabled = !s.uploadingVideo,
                    ) {
                        Icon(Icons.Outlined.VideoLibrary, contentDescription = null)
                        Text(" Subir desde la galería")
                    }
                    if (s.uploadingVideo) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else if (s.videoUrl.value.isNotBlank()) IconButton(onClick = vm::removeVideo) {
                        Icon(Icons.Outlined.Close, contentDescription = "Quitar video")
                    }
                }
                if (s.uploadingVideo) Text("Subiendo video… puede tardar unos minutos.", style = MaterialTheme.typography.bodySmall)
                MMTextField("Dirección del video", s.videoUrl, vm::onVideoUrl, Icons.Outlined.Link,
                    placeholder = "https://… o súbelo desde la galería",
                    helper = "mp4 o webm, máximo 60 MB al subirlo.")
            }

            MMTextField("Fuente o receta de referencia (opcional)", s.sourceUrl, vm::onSourceUrl, Icons.Outlined.Link,
                placeholder = "https://…")
            MMTextField("Autor", s.author, vm::onAuthor, Icons.Outlined.Person)
            CheckRow("Marcar como nuevo (aparece primero)", s.isNew, vm::onNew)
            CheckRow("Publicado (visible en la app y la web)", s.published, vm::onPublished)

            s.formError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton(
                if (s.id == null) "Crear contenido" else "Guardar cambios",
                onClick = vm::save,
                loading = s.saving,
                enabled = !s.uploadingVideo,
                modifier = Modifier.shake(s.failedAttempts),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Lista editable de textos (pasos, módulos o ingredientes) con agregar, quitar y reordenar. */
@Composable
private fun EditableList(
    title: String,
    itemLabel: String,
    values: List<String>,
    error: String?,
    max: Int,
    onChange: (Int, String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    onMove: ((Int, Int) -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$title (${values.count { it.isNotBlank() }}/$max)", style = MaterialTheme.typography.labelLarge)
        values.forEachIndexed { i, v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = v,
                    onValueChange = { onChange(i, it) },
                    label = { Text("$itemLabel ${i + 1}") },
                    modifier = Modifier.weight(1f),
                    minLines = 1,
                    maxLines = 5,
                    isError = error != null && v.isBlank(),
                )
                Column {
                    if (onMove != null) {
                        IconButton(onClick = { onMove(i, -1) }, enabled = i > 0, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Subir $itemLabel ${i + 1}")
                        }
                        IconButton(onClick = { onMove(i, 1) }, enabled = i < values.lastIndex, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.ArrowDownward, contentDescription = "Bajar $itemLabel ${i + 1}")
                        }
                    }
                    IconButton(onClick = { onRemove(i) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Quitar $itemLabel ${i + 1}")
                    }
                }
            }
        }
        TextButton(onClick = onAdd, enabled = values.size < max) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(" Agregar ${itemLabel.lowercase()}")
        }
        FieldMessage(error)
    }
}
