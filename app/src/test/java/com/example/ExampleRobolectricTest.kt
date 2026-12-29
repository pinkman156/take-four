package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Take Four`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Take Four", context.getString(R.string.app_name))
    }

    @Test
    fun `initial setlist renders and navigates across all five tabs`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SETLIST").assertIsDisplayed()
        composeTestRule.onNodeWithText("Low Sun").assertIsDisplayed()

        // Navigate across Tuner -> Click -> Record -> Riffs -> Songs
        composeTestRule.onNodeWithTag("nav_tab_tuner").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("TUNER").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_click").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("CLICK").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_record").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("RECORD").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_riffs").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("RIFFS").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_songs").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SETLIST").assertIsDisplayed()
    }

    @Test
    fun `appearance sheet opens from wordmark and switches edition`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("appearance_wordmark_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("APPEARANCE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edition_option_encore").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("appearance_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SETLIST").assertIsDisplayed()
    }
}
