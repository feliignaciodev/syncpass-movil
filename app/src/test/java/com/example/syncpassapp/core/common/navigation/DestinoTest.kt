package com.example.syncpassapp.core.common.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinoTest {

    @Test
    fun `patron y ruta concreta de InicioProfesor`() {
        assertEquals("teacher_home/{profesorId}", Destino.InicioProfesor.patron)
        assertEquals("teacher_home/42", Destino.InicioProfesor.crearRuta(42L))
    }

    @Test
    fun `construirRuta rechaza cantidad incorrecta de argumentos`() {
        var lanzada = false
        try {
            Destino.InicioProfesor.construirRuta(1L, 2L)
        } catch (e: IllegalArgumentException) {
            lanzada = true
        }
        assertTrue(lanzada)
    }

    @Test
    fun `coincideCon reconoce base y rutas hijas`() {
        assertTrue(Destino.InicioProfesor.coincideCon("teacher_home"))
        assertTrue(Destino.InicioProfesor.coincideCon("teacher_home/42"))
        assertFalse(Destino.InicioProfesor.coincideCon("session/42"))
        assertFalse(Destino.InicioProfesor.coincideCon(null))
    }

    @Test
    fun `CuestionarioEstudiante construye ruta con dos argumentos en orden`() {
        assertEquals(
            "student_questionnaire/7/9",
            Destino.CuestionarioEstudiante.crearRuta(7L, 9L)
        )
    }

    @Test
    fun `ArgumentoRuta definicion usa el tipo indicado`() {
        assertEquals("profesorId", Destino.InicioProfesor.argumentos.single().nombre)
    }

    @Test
    fun `definiciones de argumentos para el NavHost`() {
        val definiciones = Destino.CuestionarioEstudiante.definicionesArgumentos

        assertEquals(listOf("claseId", "estudianteId"), definiciones.map { it.name })
        assertEquals(androidx.navigation.NavType.LongType, definiciones.first().argument.type)
        assertTrue(Destino.Login.definicionesArgumentos.isEmpty())
    }

    @Test
    fun `cada destino arma su patron y su ruta concreta`() {
        val esperados = listOf(
            Triple(Destino.Login.patron, Destino.Login.construirRuta(), "login"),
            Triple(Destino.Registro.patron, Destino.Registro.construirRuta(), "register"),
            Triple(Destino.InicioEstudiante.patron, Destino.InicioEstudiante.crearRuta(3L), "student_home/3"),
            Triple(Destino.Sesion.patron, Destino.Sesion.crearRuta(4L), "session/4"),
            Triple(Destino.DetalleSesion.patron, Destino.DetalleSesion.crearRuta(5L), "session_detail/5"),
            Triple(Destino.EditarSesion.patron, Destino.EditarSesion.crearRuta(6L), "session_edit/6"),
            Triple(Destino.Perfil.patron, Destino.Perfil.crearRuta(7L), "profile/7")
        )

        esperados.forEach { (patron, ruta, esperada) ->
            assertEquals(esperada, ruta)
            assertTrue("$ruta debe coincidir con $patron", ruta.startsWith(patron.substringBefore("/{")))
        }
        assertEquals("student_home/{estudianteId}", Destino.InicioEstudiante.patron)
        assertEquals("profile/{usuarioId}", Destino.Perfil.patron)
        assertEquals("login", Destino.Login.patron)
    }

    @Test
    fun `las pestanas de inicio y perfil se distinguen por la ruta actual`() {
        assertTrue(Destino.Perfil.coincideCon("profile/7"))
        assertFalse(Destino.Perfil.coincideCon("profile_edit/7"))
        assertFalse(Destino.InicioEstudiante.coincideCon("teacher_home/1"))
        assertTrue(Destino.Sesion.coincideCon("session/1"))
        assertFalse(Destino.Sesion.coincideCon("session_detail/1"))
    }
}
