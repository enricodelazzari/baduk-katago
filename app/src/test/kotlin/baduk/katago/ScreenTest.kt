package baduk.katago

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The screen in each state; saves some pictures in app/build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class ScreenTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private companion object {
        /** AndroidX creates every view model with the first Application of the process: its folder is the one used. */
        val installation by lazy { Installation(ApplicationProvider.getApplicationContext<Application>()) }
    }

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun close() {
        scenario?.close()
    }

    /** Opens the app as if only these [networks] had been downloaded. */
    private fun launch(vararg networks: Network) {
        installation.prepareFolder()
        for (network in Network.entries) {
            val file = installation.file(network)
            if (network in networks) file.writeText("") else file.delete()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun screenshot(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        val image = rule.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun offersTheDownload() {
        launch()
        rule.onNodeWithText("KataGo needs its neural networks to play.").assertIsDisplayed()
        rule.onNodeWithText("Try it").assertDoesNotExist()
        screenshot("missing")
        rule.onNodeWithText("Licenses").performScrollTo().performClick()
        rule.onNodeWithText("MIT License").assertIsDisplayed()
        screenshot("licenses")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithText("KataGo needs its neural networks to play.").assertIsDisplayed()
    }

    @Test
    fun offersTheStrongNetworkWhenReady() {
        launch(Network.NORMAL, Network.HUMAN)
        rule.onNodeWithText("Try it").assertIsDisplayed()
        rule.onNodeWithText("KataGo is ready").assertIsDisplayed()
        rule.onNodeWithText("Download (${Network.STRONG.megabytes} MB)").assertIsDisplayed()
        screenshot("ready")
    }

    @Test
    fun tellsHowTheTestWent() {
        launch(Network.NORMAL, Network.HUMAN)
        // There is no KataGo for this computer.
        rule.onNodeWithText("Try it").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("KataGo is not working").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("KataGo is ready").assertDoesNotExist()
        screenshot("test-failed")
    }

    @Test
    @Config(qualifiers = "de-w360dp-h640dp-night-xhdpi")
    fun hasNothingToDownloadWithEveryNetwork() {
        launch(*Network.entries.toTypedArray())
        rule.onNodeWithText("Download", substring = true).assertDoesNotExist()
        screenshot("complete-dark-german")
    }

    @Test
    fun deletesOneNetworkAtATime() {
        launch(*Network.entries.toTypedArray())
        rule.onAllNodesWithContentDescription("Delete")[2].performScrollTo().performClick()
        rule.onNodeWithText("Delete kata1-tf2-b10c384?").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        assertTrue(installation.has(Network.STRONG))
        screenshot("networks")

        rule.onAllNodesWithContentDescription("Delete")[2].performScrollTo().performClick()
        rule.onNodeWithText("Delete").performClick()
        assertEquals(listOf(Network.NORMAL, Network.HUMAN), installation.installed())
        rule.onNodeWithText("Download (38 MB)").assertExists()

        // Without one of the others KataGo cannot play, and only that one has to be downloaded.
        rule.onAllNodesWithContentDescription("Delete")[1].performScrollTo().performClick()
        rule.onNodeWithText("KataGo will not work until you download it again.").assertIsDisplayed()
        rule.onNodeWithText("Delete").performClick()
        rule.onNodeWithText("Download (99 MB)").assertExists()
        rule.onNodeWithText("Try it").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ko-w411dp-h891dp-xhdpi")
    fun speaksKorean() {
        launch(Network.NORMAL, Network.HUMAN)
        rule.onNodeWithText("시험해 보기").assertIsDisplayed()
        screenshot("ready-korean")
    }
}
