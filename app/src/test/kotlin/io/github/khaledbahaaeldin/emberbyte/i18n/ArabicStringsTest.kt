package io.github.khaledbahaaeldin.emberbyte.i18n

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Every word an Arabic phone can see has an Arabic version: each translatable string and plural, with the same
 * placeholders as the English one, and every plural in all six Arabic forms. A missing one would show as English
 * inside a mirrored screen; a changed placeholder would crash or print the wrong value.
 */
class ArabicStringsTest {
    private val modules = listOf(File("src/main/res"), File("../ui/design/src/main/res"), File("../core/data/src/main/res"))
    private val placeholder = Regex("""%(\d+\$)?[sd]""")
    private val quantities = setOf("zero", "one", "two", "few", "many", "other")

    private fun entries(dir: File): Map<String, Element> =
        dir.listFiles { f -> f.extension == "xml" }.orEmpty().flatMap { file ->
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            listOf("string", "plurals", "string-array").flatMap { tag ->
                val nodes = doc.getElementsByTagName(tag)
                (0 until nodes.length).map { nodes.item(it) as Element }
            }
        }.filter { it.getAttribute("translatable") != "false" }.associateBy { "${it.tagName}/${it.getAttribute("name")}" }

    private fun args(text: String) = placeholder.findAll(text).map { it.value }.sorted().toList()

    private fun items(e: Element): List<Element> =
        e.getElementsByTagName("item").let { n -> (0 until n.length).map { n.item(it) as Element } }

    @Test
    fun every_english_string_has_an_arabic_one_with_the_same_placeholders() {
        val problems = mutableListOf<String>()
        var checked = 0
        modules.filter { File(it, "values").isDirectory }.forEach { res ->
            val english = entries(File(res, "values"))
            val arabic = entries(File(res, "values-ar"))
            checked += english.size
            english.forEach { (key, en) ->
                val ar = arabic[key]
                when {
                    ar == null -> problems += "missing $key"
                    en.tagName == "string" ->
                        if (args(en.textContent) != args(ar.textContent)) problems += "placeholders differ in $key"
                    en.tagName == "plurals" -> {
                        val forms = items(ar).associate { it.getAttribute("quantity") to it.textContent }
                        if (forms.keys != quantities) problems += "$key has forms ${forms.keys}"
                        // A form for one or two may name the count in words instead of printing it.
                        val wanted = args(items(en).first { it.getAttribute("quantity") == "other" }.textContent)
                        forms.forEach { (q, text) ->
                            val got = args(text)
                            val ok = if (q in setOf("zero", "one", "two")) wanted.containsAll(got) else got == wanted
                            if (!ok) problems += "placeholders differ in $key/$q"
                        }
                    }
                }
            }
            (arabic.keys - english.keys).forEach { problems += "no English for $it" }
        }
        assertTrue("no strings found from ${File(".").absolutePath}", checked > 500)
        assertTrue("${problems.size} problems:\n" + problems.take(40).joinToString("\n"), problems.isEmpty())
    }

    /**
     * A value placed inside an Arabic sentence is wrapped in a bidi isolate. Without it "3.8 GB" after an Arabic word
     * is shown as "GB 3.8", and a sentence that starts with a number is laid out left to right.
     */
    @Test
    fun values_inside_arabic_sentences_are_isolated() {
        val isolated = Regex("\u2068[^\u2068\u2069]*\u2069")
        val value = Regex("""%(\d+\$)?[sd]|\p{Nd}[\p{Nd},.٫٬]* (GB|MB|TB|GiB|MiB|KB)""")
        val loose = modules.filter { File(it, "values-ar").isDirectory }.flatMap { res ->
            entries(File(res, "values-ar")).flatMap { (key, e) ->
                val texts = if (e.tagName == "plurals") items(e).map { it.textContent } else listOf(e.textContent)
                texts.filter { value.containsMatchIn(isolated.replace(it, "")) }.map { "$key: $it" }
            }
        }
        assertTrue("${loose.size} unisolated:\n" + loose.take(20).joinToString("\n"), loose.isEmpty())
    }


    /** Arabic text writes its own digits. Placeholders and the licence's name are the only places 0-9 may stay. */
    @Test
    fun arabic_strings_use_arabic_digits() {
        val allowed = Regex("""%\d+\$[sd]|GPL-3\.0""")
        val western = modules.filter { File(it, "values-ar").isDirectory }.flatMap { res ->
            entries(File(res, "values-ar")).flatMap { (key, e) ->
                val texts = if (e.tagName == "plurals") items(e).map { it.textContent } else listOf(e.textContent)
                texts.filter { t -> allowed.replace(t, "").any { it in '0'..'9' } }.map { "$key: $it" }
            }
        }
        assertTrue("${western.size} with 0-9:\n" + western.take(20).joinToString("\n"), western.isEmpty())
    }

}
