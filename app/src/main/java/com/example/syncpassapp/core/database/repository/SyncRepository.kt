package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.common.location.Coordenada
import com.example.syncpassapp.core.common.location.ResultadoValidacion
import com.example.syncpassapp.core.common.location.ValidacionUbicacion
import com.example.syncpassapp.core.database.local.entities.AsistenciaEntity
import com.example.syncpassapp.core.database.local.entities.EncuestaEntity
import com.example.syncpassapp.core.database.local.entities.EventoEntity
import com.example.syncpassapp.core.database.local.entities.InscripcionEntity
import com.example.syncpassapp.core.database.local.entities.ParticipanteEntity
import com.example.syncpassapp.core.database.local.entities.ProyectoEntity
import com.example.syncpassapp.core.datasource.local.SyncLocalDataSource
import com.example.syncpassapp.core.datasource.remote.SyncRemoteDataSource
import com.example.syncpassapp.core.network.remote.model.AsistenciaDto
import com.example.syncpassapp.core.network.remote.model.EncuestaDto
import com.example.syncpassapp.core.network.remote.model.ResultadoSyncResponse
import com.example.syncpassapp.core.network.remote.model.UbicacionAlumnoRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Resumen agregado de una corrida de sincronización de todos los pendientes. */
data class ResumenSync(
    val aceptados: Int = 0,
    val duplicados: Int = 0,
    val rechazados: Int = 0
)

/**
 * Repositorio offline-first del modelo SyncPass.
 *
 * Coordina dos datasources: [SyncLocalDataSource] (Room) y [SyncRemoteDataSource]
 * (Retrofit). Convierte DTO ↔ entidad y decide qué registros quedan sincronizados.
 */
