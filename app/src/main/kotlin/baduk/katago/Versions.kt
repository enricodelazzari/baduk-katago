package baduk.katago

import org.json.JSONObject
import java.net.URL

/** The KataGo built with the app: the same as in engine/CMakeLists.txt. */
const val KATAGO_VERSION = "1.19.0"

const val KATAGO_LATEST_RELEASE = "https://api.github.com/repos/lightvector/KataGo/releases/latest"

/** The version of KataGo's latest release, which GitHub describes at [url]. */
fun findLatestKataGo(url: String): String {
    val connection = URL(url).openConnection().apply {
        connectTimeout = TIMEOUT_MILLIS
        readTimeout = TIMEOUT_MILLIS
    }
    val release = connection.getInputStream().use { it.readBytes().decodeToString() }
    return JSONObject(release).getString("tag_name").removePrefix("v")
}

/** Compares number by number, so that 1.20 comes after 1.9. */
fun isNewer(version: String, than: String): Boolean {
    val left = version.split('.').map { it.toIntOrNull() ?: 0 }
    val right = than.split('.').map { it.toIntOrNull() ?: 0 }
    return (0 until maxOf(left.size, right.size))
        .map { (left.getOrNull(it) ?: 0).compareTo(right.getOrNull(it) ?: 0) }
        .firstOrNull { it != 0 } == 1
}

private const val TIMEOUT_MILLIS = 15_000
