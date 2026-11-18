# Instrucciones de Proyecto: IronHabits (Android)

Actúa como un arquitecto Android senior. Tu objetivo es construir **IronHabits**, una aplicación móvil personal de seguimiento de hábitos, estilos de vida y recordatorios en **Kotlin**, **Jetpack Compose** y **Material 3**, siguiendo **Clean Architecture (MVVM + Repository)** y almacenamiento 100 % local (*offline-first*).

---

## 1. Principios de Diseño y Stack Técnico

- **Estética y UX:** Moderna, limpia, *aesthetic* y sencilla. Dark Mode basado en superficies elevadas con contraste suave (fondo base `#111317`, tarjetas `#1B1E24`, contenedores secundarios `#252932`, bordes sutiles `#2F3440`), esquinas redondeadas (`16.dp` en tarjetas, `12.dp` en badges), colores de acento personalizables por hábito, iconografía expresiva y gamificación sobria (rachas `🔥`, récords `⭐` y escudo de abstinencia). Cero cuentas, cero nube y cero funciones sociales.
- **Lenguaje y UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose.
- **Librerías permitidas:**
  - Iconografía: `androidx.compose.material:material-icons-extended` (para el selector de iconos de hábitos y estilos de vida).
  - Gráficos / Calendarios: Se permite utilizar librerías ligeras compatibles con Compose (como `Vico` o `kizitonwose/Calendar`) o componentes `Canvas` nativos cuando aporten mejor acabado visual y fluidez.
- **Persistencia:** Room (SQLite) procesado con **KSP** (prohibido `kapt`), Kotlin Coroutines y `Flow`. Configurar `Room.databaseBuilder(...).fallbackToDestructiveMigration()` para regenerar limpiamente el esquema local tras la unificación de entidades.
- **Preferencias:** Jetpack DataStore (`PreferencesDataStore`).
- **Serialización (Backup):** `kotlinx.serialization-json`.
- **Inyección de dependencias:** Hilt.
- **Notificaciones y Alarmas:** `AlarmManager` (alarmas exactas) + `BroadcastReceiver` + receptor `RECEIVE_BOOT_COMPLETED` para reprogramar alarmas tras reiniciar el dispositivo.

---

## 2. Estructura de Paquetes (`app/src/main/java/<paquete_base>/`)

Respeta esta separación de responsabilidades:
- `data/local/entity/` -> Entidades de Room (`HabitEntity`, `HabitLogEntity`, `LifestyleEntity`, `LifestyleLogEntity`, `ReminderEntity`) y enums.
- `data/local/converter/` -> `TypeConverters` de Room (`LocalDate` en formato ISO-8601 `String` y enums).
- `data/local/dao/` -> `@Dao` (`HabitDao`, `LifestyleDao`, `ReminderDao`).
- `data/local/AppDatabase.kt` -> Configuración de `RoomDatabase`.
- `data/datastore/` -> `SettingsDataStore` (almacena `cutoffMinutes` y configuración de alarma global).
- `data/backup/` -> `BackupManager` para exportar/importar toda la base de datos y preferencias a JSON.
- `data/repository/` -> Implementaciones de repositorios.
- `domain/model/` -> Modelos de dominio enriquecidos (`HabitWithStats`, `WeeklyDayCell`, `HeatmapCell`, `LifestyleWithTodayCount`).
- `domain/usecase/` -> Lógica de negocio pura (evaluación de cumplimiento diario/semanal, cálculo de rachas `🔥`/`⭐`, estado de escudo en abstinencia y ventana móvil `EVERY_N_DAYS`).
- `domain/util/` -> `LogicalDateUtil.kt` (cálculo de fecha lógica según *Day Cutoff*).
- `notifications/` -> Programador de `AlarmManager`, `AlarmReceiver`, `NotificationActionReceiver` y `BootReceiver`.
- `ui/theme/` -> Paleta Dark Mode moderna, tipografía y colores de acento seleccionables.
- `ui/util/` -> `LifestyleColorResolver.kt` (interpolación progresiva a verde según contador diario).
- `ui/components/` -> Componentes reutilizables (`HabitTodayCard`, `HabitWeeklyCard`, `HabitMonthlyHeatmapCard`, `LifestyleCard`, `NoteBottomSheet`, `IconPickerGrid`, `ColorPickerRow`).
- `ui/screens/habits/` -> Pestaña principal `Hábitos` con sub-vistas `Hoy`, `Semanal` y `Mensual`, menú `[Filtro]` y navegación a edición/detalle.
- `ui/screens/habits/editor/` -> Creación y edición de hábitos (nombre, icono, color, tipo, objetivo, frecuencia y recordatorios asociados).
- `ui/screens/habits/detail/` -> Analítica detallada del hábito, historial de notas y estadísticas completas.
- `ui/screens/reminders/` -> Pestaña `Recordatorios` (gestión de recordatorios puntuales y recurrentes).
- `ui/screens/lifestyle/` -> Pestaña `Estilo de Vida` (contadores positivos diarios sin objetivo).
- `ui/screens/settings/` -> Pestaña `Ajustes` (*Day Cutoff*, recordatorio global y backup JSON).

