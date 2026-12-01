package cl.duoc.mastermartini.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ValidatorsTest {

    @Test fun `nombre requiere nombre y apellido`() {
        assertFalse(Validators.name("").isValid)
        assertFalse(Validators.name("Rosa").isValid)
        assertFalse(Validators.name("Rosa P3rez").isValid)
        assertTrue(Validators.name("Rosa Pérez").isValid)
    }

    @Test fun `correo valida formato`() {
        assertFalse(Validators.email("rosa@").isValid)
        assertFalse(Validators.email("rosa.cl").isValid)
        assertTrue(Validators.email("rosa@ejemplo.cl").isValid)
        // Caracteres invisibles que mete el teclado no deben invalidar el correo.
        assertTrue(Validators.email("admin@gmail.com​").isValid)
        assertTrue(Validators.email("admin @gmail.com ").isValid)
        assertTrue(Validators.email("admin＠gmail.com").isValid)
        assertEquals("admin@gmail.com", Validators.cleanEmail("﻿ admin@gmail.com​"))
    }

    @Test fun `telefono celular chileno`() {
        assertTrue(Validators.phone("+56 9 1234 5678").isValid)
        assertTrue(Validators.phone("912345678").isValid)
        assertFalse(Validators.phone("+56 2 1234 5678").isValid)
        assertFalse(Validators.phone("1234").isValid)
        assertFalse(Validators.phone("9abc").isValid)
    }

    @Test fun `contrasena segura y confirmacion`() {
        assertFalse(Validators.password("corta1").isValid)
        assertFalse(Validators.password("sinnumeros").isValid)
        assertTrue(Validators.password("martini2026").isValid)
        // El backend exige 10 caracteres como mínimo.
        assertFalse(Validators.password("martini26").isValid)
        assertFalse(Validators.passwordConfirmation("martini2026", "martini2025").isValid)
        assertTrue(Validators.passwordConfirmation("martini2026", "martini2026").isValid)
    }

    @Test fun `cantidad entre 1 y maximo`() {
        assertFalse(Validators.quantity("0").isValid)
        assertFalse(Validators.quantity("abc").isValid)
        assertFalse(Validators.quantity("1000").isValid)
        assertTrue(Validators.quantity("5").isValid)
    }

    @Test fun `direccion requiere numero`() {
        assertFalse(Validators.address("Av. Siempre Viva").isValid)
        assertTrue(Validators.address("Av. Siempre Viva 742").isValid)
    }

    @Test fun `fecha futura habil`() {
        val today = LocalDate.of(2026, 10, 27) // martes
        fun millis(d: LocalDate) = d.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        assertFalse(Validators.futureWorkingDate(null, today).isValid)
        assertFalse(Validators.futureWorkingDate(millis(today), today).isValid)
        assertFalse(Validators.futureWorkingDate(millis(LocalDate.of(2026, 11, 1)), today).isValid) // domingo
        assertTrue(Validators.futureWorkingDate(millis(LocalDate.of(2026, 10, 28)), today).isValid)
        assertEquals("Máximo 60 días de anticipación",
            Validators.futureWorkingDate(millis(today.plusDays(90)), today).error)
    }

    @Test
    fun runConDigitoVerificador() {
        assertTrue(Validators.run("12.345.678-5").isValid)
        assertTrue(Validators.run("123456785").isValid)
        assertTrue(Validators.run("11.111.111-1").isValid)
        assertFalse(Validators.run("12.345.678-9").isValid)
        assertFalse(Validators.run("abc").isValid)
        assertFalse(Validators.run("").isValid)
    }

    @Test fun `fecha de asesoria solo de lunes a viernes y hasta 90 dias`() {
        val today = LocalDate.of(2026, 12, 1) // martes
        fun millis(d: LocalDate) = d.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        assertFalse(Validators.advisoryDate(null, today).isValid)
        assertFalse(Validators.advisoryDate(millis(today), today).isValid)
        assertTrue(Validators.advisoryDate(millis(LocalDate.of(2026, 12, 2)), today).isValid) // miércoles
        assertEquals("Las asesorías son de lunes a viernes",
            Validators.advisoryDate(millis(LocalDate.of(2026, 12, 5)), today).error) // sábado
        assertFalse(Validators.advisoryDate(millis(LocalDate.of(2026, 12, 6)), today).isValid) // domingo
        assertTrue(Validators.advisoryDate(millis(LocalDate.of(2027, 3, 1)), today).isValid) // lunes, día 90
        assertEquals("Máximo 90 días de anticipación",
            Validators.advisoryDate(millis(LocalDate.of(2027, 3, 2)), today).error)
    }

    @Test fun `reglas del formulario de contenido`() {
        assertTrue(Validators.slug("").isValid)
        assertTrue(Validators.slug("r-kuchen-2").isValid)
        assertFalse(Validators.slug("R Kuchen").isValid)
        assertFalse(Validators.slug("-kuchen").isValid)
        assertTrue(Validators.mediaUrl("").isValid)
        assertTrue(Validators.mediaUrl("/api/v1/videos/a.mp4").isValid)
        assertTrue(Validators.mediaUrl("https://cdn.cl/a.mp4").isValid)
        assertFalse(Validators.mediaUrl("http://cdn.cl/a.mp4").isValid)
        assertFalse(Validators.mediaUrl("https://" + "a".repeat(500)).isValid)
        assertFalse(Validators.items(listOf("", " "), 1, 20, 600, "pasos").isValid)
        assertTrue(Validators.items(listOf("Mezclar", ""), 1, 20, 600, "pasos").isValid)
        assertFalse(Validators.items(List(21) { "p" }, 1, 20, 600, "pasos").isValid)
        assertFalse(Validators.items(listOf("x".repeat(201)), 0, 40, 200, "ingredientes").isValid)
        assertEquals("Mínimo 3 caracteres", Validators.length("ab", 3, 120, "Ingresa el título").error)
        assertTrue(Validators.intRange("30", 15, 240, "x").isValid)
        assertFalse(Validators.intRange("5", 15, 240, "x").isValid)
    }
}
