package com.example.syncpassapp.feature.clases.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.syncpassapp.core.designsystem.components.MENSAJE_SIN_PERMISO_UBICACION
import com.example.syncpassapp.core.designsystem.components.rememberSolicitudPermisoUbicacion

/**
 * Diálogo para crear un curso (proyecto) y su evento inicial con ubicación en el servidor.
 * Solo ADMINISTRADOR y COORDINADOR pueden crear cursos.
 */
@Composable
fun DialogCrearCursoRemoto(
    onObtenerUbicacion: (onResultado: (Double, Double) -> Unit) -> Unit = {},
    onDismiss: () -> Unit,
    onCrear: (
        titulo: String,
        descripcion: String?,
        areaTematica: String,
        unidadVecinal: String,
        fechaInicio: String,
        fechaTermino: String,
        estado: String,
        eventoNombre: String,
        cuposMaximos: Int,
        quorumMinimo: Int,
        recinto: String,
        direccion: String,
        latitud: Double,
        longitud: Double,
        radioMetros: Int
    ) -> Unit
) {
    var titulo by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("") }
    var unidad by remember { mutableStateOf("") }
    var fechaInicio by remember { mutableStateOf("2026-01-01") }
    var fechaTermino by remember { mutableStateOf("2026-06-30") }
    var estado by remember { mutableStateOf("PLANIFICADO") }

    // Campos del evento inicial con ubicación
    var eventoNombre by remember { mutableStateOf("") }
    var cuposMaximos by remember { mutableStateOf("100") }
    var quorumMinimo by remember { mutableStateOf("10") }
    var recinto by remember { mutableStateOf("") }
    var direccion by remember { mutableStateOf("") }
    var latitudStr by remember { mutableStateOf("") }
    var longitudStr by remember { mutableStateOf("") }
    var radioMetrosStr by remember { mutableStateOf("100") }

    val contexto = androidx.compose.ui.platform.LocalContext.current
    val solicitarPermisoUbicacion = rememberSolicitudPermisoUbicacion { concedido ->
        if (!concedido) {
            android.widget.Toast.makeText(contexto, MENSAJE_SIN_PERMISO_UBICACION, android.widget.Toast.LENGTH_LONG).show()
        } else {
            onObtenerUbicacion { lat, lon ->
                latitudStr = lat.toString()
                longitudStr = lon.toString()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crear Curso y Evento con Ubicación") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Información del Curso", style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                OutlinedTextField(
                    value = titulo,
                    onValueChange = { titulo = it },
                    label = { Text("Título del curso *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text("Área temática *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unidad,
                    onValueChange = { unidad = it },
                    label = { Text("Unidad vecinal *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fechaInicio,
                        onValueChange = { fechaInicio = it },
                        label = { Text("F. inicio (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fechaTermino,
                        onValueChange = { fechaTermino = it },
                        label = { Text("F. término (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Estado inicial del curso:", style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = estado == "PLANIFICADO", onClick = { estado = "PLANIFICADO" })
                    Text("Planificado")
                    Spacer(modifier = Modifier.width(12.dp))
                    RadioButton(selected = estado == "EN_CURSO", onClick = { estado = "EN_CURSO" })
                    Text("En Curso")
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Ubicación y Evento Inicial", style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)

                OutlinedTextField(
                    value = eventoNombre,
                    onValueChange = { eventoNombre = it },
                    label = { Text("Nombre del evento *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cuposMaximos,
                        onValueChange = { cuposMaximos = it },
                        label = { Text("Cupos") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = quorumMinimo,
                        onValueChange = { quorumMinimo = it },
                        label = { Text("Quórum") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = recinto,
                    onValueChange = { recinto = it },
                    label = { Text("Recinto *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = direccion,
                    onValueChange = { direccion = it },
                    label = { Text("Dirección *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latitudStr,
                        onValueChange = { latitudStr = it },
                        label = { Text("Latitud (-90..90)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = longitudStr,
                        onValueChange = { longitudStr = it },
                        label = { Text("Longitud (-180..180)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = radioMetrosStr,
                    onValueChange = { radioMetrosStr = it },
                    label = { Text("Radio (metros, 10..5000)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { solicitarPermisoUbicacion() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Usar mi ubicación GPS actual")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = titulo.isNotBlank() &&
                    area.isNotBlank() &&
                    unidad.isNotBlank() &&
                    eventoNombre.isNotBlank() &&
                    recinto.isNotBlank() &&
                    direccion.isNotBlank() &&
                    latitudStr.toDoubleOrNull()?.let { it in -90.0..90.0 } == true &&
                    longitudStr.toDoubleOrNull()?.let { it in -180.0..180.0 } == true &&
                    radioMetrosStr.toIntOrNull()?.let { it in 10..5000 } == true &&
                    cuposMaximos.toIntOrNull()?.let { it in 1..10000 } == true &&
                    quorumMinimo.toIntOrNull()?.let { it >= 0 } == true,
                onClick = {
                    val lat = latitudStr.toDoubleOrNull() ?: return@Button
                    val lon = longitudStr.toDoubleOrNull() ?: return@Button
                    val radio = radioMetrosStr.toIntOrNull() ?: return@Button
                    val cupos = cuposMaximos.toIntOrNull() ?: return@Button
                    val quorum = quorumMinimo.toIntOrNull() ?: return@Button
                    if (radio !in 10..5000 || cupos !in 1..10000 || quorum < 0) return@Button

                    onCrear(
                        titulo.trim(),
                        descripcion.trim().ifBlank { null },
                        area.trim(),
                        unidad.trim(),
                        fechaInicio.trim(),
                        fechaTermino.trim(),
                        estado,
                        eventoNombre.trim(),
                        cupos,
                        quorum,
                        recinto.trim(),
                        direccion.trim(),
                        lat,
                        lon,
                        radio
                    )
                }
            ) {
                Text("Crear Curso y Evento")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
