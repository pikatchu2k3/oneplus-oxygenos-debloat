package io.github.pikatchu2k3.oneplusdebloat

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.pikatchu2k3.oneplusdebloat.core.PkgState
import io.github.pikatchu2k3.oneplusdebloat.ui.CleanupTheme
import io.github.pikatchu2k3.oneplusdebloat.ui.De
import io.github.pikatchu2k3.oneplusdebloat.ui.MainViewModel
import io.github.pikatchu2k3.oneplusdebloat.ui.PickerApp
import io.github.pikatchu2k3.oneplusdebloat.ui.PickerScreen
import io.github.pikatchu2k3.oneplusdebloat.ui.PickerSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Add apps" with a long list on a phone with a large font, where the filters fill half the screen. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-420dpi", fontScale = 1.15f)
class PickerScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val filters = De.pickerSource(PickerSource.USER, 0)

    private val overlays = listOf(
        "android.frameworkres.overlay.display.product",
        "android.frameworkres.overlay.display.vendor",
        "com.android.internal.systemui.navbar.gestural_extra_wide_back",
    )

    @Before
    fun setUp() {
        val vm = MainViewModel(ApplicationProvider.getApplicationContext<Application>())
        val apps = (100..399).map { PickerApp("com.vendor.app$it", "App $it", true, PkgState.ACTIVE) } +
            overlays.map { PickerApp(it, it, true, if (it.endsWith("wide_back")) PkgState.FROZEN else PkgState.ACTIVE) }
        rule.setContent { CleanupTheme(german = true, dynamic = false) { PickerScreen(apps, emptySet(), vm, {}, {}) } }
    }

    private fun list() = rule.onNode(hasScrollToIndexAction())
    private fun search() = rule.onAllNodes(hasSetTextAction()).onFirst()
    private fun shot(name: String) {
        rule.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun theFiltersMakeRoomForTheList() {
        rule.onNodeWithText(filters).assertIsDisplayed()
        shot("20_picker_top")
        list().performTouchInput { swipeUp() }
        rule.onNodeWithText(filters).assertDoesNotExist()
        rule.onNodeWithText(De.pickerIntro).assertDoesNotExist()
        rule.onNodeWithText(De.searchHint).assertIsDisplayed()
        shot("21_picker_scrolled")
    }

    @Test
    fun matchesMoveUpBelowTheSearchField() {
        list().performScrollToIndex(200)
        search().performTextInput("app3")
        rule.onNodeWithText("App 300").assertIsDisplayed()
        shot("22_picker_search")
        val field = search().fetchSemanticsNode().boundsInRoot
        val first = rule.onNodeWithText("com.vendor.app300").fetchSemanticsNode().boundsInRoot
        assertTrue("$first starts too far below $field", first.top >= field.bottom && first.top < field.bottom + field.height)
        search().performTextReplacement("app350")
        rule.onNodeWithText("App 350").assertIsDisplayed()
        search().performTextReplacement("")
        rule.onNodeWithText(filters).assertIsDisplayed()
        rule.onNodeWithText("App 100").assertIsDisplayed()
    }

    @Test
    fun longPackageNamesAreShownToTheEnd() {
        search().performTextInput("android.")
        shot("23_picker_long_names")
        for (pkg in overlays) {
            // The label is the same text here; the package name comes second.
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onAllNodesWithText(pkg, useUnmergedTree = true)[1].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertFalse("$pkg is cut off", layouts.single().hasVisualOverflow)
        }
    }

    @Test
    fun aFilterChangeKeepsTheFiltersInView() {
        rule.onNodeWithText(filters).performClick()
        rule.onNodeWithText(De.pickerNothing).assertIsDisplayed()
        rule.onNodeWithText(filters).performClick().assertIsDisplayed()
    }
}
