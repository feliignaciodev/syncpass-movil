package com.example.syncpassapp.core.common.navigation

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArgumentosNavegacionTest {

    @Test
    fun `lee el argumento como Long, Int o texto`() {
        assertEquals(7L, SavedStateHandle(mapOf("id" to 7L)).argumentoLong("id"))
        assertEquals(8L, SavedStateHandle(mapOf("id" to 8)).argumentoLong("id"))
        assertEquals(9L, SavedStateHandle(mapOf("id" to "9")).argumentoLong("id"))
    }

    @Test
    fun `argumento faltante o no numerico es un error claro`() {
        for (estado in listOf(SavedStateHandle(), SavedStateHandle(mapOf("id" to "abc")))) {
            val error = runCatching { estado.argumentoLong("id") }.exceptionOrNull()

            assertTrue(error is IllegalStateException)
            assertEquals("id es requerido", error?.message)
        }
    }
}
