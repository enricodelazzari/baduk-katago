package baduk.katago

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class LanguagesTest {

    /** The texts in a strings.xml file, by name, without those that stay the same. */
    private fun texts(folder: File): Map<String, String> =
        Regex("""<string name="(\w+)">(.*)</string>""").findAll(File(folder, "strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private fun arguments(text: String) = Regex("""%\d\$[.\w]*[df]|%%""").findAll(text).map { it.value }.toList()

    @Test
    fun everyLanguageIsComplete() {
        val english = texts(File("src/main/res/values"))
        val folders = File("src/main/res").listFiles { file -> File(file, "strings.xml").exists() && file.name != "values" }!!
        assertEquals(setOf("de", "es", "fr", "it", "ja", "ko", "pt", "zh"), folders.map { it.name.removePrefix("values-") }.toSet())
        for (folder in folders) {
            val translated = texts(folder)
            assertEquals(folder.name, english.keys, translated.keys)
            for ((name, text) in english) {
                assertEquals("${folder.name} $name", arguments(text), arguments(translated.getValue(name)))
            }
        }
    }
}
