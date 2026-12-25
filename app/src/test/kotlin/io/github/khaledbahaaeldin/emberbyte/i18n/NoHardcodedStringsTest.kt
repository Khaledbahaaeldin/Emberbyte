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
 * Rule B: any literal that reads like a sentence (two words) or is a single capitalised word such as
 *         "Mobile", wherever it sits, unless the line is a log, precondition, test tag, route or similar.
 */
class NoHardcodedStringsTest {

    private val roots = listOf(File("src/main"), File("../ui/design/src/main"))

    private val pendingAreas = listOf(
        "nav/", "EmberbyteApp.kt", "plans/", "settings/", "sampler/",
    )

    /**
     * Files whose words are not translated on purpose: contrast-check diagnostics shown only to
     * developers, the theme preset names, which are proper nouns, and the plain-English twins that the widget
     * package still calls with String signatures (a parity test keeps them equal to the UiText versions).
     */
    private val notTranslated = setOf(
        "ui/design/theme/palette/ContrastPairs.kt",
        "ui/design/theme/palette/ThemePresets.kt",
        "common/PlainEnglishText.kt",
    )

    /** Literals that are identifiers, date patterns, routes or file names rather than words. */
    private val notWords = listOf(
        Regex(""".*[\[\]^].*"""), // regular expressions
        Regex("""[A-Z][a-z]+([A-Z][a-z]+)+"""), // PascalCase animation labels
        Regex("""[a-z]+([A-Z_.][A-Za-z0-9_.]*)+"""), // camelCase, snake_case, dotted keys
        Regex("""[HhmsSaEdMyLu:. ,/'\-]+"""), // java.time patterns: "HH:mm", "d MMM yyyy"
        Regex("""[a-z_]+[?/=].*"""), // routes and query strings
        Regex("""[A-Za-z0-9_.-]+\.(?:ebk|csv|json|txt|png)"""), // file names
        Regex("""(?:https?|package|content|file):.*"""), // uris
        Regex("""[a-z]+(?:\.[a-z0-9]+){2,}"""), // package names
    )

    /** The text right before a literal that marks it as something the user reads. */
    private val callSitePrefix = Regex(
        """(?:\bText\(\s*(?:text\s*=\s*)?|\bcontentDescription\s*=\s*|\bsetContentTitle\(\s*|\bsetContentText\(\s*|\bsetSubText\(\s*|\bsetTicker\(\s*|\blabel\s*=\s*|\btitle\s*=\s*|\bplaceholder\s*=\s*|\bsupportingText\s*=\s*|\bsubtitle\s*=\s*|\bbody\s*=\s*|\bsummary\s*=\s*|\bheadline\s*=\s*|\btext\s*=\s*|\bappend\(\s*|\bdescription\s*=\s*|\bdisplayName\s*=\s*|\bname\s*=\s*|\bmessage\s*=\s*|\bhint\s*=\s*|\bstateDescription\s*=\s*|\bonClickLabel\s*=\s*|\bactionLabel\s*=\s*|\bheading\s*=\s*|\bcaption\s*=\s*|\bnote\s*=\s*)$""",
    )
    private val sentence = Regex("""[A-Za-z]{2,}[ ,.:;!?'’-]+[A-Za-z]{2,}|[A-Z][a-z]{1,}(?:-[A-Za-z]+)?""")
    private val wordInTemplate = Regex("""(?<![A-Za-z0-9_:.=/-])[A-Za-z]{2,}(?![A-Za-z0-9_:.=/])""")

    /** Exact literals that are symbols or units, not words; "Emberbyte navigation log" is a clipboard label that is never shown. */
    private val allowedLiterals = setOf("Emberbyte navigation log", "B", "KB", "MB", "GB", "TB", "PB", "KiB", "MiB", "GiB", "TiB", "PiB", "•", "·", "–", "—", "…", "%", "/", "+", "-", "×")

    /** Lines that are not UI text: logging, preconditions, test tags, previews, annotations, keys. */
    private val ignoredLine = Regex(
        """(?:@Preview|@Suppress|\b(?:Log\.[a-z]\(|Timber|require\(|check\(|error\(|IllegalArgumentException|IllegalStateException|testTag|TAG\b|route|Routes\.|key\s*=|stringPreferencesKey|intPreferencesKey|booleanPreferencesKey|longPreferencesKey|setAction|putExtra|getStringExtra|const val|deepLink|Uri\.|animate[A-Za-z]*\(|updateTransition|Crossfade|AnimatedContent|InfiniteTransition|rememberTransition))""",
    )

