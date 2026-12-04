package com.example.syncpassapp.core.database.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.syncpassapp.core.database.local.entities.AsistenciaClaseEntity
import com.example.syncpassapp.core.database.local.entities.AsistenciaEntity
import com.example.syncpassapp.core.database.local.entities.ClaseEntity
import com.example.syncpassapp.core.database.local.entities.EncuestaEntity
import com.example.syncpassapp.core.database.local.entities.EventoEntity
import com.example.syncpassapp.core.database.local.entities.InscripcionEntity
import com.example.syncpassapp.core.database.local.entities.ParticipanteEntity
import com.example.syncpassapp.core.database.local.entities.ProyectoEntity
import com.example.syncpassapp.core.database.local.entities.RolEntity
import com.example.syncpassapp.core.database.local.entities.UsuarioEntity
import com.example.syncpassapp.core.database.local.entities.UsuarioRolCrossRef

@Database(
    entities = [
        UsuarioEntity::class,
        RolEntity::class,
        UsuarioRolCrossRef::class,
        ClaseEntity::class,
        AsistenciaClaseEntity::class,
        ProyectoEntity::class,
        EventoEntity::class,
        ParticipanteEntity::class,
        InscripcionEntity::class,
        AsistenciaEntity::class,
        EncuestaEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun universidadDao(): UniversidadDao
    abstract fun syncPassDao(): SyncPassDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** Migración 3 → 4: agrega columna remoteEventoId (nullable) a la tabla clases. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE clases ADD COLUMN remote_evento_id INTEGER")
            }
        }

        /** Migración 4 → 5: agrega columna requiereUbicacionAlumno a asistencias_offline. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE asistencias_offline ADD COLUMN requiereUbicacionAlumno INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** Migración 5 → 6: agrega columnas de ubicación (recinto, dirección, latitud, longitud, radioMetros) a clases. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE clases ADD COLUMN recinto TEXT")
                database.execSQL("ALTER TABLE clases ADD COLUMN direccion TEXT")
                database.execSQL("ALTER TABLE clases ADD COLUMN latitud REAL")
                database.execSQL("ALTER TABLE clases ADD COLUMN longitud REAL")
                database.execSQL("ALTER TABLE clases ADD COLUMN radioMetros INTEGER")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "syncpass_database"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
