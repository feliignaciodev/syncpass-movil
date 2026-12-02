package com.example.syncpassapp.core.common.auth

/**
 * Usuario de la sesión, decodificado del token de Cognito (o armado con lo que
 * informa el backend en el login). Es un modelo: no sabe de DataStore ni de Retrofit.
 */
data class UserInfo(
    val userId: String?,
    val email: String?,
    val name: String?,
    val phone: String?,
    val groups: List<String>
) {
    /** Perfiles de la rúbrica según los grupos de Cognito (ver [Rol]). */
    val roles: Set<Rol> = Rol.desdeGrupos(groups)

    /** Perfil que decide la navegación y el que se muestra en Perfil. */
    val rolPrincipal: Rol = Rol.principal(roles)

    /** Docente, Voluntario o Administrador: entra al inicio docente. */
    val esPersonal: Boolean = rolPrincipal.esPersonal
}