@Singleton
class SyncRepository @Inject constructor(
    private val remote: SyncRemoteDataSource,
    private val local: SyncLocalDataSource
) {

    /** Evita que una sincronización manual y una automática suban el mismo lote a la vez. */
    private val sincronizacion = Mutex()

    /** Contadores reactivos para que la UI muestre los pendientes. */
    val asistenciasPendientes: Flow<Int> = local.contarAsistenciasPendientes()
    val encuestasPendientes: Flow<Int> = local.contarEncuestasPendientes()

    /** Descarga el catálogo del backend y lo guarda en Room para trabajar sin conexión. */
    suspend fun descargarYGuardarCatalogo(): Result<Unit> {
        return try {
            val response = remote.obtenerCatalogo()

            val proyectos = response.proyectos.map {
                ProyectoEntity(
                    id = it.id,
                    titulo = it.titulo,
                    descripcion = it.descripcion,
                    areaTematica = it.areaTematica,
                    unidadVecinal = it.unidadVecinal,
                    fechaInicio = it.fechaInicio,
                    fechaTermino = it.fechaTermino,
                    estado = it.estado
                )
            }

            val eventos = response.eventos.map {
                EventoEntity(
                    id = it.id,
                    proyectoId = it.proyectoId,
                    nombre = it.nombre,
                    fechaHora = it.fechaHora,
                    cuposMaximos = it.cuposMaximos,
                    quorumMinimo = it.quorumMinimo,
                    recinto = it.recinto,
                    direccion = it.direccion,
                    latitud = it.latitud,
                    longitud = it.longitud,
                    radioMetros = it.radioMetros
                )
            }

            val participantes = response.participantes.map {
                ParticipanteEntity(
                    id = it.id,
                    alias = it.alias,
                    tipo = it.tipo
                )
            }

            val inscripciones = response.inscripciones.map {
                InscripcionEntity(
                    eventoId = it.eventoId,
                    participanteId = it.participanteId,
                    estado = it.estado
                )
            }

            local.guardarCatalogo(proyectos, eventos, participantes, inscripciones)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sincronizarAsistenciasPendientes(): Result<ResultadoSyncResponse?> {
        return try {
            val pendientes = local.asistenciasPendientes()
            if (pendientes.isEmpty()) return Result.success(null)

            val dtos = pendientes.map {
                AsistenciaDto(
                    uuid = it.uuid,
                    eventoId = it.eventoId,
                    participanteId = it.participanteId,
                    tipoParticipante = it.tipoParticipante,
                    timestamp = it.timestamp,
                    latitud = it.latitud,
                    longitud = it.longitud,
                    distanciaMetros = it.distanciaMetros,
                    estadoValidacion = it.estadoValidacion,
                    inscritoEnSitio = it.inscritoEnSitio,
                    registradoPor = it.registradoPor,
                    dispositivoId = it.dispositivoId,
                    requiereUbicacionAlumno = it.requiereUbicacionAlumno
                )
            }

            val resultado = remote.enviarAsistencias(dtos)

            // Aceptados y duplicados ya están en el servidor: se marcan para no reenviarlos.
            local.marcarAsistenciasSincronizadas(resultado.aceptados + resultado.duplicados)

            Result.success(resultado)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sincronizarEncuestasPendientes(): Result<ResultadoSyncResponse?> {
        return try {
            val pendientes = local.encuestasPendientes()
            if (pendientes.isEmpty()) return Result.success(null)

            val dtos = pendientes.map {
                EncuestaDto(
                    uuid = it.uuid,
                    eventoId = it.eventoId,
                    participanteId = it.participanteId,
                    satisfaccion = it.satisfaccion,
                    utilidad = it.utilidad,
                    comentario = it.comentario,
                    fechaEnvio = it.fechaEnvio
                )
            }

            val resultado = remote.enviarEncuestas(dtos)

            local.marcarEncuestasSincronizadas(resultado.aceptados + resultado.duplicados)

            Result.success(resultado)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sube todos los pendientes (asistencias y encuestas) y devuelve el resumen.
     *
     * Si no hay pendientes no se hace ninguna llamada HTTP. Los registros
     * aceptados y duplicados se marcan como sincronizados dentro de los métodos
     * específicos; los rechazados y los que fallan por red quedan pendientes
     * para el siguiente intento. Si una de las dos subidas falla, se propaga el
     * error aunque la otra haya podido completarse. Dos llamadas simultáneas
     * (botón manual y red recuperada) se ejecutan una después de la otra.
     */
    suspend fun sincronizarPendientes(): Result<ResumenSync?> = sincronizacion.withLock {
        try {
            val asistencias = sincronizarAsistenciasPendientes()
            val encuestas = sincronizarEncuestasPendientes()

            val error = asistencias.exceptionOrNull() ?: encuestas.exceptionOrNull()
            if (error != null) {
                Result.failure(error)
            } else {
                val a = asistencias.getOrNull()
                val e = encuestas.getOrNull()
                if (a == null && e == null) {
                    // No había nada pendiente en ninguna de las dos tablas.
                    Result.success(null)
                } else {
                    Result.success(
                        ResumenSync(
                            aceptados = (a?.aceptados?.size ?: 0) + (e?.aceptados?.size ?: 0),
                            duplicados = (a?.duplicados?.size ?: 0) + (e?.duplicados?.size ?: 0),
                            rechazados = (a?.rechazados?.size ?: 0) + (e?.rechazados?.size ?: 0)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Reintento automático: cada vez que [redDisponible] emite (volvió internet) se suben los
     * pendientes. No termina mientras el flujo siga activo; se cancela con el scope que la llama.
     * `conflate` descarta avisos repetidos mientras hay una subida en curso (no se apilan lotes).
     */
    suspend fun sincronizarCadaVezQueVuelvaLaRed(redDisponible: Flow<Unit>) {
        redDisponible.conflate().collect { sincronizarPendientes() }
    }

    /** Guarda una asistencia en Room con `sincronizado = false` (funciona sin red). */
    suspend fun registrarAsistenciaLocal(asistencia: AsistenciaEntity) {
        local.guardarAsistencia(asistencia)
    }

    /**
     * Crea y guarda (sin red) una asistencia pendiente validando la ubicación real contra el
     * evento del catálogo local ([ValidacionUbicacion]). Sin [coordenada] queda SIN_UBICACION
     * con latitud, longitud y distancia en null; con coordenada se envían ambas (el backend
     * rechaza una sola) y el servidor recalcula distancia y estado al sincronizar.
     *
     * @return la validación guardada, para informar el resultado en la UI.
     */
    suspend fun registrarAsistenciaPendiente(
        eventoId: Long,
        participanteId: String,
        tipoParticipante: String,
        coordenada: Coordenada?,
        inscritoEnSitio: Boolean,
        registradoPor: Long? = null,
        dispositivoId: String? = null,
        requiereUbicacionAlumno: Boolean = false
    ): ResultadoValidacion {
        val validacion = ValidacionUbicacion.validar(coordenada, local.evento(eventoId))
        local.guardarAsistencia(
            AsistenciaEntity(
                uuid = UUID.randomUUID().toString(),
                eventoId = eventoId,
                participanteId = participanteId,
                tipoParticipante = tipoParticipante,
                timestamp = System.currentTimeMillis(),
                latitud = validacion.latitud,
                longitud = validacion.longitud,
                distanciaMetros = validacion.distanciaMetros,
                estadoValidacion = validacion.estado.name,
                inscritoEnSitio = inscritoEnSitio,
                registradoPor = registradoPor,
                dispositivoId = dispositivoId,
                sincronizado = false,
                requiereUbicacionAlumno = requiereUbicacionAlumno
            )
        )
        return validacion
    }

    /**
     * El dispositivo del alumno reporta su ubicación actual para un evento (vigencia de 5 minutos en el backend).
     * Requiere red; se usa para que el servidor valide la presencia del alumno además del docente.
     */
    suspend fun reportarUbicacionAlumno(eventoId: Long, participanteId: String, coordenada: Coordenada): Result<Unit> {
        return try {
            remote.reportarUbicacionAlumno(
                UbicacionAlumnoRequest(
                    eventoId = eventoId,
                    participanteId = participanteId,
                    latitud = coordenada.latitud,
                    longitud = coordenada.longitud
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Guarda una encuesta en Room con `sincronizado = false` (funciona sin red). */
    suspend fun registrarEncuestaLocal(encuesta: EncuestaEntity) {
        local.guardarEncuesta(encuesta)
    }

    /** Lectura del catálogo ya descargado (offline). */
    fun obtenerEventosLocales(): Flow<List<EventoEntity>> = local.eventos()

    fun obtenerParticipantesLocales(): Flow<List<ParticipanteEntity>> = local.participantes()

    /** Cursos (proyectos) remotos descargados desde el backend. */
    fun obtenerCursosRemotos(): Flow<List<ProyectoEntity>> = local.proyectos()
}
