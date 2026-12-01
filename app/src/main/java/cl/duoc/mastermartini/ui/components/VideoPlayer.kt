package cl.duoc.mastermartini.ui.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/** Video del backend (o del APK) que se reproduce dentro de una tarjeta, con portada y botón de reproducir. */
@Composable
fun VideoCard(
    title: String,
    label: String,
    /** Fuentes en orden de preferencia: si una falla (por ejemplo, sin conexión) se prueba la siguiente. */
    sources: List<Uri>,
    modifier: Modifier = Modifier,
    height: Dp = 205.dp,
    cover: @Composable (Modifier) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    MMCard(modifier) {
        Box(Modifier.fillMaxWidth().height(height).clip(MaterialTheme.shapes.medium)) {
            if (open && sources.isNotEmpty()) {
                EmbeddedVideo(
                    sources = sources,
                    onClose = { open = false },
                    onError = { failed = true; open = false },
                    onEnded = { open = false },
                )
            } else {
                Box(Modifier.fillMaxSize().clickable(enabled = sources.isNotEmpty()) { failed = false; open = true }) {
                    cover(Modifier.fillMaxSize())
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.05f), Color.Black.copy(alpha = 0.74f))),
                        ),
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White,
                        shape = CircleShape,
                        shadowElevation = 4.dp,
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Reproducir video: $title",
                            modifier = Modifier.padding(14.dp).size(34.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(Modifier.align(Alignment.BottomStart).padding(15.dp)) {
                        Text(label, color = Color(0xFFFFD478), style = MaterialTheme.typography.labelMedium)
                        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                        if (failed) {
                            Text(
                                "No se pudo reproducir. Revisa tu conexión y toca para reintentar.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reproductor Media3. Sigue redirecciones de http a https (el backend puede responder 302 hacia S3)
 * y, si una fuente falla, continúa con la siguiente (por ejemplo, el video incluido en el APK).
 */
@OptIn(UnstableApi::class)
@Composable
private fun EmbeddedVideo(
    sources: List<Uri>,
    onClose: () -> Unit,
    onError: () -> Unit,
    onEnded: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnError by rememberUpdatedState(onError)
    val currentOnEnded by rememberUpdatedState(onEnded)
    val exoPlayer = remember(context, sources) {
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(20_000)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, http)))
            .build()
            .apply { setMediaItem(MediaItem.fromUri(sources.first())) }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        var index = 0
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                index++
                if (index < sources.size) {
                    exoPlayer.setMediaItem(MediaItem.fromUri(sources[index]))
                    exoPlayer.prepare()
                    exoPlayer.play()
                } else currentOnError()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) currentOnEnded()
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) exoPlayer.pause()
        }
        exoPlayer.addListener(listener)
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    useController = true
                    controllerAutoShow = true
                    controllerShowTimeoutMs = 3500
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    player = exoPlayer
                }
            },
            update = { view -> if (view.player !== exoPlayer) view.player = exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(Color.Black.copy(alpha = 0.65f), CircleShape),
        ) {
            Icon(Icons.Filled.Close, contentDescription = "Cerrar video", tint = Color.White)
        }
    }
}
