package com.example.syncpassapp.core.database.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clases",
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["usuarioId"],
            childColumns = ["profesorId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["profesorId"])
    ]
)
data class ClaseEntity(
    @PrimaryKey(autoGenerate = true)
    val claseId: Long = 0,
    val nombre: String,
    val descripcion: String,
    val profesorId: Long, // ID del usuario que imparte la clase como profesor
    val cuestionarioEstructuraJson: String, // Estructura/preguntas del cuestionario para esta clase en JSON
    val estado: String = "EN_CURSO", // "EN_CURSO" o "FINALIZADO"
    // ID del evento remoto (backend) vinculado a esta clase. Null si no hay vínculo.
    val remoteEventoId: Long? = null,
    // Ubicación opcional de la clase local (recinto, dirección, coordenadas y radio en metros)
    val recinto: String? = null,
    val direccion: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val radioMetros: Int? = null
)
