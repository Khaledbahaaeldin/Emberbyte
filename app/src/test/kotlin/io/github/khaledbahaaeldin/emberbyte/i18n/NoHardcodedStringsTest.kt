package io.github.khaledbahaaeldin.emberbyte.i18n

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guard for L1: user-visible text lives in string resources, never in Kotlin literals, so a
 * translation can change every word and its order. Scans the app and design-system sources.
 * The widget package is out of scope here (the widget lane uses resources from the start).
 *
 * [pendingAreas] lists areas not migrated yet so each commit of the migration stays green; an area
 * is removed from it in the same commit that migrates it, and the list ends empty.
 *
 * Rule A: a literal with a letter handed straight to Text(...), contentDescription, a notification
 *         title/text, label, title, placeholder, supportingText, or a `text =` argument.
 * Rule B: any literal that reads like a sentence (two words), wherever it sits, unless the line is a
 *         log, precondition, test tag, route or similar.
 */
class NoHardcodedStringsTest {

    private val roots = listOf(File("src/main"), File("../ui/design/src/main"))

    private val pendingAreas = listOf(
        "ui/design/", "common/", "home/", "nav/", "placeholder/", "EmberbyteApp.kt", "apps/", "history/",
        "plans/", "settings/", "onboarding/", "sampler/", "whatsnew/",
    )

    /** Literals that are identifiers, date patterns, routes or file names rather than words. */
    private val notWords = listOf(
        Regex("""[a-z]+([A-Z_.][A-Za-z0-9_.]*)+"""), // camelCase, snake_case, dotted keys
        Regex("""[HhmsSaEdMyLu:. ,/'\-]+"""), // java.time patterns: "HH:mm", "d MMM yyyy"
        Regex("""[a-z_]+[?/=].*"""), // routes and query strings
        Regex("""[A-Za-z0-9_.-]+\.(?:ebk|csv|json|txt|png)"""), // file names
        Regex("""(?:https?|package|content|file):.*"""), // uris
        Regex("""[a-z]+(?:\.[a-z0-9]+){2,}"""), // package names
    )

    private val callSite = Regex(
        """(?:\bText\(\s*(?:text\s*=\s*)?|\bcontentDescription\s*=\s*|\bsetContentTitle\(\s*|\bsetContentText\(\s*|\bsetSubText\(\s*|\bsetTicker\(\s*|\blabel\s*=\s*|\btitle\s*=\s*|\bplaceholder\s*=\s*|\bsupportingText\s*=\s*|\bsubtitle\s*=\s*|\bbody\s*=\s*|\bsummary\s*=\s*|\bheadline\s*=\s*|\btext\s*=\s*)"((?:[^"\\\n]|\\.)*)"""",
    )
    private val anyLiteral = Regex(""""((?:[^"\\\n]|\\.)*)"""")
    private val sentence = Regex("""[A-Za-z]{2,}[ ,.:;!?'’-]+[A-Za-z]{2,}""")

    /** Exact literals that are symbols or units, not words. */
    private val allowedLiterals = setOf("•", "·", "–", "—", "…", "%", "/", "+", "-", "×")

    /** Lines that are not UI text: logging, preconditions, test tags, previews, annotations, keys. */
    private val ignoredLine = Regex(
        """\b(?:Log\.[a-z]\(|Timber|require\(|check\(|error\(|IllegalArgumentException|IllegalStateException|testTag|TAG\b|@Preview|@Suppress|route|Routes\.|key\s*=|stringPreferencesKey|intPreferencesKey|booleanPreferencesKey|longPreferencesKey|setAction|putExtra|getStringExtra|const val|deepLink|Uri\.)""",
    )

    private fun hasWords(s: String): Boolean {
        // Ignore ${...} and $name interpolation, then look for a letter in what is left.
        val stripped = s.replace(Regex("""\$\{[^}]*\}"""), "").replace(Regex("""\$[A-Za-z_][A-Za-z0-9_]*"""), "")
        return stripped.any { it.isLetter() } && notWords.none { it.matches(stripped.trim()) }
    }

    private fun offenders(): List<String> {
        val out = mutableListOf<String>()
        for (root in roots) {
            if (!root.exists()) continue
            root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                val path = file.invariantSeparatorsPath.substringAfter("src/main/kotlin/")
                    .removePrefix("io/github/khaledbahaaeldin/emberbyte/")
                if (path.startsWith("widget/")) return@forEach
                if (pendingAreas.any { path.startsWith(it) }) return@forEach
                val lines = file.readText().lines().map { line ->
                    // Drop // comments but keep a "//" that sits inside a string.
                    val idx = line.indexOf("//")
                    if (idx >= 0 && line.substring(0, idx).count { it == '"' } % 2 == 0) line.substring(0, idx) else line
                }
                lines.forEachIndexed { i, line ->
                    if (ignoredLine.containsMatchIn(line)) return@forEachIndexed
                    val joined = if (line.trimEnd().endsWith("(") || line.trimEnd().endsWith("=")) {
                        line + " " + lines.getOrElse(i + 1) { "" }.trim()
                    } else {
                        line
                    }
                    var flagged = false
                    for (m in callSite.findAll(joined)) {
                        val lit = m.groupValues[1]
                        if (lit in allowedLiterals || !hasWords(lit)) continue
                        flagged = true
                        out += "$path:${i + 1}: \"$lit\""
                    }
                    if (flagged) return@forEachIndexed
                    for (m in anyLiteral.findAll(line)) {
                        val lit = m.groupValues[1]
                        if (lit in allowedLiterals || !hasWords(lit) || !sentence.containsMatchIn(lit)) continue
                        out += "$path:${i + 1}: \"$lit\""
                    }
                }
            }
        }
        return out.distinct()
    }

    @Test
    fun no_user_visible_string_literals_in_kotlin() {
        val found = offenders()
        assertTrue(
            "${found.size} hard-coded user-visible literal(s); move them to string resources:\n" + found.joinToString("\n"),
            found.isEmpty(),
        )
    }

    @Test
    fun every_area_still_pending_exists_so_the_list_cannot_go_stale() {
        val existing = roots.flatMap { r -> r.walkTopDown().filter { it.isFile }.map { it.invariantSeparatorsPath }.toList() }
        val stale = pendingAreas.filter { area -> existing.none { it.contains("/emberbyte/$area") } }
        assertTrue("pending areas that match no file: $stale", stale.isEmpty())
    }
}
