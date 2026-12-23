package com.ionicbyte.ibancalculator

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

class GalleryTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    // Opt-in captures on the test device. Only use published SWIFT examples.
    @Test fun gallery() {
        val locale = InstrumentationRegistry.getArguments().getString("gallery") ?: return
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun tap(id: Int) = ui.onNode(hasText(ui.activity.getString(id)) and hasClickAction()).performClick()
        fun shot(name: String) {
            ui.waitForIdle()
            Thread.sleep(800)
            val bmp = automation.takeScreenshot()
            java.io.File(ui.activity.filesDir, "$locale-$name.png").outputStream().use {
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            bmp.recycle()
        }
        ui.runOnUiThread { ui.activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
        ui.onNodeWithTag("input").performTextReplacement("21000418450200051332")
        tap(R.string.calculate)
        shot("1")
        ui.onNodeWithText(ui.activity.getString(R.string.account)).performScrollTo()
        shot("2")
        ui.onNodeWithText(ui.activity.getString(R.string.check)).performScrollTo().performClick()
        ui.onNodeWithTag("input").performTextReplacement("GB29NWBK60161331926819")
        shot("3")
        tap(R.string.guide)
        shot("4")
    }
}


