package com.lexicurio.app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.test.hasSetTextAction
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.lexicurio.app.game.WordBank
import com.lexicurio.app.games.PlayGamesManager
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders each screen to android/screenshots/ so the layout can be checked without a device.
 * Uses a plain Application so no ads, billing or Play Games connections are made.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        WordBank.load(app)
        PlayGamesManager.initialize(app)
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val dir = File("../screenshots").apply { mkdirs() }
        // Draw the window in software; captureToImage's PixelCopy path stalls under Robolectric.
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(android.graphics.Canvas(bitmap)) }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun playFlow() {
        compose.setContent { LexicurioTheme { RootScreen() } }
        shot("01-intro")
        compose.onNodeWithText("Start today’s seven").performClick()
        shot("02-round")
        val word = WordBank.entries.first { compose.onAllNodes(androidx.compose.ui.test.hasText(it.word)).fetchSemanticsNodes().isNotEmpty() }
        val rare = word.rarest(8).last().first
        compose.onNode(hasSetTextAction()).performTextInput(rare)
        compose.onNodeWithText("Lock it in").performClick()
        shot("03-result")
    }

    @Test fun otherTabs() {
        compose.setContent { LexicurioTheme { RootScreen() } }
        compose.onNodeWithText("Leaderboard").performClick()
        shot("05-leaderboard")
        compose.onNodeWithText("Medals").performClick()
        shot("06-medals")
        compose.onNodeWithText("Settings").performClick()
        shot("07-settings")
    }
}
