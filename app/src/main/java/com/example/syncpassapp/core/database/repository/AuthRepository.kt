package com.example.syncpassapp.core.database.repository

import com.example.syncpassapp.core.common.auth.UserInfo
import com.example.syncpassapp.core.datasource.local.SesionLocalDataSource
import com.example.syncpassapp.core.datasource.remote.AuthRemoteDataSource
import com.example.syncpassapp.core.network.remote.model.RegistroRequest
import com.example.syncpassapp.core.network.remote.model.UsuarioResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio de autenticación: login, registro, sesión y logout.
 *
 * Usa [AuthRemoteDataSource] (backend → Cognito) y [SesionLocalDataSource]
 * (token en DataStore). Los ViewModels nunca tocan Retrofit ni DataStore.
 */
@Singleton
class AuthRepository @Inject constructor(
    private val remote: AuthRemoteDataSource,
    private val sesion: SesionLocalDataSource
) {

    suspend fun login(username: String, password: String): Result<AuthResult> {
        return try {
            val response = remote.login(username, password)

            val token = response.token
            if (token.isBlank()) {
                return Result.failure(Exception("Token de acceso vacío"))
            }

            sesion.guardarToken(token)

            // El rol que informa el backend manda; si no viene, se usan los grupos del token.
            val usuario = response.usuario
            val decodedUserInfo = sesion.usuarioActual()
            val rolesFromUsuario = listOfNotNull(usuario?.rol)

            val userInfo = UserInfo(
                userId = usuario?.id?.toString() ?: decodedUserInfo?.userId,
                email = decodedUserInfo?.email ?: username,
                name = usuario?.nombre ?: decodedUserInfo?.name ?: username,
                phone = decodedUserInfo?.phone,
                groups = rolesFromUsuario.ifEmpty { decodedUserInfo?.groups ?: listOf("BENEFICIARIO") }
            )

            Result.success(AuthResult(userInfo, token))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Auto-registro (el backend lo crea en Cognito con el grupo BENEFICIARIO). */
    suspend fun registrar(
        email: String,
        password: String,
        nombre: String,
        telefono: String
    ): Result<UsuarioResponse> {
        return try {
            Result.success(
                remote.registrar(
                    RegistroRequest(email = email, password = password, nombre = nombre, telefono = telefono)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun confirmarRegistro(email: String, codigo: String): Result<Unit> {
        return try {
            remote.confirmarRegistro(email, codigo)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reenviarCodigo(email: String): Result<Unit> {
        return try {
            remote.reenviarCodigo(email)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Cierra la sesión.
     *
     * 1. Lee el access token guardado.
     * 2. Borra la sesión local SIEMPRE y primero (aunque luego no haya red), sin que una
     *    cancelación lo interrumpa: el teléfono queda sin sesión pase lo que pase.
     * 3. Best-effort: pide al backend revocar ese token en Cognito (`POST /api/auth/logout`,
     *    GlobalSignOut), con un tiempo máximo de [TIEMPO_MAXIMO_REVOCACION_MS]. Si falla
     *    (sin red, 401, 5xx, timeout) no se reintenta: el token igual ya no está en el teléfono.
     */
    suspend fun logout(): ResultadoLogout {
        val token = try {
            sesion.accessToken()
        } catch (e: Exception) {
            null
        }

        val sesionLocalBorrada = withContext(NonCancellable) {
            try {
                sesion.borrar()
                true
            } catch (e: Exception) {
                false
            }
        }

        val revocadaEnServidor = if (token.isNullOrBlank()) {
            false
        } else {
            try {
                withTimeoutOrNull(TIEMPO_MAXIMO_REVOCACION_MS) { remote.logout(token) } ?: false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
        }

        return ResultadoLogout(sesionLocalBorrada, revocadaEnServidor)
    }

    suspend fun getAccessToken(): String? = sesion.accessToken()

    suspend fun getUserInfo(): UserInfo? = sesion.usuarioActual()

    suspend fun isTokenExpired(): Boolean = sesion.tokenExpirado()

    companion object {
        /** Espera máxima por la revocación en el servidor antes de terminar el logout. */
        const val TIEMPO_MAXIMO_REVOCACION_MS = 5_000L
    }
}

data class AuthResult(
    val userInfo: UserInfo,
    val accessToken: String
)

/**
 * Resultado del logout.
 * @property sesionLocalBorrada los tokens se borraron del teléfono.
 * @property revocadaEnServidor el backend confirmó el GlobalSignOut en Cognito (best-effort).
 */
data class ResultadoLogout(
    val sesionLocalBorrada: Boolean,
    val revocadaEnServidor: Boolean
)
