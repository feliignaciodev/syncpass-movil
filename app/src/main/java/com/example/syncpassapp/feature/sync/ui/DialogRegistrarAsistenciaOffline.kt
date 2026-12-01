package com.example.syncpassapp.feature.sync.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.syncpassapp.core.common.location.EstadoValidacion
import com.example.syncpassapp.core.common.location.ResultadoUbicacion
import com.example.syncpassapp.core.common.location.ValidacionUbicacion
import com.example.syncpassapp.core.common.location.coordenada
import com.example.syncpassapp.core.common.location.motivoSinUbicacion
import com.example.syncpassapp.core.database.local.entities.EventoEntity
import com.example.syncpassapp.core.database.local.entities.ParticipanteEntity
import com.example.syncpassapp.core.designsystem.components.IndicadorObteniendoUbicacion
import com.example.syncpassapp.core.designsystem.components.abrirAjustesUbicacion
import com.example.syncpassapp.core.designsystem.components.rememberSolicitudPermisoUbicacion
import kotlin.math.roundToInt

/**
 * Diálogo para crear un registro offline REAL usando IDs del catálogo remoto.
 *
 * Al abrirse pide el permiso de ubicación y luego la ubicación real del teléfono
 * ([onObtenerUbicacion]); muestra la precisión, la distancia al evento elegido y el estado
 * (VALIDO / FUERA_DE_RADIO / SIN_UBICACION) calculados con [ValidacionUbicacion], los mismos
 * valores que guarda [SyncViewModel.registrarAsistenciaOffline].
 */
@Composable
fun DialogRegistrarAsistenciaOffline(
    eventos: List<EventoEntity>,
    participantes: List<ParticipanteEntity>,
    obteniendoUbicacion: Boolean,
    ubicacion: ResultadoUbicacion?,
    onObtenerUbicacion: () -> Unit,
    onDismiss: () -> Unit,
    onRegistrar: (eventoId: Long, participanteId: String, tipoParticipante: String) -> Unit
) {
    var eventoSeleccionado by remember(eventos) { mutableStateOf(eventos.firstOrNull()) }
    var participanteSeleccionado by remember(participantes) { mutableStateOf(participantes.firstOrNull()) }

    // Hasta que se responde el permiso no se muestra la ubicación de una apertura anterior.
    var permisoResuelto by remember { mutableStateOf(false) }
    val solicitarPermiso = rememberSolicitudPermisoUbicacion {
        permisoResuelto = true
        // Aunque se haya denegado: el repositorio responde SinPermiso y se guarda SIN_UBICACION.
        onObtenerUbicacion()
    }
    LaunchedEffect(Unit) { solicitarPermiso() }

    val esperandoUbicacion = !permisoResuelto || obteniendoUbicacion

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar asistencia offline") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Se guardará como pendiente de sincronización.")
                Text(
                    if (eventos.isEmpty()) {
                        "Descarga el catálogo para poder registrar asistencias."
                    } else {
                        "Elige el evento y el participante del catálogo remoto:"
                    }
                )

                Selector(
                    etiqueta = "Evento",
                    selectedText = eventoSeleccionado?.nombre ?: "Evento",
                    enabled = eventos.isNotEmpty()
                ) {
                    eventos.forEach { evento ->
                        DropdownMenuItem(
                            text = { Text(evento.nombre) },
                            onClick = {
                                eventoSeleccionado = evento
                                it()
                            }
                        )
                    }
                }

                Selector(
                    etiqueta = "Participante",
                    selectedText = participanteSeleccionado?.alias ?: "Participante",
                    enabled = participantes.isNotEmpty()
                ) {
                    participantes.forEach { participante ->
                        DropdownMenuItem(
                            text = { Text("${participante.alias} (${participante.tipo})") },
                            onClick = {
                                participanteSeleccionado = participante
                                it()
                            }
                        )
                    }
                }

                HorizontalDivider()

                SeccionUbicacion(
                    esperando = esperandoUbicacion,
                    ubicacion = ubicacion,
                    evento = eventoSeleccionado,
                    onReintentar = {
                        permisoResuelto = false
                        solicitarPermiso()
                    }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = eventoSeleccionado != null && participanteSeleccionado != null && !esperandoUbicacion,
                onClick = {
                    val evento = eventoSeleccionado ?: return@Button
                    val participante = participanteSeleccionado ?: return@Button
                    val tipo = participante.tipo.ifBlank { "ESTUDIANTE" }
                    onRegistrar(evento.id, participante.id, tipo)
                }
            ) {
                Text("Guardar pendiente")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

/** Estado de la ubicación: cargando, fix con precisión/distancia/estado, o motivo de SIN_UBICACION. */
@Composable
private fun SeccionUbicacion(
    esperando: Boolean,
    ubicacion: ResultadoUbicacion?,
    evento: EventoEntity?,
    onReintentar: () -> Unit
) {
    val context = LocalContext.current
    val estiloDetalle = MaterialTheme.typography.bodySmall
    val colorDetalle = MaterialTheme.colorScheme.onSurfaceVariant

    Text("Ubicación", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

    if (esperando) {
        IndicadorObteniendoUbicacion()
        return
    }

    val coordenada = ubicacion?.coordenada
    val validacion = ValidacionUbicacion.validar(coordenada, evento)

    if (coordenada != null) {
        Text(
            text = "Precisión: " + (coordenada.precisionMetros?.let { "±${it.roundToInt()} m" } ?: "desconocida"),
            style = estiloDetalle,
            color = colorDetalle
        )
        if (evento != null && validacion.distanciaMetros != null) {
            Text(
                text = "Distancia al evento: ${validacion.distanciaMetros.roundToInt()} m (radio: ${evento.radioMetros} m)",
                style = estiloDetalle,
                color = colorDetalle
            )
        }
    } else {
        val motivo = ubicacion?.motivoSinUbicacion ?: "sin ubicación"
        Text(
            text = "Sin ubicación: ${motivo.replaceFirstChar { it.uppercase() }}. " +
                "Puedes guardar igual: quedará como SIN_UBICACION.",
            style = estiloDetalle,
            color = MaterialTheme.colorScheme.error
        )
    }

    Text(
        text = "Estado: ${validacion.estado.name}",
        style = estiloDetalle,
        fontWeight = FontWeight.Bold,
        color = if (validacion.estado == EstadoValidacion.VALIDO) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.error
        }
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onReintentar) { Text("Reintentar") }
        if (ubicacion == ResultadoUbicacion.ServiciosDesactivados) {
            TextButton(onClick = { abrirAjustesUbicacion(context) }) { Text("Activar ubicación") }
        }
    }
}

/** Selector sencillo con DropdownMenu anclado a un OutlinedButton. */
@Composable
private fun Selector(
    etiqueta: String,
    selectedText: String,
    enabled: Boolean,
    contenido: @Composable (close: () -> Unit) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { if (enabled) expandido = true },
            enabled = enabled,
            modifier = Modifier.weight(1f)
        ) {
            Text("$etiqueta: $selectedText")
        }
        DropdownMenu(
            expanded = expandido,
            onDismissRequest = { expandido = false }
        ) {
            contenido { expandido = false }
        }
    }
}
