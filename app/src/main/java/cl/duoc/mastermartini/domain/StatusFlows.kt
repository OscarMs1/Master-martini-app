package cl.duoc.mastermartini.domain

/**
 * Estados de seguimiento de pedidos y de solicitudes de asesoría, con las transiciones que acepta
 * el backend (contrato compartido). La app solo ofrece los cambios válidos; el backend responde 409
 * si igual llega uno inválido.
 */
enum class OrderStatus(val label: String, val rank: Int) {
    RECIBIDO("Recibido", 0),
    EN_PREPARACION("En preparación", 1),
    EN_CAMINO("En camino", 2),
    LISTO_PARA_RETIRO("Listo para retiro", 2),
    ENTREGADO("Entregado", 3),
    CANCELADO("Cancelado", 4);

    val isFinal: Boolean get() = this == ENTREGADO || this == CANCELADO

    companion object {
        fun from(value: String?): OrderStatus? = entries.firstOrNull { it.name == value }

        /**
         * Estados a los que puede pasar un pedido: siempre hacia adelante (se puede saltar pasos),
         * EN_CAMINO solo con despacho a domicilio y LISTO_PARA_RETIRO solo con retiro en tienda.
         * CANCELADO desde cualquier estado no final. Sin estado (pago rechazado) no se cambia.
         */
        fun nextFor(current: OrderStatus?, delivery: String?): List<OrderStatus> {
            if (current == null || current.isFinal) return emptyList()
            val forward = entries.filter { it != CANCELADO && it.rank > current.rank }.filter {
                when (it) {
                    EN_CAMINO -> delivery != "retiro"
                    LISTO_PARA_RETIRO -> delivery != "domicilio"
                    else -> true
                }
            }
            return forward + CANCELADO
        }

        /** Texto para el cliente: el pago rechazado no tiene seguimiento. */
        fun labelFor(orderStatus: String?, payment: String?): String = from(orderStatus)?.label
            ?: if (payment == "RECHAZADO") "Pago rechazado" else "Recibido"
    }
}

enum class AdvisoryStatus(val label: String) {
    PENDIENTE("Pendiente"),
    CONFIRMADA("Confirmada"),
    REALIZADA("Realizada"),
    CANCELADA("Cancelada");

    val isFinal: Boolean get() = this == REALIZADA || this == CANCELADA
    /** El cliente puede cancelar mientras la asesoría no se haya realizado. */
    val cancellable: Boolean get() = this == PENDIENTE || this == CONFIRMADA

    /** PENDIENTE → CONFIRMADA → REALIZADA; CANCELADA desde PENDIENTE o CONFIRMADA. */
    val next: List<AdvisoryStatus>
        get() = when (this) {
            PENDIENTE -> listOf(CONFIRMADA, CANCELADA)
            CONFIRMADA -> listOf(REALIZADA, CANCELADA)
            REALIZADA, CANCELADA -> emptyList()
        }

    companion object {
        fun from(value: String?): AdvisoryStatus? = entries.firstOrNull { it.name == value }
    }
}

/** Horario preferido de la asesoría. */
enum class AdvisorySlot(val label: String) { MANANA("Mañana (9:00 a 13:00)"), TARDE("Tarde (14:00 a 18:00)") }

/** Modalidad de una asesoría. La oferta puede ser AMBAS; la solicitud elige una. */
enum class AdvisoryModality(val label: String) {
    VIDEOLLAMADA("Videollamada"),
    PRESENCIAL("Presencial en tu local"),
    AMBAS("Videollamada o presencial");

    companion object {
        fun from(value: String?): AdvisoryModality = entries.firstOrNull { it.name == value } ?: AMBAS

        /** Opciones que el cliente puede elegir según la oferta. */
        fun choicesFor(offer: String?): List<AdvisoryModality> = when (from(offer)) {
            VIDEOLLAMADA -> listOf(VIDEOLLAMADA)
            PRESENCIAL -> listOf(PRESENCIAL)
            AMBAS -> listOf(VIDEOLLAMADA, PRESENCIAL)
        }
    }
}
