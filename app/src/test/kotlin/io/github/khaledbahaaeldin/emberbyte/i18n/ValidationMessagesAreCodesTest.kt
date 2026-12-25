package io.github.khaledbahaaeldin.emberbyte.i18n

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * core:data has no Android resources, so its validation does not word messages: it returns stable codes
 * (`name_length`, `choose_app`) and the app turns each code into a string resource. The main hard-coded text
 * guard only scans :app and :ui:design, so this one covers the validation in :core:data: every reason handed
 * to `Invalid(...)` or stored in a validation map must be a code, never an English sentence.
 */
class ValidationMessagesAreCodesTest {
    private val root = File("../core/data/src/main")

    /**
     * Files whose reasons are still English sentences (backup, budget and alert rules). They are shown through
     * the raw reason today; moving them to codes is a follow-up, so the list may only shrink.
     */
    private val pendingFiles = setOf(
        "data/alert/RoomAlertRepository.kt",
        "data/budget/RoomBudgetRepository.kt",
        "data/backup/DefaultBackupService.kt",
    )

    private val reasonLiteral = listOf(
        Regex("""Invalid\(\s*[^,()]+,\s*"((?:[^"\\]|\\.)*)""""),
        Regex("""problems\[[^\]]+\]\s*=\s*"((?:[^"\\]|\\.)*)""""),
    )
    private val isCode = Regex("""[a-z][a-z0-9_]*""")

    @Test
    fun validation_reasons_are_stable_codes_not_english_sentences() {
        assertTrue("core:data sources not found from ${File(".").absolutePath}", root.isDirectory)
        val offenders = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val rel = file.invariantSeparatorsPath.substringAfter("/emberbyte/")
            if (pendingFiles.any { rel.endsWith(it) }) return@forEach
            file.readLines().forEachIndexed { i, line ->
                for (rx in reasonLiteral) {
                    rx.findAll(line).forEach { m ->
                        val reason = m.groupValues[1]
                        if (!isCode.matches(reason)) offenders += "$rel:${i + 1}: \"$reason\""
                    }
                }
            }
        }
        assertTrue(
            "${offenders.size} validation message(s) are English text; return a code and add a string resource:\n" +
                offenders.joinToString("\n"),
            offenders.isEmpty(),
        )
    }

    @Test
    fun the_pending_list_cannot_go_stale() {
        val stale = pendingFiles.filter { pending ->
            root.walkTopDown().none { it.isFile && it.invariantSeparatorsPath.endsWith("/emberbyte/$pending") }
        }
        assertTrue("pending files that do not exist: $stale", stale.isEmpty())
    }
}
