package com.example.syncpassapp.feature.clases.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.syncpassapp.core.database.local.model.ClaseConDetalles
import com.example.syncpassapp.core.database.repository.SyncRepository
import com.example.syncpassapp.core.database.repository.UbicacionRepository
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SessionUiState(
    val claseId: Long = 0L,
    val detalles: ClaseConDetalles? = null,
    /** true mientras se obtiene la ubicación de una asistencia escaneada (máx. ~15 s). */
    val obteniendoUbicacion: Boolean = false
)

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val repository: UniversidadRepository,
    private val syncRepository: SyncRepository,
    private val ubicacionRepository: UbicacionRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val claseId: Long = checkNotNull(
        savedStateHandle.get<Long>("claseId")
            ?: savedStateHandle.get<String>("claseId")?.toLongOrNull()
    ) { "claseId es requerido" }

    private val _ubicacionesEnCurso = MutableStateFlow(0)

    val uiState: StateFlow<SessionUiState> = combine(
        repository.obtenerClaseConDetalles(claseId),
        _ubicacionesEnCurso
    ) { detalles, ubicacionesEnCurso ->
        SessionUiState(
            claseId = claseId,
            detalles = detalles,
            obteniendoUbicacion = ubicacionesEnCurso > 0
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SessionUiState(claseId = claseId)
    )

    /**
     * Marca presente al estudiante. Si la clase está vinculada a un evento remoto, también
     * registra la asistencia en asistencias_offline (para sincronizarla al backend) con la
     * ubicación real del teléfono validada contra ese evento.
     *
     * @param onSuccess recibe el resumen de la validación de ubicación, o null si la clase no
     * está vinculada a un evento remoto.
     */
    fun marcarEstudiantePresente(estudianteId: Long, onSuccess: (detalleUbicacion: String?) -> Unit) {
        viewModelScope.launch {
            repository.registrarAsistenciaYCuestionario(
                usuarioId = estudianteId,
                claseId = claseId,
                esPresente = true,
                respuestasJson = null
            )

            val remoteEventoId = repository.obtenerClasePorId(claseId)?.remoteEventoId
            val detalleUbicacion = if (remoteEventoId != null) {
                _ubicacionesEnCurso.update { it + 1 }
                try {
                    registrarAsistenciaEventoRemoto(remoteEventoId, estudianteId, syncRepository, ubicacionRepository)
                } finally {
                    _ubicacionesEnCurso.update { it - 1 }
                }
            } else {
                null
            }

            onSuccess(detalleUbicacion)
        }
    }
}
