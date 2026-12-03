# Estado de Avance — Rúbrica EVA3 (SyncPass)

> Documento corregido para reflejar el estado real del código (no sobrestimar).

## 1. Lo que YA está realizado

### A. Infraestructura y Backend (código preparado; nube NO verificada en esta entrega)
- [x] Backend Spring Boot + Flyway + PostgreSQL (Supabase) preparado.
- [x] Autenticación con Cognito (access token, grupos/roles).
- [x] Control de roles: `ADMINISTRADOR`, `COORDINADOR`, `VOLUNTARIO`, `BENEFICIARIO` (equivalencias con la rúbrica documentadas en `ALCANCE.md`).
- [ ] Despliegue AWS EC2 verificado actualmente (scripts listos, disponibilidad no comprobada).
- [ ] API Gateway: **no desplegado** (nginx actúa como reverse proxy).

### B. Aplicación Móvil Android
- [x] Arquitectura MVVM en capas (Screens → ViewModels → Repositories → DataSources → Room/DataStore/Retrofit). Los ViewModels solo dependen de repositorios.
- [x] Perfiles de la rúbrica (`Rol`: Estudiante, Docente, Voluntario, Administrador) con navegación por rol; Voluntario entra al inicio docente.
- [x] Persistencia local Room + offline-first (asistencias/encuestas pendientes).
- [x] Registro offline con evento/participante del catálogo y sincronización manual con botón (`SyncViewModel` + Perfil) y automática al recuperar red (`NetworkCallback` en la aplicación).
- [x] Descarga de catálogo remoto.
- [x] APIs nativas: cámara/QR (CameraX + ML Kit + ZXing), notificaciones (ntfy/FCM parcial) y geolocalización.
- [x] Geolocalización con GPS real sin Play Services (`LocationManagerCompat`, funciona sin internet): permiso en runtime, timeout 15 s con respaldo a la última ubicación conocida (< 2 min), distancia Haversine al evento y estado VALIDO/FUERA_DE_RADIO; sin permiso, GPS apagado o sin fix → SIN_UBICACION. Se aplica al registro offline (Perfil) y al escaneo QR del docente en clases vinculadas a un evento remoto.
- [x] Descarga de cursos del servidor (botón "Descargar" + sección "Cursos del servidor" con detalles).
- [x] Crear curso en servidor desde la app (botón "Crear" + diálogo, requiere rol ADMINISTRADOR o COORDINADOR).
- [x] Vincular clase local con evento remoto (dropdown en DialogCrearClase).
- [x] UI rediseñada (logo SyncPass, colores pasteles, bordes redondeados, diálogo de detalle de curso, secciones claras, se eliminaron demos).
- [x] QR para docentes/admin (botón "Escanear QR" en Panel Docente para marcar estudiantes presentes).
- [x] Tests: 197 pruebas JVM (Robolectric incluido), 80,6 % cobertura de líneas (JaCoCo, umbral 80 %).

### C. Documentación
- [x] `ARQUITECTURA.md` con C1/C2 (real, sin API Gateway)/C3.
- [x] `ALCANCE.md` con RF/RNF, casos de uso, flujos, matriz, equivalencia de roles, backlog.
- [x] `MOCKUPS.md` con wireframes de las 10 vistas y 4 diálogos, flujo de navegación y trazabilidad vista → RF → estado.
- [x] `NOTIFICACIONES_NTFY.md` reescrito para SyncPass (sin restos `EOF`/`echo done` ni nombres del caso base) y sin el endpoint `/api/notificar`, que el backend SyncPass no tiene.
- [x] `REQUERIMIENTOS.md` marcado como caso de estudio base ("Disco"); el alcance vigente está en `ALCANCE.md`.

## 2. Pendiente / Backlog
- [ ] Integrar la sincronización remota con el flujo local de `SessionScreen` (hoy existe un registro offline real separado que usa el catálogo remoto desde Perfil; unificar ambos modelos sería una migración controlada).
- [x] Tests: 128 tests JVM, cobertura JaCoCo **51,4 % de líneas** (alcance: lógica de negocio; Compose/UI excluida). Reporte portable: `./gradlew jacocoTestReport` → `app/build/reports/jacoco/jacocoTestReport/html/index.html`; mínimo verificable con `./gradlew jacocoTestCoverageVerification`.
- [x] Verificación real de Supabase/EC2/Cognito y E2E Android (20-11-2026): health UP, login real OK, sync E2E OK (catálogo + asistencia aceptada + idempotencia).
- [ ] Notificaciones: historial persistido, deduplicación de recordatorios, credenciales FCM.
- [ ] Refresh de token automático (actualmente `TokenAuthenticator` borra tokens ante 401).

## 3. Resumen

| Componente | Estado |
|---|---|
| Backend & Cloud (código) | Preparado (nube no verificada) |
| App Android (Compose, MVVM, Offline) | Implementado |
| APIs nativas (Cámara/QR, Notificaciones, Ubicación) | Implementado (3 APIs) |
| Geolocalización | Implementado (GPS real, sin Play Services; sin verificar en dispositivo físico) |
| Documentación C4 / Alcance / Mockups | Implementado |
| Testing & Coverage | Implementado (128 tests JVM, 51,4 % de líneas) |
| Defensa individual | Pendiente |
