package com.example.syncpassapp.feature.asistencia.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.syncpassapp.core.common.qr.CodigoQr
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.designsystem.components.DialogEscanearQr
import com.example.syncpassapp.core.designsystem.components.EstadoVacio
import com.example.syncpassapp.core.designsystem.components.TarjetaClase
import com.example.syncpassapp.core.designsystem.components.SeccionHeader
import com.example.syncpassapp.core.designsystem.components.BannerDestacado
import com.example.syncpassapp.feature.sync.ui.CursosRemotosViewModel

@Composable
fun StudentHomeScreen(
    viewModel: StudentHomeViewModel = hiltViewModel(),
    cursosRemotosViewModel: CursosRemotosViewModel = hiltViewModel(),
    onNavigateToQuestionnaire: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val cursosRemotos by cursosRemotosViewModel.cursos.collectAsState()
    val descargandoCursos by cursosRemotosViewModel.descargando.collectAsState()
    val mensajeCursos by cursosRemotosViewModel.mensaje.collectAsState()
    var showDialogEscanearClase by remember { mutableStateOf(false) }
    var cursoSeleccionado by remember { mutableStateOf<com.example.syncpassapp.core.database.local.entities.ProyectoEntity?>(null) }

    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Mis Cursos y Encuestas",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    uiState.usuarioInfo?.let { info ->
                        Text(
                            text = "Hola, ${info.usuario.nombre}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Banner destacado para escaneo QR de clase
            BannerDestacado(
                titulo = "Asistencia por QR",
                subtitulo = "Escanea el código QR que proyecta tu profesor para registrar tu asistencia.",
                textoBoton = "Escanear Clase",
                onClickAccion = { showDialogEscanearClase = true }
            )

            Spacer(modifier = Modifier.height(20.dp))

            SeccionHeader(titulo = "Cursos disponibles")
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (cursosRemotos.isEmpty()) "Sin cursos descargados" else "${cursosRemotos.size} curso(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { cursosRemotosViewModel.descargar() },
                    enabled = !descargandoCursos,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (descargandoCursos) {
                        CircularProgressIndicator(modifier = Modifier.height(16.dp))
                    } else {
                        Text("Descargar")
                    }
                }
            }

            mensajeCursos?.let { msg ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (cursosRemotos.isNotEmpty()) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(cursosRemotos) { curso ->
                        TarjetaClase(
                            nombre = curso.titulo,
                            descripcion = buildString {
                                append(curso.descripcion)
                                append("\nÁrea: ${curso.areaTematica}")
                                append(" | ${curso.fechaInicio} → ${curso.fechaTermino}")
                            },
                            onClick = { cursoSeleccionado = curso },
                            colorContenedor = MaterialTheme.colorScheme.surface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SeccionHeader(titulo = "Mis clases inscritas")
            Spacer(modifier = Modifier.height(8.dp))

            if (uiState.clases.isEmpty()) {
                EstadoVacio(
                    texto = "No estás inscrito/a en ninguna clase actualmente.",
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(uiState.clases) { clase ->
                        TarjetaClaseEstudiante(
                            clase = clase,
                            viewModel = viewModel,
                            onClick = { onNavigateToQuestionnaire(clase.claseId) }
                        )
                    }
                }
            }
        }

        cursoSeleccionado?.let { curso ->
            com.example.syncpassapp.feature.clases.ui.DialogDetalleCurso(
                curso = curso,
                onDismiss = { cursoSeleccionado = null }
            )
        }

        if (showDialogEscanearClase) {
            DialogEscanearQr(
                titulo = "Escanear QR de Clase",
                prompt = "Apunta la cámara al código QR de la clase que muestra tu profesor.",
                valorSugeridoQr = CodigoQr.Clase.generar(1L),
                onDismiss = { showDialogEscanearClase = false },
                onQrEscaneado = { codigoEscaneado ->
                    val claseId = CodigoQr.Clase.leer(codigoEscaneado)
                    if (claseId != null) {
                        showDialogEscanearClase = false
                        onNavigateToQuestionnaire(claseId)
                    } else {
                        Toast.makeText(
                            context,
                            "Código QR de clase inválido. Formato esperado: ${CodigoQr.Clase.formato}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        }
    }
}

@Composable
fun TarjetaClaseEstudiante(
    clase: ClaseEntity,
    viewModel: StudentHomeViewModel,
    onClick: () -> Unit
) {
    val asistencia by viewModel.obtenerAsistenciaEstudiante(clase.claseId)
        .collectAsState(initial = null)

    val esPresente = asistencia?.esPresente == true
    val tieneRespuesta = !asistencia?.respuestasCuestionarioJson.isNullOrBlank()

    TarjetaClase(
        nombre = clase.nombre,
        descripcion = clase.descripcion,
        onClick = onClick,
        colorContenedor = MaterialTheme.colorScheme.surface,
        encabezado = {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (esPresente) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = if (esPresente) "PRESENTE" else "PENDIENTE",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (esPresente) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        },
        pie = {
            Text(
                text = if (tieneRespuesta) "Encuesta respondida ✓" else "Toca para responder encuesta →",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    )
}
