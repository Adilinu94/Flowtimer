package com.flowtimer.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the resource-set contract introduced with the i18n swap (V4 §2.4):
 * `values/` is the English default, `values-de/` the German translation, and
 * **every** name in the default set must exist in the German one.
 *
 * A missing translation is the classic i18n regression: nothing fails, lint
 * only warns (`MissingTranslation` is not fatal), and a German user simply sees
 * an English string in the middle of an otherwise German screen. This test
 * makes it a build failure instead.
 *
 * Reads the XML from disk rather than the merged resources: the point is to
 * compare the *source* sets, and a plain regex over `name="…"` is enough —
 * only `<string>`, `<plurals>` and `<string-array>` carry one.
 */
class ResourceParityTest {

    private val elementPattern =
        // (?s) = DOTALL, so a multi-line <plurals> body is captured whole.
        Regex("""(?s)<(string|plurals|string-array)\s+name="([^"]+)">(.*?)</\1>""")

    private fun namesOf(path: String): Set<String> {
        val file = findResourceFile(path)
        assertTrue("missing resource file: $path", file.exists())
        return elementPattern.findAll(file.readText()).map { it.groupValues[2] }.toSet()
    }

    /** name -> element body, so a format check cannot bleed into the next element. */
    private fun elementsOf(path: String): Map<String, String> {
        val file = findResourceFile(path)
        assertTrue("missing resource file: $path", file.exists())
        return elementPattern.findAll(file.readText())
            .associate { it.groupValues[2] to it.groupValues[3] }
    }

    @Test
    fun germanCoversEveryDefaultResource() {
        val default = namesOf("values/strings.xml")
        val german = namesOf("values-de/strings.xml")

        val missing = (default - german).sorted()
        assertEquals("values-de/strings.xml is missing: $missing", emptyList<String>(), missing)
    }

    @Test
    fun germanHasNoResourcesTheDefaultDoesNot() {
        val default = namesOf("values/strings.xml")
        val german = namesOf("values-de/strings.xml")

        val extra = (german - default).sorted()
        assertEquals("values-de/strings.xml has stray resources: $extra", emptyList<String>(), extra)
    }

    /**
     * The two format placeholders the notification and the set rows rely on.
     * A translation that drops or renumbers an argument crashes at runtime, and
     * lint's `StringFormatCount` only sees single-locale files.
     */
    @Test
    fun translationsKeepTheirFormatArguments() {
        val default = elementsOf("values/strings.xml")
        val german = elementsOf("values-de/strings.xml")
        val argPattern = Regex("""%(1|2|3|4)\$[sd]""")

        default.forEach { (name, body) ->
            val defaultArgs = argPattern.findAll(body).map { it.value }.toSet()
            if (defaultArgs.isEmpty()) return@forEach
            val germanArgs = argPattern.findAll(german[name].orEmpty()).map { it.value }.toSet()
            assertEquals(
                "format arguments for \"$name\" differ between values/ and values-de/",
                defaultArgs,
                germanArgs,
            )
        }
    }

    /**
     * Unit tests run with the module directory as the working directory, but a
     * run from an IDE can differ — walk up until `src/main/res` shows up.
     */
    private fun findResourceFile(relative: String): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, "src/main/res/$relative")
            if (candidate.exists()) return candidate
            dir = dir.parentFile
        }
        return File("src/main/res/$relative")
    }
}