---

## 3. Contratos de Persistencia y Fecha Lógica (Room)

### A. Utilidad de Fecha Lógica (`domain/util/LogicalDateUtil.kt`)
Toda operación de registro, reseteo diario de contadores de Estilo de Vida, consulta del día actual, evaluación de rachas y disparo de notificaciones debe trabajar con la fecha lógica ajustada por la hora de corte (*Day Cutoff*, por defecto `180` minutos = `03:00 AM`):

```kotlin
package com.example.habits.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun Instant.toLogicalDate(
    cutoffMinutes: Int,
    zoneId: ZoneId = ZoneId.systemDefault()
): LocalDate = this.atZone(zoneId).minusMinutes(cutoffMinutes.toLong()).toLocalDate()
```

### B. Entidades de Room Unificadas (`data/local/entity/AppEntities.kt`)

```kotlin
package com.example.habits.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class HabitType {
    BOOLEAN,      // Hábito binario de cumplimiento diario/programado (ej. Meditar, Leer)
    QUANTIFIABLE, // Hábito cuantificable con objetivo numérico o de tiempo (ej. 2000 ml agua, 30 min estudio)
    ABSTINENCE    // Hábito de abstinencia con lógica de Escudo (ej. Cero azúcar, No fumar)
}

enum class FrequencyType {
    DAILY,          // Todos los días
    SPECIFIC_DAYS,  // Días concretos de la semana (bitmask)
    TIMES_PER_WEEK, // N veces por semana (ej. 4x por semana)
    EVERY_N_DAYS    // Intervalo móvil cada N días desde la última completación
}

/**
 * Unifica los antiguos CounterHabit (con objetivo) y ScheduledHabit en una sola entidad.
 */
@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,            // Nombre de Material Icon (ej. "FitnessCenter", "WaterDrop")
    val accentColorHex: Long,        // Color ARGB en Long (ej. 0xFF4CAF50)
    val type: HabitType,
    val targetValue: Double = 1.0,   // 1.0 para BOOLEAN/ABSTINENCE; > 1.0 para QUANTIFIABLE
    val unitLabel: String? = null,   // Ej. "vasos", "min", "km" (opcional)
    val frequencyType: FrequencyType,
    val daysOfWeekMask: Int? = null, // Bitmask 1..127 (Lun=1, Mar=2, Mie=4, Jue=8, Vie=16, Sab=32, Dom=64)
    val timesPerWeek: Int? = null,   // Ej. 4 para "4x por semana"
    val intervalDays: Int? = null,   // Ej. 3 para "Cada 3 días"
    val createdDate: LocalDate,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [ForeignKey(
        entity = HabitEntity::class,
        parentColumns = ["id"],
        childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["habitId", "logicalDate"], unique = true)]
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val logicalDate: LocalDate,
    val currentValue: Double = 0.0, // BOOLEAN: 1.0 = completado; QUANTIFIABLE: acumulado; ABSTINENCE: > 0.0 = recaída
    val note: String? = null,       // Nota diaria asociada al icono 📄
    val updatedAtUtc: Long
)

/**
 * Estilo de Vida: hábito exclusivamente positivo, sin objetivo numérico,
 * que actúa como contador diario reseteado cada día lógico y se tiñe
 * progresivamente más verde con cada pulsación.
 */
@Entity(tableName = "lifestyles")
data class LifestyleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,
    val createdDate: LocalDate,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "lifestyle_logs",
    foreignKeys = [ForeignKey(
        entity = LifestyleEntity::class,
        parentColumns = ["id"],
        childColumns = ["lifestyleId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["lifestyleId", "logicalDate"], unique = true)]
)
data class LifestyleLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lifestyleId: Long,
    val logicalDate: LocalDate,
    val count: Int = 0,             // Contador del día (se reinicia a 0 al cambiar logicalDate)
    val updatedAtUtc: Long
)

/**
 * Recordatorios unificados: pueden ser independientes (habitId == null, creados desde
 * la pestaña Recordatorios) o asociados a un hábito concreto (habitId != null).
 */
@Entity(
    tableName = "reminders",
    foreignKeys = [ForeignKey(
        entity = HabitEntity::class,
        parentColumns = ["id"],
        childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["habitId"])]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long? = null,       // null = recordatorio independiente; != null = vinculado a hábito
    val title: String,
    val note: String? = null,
    val hour: Int,
    val minute: Int,
    val isOneTime: Boolean = false,  // true = fecha única (triggerDate); false = recurrente (daysOfWeekMask)
    val triggerDate: LocalDate? = null,
    val daysOfWeekMask: Int = 127,   // Por defecto todos los días (1..127)
    val isEnabled: Boolean = true,
    val createdAtUtc: Long
)
```

