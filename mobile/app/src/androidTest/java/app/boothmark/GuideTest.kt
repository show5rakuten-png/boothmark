package app.boothmark

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class GuideTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun tap(s:String)=ui.onNodeWithText(s,substring=true).performScrollTo().performClick()
    @Test fun guideVerifiesTwoOffersAndRejectsEdit(){
        tap("Try two sample quotes")
        ui.onNodeWithText("Signed, but above",substring=true).assertExists()
        tap("Compare a second quote")
        ui.onNodeWithText("125 SKR less").assertExists()
        tap("Change 750")
        ui.onNodeWithText("Edited quote rejected").assertExists()
        tap("Back to quote checker")
        ui.onNodeWithText("Check before you pay").assertExists()
    }
}
