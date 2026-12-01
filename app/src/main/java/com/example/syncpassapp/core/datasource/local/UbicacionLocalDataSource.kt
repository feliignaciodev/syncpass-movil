package com.example.syncpassapp.core.datasource.local

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationCompat
import androidx.core.location.LocationManagerCompat
import com.example.syncpassapp.core.common.location.Coordenada
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Datasource de la ubicación del teléfono. Es la única clase que toca `LocationManager`.
 *
 * Es una interfaz (como [SesionLocalDataSource]) porque la implementación real necesita el
 * sistema Android: en las pruebas JVM se reemplaza por un fake.
 */
interface UbicacionLocalDataSource {
    /** Pide un fix actual; nunca lanza excepciones (los fallos se devuelven como resultado). */
    suspend fun obtenerUbicacionActual(): ResultadoUbicacion
}

/**
 * Implementación con la API nativa de Android (`LocationManagerCompat`), sin Google Play
 * Services. El GPS no necesita internet, así que funciona sin conexión.
 *
 * 1. Sin permiso FINE ni COARSE → [ResultadoUbicacion.SinPermiso].
 * 2. Ubicación del sistema apagada → [ResultadoUbicacion.ServiciosDesactivados].
 * 3. `getCurrentLocation` en el proveedor preferido (GPS con permiso preciso) y, en paralelo,
 *    en el siguiente proveedor habilitado como respaldo (red / fusionado), con un timeout de
 *    [ReglasUbicacion.TIMEOUT_MS] que cancela la petición vía `CancellationSignal`.
 * 4. Si no llega fix: la última ubicación conocida con menos de
 *    [ReglasUbicacion.EDAD_MAXIMA_ULTIMA_CONOCIDA_MS] de antigüedad.
 * 5. Si tampoco hay → [ResultadoUbicacion.NoDisponible].
 */
@Singleton
class AndroidUbicacionLocalDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) : UbicacionLocalDataSource {

    private val locationManager: LocationManager? by lazy {
        ContextCompat.getSystemService(context, LocationManager::class.java)
    }

    override suspend fun obtenerUbicacionActual(): ResultadoUbicacion {
        val permisoFino = concedido(Manifest.permission.ACCESS_FINE_LOCATION)
        val permisoAproximado = concedido(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (!permisoFino && !permisoAproximado) return ResultadoUbicacion.SinPermiso

        val lm = locationManager ?: return ResultadoUbicacion.NoDisponible
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            return ResultadoUbicacion.ServiciosDesactivados
        }

        val habilitados = ReglasUbicacion.PROVEEDORES_ACTUALES
            .filter { proveedorHabilitado(lm, it) }
            .toSet()
        val proveedores = ReglasUbicacion.proveedoresEnOrden(permisoFino, Build.VERSION.SDK_INT, habilitados)

        val ubicacion = ubicacionActual(lm, proveedores) ?: ultimaUbicacionReciente(lm)
        return ubicacion
            ?.let { ResultadoUbicacion.Obtenida(it.aCoordenada()) }
            ?: ResultadoUbicacion.NoDisponible
    }

    /** Pide el preferido y el respaldo a la vez; gana el preferido si entrega un fix a tiempo. */
    private suspend fun ubicacionActual(lm: LocationManager, proveedores: List<String>): Location? {
        if (proveedores.isEmpty()) return null
        return coroutineScope {
            val pedidos = proveedores.take(2).map { proveedor ->
                async {
                    withTimeoutOrNull(ReglasUbicacion.TIMEOUT_MS) { pedirUbicacionActual(lm, proveedor) }
                }
            }
            var resultado: Location? = null
            for (pedido in pedidos) {
                resultado = pedido.await()
                if (resultado != null) break
            }
            pedidos.forEach { it.cancel() }
            resultado
        }
    }