---

## 4. Lógica de Negocio y Fórmulas Exactas

### A. Hábitos Unificados (`HabitEntity`): Evaluación y Rachas
1. **Evaluación diaria (`DayEvaluation`):**
   - `COMPLETED`:
     - En `BOOLEAN` / `QUANTIFIABLE`: `currentValue >= targetValue`.
     - En `ABSTINENCE`: día pasado cerrado (`date < todayLogicalDate`) sin recaída (`currentValue == 0.0`), o día actual (`date == todayLogicalDate`) sin recaída (`SHIELD_ACTIVE`).
   - `PARTIAL`: `currentValue > 0.0 && currentValue < targetValue` en `QUANTIFIABLE`.
   - `FAILED` / `RELAPSED`:
     - En `ABSTINENCE`: `currentValue > 0.0` (recaída confirmada).
     - En `BOOLEAN` / `QUANTIFIABLE`: día pasado aplicable (`date < todayLogicalDate`) con `currentValue < targetValue`.
   - `NOT_DUE`: Día no programado según `SPECIFIC_DAYS` o dentro de la ventana de descanso de `EVERY_N_DAYS` ($\Delta < N$ días desde la última fecha `COMPLETED`).
2. **Cálculo de Rachas (`🔥 {racha}` y `⭐ {mejor}`):**
   - **En `DAILY`, `SPECIFIC_DAYS` y `EVERY_N_DAYS`:** Se recorre el histórico desde `createdDate` hasta `todayLogicalDate`. Los días `NOT_DUE` actúan como puente transparente (ni suman ni rompen la racha). Cada día `COMPLETED` incrementa `currentStreak`; un día pasado `FAILED` reinicia `currentStreak = 0`. El día actual (`todayLogicalDate`) suma si ya está `COMPLETED`, pero no penaliza mientras siga abierto.
   - **En `TIMES_PER_WEEK` (ej. `4x por semana`):** Se evalúa por semanas naturales (Lunes a Domingo). Cada semana cerrada con $\ge N$ días completados incrementa la racha; una semana cerrada con $< N$ días completados la reinicia a `0`.
   - **En `ABSTINENCE`:** Cuenta los días consecutivos limpios desde `createdDate` (o desde el día siguiente a la última recaída) hasta `todayLogicalDate`. Si se registra recaída hoy, `currentStreak = 0`.
3. **Etiquetas de frecuencia:**
   - `DAILY` -> `"Todos los días"`
   - `TIMES_PER_WEEK` -> `"${timesPerWeek}x por semana"`
   - `SPECIFIC_DAYS` -> Días abreviados (ej. `"Lun, Mié, Vie"`)
   - `EVERY_N_DAYS` -> `"Cada ${intervalDays} días"`

