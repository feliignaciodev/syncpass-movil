package com.example.syncpassapp.feature.auth.ui

import com.example.syncpassapp.core.database.repository.AuthRepository
import com.example.syncpassapp.core.datasource.remote.AuthRemoteDataSource
import com.example.syncpassapp.util.FakeAuthApi
import com.example.syncpassapp.util.FakeSesionLocalDataSource
import com.example.syncpassapp.util.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class RegisterViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var api: FakeAuthApi
    private lateinit var viewModel: RegisterViewModel
    private val exitos = mutableListOf<String>()

    @Before
    fun setUp() {
        api = FakeAuthApi()
        viewModel = RegisterViewModel(AuthRepository(AuthRemoteDataSource(api), FakeSesionLocalDataSource()))
    }

    private fun completar(
        email: String = " ana@x.cl ",
        password: String = "Clave#2026",
        nombre: String = " Ana ",
        telefono: String = "+56912345678"
    ) {
        viewModel.onEmailChanged(email)
        viewModel.onPasswordChanged(password)
        viewModel.onNombreChanged(nombre)
        viewModel.onTelefonoChanged(telefono)
    }

    @Test
    fun `campos vacios muestran error y no llaman al backend`() = runTest {
        completar(nombre = " ")

        viewModel.registrar { exitos += it }

        assertEquals("Todos los campos son obligatorios.", viewModel.uiState.value.errorMessage)
        assertTrue(api.registros.isEmpty())
        assertTrue(exitos.isEmpty())
    }

    @Test
    fun `telefono que no es E164 muestra error`() = runTest {
        for (telefono in listOf("912345678", "+0912345678", "+56 9 1234 5678", "+561")) {
            completar(telefono = telefono)

            viewModel.registrar { exitos += it }

            assertTrue(telefono, viewModel.uiState.value.errorMessage!!.contains("E.164"))
        }
        assertTrue(api.registros.isEmpty())
    }

    @Test
    fun `registro exitoso envia los datos limpios y avisa con el correo`() = runTest {
        completar()

        viewModel.registrar { exitos += it }

        val enviado = api.registros.single()
        assertEquals("ana@x.cl", enviado.email)
        assertEquals("Ana", enviado.nombre)
        assertEquals("+56912345678", enviado.telefono)
        assertEquals(listOf("ana@x.cl"), exitos)
        val estado = viewModel.uiState.value
        assertFalse(estado.isLoading)
        assertNull(estado.errorMessage)
        assertTrue(estado.successMessage!!.contains("Registro exitoso"))
    }

    @Test
    fun `error del backend se muestra y no navega`() = runTest {
        api.error = IOException("correo ya registrado")
        completar()

        viewModel.registrar { exitos += it }

        assertEquals("Error en registro: correo ya registrado", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(exitos.isEmpty())
    }

    @Test
    fun `editar un campo limpia el error anterior`() = runTest {
        viewModel.registrar { exitos += it }
        assertEquals("Todos los campos son obligatorios.", viewModel.uiState.value.errorMessage)

        viewModel.onEmailChanged("a@x.cl")

        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals("a@x.cl", viewModel.uiState.value.email)
    }
}
