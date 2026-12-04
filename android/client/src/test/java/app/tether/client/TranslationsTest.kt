package app.tether.client

import app.tether.client.R
import app.tether.client.ui.RingerErrors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Best-effort translations (Turkish, #39): a missing string is fine, it shows in English, but a string that is there
 * must take the same placeholders as the English one (a wrong one crashes String.format), and there must be no key
 * English does not have. App names are never translated.
 */
class TranslationsTest {
    private val res = File("src/main/res")
    private val placeholder = Regex("""%%|%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[sdfxc]""")

    private fun strings(dir: String): Map<String, String> =
        Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(File(res, "$dir/strings.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }

    @Test fun ringerErrorMessagesAreLocalizedForSupportedPhoneErrors() {
        val en = strings("values")
        val fa = strings("values-fa")
        val tr = strings("values-tr")
        val keys = listOf("ringer_error_unknown_mode", "ringer_error_not_changed", "ringer_error_dnd")
        for (key in keys) {
            assertTrue("English missing $key", key in en)
            assertTrue("Persian missing $key", key in fa)
            assertTrue("Turkish missing $key", key in tr)
        }
        assertEquals(R.string.ringer_error_unknown_mode, RingerErrors.resource("Unknown ringer mode"))
        assertEquals(R.string.ringer_error_not_changed, RingerErrors.resource("Android did not change the ringer (Do Not Disturb access may be needed)"))
        assertEquals(R.string.ringer_error_dnd, RingerErrors.resource("Do Not Disturb access is needed for silent: allow Tether"))
        assertEquals(R.string.err_no_answer, RingerErrors.resource("no_answer"))
        assertNull("an unknown phone error is shown as-is", RingerErrors.resource("Some other phone error"))
    }

    @Test fun turkishMatchesEnglish() {
        val en = strings("values")
        val tr = strings("values-tr")
        assertTrue("values-tr has no strings", tr.isNotEmpty())
        assertEquals("keys English does not have", emptySet<String>(), tr.keys - en.keys)
        assertTrue("app names stay untranslated", "app_name" !in tr && "dialer_label" !in tr)
        for ((key, text) in tr) {
            assertEquals("placeholders of $key", placeholder.findAll(en.getValue(key)).map { it.value }.sorted().toList(),
                placeholder.findAll(text).map { it.value }.sorted().toList())
        }
    }
}
