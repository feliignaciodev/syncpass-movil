package com.example.syncpassapp.core.datasource.local

import com.example.syncpassapp.core.datasource.local.ReglasUbicacion.FUSIONADO
import com.example.syncpassapp.core.datasource.local.ReglasUbicacion.GPS
import com.example.syncpassapp.core.datasource.local.ReglasUbicacion.RED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasUbicacionTest {

    private val todos = setOf(GPS, FUSIONADO, RED)

    @Test
    fun `con permiso preciso el GPS va primero y la red queda de respaldo`() {
        assertEquals(listOf(GPS, RED), ReglasUbicacion.proveedoresEnOrden(true, 30, todos))
    }

    @Test
    fun `el proveedor fusionado solo se usa desde API 31`() {
        assertEquals(listOf(GPS, FUSIONADO, RED), ReglasUbicacion.proveedoresEnOrden(true, 31, todos))
        assertEquals(listOf(RED, FUSIONADO), ReglasUbicacion.proveedoresEnOrden(false, 33, todos))
    }

    @Test
    fun `solo con permiso aproximado no se pide GPS`() {
        assertEquals(listOf(RED), ReglasUbicacion.proveedoresEnOrden(false, 29, todos))
    }

    @Test
    fun `se omiten los proveedores deshabilitados`() {
        assertEquals(listOf(RED), ReglasUbicacion.proveedoresEnOrden(true, 28, setOf(RED)))
        assertEquals(listOf(GPS), ReglasUbicacion.proveedoresEnOrden(true, 28, setOf(GPS)))
        assertTrue(ReglasUbicacion.proveedoresEnOrden(false, 28, setOf(GPS)).isEmpty())
        assertTrue(ReglasUbicacion.proveedoresEnOrden(true, 34, emptySet()).isEmpty())
    }

    @Test
    fun `la ultima ubicacion conocida sirve si tiene menos de dos minutos`() {
        assertTrue(ReglasUbicacion.esReciente(0L))
        assertTrue(ReglasUbicacion.esReciente(119_999L))
        assertTrue(ReglasUbicacion.esReciente(ReglasUbicacion.EDAD_MAXIMA_ULTIMA_CONOCIDA_MS))
        assertFalse(ReglasUbicacion.esReciente(ReglasUbicacion.EDAD_MAXIMA_ULTIMA_CONOCIDA_MS + 1))
        assertFalse(ReglasUbicacion.esReciente(-1L))
    }

    @Test
    fun `timeout de quince segundos`() {
        assertEquals(15_000L, ReglasUbicacion.TIMEOUT_MS)
    }
}
