package baduk.katago

import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest

/** The networks KataGo needs, always downloaded from its own sites. */
enum class Network(
    /** The short form of its name. */
    val label: String,
    val url: String,
    val megabytes: Int,
    val sha256: String,
    val isOptional: Boolean = false,
) {
    /** Judges the position. Old and small, but still stronger than nearly every player. */
    NORMAL(
        "g170e-b10c128",
        "https://raw.githubusercontent.com/lightvector/KataGo/v1.19.0/cpp/tests/models/" +
            "g170e-b10c128-s1141046784-d204142634.bin.gz",
        megabytes = 11,
        sha256 = "1a8e05a4ea3fca20dab79410cbb566c760767fcdd2fa0b701cfe259a84cc8b04",
    ),

    /** Plays like people of any level. */
    HUMAN(
        "b18c384nbt-humanv0",
        "https://github.com/lightvector/KataGo/releases/download/v1.15.0/b18c384nbt-humanv0.bin.gz",
        megabytes = 99,
        sha256 = "637746e44f0efe00ad1245a50aa9bbf0716efe364c43965ead97bd6835d84ab5",
    ),

    /** Judges the position much better, but too slowly to play: only for the deep analysis. */
    STRONG(
        "kata1-tf2-b10c384",
        "https://media.katagotraining.org/uploaded/networks/models/kata1/kata1-tf2-b10c384-s2941M-d5872M.bin.gz",
        megabytes = 38,
        sha256 = "8015d49bdf45854c94e5f9e22b2b70e8738d3e56a6edca730e5b82509998a5b5",
        isOptional = true,
    );

    val fileName = url.substringAfterLast('/')
}

/**
 * Downloads [url] to [file], which appears only once it is complete and matches [sha256].
 * [onProgress] receives the percentage, when the size is known.
 */
fun download(url: String, sha256: String, file: File, onProgress: (Int) -> Unit) {
    val partial = File(file.path + ".part")
    try {
        val digest = MessageDigest.getInstance("SHA-256")
        val connection = URL(url).openConnection().apply {
            connectTimeout = TIMEOUT_MILLIS
            readTimeout = TIMEOUT_MILLIS
        }
        connection.getInputStream().use { input ->
            val size = connection.contentLengthLong
            partial.outputStream().use { output ->
                val buffer = ByteArray(BUFFER_BYTES)
                var done = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    digest.update(buffer, 0, count)
                    done += count
                    if (size > 0) onProgress((done * 100 / size).toInt())
                }
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (actual != sha256) throw IOException("The downloaded file is damaged")
        if (!partial.renameTo(file)) throw IOException("Cannot write ${file.name}")
    } finally {
        partial.delete()
    }
}

private const val TIMEOUT_MILLIS = 30_000
private const val BUFFER_BYTES = 64 * 1024
