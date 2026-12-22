package baduk.katago

import java.io.Closeable
import java.io.File
import java.io.IOException

/** A go engine in its own process, driven with GTP, the usual text protocol of go programs. */
class Engine(command: List<String>, folder: File) : Closeable {

    private val errors = File(folder, "engine-errors.txt")
    private val process = ProcessBuilder(command).directory(folder).redirectError(errors).start()
    private val input = process.outputStream.bufferedWriter()
    private val output = process.inputStream.bufferedReader()

    /** Sends a command and waits for the answer, which ends with an empty line. */
    fun send(command: String): String {
        try {
            input.write("$command\n")
            input.flush()
        } catch (_: IOException) {
            throw IOException(failure())
        }
        val lines = mutableListOf<String>()
        while (true) {
            val line = output.readLine() ?: throw IOException(failure())
            if (line.isNotEmpty()) lines += line else if (lines.isNotEmpty()) break
        }
        val answer = lines.joinToString("\n")
        if (!answer.startsWith("=")) throw IOException("$command: $answer")
        return answer.drop(1).trim()
    }

    /** Why the engine stopped, in its own words. */
    private fun failure(): String {
        val code = process.waitFor()
        return "The engine stopped ($code)\n${errors.readText().takeLast(1000)}".trim()
    }

    override fun close() {
        process.destroy()
    }
}

/** The command that starts KataGo with up to [threads] threads. */
fun kataGo(program: File, network: File, config: File, folder: File, threads: Int): List<String> = listOf(
    program.path, "gtp", "-model", network.path, "-config", config.path, "-override-config",
    "homeDataDir=${folder.path},numSearchThreads=$threads,numEigenThreadsPerModel=$threads",
)
