package com.forgis.ironhabits.data.backup

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.format.DateTimeParseException

/** Why a file could not be restored. */
sealed class BackupException(message: String) : Exception(message) {
    /** Not JSON, or not an IronHabits backup at all. */
    class NotABackup(detail: String) : BackupException(detail)

    /** Written by a newer app version with an unknown schema. */
    class UnsupportedVersion(val version: Int) : BackupException("Unsupported schema version $version")

    /** Well-formed JSON with inconsistent data (broken references, out-of-range values...). */
    class Invalid(val issues: List<String>) : BackupException(issues.joinToString("\n"))
}

/** JSON encoding plus schema validation. Pure: no Android dependencies. */
object BackupCodec {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        // Strict on purpose: an unknown field means the file is not what we think it is.
        ignoreUnknownKeys = false
    }

    fun encode(file: BackupFile): String = json.encodeToString(BackupFile.serializer(), file)

    /** Parses and validates; throws [BackupException] describing the first blocking problem. */
    fun decode(text: String): BackupFile {
        val root: JsonObject = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: SerializationException) {
            throw BackupException.NotABackup(e.message ?: "Malformed JSON")
        } catch (e: IllegalArgumentException) {
            throw BackupException.NotABackup(e.message ?: "Not a JSON object")
        }
        val format = (root["format"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        if (format != BackupFile.FORMAT) throw BackupException.NotABackup("format=$format")
        val version = root["schemaVersion"]?.jsonPrimitive?.intOrNull
            ?: throw BackupException.NotABackup("Missing schemaVersion")
        if (version > BackupFile.SCHEMA_VERSION || version < 1) throw BackupException.UnsupportedVersion(version)

        // Snapshots before v3 hold EMA scores on another scale: drop them, the rollover run after
        // every restore rebuilds them from the events.
        val current = if (version < BackupFile.SCORE_SCALE_VERSION) {
            JsonObject(root + ("impulseSnapshots" to JsonArray(emptyList())))
        } else {
            root
        }
        val file = try {
            json.decodeFromJsonElement(BackupFile.serializer(), current)
        } catch (e: SerializationException) {
            throw BackupException.Invalid(listOf(e.message ?: "Schema mismatch"))
        } catch (e: DateTimeParseException) {
            throw BackupException.Invalid(listOf("Invalid date: ${e.parsedString}"))
        } catch (e: IllegalArgumentException) {
            throw BackupException.Invalid(listOf(e.message ?: "Invalid value"))
        }
        val issues = BackupValidator.validate(file)
        if (issues.isNotEmpty()) throw BackupException.Invalid(issues)
        return file
    }
}
