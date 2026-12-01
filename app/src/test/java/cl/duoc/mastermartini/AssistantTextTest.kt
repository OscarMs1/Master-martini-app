package cl.duoc.mastermartini

import cl.duoc.mastermartini.domain.AssistantLink
import cl.duoc.mastermartini.domain.AssistantText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantTextTest {

    @Test
    fun cambiaLasRutasDeLaWebPorPantallasDeLaApp() {
        val r = AssistantText.parse("Revisa /ofertas o el producto /producto/12. Las clases están en /clases.")
        assertEquals(listOf("Revisa Catálogo (ofertas) o el producto Catálogo. Las clases están en Clases."), r.lines)
        // Catálogo aparece una sola vez aunque se mencione dos veces.
        assertEquals(listOf(AssistantLink.CATALOG, AssistantLink.CLASSES), r.links)
    }

    @Test
    fun listasYNegritasSeMuestranComoTextoLimpio() {
        val r = AssistantText.parse("Te recomiendo:\n- **Cobertura** de chocolate\n* Crema para batir\n\nEscríbenos en /contacto")
        assertEquals(listOf("Te recomiendo:", "• Cobertura de chocolate", "• Crema para batir", "Escríbenos en Cuenta → Contacto"), r.lines)
        assertEquals(listOf(AssistantLink.ACCOUNT), r.links)
    }

    @Test
    fun rutasSinPantallaEnLaAppNoGeneranBoton() {
        val r = AssistantText.parse("Mira /novedades y /nosotros; tu pedido está en /carrito")
        assertTrue(r.lines.single().contains("Novedades (en la web)"))
        assertEquals(listOf(AssistantLink.CART), r.links)
    }
}
