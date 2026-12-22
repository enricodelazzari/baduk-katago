package baduk.katago

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class DownloadTest {

    @get:Rule
    val temporary = TemporaryFolder()

    private val content = ByteArray(200_000) { it.toByte() }
    private val sha256 = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }

    @Test
    fun keepsOnlyCompleteFiles() {
        val source = temporary.newFile().apply { writeBytes(content) }.toURI().toString()
        val folder = temporary.newFolder()
        val file = File(folder, "network.bin.gz")
        val progress = mutableListOf<Int>()

        assertThrows(IOException::class.java) { download(source, "wrong", file) {} }
        assertThrows(IOException::class.java) { download("file:///missing", sha256, file) {} }
        assertEquals(emptyList<String>(), folder.list()!!.toList())

        download(source, sha256, file, progress::add)
        assertArrayEquals(content, file.readBytes())
        assertEquals(listOf("network.bin.gz"), folder.list()!!.toList())
        assertEquals(100, progress.last())
        assertEquals(progress.sorted(), progress)
    }

    /** Downloads the real networks; runs only when DOWNLOAD_NETWORKS is set. */
    @Test
    fun downloadsTheRealNetworks() {
        assumeTrue(System.getenv("DOWNLOAD_NETWORKS") != null)
        for (network in Network.entries) {
            val file = File(temporary.root, network.fileName)
            download(network.url, network.sha256, file) {}
            assertEquals(network.megabytes.toLong(), file.length() / 1_000_000)
        }
    }
}
