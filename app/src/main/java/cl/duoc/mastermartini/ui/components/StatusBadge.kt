package cl.duoc.mastermartini.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cl.duoc.mastermartini.domain.AdvisoryStatus
import cl.duoc.mastermartini.domain.OrderStatus
import cl.duoc.mastermartini.ui.theme.LocalExtraColors

/** Tono de una insignia de estado (el texto siempre acompaña al color, por accesibilidad). */
enum class StatusTone { NEUTRAL, INFO, PROGRESS, SUCCESS, ERROR }

@Composable
fun StatusBadge(text: String, tone: StatusTone, modifier: Modifier = Modifier, description: String? = null) {
    val extra = LocalExtraColors.current
    val (container, content) = when (tone) {
        StatusTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        StatusTone.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        StatusTone.PROGRESS -> extra.badge.copy(alpha = 0.22f) to MaterialTheme.colorScheme.onSurface
        StatusTone.SUCCESS -> extra.successContainer to extra.success
        StatusTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        color = container,
        contentColor = content,
        shape = CircleShape,
        modifier = modifier.semantics { contentDescription = description ?: "Estado: $text" },
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

fun orderTone(status: OrderStatus?, payment: String?): StatusTone = when (status) {
    null -> if (payment == "RECHAZADO") StatusTone.ERROR else StatusTone.INFO
    OrderStatus.RECIBIDO -> StatusTone.INFO
    OrderStatus.EN_PREPARACION, OrderStatus.EN_CAMINO, OrderStatus.LISTO_PARA_RETIRO -> StatusTone.PROGRESS
    OrderStatus.ENTREGADO -> StatusTone.SUCCESS
    OrderStatus.CANCELADO -> StatusTone.ERROR
}

fun advisoryTone(status: AdvisoryStatus?): StatusTone = when (status) {
    AdvisoryStatus.PENDIENTE -> StatusTone.INFO
    AdvisoryStatus.CONFIRMADA -> StatusTone.PROGRESS
    AdvisoryStatus.REALIZADA -> StatusTone.SUCCESS
    AdvisoryStatus.CANCELADA -> StatusTone.ERROR
    null -> StatusTone.NEUTRAL
}

/** Color de acento opcional para textos de estado sin insignia. */
@Composable
fun toneColor(tone: StatusTone): Color = when (tone) {
    StatusTone.SUCCESS -> LocalExtraColors.current.success
    StatusTone.ERROR -> MaterialTheme.colorScheme.error
    StatusTone.INFO -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