### B. Estilo de Vida (`LifestyleEntity`): Contador Diario Positivo
- **Comportamiento:** No tiene objetivo numérico ni penalización por inactividad. Al consultar `todayLogicalDate`, si no existe fila en `lifestyle_logs` para esa fecha, su valor hoy es `0` (reseteo automático diario).
- **Interacción:**
  - Pulsación corta sobre la tarjeta: incrementa `count + 1` en `todayLogicalDate` con `HapticFeedback`.
  - Pulsación larga o botón secundario en detalle/edición: permite restar `-1` (corrección de toque accidental), editar o eliminar el elemento.
- **Interpolación progresiva de color verde (`ui/util/LifestyleColorResolver.kt`):**
  Usa saturación exponencial suave ($1 - 0.75^{c}$) para que cada pulsación tiña la tarjeta progresivamente más verde sin límite artificial:

```kotlin
package com.example.habits.ui.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.pow

fun resolveLifestyleCardColor(todayCount: Int): Color {
    val baseSurface = Color(0xFF1B1E24)
    val maxGreen = Color(0xFF1B5E20)

    if (todayCount <= 0) return baseSurface
    val intensity = (1f - 0.75f.pow(todayCount)).coerceIn(0f, 1f)
    return lerp(baseSurface, maxGreen, intensity)
}
```

---

## 5. Arquitectura de Pantallas y Bocetos Estructurales

### Navegación Principal (`Scaffold` + `NavigationBar` Inferior)
Barra inferior persistente de **4 destinos**:
1. **`Hábitos`** (con sub-navegación superior de 3 pestañas: `Hoy`, `Semanal`, `Mensual`)
2. **`Recordatorios`** (gestión de recordatorios independientes y vista de alarmas)
3. **`Estilo de Vida`** (contadores positivos diarios con progresión verde)
4. **`Ajustes`** (configuración general y backup JSON)

---

### Pantalla 1A: Hábitos — Sub-vista `Hoy`
- **Top Bar:** Título `IRONHABITS`, botón `[Filtro]` (despliega chips/menú para filtrar por `Todos`, `Pendientes hoy`, `Completados`, `Abstinencia`, `Cuantificables`) y botón `[+]` (abre `HabitEditorScreen`).
- **Selector de sub-vista:** Pestañas `Hoy` (activa), `Semanal`, `Mensual`.
- **Tarjetas unificadas de Hábito:**
  - **Hábito estándar / cuantificable:** `[Icono]` con fondo tintado, título, botón de acción `(+ 0/1)` (o `+ 2/5`; incrementa al pulsar o abre diálogo de entrada rápida si `targetValue > 1`), botón de nota diaria `📄` (abre `NoteBottomSheet` para leer/escribir la nota del día; muestra punto indicador si tiene texto) y fila inferior `🔥 {racha}   ⭐ {mejor}`.
  - **Hábito de abstinencia (`ABSTINENCE`):** `[Icono]`, título, botón `(Escudo)` (verde mientras no haya recaída hoy; al pulsar abre diálogo de confirmación para registrar recaída), icono `📄` y `🔥 {racha}   ⭐ {mejor}`.
  - **Hábito completado:** `[Icono]`, título, botón `( ✓ )` en color de acento, icono `📄` y `🔥 {racha}   ⭐ {mejor}`.

```text
+-------------------------------------------------------+
| IRONHABITS                                [Filtro] [+] |
|-------------------------------------------------------|
| [Hoy]      Semanal      Mensual                       |
|  ---                                                  |
| +---------------------------------------------------+ |
| | [Icono]  Título del hábito               (+ 0/1) 📄| |
| |          🔥 {racha}   ⭐ {mejor}                   | |
| +---------------------------------------------------+ |
|                                                       |
| +---------------------------------------------------+ |
| | [Icono]  Título del hábito (abstinencia) (Escudo)📄| |
| |          🔥 {racha}   ⭐ {mejor}                   | |
| +---------------------------------------------------+ |
|                                                       |
| +---------------------------------------------------+ |
| | [Icono]  Título del hábito (completado)    ( ✓ ) 📄| |
| |          🔥 {racha}   ⭐ {mejor}                   | |
| +---------------------------------------------------+ |
|                          ...                          |
|-------------------------------------------------------|
|  [Hábitos]   Recordatorios   Estilo de Vida   Ajustes |
+-------------------------------------------------------+
```

