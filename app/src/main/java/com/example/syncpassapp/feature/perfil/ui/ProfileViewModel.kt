package com.example.syncpassapp.feature.perfil.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.syncpassapp.core.common.auth.Rol
import com.example.syncpassapp.core.common.navigation.argumentoLong
import com.example.syncpassapp.core.database.local.model.UsuarioConRoles
import com.example.syncpassapp.core.database.repository.AuthRepository
import com.example.syncpassapp.core.database.repository.NotificacionesRepository
import com.example.syncpassapp.core.database.repository.UniversidadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val usuarioId: Long = 0L,
    val usuarioConRoles: UsuarioConRoles? = null,
    /** Perfil de la rúbrica según el token de la sesión (Estudiante, Docente, Voluntario o Administrador). */
    val rol: Rol? = null,
    /** true mientras se cierra la sesión (se espera la revocación en el servidor, máx. ~5 s). */
    val cerrandoSesion: Boolean = false
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: UniversidadRepository,
    private val authRepository: AuthRepository,
    private val notificacionesRepository: NotificacionesRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // El argumento de navegación puede llegar como Long o como texto.
    val usuarioId: Long = savedStateHandle.argumentoLong("usuarioId")

    private val rolSesion = flow { emit(authRepository.getUserInfo()?.rolPrincipal) }
        .onStart { emit(null) }

    private val _cerrandoSesion = MutableStateFlow(false)

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.obtenerUsuarioConRoles(usuarioId),
        rolSesion,
        _cerrandoSesion
    ) { usuarioConRoles, rol, cerrando ->
        ProfileUiState(
            usuarioId = usuarioId,
            usuarioConRoles = usuarioConRoles,
            rol = rol,
            cerrandoSesion = cerrando
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState(usuarioId = usuarioId)
    )

    /**
     * Cierra la sesión: deja de escuchar notificaciones, borra los tokens del teléfono y
     * pide al backend revocar la sesión en Cognito (best-effort, ver [AuthRepository.logout]).
     *
     * [onFinalizado] (navegar al login) se llama cuando el repositorio terminó; así la
     * navegación no cancela la llamada al servidor a medio camino. Se llama siempre,
     * aunque no haya red: la sesión local ya quedó borrada.
     */
    fun logout(onFinalizado: () -> Unit) {
        if (_cerrandoSesion.value) return
        _cerrandoSesion.value = true
        viewModelScope.launch {
            try {
                // Un fallo al detener el servicio no debe impedir borrar la sesión.
                runCatching { notificacionesRepository.desactivar() }
                authRepository.logout()
            } finally {
                _cerrandoSesion.value = false
            }
            onFinalizado()
        }
    }
}
