package baduk.katago

import kotlin.time.Duration
import kotlin.time.measureTimedValue

data class Timing(val visits: Int, val threads: Int, val move: String, val duration: Duration)

/** Times the first moves of a game: a single glance at the board, then real thinking. */
fun benchmark(engine: Engine, cores: Int, onTiming: (Timing) -> Unit) {
    // On most phones only some of the cores are fast, so using them all may not pay off.
    val threads = listOf((cores / 2).coerceAtLeast(1), cores).distinct()
    val runs = listOf(1 to 1) + threads.map { VISITS to it }
    engine.send("boardsize 19")
    engine.send("komi 6.5")
    for ((visits, count) in runs) {
        engine.send("clear_board")
        engine.send("clear_cache")
        engine.send("play B Q16")
        engine.send("kata-set-param maxVisits $visits")
        engine.send("kata-set-param numSearchThreads $count")
        val (move, duration) = measureTimedValue { engine.send("genmove W") }
        onTiming(Timing(visits, count, move, duration))
    }
}

private const val VISITS = 50