---

### Pantalla 1B: Hábitos — Sub-vista `Semanal`
- **Tarjeta Semanal:** `[Icono]`, título, badge de frecuencia (`[4x por semana]`, `[Todos los días]`), fila `🔥 {racha}   ⭐ {mejor}`, y matriz de **7 días móviles** terminando en hoy (`Jue Vie Sáb Dom Lun Mar Mié`, destacando hoy con subrayado). Cada celda es interactiva para marcar/incrementar el día correspondiente (`(+0/1)` en cuantificables, `(O)` / `(✓)` en booleanos o abstinencia).

```text
+-------------------------------------------------------+
| IRONHABITS                                [Filtro] [+] |
|-------------------------------------------------------|
|  Hoy      [Semanal]     Mensual                       |
|            -------                                    |
| +---------------------------------------------------+ |
| | [Icono]  Título del hábito        [4x por semana] | |
| |          🔥 {racha}   ⭐ {mejor}                   | |
| |                                                   | |
| |   Jue    Vie    Sáb    Dom    Lun    Mar    Mié   | |
| |                                             ---   | |
| |  (+0/1) (+0/1) (+0/1) (+0/1) (+0/1) (+0/1) (+0/1) | |
| +---------------------------------------------------+ |
|                                                       |
| +---------------------------------------------------+ |
| | [Icono]  Título del hábito       [Todos los días] | |
| |          🔥 {racha}   ⭐ {mejor}                   | |
| |                                                   | |
| |   Jue    Vie    Sáb    Dom    Lun    Mar    Mié   | |
| |                                             ---   | |
| |   (O)    (O)    (O)    (O)    (O)    (O)    (O)   | |
| +---------------------------------------------------+ |
|                          ...                          |
|-------------------------------------------------------|
|  [Hábitos]   Recordatorios   Estilo de Vida   Ajustes |
+-------------------------------------------------------+
```

---

### Pantalla 1C: Hábitos — Sub-vista `Mensual`
- **Tarjeta Mensual (Heatmap estilo contribución):** `[Icono]`, título, botón rápido de hoy `(+ 0/1)`, etiqueta `{frecuencia}`, matriz de calor de 7 filas (`L M M J V S D`) por ~14–16 semanas con cabeceras de mes (`jul ago sept oct nov`) e intensidad de color proporcional al cumplimiento, y pie `🔥 {racha}   ⭐ {mejor}`. Al pulsar la tarjeta navega a `HabitDetailScreen`.

```text
+-------------------------------------------------------+
| IRONHABITS                                [Filtro] [+] |
|-------------------------------------------------------|
|  Hoy       Semanal     [Mensual]                      |
|                         -------                       |
| +---------------------------------------------------+ |
| | [Icono]  Título del hábito               (+ 0/1)  | |
| |          {frecuencia}                             | |
| |                                                   | |
| |       jul     ago     sept     oct     nov        | |
| |   L  [ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ]   | |
| |   M  [ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ]   | |
| |   M  [ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ]   | |
| |   J  [ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ]      | |
| |   V  [ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ]      | |
| |   S  [ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ]      | |
| |   D  [ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ][ ]      | |
| |                                                   | |
| |   🔥 {racha}   ⭐ {mejor}                          | |
| +---------------------------------------------------+ |
|                          ...                          |
|-------------------------------------------------------|
|  [Hábitos]   Recordatorios   Estilo de Vida   Ajustes |
+-------------------------------------------------------+
```

---

### Pantalla 2: Pestaña `Recordatorios`
- **Top Bar:** Título `Recordatorios` y botón `[+]` (abre modal/pantalla para crear recordatorio con título, nota opcional, hora, y periodicidad puntual o días de la semana).
- **Lista de recordatorios:** Tarjetas con título, hora (`HH:mm`), recurrencia/fecha, interruptor `Switch` para activar/desactivar la alarma en `AlarmManager` y opción de eliminar.
- **Estado vacío:** Centrado cuando no existen recordatorios.