    /** End (exclusive) of the string literal that starts at [i], skipping nested templates; -1 if it does not close on this line. */
    private fun scanString(s: String, i: Int): Int {
        var j = i + 1
        while (j < s.length) {
            val c = s[j]
            if (c == '\\') { j += 2; continue }
            if (c == '"') return j + 1
            if (c == '$' && j + 1 < s.length && s[j + 1] == '{') {
                var depth = 0
                var k = j + 1
                while (k < s.length) {
                    when (s[k]) {
                        '{' -> depth++
                        '}' -> { depth--; if (depth == 0) break }
                        '"' -> { val e = scanString(s, k); if (e < 0) return -1; k = e; continue }
                    }
                    k++
                }
                if (k >= s.length) return -1
                j = k + 1
                continue
            }
            j++
        }
        return -1
    }

    private fun literalSpans(line: String): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\'' && i + 2 < line.length && line[i + 1] != '\\' && line[i + 2] == '\'') { i += 3; continue }
            if (line.startsWith("\"\"\"", i)) return out
            if (c == '/' && line.startsWith("//", i)) return out
            if (c == '"') {
                val e = scanString(line, i)
                if (e < 0) return out
                out += i until e
                i = e
                continue
            }
            i++
        }
        return out
    }

    /** The literal with every ${...} and $name template removed. */
    private fun withoutTemplates(inner: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < inner.length) {
            if (inner[i] == '\\') { i += 2; continue }
            if (inner.startsWith("\${", i)) {
                var depth = 0
                var k = i + 1
                while (k < inner.length) {
                    when (inner[k]) {
                        '{' -> depth++
                        '}' -> { depth--; if (depth == 0) break }
                        '"' -> { val e = scanString(inner, k); k = if (e < 0) inner.length else e; continue }
                    }
                    k++
                }
                i = k + 1
                continue
            }
            if (inner[i] == '$' && i + 1 < inner.length && (inner[i + 1].isLetter() || inner[i + 1] == '_')) {
                var k = i + 1
                while (k < inner.length && (inner[k].isLetterOrDigit() || inner[k] == '_')) k++
                i = k
                continue
            }
            sb.append(inner[i]); i++
        }
        return sb.toString()
    }

    private fun hasWords(stripped: String) =
        stripped.any { it.isLetter() } && notWords.none { it.matches(stripped.trim()) }

    private fun offenders(): List<String> {
        val out = mutableListOf<String>()
        for (root in roots) {
            if (!root.exists()) continue
            root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                val path = file.invariantSeparatorsPath.substringAfter("src/main/kotlin/")
                    .removePrefix("io/github/khaledbahaaeldin/emberbyte/")
                if (path.startsWith("widget/") || path in notTranslated) return@forEach
                if (pendingAreas.any { path.startsWith(it) }) return@forEach
                val lines = file.readText().lines()
                lines.forEachIndexed { i, line ->
                    val t = line.trimStart()
                    if (t.startsWith("*") || t.startsWith("/*") || t.startsWith("//")) return@forEachIndexed
                    if (ignoredLine.containsMatchIn(line)) return@forEachIndexed
                    for (span in literalSpans(line)) {
                        val inner = line.substring(span.first + 1, span.last)
                        if (inner in allowedLiterals) continue
                        val stripped = withoutTemplates(inner)
                        if (!hasWords(stripped)) continue
                        var before = line.substring(0, span.first)
                        if (before.isBlank() && i > 0) before = lines[i - 1].trimEnd() + " "
                        val callSite = callSitePrefix.containsMatchIn(before.trimEnd()) || callSitePrefix.containsMatchIn(before)
                        if (callSite && Regex("""\blabel\s*=\s*$""").containsMatchIn(before) && stripped.none { it.isUpperCase() || it == ' ' }) continue
                        val hasTemplate = stripped != inner
                        val reads = callSite || sentence.containsMatchIn(stripped) || (hasTemplate && wordInTemplate.containsMatchIn(stripped))
                        if (reads) out += "$path:${i + 1}: \"$inner\""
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
