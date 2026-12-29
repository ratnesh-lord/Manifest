package com.manifest.app

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Walks the real app: onboarding, every screen, and a few saves. Expects a fresh install. */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private fun await(text: String) {
        try {
            app.waitUntil(15_000) { app.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("Never saw \"$text\"", e)
        }
    }

    private fun tap(text: String) {
        await(text)
        app.onAllNodesWithText(text).onLast().performClick()
        app.waitForIdle()
    }

    private fun scrollTap(text: String) {
        app.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        tap(text)
    }

    private fun type(label: String, value: String) {
        app.onNode(hasSetTextAction() and hasText(label)).performTextInput(value)
    }

    private fun back() {
        app.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        app.waitForIdle()
    }

    private fun shot(name: String) {
        app.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = instrumentation.targetContext.getExternalFilesDir(null)
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun walkThroughApp() {
        await("Begin"); shot("01-welcome")
        tap("Begin")
        repeat(4) { tap("Continue") }
        tap("Create my dashboard")
        await("TODAY'S INTENTION"); shot("02-home")

        tap("Vision"); tap("New vision board")
        type("Title", "Test board")
        tap("Create")
        tap("Text"); type("Words for your board", "I am building this"); tap("Save")
        await("I am building this"); shot("03-board")
        app.onNodeWithContentDescription("Export image").performClick()
        back()
        await("Test board")

        tap("Create"); shot("04-create")
        val screens = listOf(
            "AI coach" to "Coach", "Goals" to "New goal", "Affirmations" to "PLAYER", "369 practice" to "YOUR WORDS",
            "Scripting" to "New entry", "Gratitude" to "I am grateful for…", "Visualization" to "Inner peace", "Habits" to "Add habit",
        )
        screens.forEachIndexed { i, (card, expected) ->
            scrollTap(card)
            await(expected); shot("05-screen-$i")
            back()
            await("Create")
        }

        scrollTap("Goals"); tap("New goal"); type("What do you want?", "Run five kilometres"); tap("Save")
        await("Your goal"); shot("06-goal")
        back(); back()

        tap("Journal"); tap("New entry")
        app.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Title"))
        type("Title", "First entry")
        app.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Save entry"))
        tap("Save entry")
        app.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("First entry"))
        shot("07-journal")

        tap("Profile"); await("YOU"); shot("08-profile")
        app.activityRule.scenario.recreate()
        await("YOU")
    }
}
