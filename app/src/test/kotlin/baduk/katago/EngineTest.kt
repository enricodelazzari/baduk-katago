package baduk.katago

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class EngineTest {

    @get:Rule
    val temporary = TemporaryFolder()

    /** A tiny engine, written as a shell script, that answers as GTP wants. */
    private val fake = """
        while read -r command rest; do
          case "${'$'}command" in
            genmove) printf '= D4\n\n' ;;
            wrong) printf '? unknown command\n\n' ;;
            long) printf '= one\ntwo\n\n' ;;
            crash) echo 'out of memory' >&2; exit 3 ;;
            *) printf '= \n\n' ;;
          esac
        done
    """.trimIndent()

    private fun engine() = Engine(listOf("sh", "-c", fake), temporary.root)

    @Test
    fun readsTheAnswers() = engine().use {
        assertEquals("D4", it.send("genmove B"))
        assertEquals("", it.send("boardsize 19"))
        assertEquals("one\ntwo", it.send("long"))
        val error = assertThrows(IOException::class.java) { it.send("wrong") }
        assertTrue(error.message!!.contains("unknown command"))
        assertEquals("D4", it.send("genmove B"))
    }

    @Test
    fun tellsWhyTheEngineStopped() = engine().use {
        val error = assertThrows(IOException::class.java) { it.send("crash") }
        assertTrue(error.message!!.contains("(3)"))
        assertTrue(error.message!!.contains("out of memory"))
        assertThrows(IOException::class.java) { it.send("name") }
        Unit
    }

    @Test
    fun runsCommandsAtALevel() = engine().use {
        assertEquals("D4", it.run("5k", "clear_board\nplay B Q16\ngenmove W\n"))
        assertThrows(IllegalArgumentException::class.java) { it.run("100k", "genmove W") }
        assertEquals("20k", LEVELS.first())
        assertTrue(LEVELS.containsAll(listOf("1k", "1d", "9d")))
    }

    /** Runs only when KATAGO, a program for this computer, and the folder KATAGO_NETWORKS are set. */
    @Test
    fun playsWithTheRealKataGo() {
        val program = System.getenv("KATAGO")
        val networks = System.getenv("KATAGO_NETWORKS")
        assumeTrue(program != null && networks != null)
        val (normal, human, strong) = Network.entries.map { File(networks!!, it.fileName) }
        val config = File("src/main/assets/engine.cfg").absoluteFile
        Engine(kataGo(File(program!!), normal, human, config, temporary.root), temporary.root).use {
            val position = "boardsize 9\nclear_board\nkomi 7.5\nkata-set-rules chinese\nplay B E5"
            for (level in listOf(LEVELS.first(), "1d", LEVELS.last())) {
                val move = it.run(level, "$position\ngenmove W")
                assertTrue("$level: $move", move.matches(Regex("[A-J][1-9]")))
                // The analysis changes the settings, and every move must set them again.
                val analysis = it.analyze("$position\nkata-search_analyze W 100000 maxmoves 1 rootInfo true")
                assertTrue(analysis, analysis.startsWith("info move ") && "rootInfo visits 5" in analysis)
                // Baduk may ask for a longer look, which must not last.
                val longer = it.analyze("kata-set-param maxVisits 150\n$position\nkata-search_analyze W 100000 maxmoves 1 rootInfo true")
                assertTrue(longer, "rootInfo visits 15" in longer)
            }
        }
        // The deep analysis works without the human network.
        Engine(kataGo(File(program), strong, null, config, temporary.root), temporary.root).use {
            val analysis = it.analyze("kata-set-param maxVisits 5\nboardsize 9\nclear_board\nkata-search_analyze B 100000 maxmoves 1 rootInfo true")
            assertTrue(analysis, analysis.startsWith("info move ") && "rootInfo visits" in analysis)
        }
    }
}
