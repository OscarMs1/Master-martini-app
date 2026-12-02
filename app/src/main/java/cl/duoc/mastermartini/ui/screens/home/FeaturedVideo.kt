package cl.duoc.mastermartini.ui.screens.home

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import cl.duoc.mastermartini.R
import cl.duoc.mastermartini.ui.components.VideoCard

/**
 * Video técnico destacado de Inicio: el del contenido "v-templado" del backend si tiene video;
 * si no hay conexión (o el contenido no tiene video) se usa el video incluido en la app.
 */
@Composable
internal fun FeaturedVideoCard(videoUrl: String?, title: String?) {
    val context = LocalContext.current
    val local = remember(context) { Uri.parse("android.resource://${context.packageName}/${R.raw.templado_chocolate}") }
    val sources = remember(videoUrl, local) { listOfNotNull(videoUrl?.let(Uri::parse), local) }
    VideoCard(
        title = title?.takeIf { it.isNotBlank() } ?: "Templado de chocolate",
        label = "VIDEO TÉCNICO",
        sources = sources,
    ) { modifier ->
        Image(
            painter = painterResource(R.drawable.video_templado_portada),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    }
}
