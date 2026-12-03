package com.forgis.ironhabits.architecture

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * Enforces the "no LocalDate.now()" rule: every date must come from `LogicalDateProvider`.
 * Only `SystemTimeSource` is allowed to touch the system clock.
 */
class NoDirectClockAccessTest {

    private val forbidden =
        Regex("""\b(LocalDate|LocalDateTime|ZonedDateTime|OffsetDateTime|Instant)\.now\(|System\.currentTimeMillis\(""")

    private val allowList = setOf("SystemTimeSource.kt")

    @Test
    fun `main sources never read the clock directly`() {
        val root = File("src/main/java")
        assertTrue(root.isDirectory, "Run from the :app module directory (was ${File(".").absolutePath})")
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name !in allowList }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line ->
                    val code = line.trim()
                    val isComment = code.startsWith("*") || code.startsWith("//") || code.startsWith("/*")
                    if (!isComment && forbidden.containsMatchIn(code)) "${file.path}:${i + 1}: $code" else null
                }
            }
            .toList()
        assertTrue(offenders.isEmpty(), "Use LogicalDateProvider / TimeSource instead:\n" + offenders.joinToString("\n"))
    }
}
