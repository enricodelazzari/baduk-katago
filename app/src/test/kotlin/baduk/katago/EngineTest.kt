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
    fun timesAGlanceThenRealThinking() = engine().use {
        val timings = mutableListOf<Timing>()
        benchmark(it, cores = 8, timings::add)
        assertEquals(listOf(1 to 1, 50 to 4, 50 to 8), timings.map { timing -> timing.visits to timing.threads })
        assertTrue(timings.all { timing -> timing.move == "D4" })
    }

    /** Runs only when KATAGO (a program for this computer) and KATAGO_NETWORK are set. */
    @Test
    fun playsWithTheRealKataGo() {
        val program = System.getenv("KATAGO")
        val network = System.getenv("KATAGO_NETWORK")
        assumeTrue(program != null && network != null)
        val config = File("src/main/assets/engine.cfg").absoluteFile
        val command = kataGo(File(program!!), File(network!!), config, temporary.root, 4)
        Engine(command, temporary.root).use {
            assertEquals("KataGo", it.send("name"))
            val timings = mutableListOf<Timing>()
            benchmark(it, cores = 4, timings::add)
            println(timings)
            assertEquals(3, timings.size)
            assertTrue(timings.all { timing -> timing.move.matches(Regex("[A-T][0-9]+")) })
        }
    }
}
