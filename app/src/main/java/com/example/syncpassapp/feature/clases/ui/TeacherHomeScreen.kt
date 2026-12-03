package com.example.syncpassapp.feature.clases.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.syncpassapp.core.common.qr.CodigoQr
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.designsystem.components.DialogEscanearQr
import com.example.syncpassapp.core.designsystem.components.EstadoVacio
import com.example.syncpassapp.core.designsystem.components.IndicadorObteniendoUbicacion
import com.example.syncpassapp.core.designsystem.components.MENSAJE_SIN_PERMISO_UBICACION
import com.example.syncpassapp.core.designsystem.components.rememberSolicitudPermisoUbicacion
import com.example.syncpassapp.core.designsystem.components.TarjetaClase
import com.example.syncpassapp.core.designsystem.components.SeccionHeader
import com.example.syncpassapp.core.designsystem.components.BannerDestacado
import com.example.syncpassapp.core.designsystem.theme.BackgroundMint
import com.example.syncpassapp.core.designsystem.theme.PrimarySage
import com.example.syncpassapp.feature.sync.ui.CursosRemotosViewModel

@Composable
fun TeacherHomeScreen(
    viewModel: TeacherHomeViewModel = hiltViewModel(),
    cursosRemotosViewModel: CursosRemotosViewModel = hiltViewModel(),
    onNavigateToSession: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val cursosRemotos by cursosRemotosViewModel.cursos.collectAsState()
    val descargandoCursos by cursosRemotosViewModel.descargando.collectAsState()
    val creandoCurso by cursosRemotosViewModel.creando.collectAsState()
    val mensajeCursos by cursosRemotosViewModel.mensaje.collectAsState()
    var showDialogCrearClase by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var showDialogCrearCursoRemoto by remember { mutableStateOf(false) }
    var showDialogEscanearEstudiante by remember { mutableStateOf(false) }
    // Clase usada por el escaneo QR: determina tanto el permiso de GPS como el registro.
    var claseParaQr by remember { mutableStateOf<ClaseEntity?>(null) }
    var cursoSeleccionado by remember { mutableStateOf<com.example.syncpassapp.core.database.local.entities.ProyectoEntity?>(null) }

    val solicitarPermisoUbicacion = rememberSolicitudPermisoUbicacion { concedido ->
        if (!concedido) {
            Toast.makeText(context, MENSAJE_SIN_PERMISO_UBICACION, Toast.LENGTH_LONG).show()
        }
        showDialogEscanearEstudiante = true
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Cabecera limpia y moderna sin FAB flotante
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Panel Docente",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Gestión de clases y eventos SyncPass",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = { showDialogCrearClase = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nueva Clase")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Banner destacado minimalista para acceso rápido a escaneo QR
            BannerDestacado(
                titulo = "Control de Asistencia QR",
                subtitulo = "Escanea el código QR de tus estudiantes de forma rápida y segura.",
                textoBoton = "Escanear Estudiante",
                onClickAccion = {
                    val claseConEvento = uiState.clases.firstOrNull { it.remoteEventoId != null }
                    if (claseConEvento != null) {
                        claseParaQr = claseConEvento
                        solicitarPermisoUbicacion()
                    } else {
                        claseParaQr = uiState.clases.firstOrNull()
                        showDialogEscanearEstudiante = true
                    }
                }
            )

            if (uiState.obteniendoUbicacion) {
                Spacer(modifier = Modifier.height(8.dp))
                IndicadorObteniendoUbicacion(texto = "Obteniendo ubicación para la asistencia…")
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Filtros de estado modernos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.filtroEstado == "TODOS",
                    onClick = { viewModel.cambiarFiltro("TODOS") },
                    label = { Text("Todos") },
                    shape = RoundedCornerShape(10.dp)
                )
                FilterChip(
                    selected = uiState.filtroEstado == "EN_CURSO",
                    onClick = { viewModel.cambiarFiltro("EN_CURSO") },
                    label = { Text("En Curso") },
                    shape = RoundedCornerShape(10.dp)
                )
                FilterChip(
                    selected = uiState.filtroEstado == "FINALIZADO",
                    onClick = { viewModel.cambiarFiltro("FINALIZADO") },
                    label = { Text("Finalizados") },
                    shape = RoundedCornerShape(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Lista de clases locales
            if (uiState.clases.isEmpty()) {
                EstadoVacio(
                    texto = "No hay clases en esta categoría.",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { showDialogCrearClase = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Crear Primera Clase")
                    }
                }
            } else {
                SeccionHeader(titulo = "Mis clases")

                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(uiState.clases) { clase ->
                        val esEnCurso = clase.estado == "EN_CURSO"
                        TarjetaClase(
                            nombre = clase.nombre,
                            descripcion = clase.descripcion,
                            onClick = { onNavigateToSession(clase.claseId) },
                            colorContenedor = MaterialTheme.colorScheme.surface,
                            encabezado = {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (esEnCurso) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = if (esEnCurso) "En Curso" else "Finalizado",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (esEnCurso) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Cursos del servidor
            SeccionHeader(titulo = "Cursos del servidor")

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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDialogCrearCursoRemoto = true },
                        enabled = !creandoCurso,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (creandoCurso) {
                            CircularProgressIndicator(modifier = Modifier.height(16.dp))
                        } else {
                            Text("Crear")
                        }
                    }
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
        }

        cursoSeleccionado?.let { curso ->
            DialogDetalleCurso(
                curso = curso,
                onDismiss = { cursoSeleccionado = null }
            )
        }

        if (showDialogEscanearEstudiante) {
            DialogEscanearQr(
                titulo = "Escanear QR de Estudiante",
                prompt = "Apunta la cámara al código QR que muestra el estudiante en su perfil.",
                valorSugeridoQr = CodigoQr.Estudiante.generar(2L),
                onDismiss = { showDialogEscanearEstudiante = false },
                onQrEscaneado = { codigoEscaneado ->
                    val estudianteId = CodigoQr.Estudiante.leer(codigoEscaneado)
                    if (estudianteId != null) {
                        val claseQr = claseParaQr ?: uiState.clases.firstOrNull()
                        if (claseQr != null) {
                            viewModel.marcarEstudiantePresente(claseQr.claseId, estudianteId) { detalleUbicacion ->
                                Toast.makeText(
                                    context,
                                    "Estudiante $estudianteId marcado como PRESENTE en ${claseQr.nombre}" +
                                        (detalleUbicacion?.let { ". Ubicación: $it" } ?: ""),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } else {
                            Toast.makeText(
                                context,
                                "No hay clases creadas. Crea una clase primero.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        showDialogEscanearEstudiante = false
                    } else {
                        Toast.makeText(
                            context,
                            "Código QR inválido. Formato esperado: ${CodigoQr.Estudiante.formato}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        }

        if (showDialogCrearCursoRemoto) {
            DialogCrearCursoRemoto(
                onDismiss = { showDialogCrearCursoRemoto = false },
                onCrear = { titulo, descripcion, area, unidad, fechaInicio, fechaTermino, estado ->
                    cursosRemotosViewModel.crearCurso(
                        titulo = titulo,
                        descripcion = descripcion,
                        areaTematica = area,
                        unidadVecinal = unidad,
                        fechaInicio = fechaInicio,
                        fechaTermino = fechaTermino,
                        estado = estado
                    )
                    showDialogCrearCursoRemoto = false
                }
            )
        }

        if (showDialogCrearClase) {
            DialogCrearClase(
                eventos = cursosRemotosViewModel.eventos.collectAsState().value,
                onDismiss = { showDialogCrearClase = false },
                onClaseCreada = { nombre, descripcion, cuestionarioJson, estado, remoteEventoId ->
                    viewModel.crearClase(nombre, descripcion, cuestionarioJson, estado, remoteEventoId)
                    showDialogCrearClase = false
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogCrearClase(
    eventos: List<com.example.syncpassapp.core.database.local.entities.EventoEntity> = emptyList(),
    onDismiss: () -> Unit,
    onClaseCreada: (String, String, String, String, Long?) -> Unit
) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var estadoSeleccionado by remember { mutableStateOf("EN_CURSO") }
    var cuestionarioJson by remember {
        mutableStateOf("{\"preguntas\":[\"¿Asististe a la clase?\", \"¿Tienes alguna duda?\"]}")
    }
    var eventoSeleccionado by remember { mutableStateOf<com.example.syncpassapp.core.database.local.entities.EventoEntity?>(null) }
    var expandedEvento by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crear Nueva Clase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre de la Clase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (eventos.isNotEmpty()) {
                    Text("Vincular con evento remoto (opcional):", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    ExposedDropdownMenuBox(
                        expanded = expandedEvento,
                        onExpandedChange = { expandedEvento = it }
                    ) {
                        OutlinedTextField(
                            value = eventoSeleccionado?.nombre ?: "Sin vincular",
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedEvento) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = expandedEvento,
                            onDismissRequest = { expandedEvento = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sin vincular") },
                                onClick = {
                                    eventoSeleccionado = null
                                    expandedEvento = false
                                }
                            )
                            eventos.forEach { evento ->
                                DropdownMenuItem(
                                    text = { Text(evento.nombre) },
                                    onClick = {
                                        eventoSeleccionado = evento
                                        expandedEvento = false
                                    }
                                )
                            }
                        }
                    }
                }

                Text("Estado Inicial:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = estadoSeleccionado == "EN_CURSO",
                        onClick = { estadoSeleccionado = "EN_CURSO" }
                    )
                    Text("En Curso")
                    Spacer(modifier = Modifier.width(16.dp))
                    RadioButton(
                        selected = estadoSeleccionado == "FINALIZADO",
                        onClick = { estadoSeleccionado = "FINALIZADO" }
                    )
                    Text("Finalizado")
                }

                OutlinedTextField(
                    value = cuestionarioJson,
                    onValueChange = { cuestionarioJson = it },
                    label = { Text("Cuestionario Estructura (JSON)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                enabled = nombre.isNotBlank(),
                onClick = {
                    onClaseCreada(nombre, descripcion, cuestionarioJson, estadoSeleccionado, eventoSeleccionado?.id)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