    // El permiso se verifica en obtenerUbicacionActual; igual se captura SecurityException
    // por si el usuario lo revoca mientras se espera el fix.
    @SuppressLint("MissingPermission")
    private suspend fun pedirUbicacionActual(lm: LocationManager, proveedor: String): Location? =
        suspendCancellableCoroutine { continuacion ->
            val cancelacion = CancellationSignal()
            continuacion.invokeOnCancellation { cancelacion.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    lm,
                    proveedor,
                    cancelacion,
                    ContextCompat.getMainExecutor(context)
                ) { location: Location? ->
                    if (continuacion.isActive) continuacion.resume(location)
                }
            } catch (e: SecurityException) {
                if (continuacion.isActive) continuacion.resume(null)
            } catch (e: IllegalArgumentException) {
                // Proveedor inexistente en este dispositivo.
                if (continuacion.isActive) continuacion.resume(null)
            }
        }

    /** La más precisa entre las últimas ubicaciones conocidas recientes de cualquier proveedor. */
    @SuppressLint("MissingPermission")
    private fun ultimaUbicacionReciente(lm: LocationManager): Location? {
        val ahora = SystemClock.elapsedRealtime()
        return ReglasUbicacion.PROVEEDORES_ULTIMA_CONOCIDA
            .mapNotNull { proveedor ->
                try {
                    lm.getLastKnownLocation(proveedor)
                } catch (e: SecurityException) {
                    null
                } catch (e: IllegalArgumentException) {
                    null
                }
            }
            .filter { ReglasUbicacion.esReciente(ahora - LocationCompat.getElapsedRealtimeMillis(it)) }
            .minByOrNull { if (it.hasAccuracy()) it.accuracy else Float.MAX_VALUE }
    }

    private fun proveedorHabilitado(lm: LocationManager, proveedor: String): Boolean =
        try {
            LocationManagerCompat.hasProvider(lm, proveedor) && lm.isProviderEnabled(proveedor)
        } catch (e: RuntimeException) {
            false
        }

    private fun concedido(permiso: String): Boolean =
        ContextCompat.checkSelfPermission(context, permiso) == PackageManager.PERMISSION_GRANTED

    private fun Location.aCoordenada() = Coordenada(
        latitud = latitude,
        longitud = longitude,
        precisionMetros = if (hasAccuracy()) accuracy else null
    )
}

/** Reglas sin Android usadas por [AndroidUbicacionLocalDataSource]; se prueban en JVM. */
internal object ReglasUbicacion {

    /** Espera máxima por un fix nuevo. */
    const val TIMEOUT_MS = 15_000L

    /** Antigüedad máxima aceptada para la última ubicación conocida (respaldo). */
    const val EDAD_MAXIMA_ULTIMA_CONOCIDA_MS = 2 * 60 * 1000L

    const val GPS = "gps" // LocationManager.GPS_PROVIDER
    const val RED = "network" // LocationManager.NETWORK_PROVIDER
    const val FUSIONADO = "fused" // LocationManager.FUSED_PROVIDER (API 31)
    const val PASIVO = "passive" // LocationManager.PASSIVE_PROVIDER
    const val SDK_FUSIONADO = 31 // Build.VERSION_CODES.S

    val PROVEEDORES_ACTUALES = listOf(GPS, FUSIONADO, RED)
    val PROVEEDORES_ULTIMA_CONOCIDA = listOf(GPS, FUSIONADO, RED, PASIVO)

    /**
     * Proveedores habilitados en orden de preferencia.
     * - Permiso preciso: GPS (funciona sin internet), luego fusionado (API 31+) y red.
     * - Solo permiso aproximado: red y luego fusionado (API 31+); el GPS exige permiso preciso.
     */
    fun proveedoresEnOrden(permisoFino: Boolean, sdk: Int, habilitados: Set<String>): List<String> {
        val orden = if (permisoFino) listOf(GPS, FUSIONADO, RED) else listOf(RED, FUSIONADO)
        return orden.filter { it in habilitados && (it != FUSIONADO || sdk >= SDK_FUSIONADO) }
    }

    fun esReciente(edadMillis: Long): Boolean = edadMillis in 0..EDAD_MAXIMA_ULTIMA_CONOCIDA_MS
}

@Module
@InstallIn(SingletonComponent::class)
abstract class UbicacionDataSourceModule {

    @Binds
    @Singleton
    abstract fun bindUbicacionLocalDataSource(impl: AndroidUbicacionLocalDataSource): UbicacionLocalDataSource
}
