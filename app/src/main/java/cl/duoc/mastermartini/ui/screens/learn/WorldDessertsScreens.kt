package cl.duoc.mastermartini.ui.screens.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mastermartini.data.model.Product
import cl.duoc.mastermartini.device.ContactHelper
import cl.duoc.mastermartini.ui.AppViewModelProvider
import cl.duoc.mastermartini.ui.components.CapsuleButton
import cl.duoc.mastermartini.ui.components.EmptyState
import cl.duoc.mastermartini.ui.components.MMCard
import cl.duoc.mastermartini.ui.components.ProductPhoto
import cl.duoc.mastermartini.data.model.formatClp
import coil.compose.AsyncImage

private const val CREDIT = "Recetas de TheMealDB.com (API pública externa), traducidas automáticamente."

/** Acceso desde Aprende a las recetas relacionadas con el catálogo. */
@Composable
fun WorldDessertsBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    MMCard(modifier, onClick = onClick, container = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.RestaurantMenu, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Recetas con nuestros productos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    "Ideas de todo el mundo para usar los insumos Master Martini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldDessertsScreen(
    onBack: () -> Unit,
    onOpen: (id: String) -> Unit,
    vm: WorldDessertsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recetas del mundo") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SearchField(s.query, vm::onQuery, "Buscar receta o producto")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        RecipeMode.entries.forEachIndexed { i, mode ->
                            SegmentedButton(
                                selected = s.mode == mode,
                                onClick = { vm.onMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(i, RecipeMode.entries.size),
                            ) { Text(mode.label, maxLines = 1) }
                        }
                    }
                    if (s.mode == RecipeMode.PRODUCTS && s.groups.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = s.productId == null, onClick = { vm.onProduct(null) }, label = { Text("Todos") })
                            s.groups.forEach { g ->
                                FilterChip(
                                    selected = s.productId == g.product.id,
                                    onClick = { vm.onProduct(g.product.id) },
                                    label = { Text(g.product.name) },
                                )
                            }
                        }
                    }
                    Text(CREDIT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val empty = s.groups.isEmpty() && s.desserts.isEmpty()
            when {
                s.loading && empty -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Buscando recetas y preparando la traducción…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                s.error != null && empty -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyState(s.error.orEmpty())
                        CapsuleButton("Reintentar", onClick = vm::retry)
                    }
                }
                s.visible.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(if (s.query.isBlank()) "Aún no hay recetas para esta selección." else "No encontramos recetas con \"${s.query}\".")
                }
                else -> items(s.visible, key = { it.recipe.id }) { card -> RecipeCardView(card) { onOpen(card.recipe.id) } }
            }
        }
    }
}

@Composable
private fun RecipeCardView(card: RecipeCard, onClick: () -> Unit) {
    MMCard(onClick = onClick) {
        AsyncImage(
            model = card.recipe.imageUrl?.let { "$it/preview" },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(Modifier.padding(12.dp)) {
            card.product?.let {
                Text(
                    "Con $it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                card.recipe.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldDessertDetailScreen(
    onBack: () -> Unit,
    onOpenCatalog: () -> Unit,
    vm: WorldDessertDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.recipe?.name ?: "Receta", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val r = s.recipe
        when {
            r == null && s.error != null -> Column(
                Modifier.padding(padding).fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyState(s.error.orEmpty())
                CapsuleButton("Reintentar", onClick = vm::retry)
            }
            r == null -> Column(
                Modifier.padding(padding).fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("Traduciendo la receta…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(
                Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    AsyncImage(
                        model = r.imageUrl,
                        contentDescription = r.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                r.originalName?.let { original ->
                    item {
                        Text(
                            "Nombre original: $original",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        r.area?.let { AssistChip(onClick = {}, label = { Text("Origen: ${areaEnEspanol(it)}") }) }
                        AssistChip(onClick = {}, label = { Text("${r.ingredients.size} ingredientes") })
                    }
                }
                if (s.products.isNotEmpty()) {
                    item { MasterMartiniProducts(s.products, onOpenCatalog) }
                }
                item { Text("Ingredientes", style = MaterialTheme.typography.titleMedium) }
                itemsIndexed(r.ingredients) { _, ing ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                        Spacer(Modifier.width(10.dp))
                        Text(ing, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                item { Text("Preparación", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                itemsIndexed(r.steps) { i, step ->
                    Row {
                        Text("${i + 1}.", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(28.dp))
                        Text(step, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        r.youtubeUrl?.let { url ->
                            OutlinedButton(onClick = { ContactHelper.openSource(context, url) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.PlayCircle, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Ver video de la receta")
                            }
                        }
                        r.sourceUrl?.let { url ->
                            OutlinedButton(onClick = { ContactHelper.openSource(context, url) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Abrir receta original")
                            }
                        }
                        Text(
                            if (r.translated) CREDIT
                            else "Recetas de TheMealDB.com (API pública externa). No se pudo descargar el traductor: se muestra el texto original en inglés.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Productos del catálogo que se pueden usar en la receta. */
@Composable
private fun MasterMartiniProducts(products: List<Product>, onOpenCatalog: () -> Unit) {
    MMCard(container = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ShoppingBag, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Prepárala con productos Master Martini",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            products.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProductPhoto(p, Modifier.size(44.dp).clip(MaterialTheme.shapes.small))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        if (p.price > 0) {
                            Text(formatClp(p.finalPrice), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            TextButton(onClick = onOpenCatalog, contentPadding = PaddingValues(0.dp)) {
                Text("Ver en el catálogo")
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }
    }
}

/** TheMealDB entrega el origen en inglés ("French", "British"…). */
fun areaEnEspanol(area: String): String = when (area) {
    "American" -> "Estados Unidos"; "Argentinian" -> "Argentina"; "British" -> "Reino Unido"; "Canadian" -> "Canadá"
    "Chinese" -> "China"; "Croatian" -> "Croacia"; "Dutch" -> "Países Bajos"; "Egyptian" -> "Egipto"; "French" -> "Francia"
    "Greek" -> "Grecia"; "Indian" -> "India"; "Irish" -> "Irlanda"; "Italian" -> "Italia"; "Jamaican" -> "Jamaica"
    "Japanese" -> "Japón"; "Kenyan" -> "Kenia"; "Malaysian" -> "Malasia"; "Mexican" -> "México"
    "Moroccan" -> "Marruecos"; "Polish" -> "Polonia"; "Portuguese" -> "Portugal"; "Russian" -> "Rusia"
    "Spanish" -> "España"; "Thai" -> "Tailandia"; "Tunisian" -> "Túnez"; "Turkish" -> "Turquía"
    "Vietnamese" -> "Vietnam"; "Unknown" -> "Sin datos"
    else -> area
}
