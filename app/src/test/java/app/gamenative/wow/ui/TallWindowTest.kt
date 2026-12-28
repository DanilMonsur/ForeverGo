package app.gamenative.wow.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.gamenative.R
import app.gamenative.ui.screen.wow.GamePath
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The launcher on a phone held upright, as wide as a Galaxy Z Fold 7's cover screen. SHOTS=<folder> also saves a picture of each screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Real text widths.
@Config(sdk = [34], qualifiers = "w480dp-h1120dp-port-hdpi", shadows = [AllFilesAccess::class])
class TallWindowTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun show(tour: Boolean = false) {
        TouchTourState.setDone(context, !tour)
        rule.setContent { ForeverGoApp(onPreparation = { _, _ -> }, onLaunch = {}) }
    }

    @Test
    fun theSetupFits() {
        GamePath.save(context, File(context.filesDir, "none").path)
        show()
        check("setup-1")
        rule.onNode(hasText(context.getString(R.string.fw_get_started)) and hasClickAction()).performClick()
        check("setup-2")
    }

    @Test
    fun theRailIsBelowPlayAndEveryScreenFits() {
        installFakeGame(context)
        show()
        check("home")
        val entries = listOf(R.string.fw_home, R.string.fw_addons, R.string.fw_files, R.string.fw_account, R.string.fw_settings, R.string.fw_help).map { rail(it).fetchSemanticsNode().boundsInRoot }
        assertEquals("one line: $entries", 1, entries.map { it.top }.distinct().size)
        val play = rule.onNode(hasText(context.getString(R.string.fw_play)) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        val height = rule.activity.window.decorView.height
        assertTrue("$play above $entries", play.bottom <= entries.first().top)
        assertTrue("$entries at the bottom of $height", entries.first().bottom > height * 0.95f)
        assertTrue("$play in the lower part of $height", play.top > height * 0.75f)

        for ((label, name) in listOf(R.string.fw_addons to "addons", R.string.fw_files to "files", R.string.fw_account to "account", R.string.fw_settings to "settings-1")) {
            rail(label).performClick()
            check(name)
        }
        val tabs = listOf(R.string.fw_controls, R.string.fw_settings_game, R.string.fw_storage, R.string.fw_set_fix, R.string.fw_app)
        tabs.forEachIndexed { index, label ->
            rule.onNode(hasText(context.getString(label)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
            check("settings-${index + 2}")
        }
    }

    @Test
    fun theTourFits() {
        installFakeGame(context)
        show(tour = true)
        check("tour")
    }

    /** The rail's labels are in its descriptions; other tabs show theirs as text. */
    private fun rail(label: Int): SemanticsNodeInteraction =
        rule.onNode(hasContentDescription(context.getString(label)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    /** Nothing runs over the sides, but for what scrolls sideways. */
    private fun check(name: String) {
        rule.waitForIdle()
        System.getenv("SHOTS")?.let { save(File(it, "$name.png")) }
        val width = rule.activity.window.decorView.width
        for (root in rule.onAllNodes(isRoot()).fetchSemanticsNodes()) for (node in root.all()) {
            if (generateSequence(node) { it.parent }.any { SemanticsProperties.HorizontalScrollAxisRange in it.config }) continue
            val left = node.positionInRoot.x
            assertTrue("$name: ${node.config.getOrNull(SemanticsProperties.Text)} at $left, ${node.size} of $width", left >= -1f && left + node.size.width <= width + 1f)
        }
    }

    private fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }

    private fun save(file: File) = rule.runOnUiThread {
        val screen: View = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(screen.width, screen.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        screen.draw(canvas)
        ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView?.draw(canvas)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
