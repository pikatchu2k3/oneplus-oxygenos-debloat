package io.github.pikatchu2k3.oneplusdebloat

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.pikatchu2k3.oneplusdebloat.data.AndroidPackageSource
import io.github.pikatchu2k3.oneplusdebloat.data.DefaultRole
import io.github.pikatchu2k3.oneplusdebloat.ui.CleanupApp
import io.github.pikatchu2k3.oneplusdebloat.ui.CleanupTheme
import io.github.pikatchu2k3.oneplusdebloat.ui.De
import io.github.pikatchu2k3.oneplusdebloat.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Clicks through the whole app on the JVM: what a user sees, not only what a screen draws. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class UiBehaviorTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var vm: MainViewModel

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        for ((pkg, label) in listOf("com.heytap.browser" to "Internet", "com.oplus.games" to "Spiele")) {
            shadowOf(app.packageManager).installPackage(PackageInfo().apply {
                packageName = pkg
                applicationInfo = ApplicationInfo().apply {
                    packageName = pkg
                    nonLocalizedLabel = label
                    flags = ApplicationInfo.FLAG_INSTALLED or ApplicationInfo.FLAG_SYSTEM
                }
            })
        }
        vm = MainViewModel(app)
        settle { vm.ui.value.loaded }
        rule.setContent { CleanupTheme(german = true, dynamic = false) { CleanupApp(vm) } }
    }

    /** The view model reads the phone on a background thread; wait until [done], then let the UI catch up. */
    private fun settle(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!done() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        check(done()) { "timed out" }
    }

    @Test
    fun messagesStayOnScreen() {
        rule.mainClock.autoAdvance = false
        vm.freeze(listOf("com.heytap.browser"))   // Shizuku is not connected
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Shizuku verbunden sein", substring = true).assertIsDisplayed()
    }

    @Test
    fun aSearchCanAlwaysBeCleared() {
        rule.onNodeWithText(De.tabApps).performClick()
        rule.onNodeWithText(De.searchHint).performTextInput("zzz")
        rule.onNodeWithText(De.listCustom).performClick()
        rule.onNodeWithText("zzz").assertIsDisplayed()
    }

    @Test
    fun anEmptySearchResultIsNotCalledAnEmptyList() {
        rule.onNodeWithText(De.tabApps).performClick()
        rule.onNodeWithText(De.searchHint).performTextInput("zzz")
        rule.onNodeWithText(De.searchEmpty("zzz")).assertIsDisplayed()
    }

    @Test
    fun selectAllTicksOnlyWhatTheSearchShows() {
        rule.onNodeWithText(De.tabApps).performClick()
        rule.onNodeWithText(De.searchHint).performTextInput("Spiele")
        rule.onNodeWithText(De.selectAllActive(1)).performClick()
        assertEquals(setOf("com.oplus.games"), vm.ui.value.selected)
    }

    @Test
    fun backLeadsToTheHomeTabFirst() {
        rule.onNodeWithText(De.tabHelp).performClick()
        rule.onNodeWithText(De.helpIntro).assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText(De.appSubtitle).assertIsDisplayed()
    }

    @Test
    fun aTabKeepsItsSearchWhileAnotherIsOpen() {
        rule.onNodeWithText(De.tabApps).performClick()
        rule.onNodeWithText(De.searchHint).performTextInput("Spiele")
        rule.onNodeWithText(De.tabHelp).performClick()
        rule.onNodeWithText(De.tabApps).performClick()
        rule.onNodeWithText("com.oplus.games").assertIsDisplayed()
        rule.onNodeWithText("com.heytap.browser").assertDoesNotExist()
    }

    @Test
    fun appsArePickedForTheOwnList() {
        rule.onNodeWithText(De.tabApps).performClick()
        rule.onNodeWithText(De.listCustom).performClick()
        rule.onNodeWithText(De.addApps).performClick()
        settle { vm.ui.value.picker != null }
        rule.onNodeWithText("com.oplus.games").performClick()
        rule.onNodeWithText(De.addCount(1)).performClick()
        settle { vm.ui.value.custom == listOf("com.oplus.games") }
        rule.onNodeWithText("com.oplus.games").assertIsDisplayed()
    }

    /** Freezing Shizuku or this app would leave nobody to undo anything. */
    @Test
    fun whatTheAppNeedsItselfNeverGetsOnTheList() {
        val own = ApplicationProvider.getApplicationContext<Application>().packageName
        vm.addCustom(listOf(own, "moe.shizuku.privileged.api", "com.android.systemui", "com.oplus.games"))
        assertEquals(3, vm.ui.value.notice?.count)
        settle { vm.ui.value.custom.isNotEmpty() }
        assertEquals(listOf("com.oplus.games"), vm.ui.value.custom)
    }

    @Test
    fun theLauncherIsProtected() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val source = AndroidPackageSource(app)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        fun activity(pkg: String) = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply { packageName = pkg; name = "$pkg.Home" }
        }
        @Suppress("DEPRECATION")
        shadowOf(app.packageManager).addResolveInfoForIntent(home, listOf(activity("com.a.launcher"), activity("com.b.launcher")))
        val roles = source.defaultRoles()
        assertEquals(DefaultRole.LAUNCHER, roles["com.a.launcher"])
    }
}