```text
+-------------------------------------------------------+
| Recordatorios                                     [+] |
|-------------------------------------------------------|
|                                                       |
|                       [ Icono ]                       |
|                                                       |
|                  Sin recordatorios aún                |
|       Toca + para crear tu primer recordatorio        |
|                                                       |
|-------------------------------------------------------|
|   Hábitos   [Recordatorios]   Estilo de Vida   Ajustes |
+-------------------------------------------------------+
```

---

### Pantalla 3: Pestaña `Estilo de Vida`
- **Top Bar:** Título `Estilo de Vida` y botón `[+]` (abre diálogo/pantalla para crear un elemento con nombre e icono).
- **Lista / Grid de tarjetas:** Cada tarjeta usa `resolveLifestyleCardColor(todayCount)` como fondo animado (`animateColorAsState`), muestra `[Icono]`, título y contador actual del día (`+0`, `+1`, `+2`...). Al tocar la tarjeta suma `+1`; al mantener pulsado permite restar `-1`, editar o eliminar.
- **Estado vacío:** Centrado cuando aún no hay elementos creados.

```text
+-------------------------------------------------------+
| Estilo de Vida                                    [+] |
|-------------------------------------------------------|
|                                                       |
|                       [ Icono ]                       |
|                                                       |
|                Sin estilos de vida aún                |
|      Toca + para crear tu primer estilo de vida       |
|                                                       |
|-------------------------------------------------------|
|   Hábitos   Recordatorios   [Estilo de Vida]   Ajustes |
+-------------------------------------------------------+
```

---

### Pantalla 4: Pestaña `Ajustes` y Notificaciones
- **Ajustes:** Selector de *Day Cutoff* (hora de reinicio del día lógico), recordatorio diario global y exportación/importación completa en JSON (`BackupManager` ejecutando la restauración dentro de `database.withTransaction { ... }`).
- **Notificaciones inteligentes:** Las alarmas vinculadas a hábitos (`habitId != null`) comprueban `logicalDate` al dispararse; si el hábito ya está `COMPLETED` o es `NOT_DUE`, cancelan la notificación silenciosamente. Incluyen acciones rápidas (`Completar` / `+1`).

---

## 6. Protocolo de Ejecución Incremental

Implementa o refactoriza el proyecto estrictamente por fases y **detente al finalizar cada fase para esperar confirmación**:

1. **Fase 1 (Capa de Datos Unificada):** Reemplaza las entidades anteriores por `HabitEntity`, `HabitLogEntity`, `LifestyleEntity`, `LifestyleLogEntity` y `ReminderEntity`; actualiza `TypeConverters`, DAOs (`HabitDao`, `LifestyleDao`, `ReminderDao`), `AppDatabase` (con `fallbackToDestructiveMigration()`), `SettingsDataStore` y módulos de Hilt. No hagas tests unitarios.
2. **Fase 2 (Dominio, Rachas, Alarmas y Backup):** Implementa `LogicalDateUtil`, los casos de uso de evaluación diaria/semanal (`DAILY`, `SPECIFIC_DAYS`, `TIMES_PER_WEEK`, `EVERY_N_DAYS`), el cálculo de rachas (`🔥`/`⭐`) y lógica de `ABSTINENCE`, `BackupManager` (JSON) y el sistema de notificaciones con `AlarmManager`. No hagas tests unitarios.
3. **Fase 3 (UI Moderna, Navegación y Vistas de Hábitos):** Implementa el tema Dark Mode moderno, la navegación inferior de 4 pestañas, las 3 sub-vistas de `Hábitos` (`Hoy`, `Semanal`, `Mensual` con heatmap), el menú `[Filtro]`, el modal de notas diarias (`📄`), `HabitEditorScreen` y `HabitDetailScreen`. No hagas tests unitarios.
4. **Fase 4 (Estilo de Vida, Recordatorios y Ajustes):** Implementa las pestañas `Estilo de Vida` (con `resolveLifestyleCardColor` y `animateColorAsState`), `Recordatorios` y `Ajustes`. No hagas tests unitarios.
