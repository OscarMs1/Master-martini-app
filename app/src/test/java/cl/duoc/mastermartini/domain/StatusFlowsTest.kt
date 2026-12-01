package cl.duoc.mastermartini.domain

import cl.duoc.mastermartini.data.remote.SolicitudDto
import cl.duoc.mastermartini.data.model.ReservationKind
import cl.duoc.mastermartini.data.repository.ReservationRepository
import cl.duoc.mastermartini.data.repository.ReservationRepository.Companion.toReservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Transiciones de pedidos y solicitudes de asesoría según el contrato compartido. */
class StatusFlowsTest {

    @Test fun `pedido recibido a domicilio puede avanzar o saltar pero nunca a retiro`() {
        val next = OrderStatus.nextFor(OrderStatus.RECIBIDO, "domicilio")
        assertEquals(
            listOf(OrderStatus.EN_PREPARACION, OrderStatus.EN_CAMINO, OrderStatus.ENTREGADO, OrderStatus.CANCELADO),
            next,
        )
    }

    @Test fun `pedido con retiro ofrece listo para retiro y no en camino`() {
        val next = OrderStatus.nextFor(OrderStatus.EN_PREPARACION, "retiro")
        assertEquals(listOf(OrderStatus.LISTO_PARA_RETIRO, OrderStatus.ENTREGADO, OrderStatus.CANCELADO), next)
    }

    @Test fun `nunca se retrocede`() {
        val next = OrderStatus.nextFor(OrderStatus.EN_CAMINO, "domicilio")
        assertEquals(listOf(OrderStatus.ENTREGADO, OrderStatus.CANCELADO), next)
        assertFalse(OrderStatus.RECIBIDO in next || OrderStatus.EN_PREPARACION in next || OrderStatus.LISTO_PARA_RETIRO in next)
    }

    @Test fun `estados finales y pago rechazado no se cambian`() {
        assertTrue(OrderStatus.nextFor(OrderStatus.ENTREGADO, "domicilio").isEmpty())
        assertTrue(OrderStatus.nextFor(OrderStatus.CANCELADO, "retiro").isEmpty())
        assertTrue(OrderStatus.nextFor(null, "domicilio").isEmpty())
    }

    @Test fun `texto del estado para el cliente`() {
        assertEquals("Pago rechazado", OrderStatus.labelFor(null, "RECHAZADO"))
        assertEquals("Recibido", OrderStatus.labelFor(null, "APROBADO")) // pedidos antiguos
        assertEquals("En camino", OrderStatus.labelFor("EN_CAMINO", "APROBADO"))
        assertEquals("Listo para retiro", OrderStatus.labelFor("LISTO_PARA_RETIRO", "APROBADO"))
    }

    @Test fun `solicitudes de asesoria siguen el flujo pendiente confirmada realizada`() {
        assertEquals(listOf(AdvisoryStatus.CONFIRMADA, AdvisoryStatus.CANCELADA), AdvisoryStatus.PENDIENTE.next)
        assertEquals(listOf(AdvisoryStatus.REALIZADA, AdvisoryStatus.CANCELADA), AdvisoryStatus.CONFIRMADA.next)
        assertTrue(AdvisoryStatus.REALIZADA.next.isEmpty())
        assertTrue(AdvisoryStatus.CANCELADA.next.isEmpty())
        assertTrue(AdvisoryStatus.PENDIENTE.cancellable && AdvisoryStatus.CONFIRMADA.cancellable)
        assertFalse(AdvisoryStatus.REALIZADA.cancellable || AdvisoryStatus.CANCELADA.cancellable)
    }

    @Test fun `modalidades que puede elegir el cliente segun la oferta`() {
        assertEquals(listOf(AdvisoryModality.VIDEOLLAMADA, AdvisoryModality.PRESENCIAL), AdvisoryModality.choicesFor("AMBAS"))
        assertEquals(listOf(AdvisoryModality.PRESENCIAL), AdvisoryModality.choicesFor("PRESENCIAL"))
        assertEquals(listOf(AdvisoryModality.VIDEOLLAMADA), AdvisoryModality.choicesFor("VIDEOLLAMADA"))
    }

    @Test fun `solicitud del backend se muestra en mis reservas con su estado`() {
        val r = SolicitudDto(
            id = 10, asesoriaId = 1, asesoriaTitulo = "Asesoría técnica con un chef",
            fechaPreferida = "2026-12-10", horario = "MANANA", modalidad = "VIDEOLLAMADA",
            estado = "CONFIRMADA", notaAdmin = "Te llamamos el martes", creado = "2026-12-01T12:00:00Z",
        ).toReservation()
        assertEquals(ReservationKind.ADVISORY, r.kind)
        assertEquals("asesoria-1", r.serviceId)
        assertEquals("jueves 10 de diciembre de 2026 · Mañana", r.dateLabel)
        assertEquals("Videollamada", r.modality)
        assertEquals("Te llamamos el martes", r.note)
        assertTrue(r.canCancel)
        assertFalse(SolicitudDto(id = 11, asesoriaId = 1, estado = "REALIZADA").toReservation().canCancel)
        assertEquals("", ReservationRepository.advisoryDateLabel(null, null))
    }
}
