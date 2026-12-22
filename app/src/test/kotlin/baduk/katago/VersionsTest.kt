package baduk.katago

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class VersionsTest {

    @get:Rule
    val rule = createComposeRule()

    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun theVersionShownIsTheOneBuilt() {
        assertTrue("/KataGo/tar.gz/refs/tags/v$KATAGO_VERSION" in File("../engine/CMakeLists.txt").readText())
    }

    @Test
    fun comparesVersionsByNumber() {
        assertEquals(
            listOf(true, true, true, false, false, false),
            listOf("1.20.0" to "1.19.0", "1.20" to "1.9.5", "2" to "1.19", "1.19" to "1.19.0", "1.9" to "1.19", "1.18.1" to "1.19")
                .map { (version, other) -> isNewer(version, other) },
        )
    }

    @Test
    fun tellsWhetherKataGoHasANewVersion() {
        val release = temporary.newFile()
        val model = MainViewModel(ApplicationProvider.getApplicationContext<Application>(), release.toURI().toString())
        rule.setContent { AppTheme { MainScreen(model) {} } }
        rule.onNodeWithText("KataGo $KATAGO_VERSION", substring = true).assertExists()

        fun check(content: String, answer: String) {
            release.writeText(content)
            rule.onNodeWithText("Check for updates").performScrollTo().performClick()
            rule.waitUntil(5_000) {
                rule.waitForIdle()
                !model.isChecking
            }
            rule.onNodeWithText(answer).performScrollTo().assertIsDisplayed()
        }
        check("""{"tag_name": "v$KATAGO_VERSION"}""", "KataGo is up to date.")
        check("""{"tag_name": "v99.0"}""", "KataGo 99.0 is out. To get it, this app needs a new version too.")
        check("not found", "Could not check for updates")
    }
}
