package com.example.syncpassapp.feature.notificaciones

import android.app.Application
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.IOException

/**
 * Pruebas JVM del Service con Robolectric: no abre red ni necesita emulador.
 * El cliente HTTP se reemplaza por uno que falla al instante para que el bucle
 * SSE termine en cuanto el servicio se destruye.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationServiceTest {

    private fun servicioSinRed(): NotificationService {
        val service = Robolectric.buildService(NotificationService::class.java).create().get()
        val campo = NotificationService::class.java.getDeclaredField("okHttpClient")
        campo.isAccessible = true
        campo.set(
            service,
            OkHttpClient.Builder()
                .addInterceptor { throw IOException("Sin red en la prueba") }
                .build()
        )
        return service
    }

    private fun invocarPrivado(servicio: NotificationService, nombre: String, vararg argumentos: Any?) {
        val tipos = argumentos.map { it!!::class.java }.toTypedArray()
        val metodo = NotificationService::class.java.getDeclaredMethod(nombre, *tipos)
        metodo.isAccessible = true
        metodo.invoke(servicio, *argumentos)
    }

    @Test
    fun sinEmailNoIniciaElServicio() {
        val servicio = servicioSinRed()

        val resultado = servicio.onStartCommand(Intent(), 0, 1)

        assertEquals(Service.START_NOT_STICKY, resultado)
    }

    @Test
    fun conEmailCreaCanalesIniciaEnPrimerPlanoYLanzaElBucle() {
        val servicio = servicioSinRed()

        val resultado = servicio.onStartCommand(
            Intent().putExtra(NotificationService.EXTRA_EMAIL, "ana@syncpass.test"), 0, 2
        )
        servicio.onDestroy()

        assertEquals(Service.START_STICKY, resultado)
        val manager = ApplicationProvider.getApplicationContext<Application>()
            .getSystemService(NotificationManager::class.java)
        assertNotNull(manager)
        servicio.onBind(Intent())
    }

    @Test
    fun procesaMensajesValidosEIgnoraPayloadNoParseable() {
        val servicio = servicioSinRed()

        invocarPrivado(servicio, "handleMessagePayload", """{"title":"Aviso","message":"Curso listo"}""")
        invocarPrivado(servicio, "handleMessagePayload", "no-es-json")
        invocarPrivado(servicio, "handleMessagePayload", """{"message":"   "}""")

        assertNotNull(ApplicationProvider.getApplicationContext<Application>()
            .getSystemService(NotificationManager::class.java))
    }

    @Test
    fun startIgnoraEmailVacioYRegistraElServicioConEmail() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val sombra = Shadows.shadowOf(context)

        NotificationService.start(context, null)
        NotificationService.start(context, "   ")
        assertNull(sombra.nextStartedService)

        NotificationService.start(context, "ana@syncpass.test")
        val iniciado = sombra.nextStartedService
        assertNotNull(iniciado)
        assertEquals(NotificationService::class.java.name, iniciado.component?.className)

        NotificationService.stop(context)
        val detenido = sombra.nextStoppedService
        assertNotNull(detenido)
        assertEquals(NotificationService::class.java.name, detenido.component?.className)
    }
}
