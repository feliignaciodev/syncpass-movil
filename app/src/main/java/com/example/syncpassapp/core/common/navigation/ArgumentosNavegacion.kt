package com.example.syncpassapp.core.common.navigation

import androidx.lifecycle.SavedStateHandle

/**
 * Lee un argumento de navegación numérico (ver [Destino]) desde el [SavedStateHandle] del
 * ViewModel. Navigation lo entrega como Long, pero se acepta también texto (deep links o
 * pruebas). `get<Long>(…) ?: get<String>(…)` no sirve: si el valor es texto, el primer
 * `get` lanza ClassCastException.
 *
 * @throws IllegalStateException si el argumento falta o no es un número.
 */
fun SavedStateHandle.argumentoLong(nombre: String): Long =
    checkNotNull(
        when (val valor = get<Any>(nombre)) {
            is Long -> valor
            is Int -> valor.toLong()
            is String -> valor.toLongOrNull()
            else -> null
        }
    ) { "$nombre es requerido" }
