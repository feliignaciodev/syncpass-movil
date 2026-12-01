package com.example.syncpassapp.core.designsystem.components

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Permisos de ubicación que se piden juntos (el usuario puede conceder solo el aproximado). */
val PERMISOS_UBICACION = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

/**
 * Devuelve una función que pide en tiempo de ejecución los permisos de ubicación
 * (FINE + COARSE). [onResultado] recibe true si se concedió al menos uno. Si ya estaban
 * concedidos, el sistema responde de inmediato sin mostrar diálogo.
 */
@Composable
fun rememberSolicitudPermisoUbicacion(onResultado: (concedido: Boolean) -> Unit): () -> Unit {
    val callback by rememberUpdatedState(onResultado)
    val lanzador = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultados ->
        callback(resultados.values.any { it })
    }
    return remember(lanzador) { { lanzador.launch(PERMISOS_UBICACION) } }
}

/** Aviso cuando el permiso de ubicación se deniega en los flujos de asistencia. */
const val MENSAJE_SIN_PERMISO_UBICACION =
    "Sin permiso de ubicación: la asistencia se guardará como SIN_UBICACION."

/** Indicador "Obteniendo ubicación…" (spinner pequeño + texto). */
@Composable
fun IndicadorObteniendoUbicacion(
    modifier: Modifier = Modifier,
    texto: String = "Obteniendo ubicación…"
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(text = texto, style = MaterialTheme.typography.bodySmall)
    }
}

/** Abre los ajustes de ubicación del sistema (para activar el GPS). */
fun abrirAjustesUbicacion(context: Context) {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
