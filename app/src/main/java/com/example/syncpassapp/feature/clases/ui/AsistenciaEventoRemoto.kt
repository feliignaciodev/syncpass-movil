package com.example.syncpassapp.feature.clases.ui

import com.example.syncpassapp.core.common.location.ValidacionUbicacion
import com.example.syncpassapp.core.common.location.coordenada
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.database.repository.UbicacionRepository

/**
 * Paso común de los dos flujos en que el docente escanea el QR de un estudiante
 * ([TeacherHomeViewModel] y [SessionViewModel]): si la clase está vinculada a un evento
 * remoto, guarda la asistencia en `asistencias_offline` (pendiente de sincronizar) con la
 * ubicación real del teléfono del docente, validada contra ese evento del catálogo local.
 *
 * @return resumen de la validación para mostrar al docente (p. ej. "VALIDO (35 m del evento)").
 */
internal suspend fun registrarAsistenciaEventoRemoto(
    remoteEventoId: Long,
    estudianteId: Long,
    syncRepository: SyncRepository,
    ubicacionRepository: UbicacionRepository
): String {
    val ubicacion = ubicacionRepository.obtenerUbicacionActual()
    val validacion = syncRepository.registrarAsistenciaPendiente(
        eventoId = remoteEventoId,
        participanteId = "W-$estudianteId", // formato walk-in que el backend acepta
        tipoParticipante = "ESTUDIANTE",
        coordenada = ubicacion.coordenada,
        inscritoEnSitio = true,
        // Validación de doble lado: el backend exige también que el alumno reporte su ubicación para este evento.
        requiereUbicacionAlumno = true
    )
    return ValidacionUbicacion.describir(validacion, ubicacion)
}
