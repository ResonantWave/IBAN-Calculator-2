package com.ionicbyte.ibancalculator

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class CalculatorTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun tap(text: String) = ui.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()
    private fun input(text: String) = ui.onNodeWithTag("input").performTextReplacement(text)

    @Test fun spanishAccount() {
        input("21000418450200051332")
        tap(ui.activity.getString(R.string.calculate))
        ui.onNodeWithText("ES91 2100 0418 4502 0005 1332").assertExists()
        tap(ui.activity.getString(R.string.mask))
        ui.onNodeWithText("ES91 2100 0418 4502 0005 1332").assertDoesNotExist()
        tap(ui.activity.getString(R.string.show))
        tap(ui.activity.getString(R.string.restart))
        ui.onNodeWithText(ui.activity.getString(R.string.result)).assertDoesNotExist()
    }

    @Test fun countrySearch() {
        ui.onNodeWithTag("country").performClick()
        ui.onNodeWithTag("search").performTextReplacement("gb")
        ui.onNodeWithTag("country-GB").performClick()
        input("nwbk 601613 31926819")
        tap(ui.activity.getString(R.string.calculate))
        ui.onNodeWithText("GB29 NWBK 6016 1331 9268 19").assertExists()
    }

    @Test fun validation() {
        ui.onNodeWithText(ui.activity.getString(R.string.check)).performClick()
        input("fr14 2004 1010 0505 0001 3m02 606")
        ui.onNodeWithText(ui.activity.getString(R.string.valid)).assertExists()
        input("fr15 2004 1010 0505 0001 3m02 606")
        ui.onNodeWithText(ui.activity.getString(R.string.valid)).assertDoesNotExist()
        ui.onNodeWithText(ui.activity.getString(R.string.guide)).performClick()
        ui.onNodeWithText(ui.activity.getString(R.string.privacy)).performScrollTo().assertIsDisplayed()
    }
}




