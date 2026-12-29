package com.manifest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class LogicTest {
    @Test fun streakCountsBackFromToday() = assertEquals(3, Rules.streak(setOf(8, 9, 10), 10))

    @Test fun streakSurvivesUntilTodayIsOver() = assertEquals(2, Rules.streak(setOf(8, 9), 10))

    @Test fun streakBreaksOnGap() = assertEquals(0, Rules.streak(setOf(7, 8), 10))

    @Test fun greetingUsesTimeAndName() {
        assertEquals("Good morning, Asha", Rules.greeting(8, " Asha "))
        assertEquals("Good evening", Rules.greeting(2, ""))
    }

    @Test fun reminderLaterTodayOrTomorrow() {
        val now = LocalDateTime.of(2026, 12, 29, 15, 0)
        assertEquals(LocalDateTime.of(2026, 12, 29, 16, 0), Rules.nextTrigger(now, 16 * 60))
        assertEquals(LocalDateTime.of(2026, 12, 30, 15, 0), Rules.nextTrigger(now, 15 * 60))
    }

    @Test fun weeklyReminderCrossesYear() {
        // 29 Dec 2026 is a Tuesday; the next Sunday is 3 Jan 2027.
        val now = LocalDateTime.of(2026, 12, 29, 15, 0)
        assertEquals(LocalDateTime.of(2027, 1, 3, 18, 0), Rules.nextTrigger(now, 18 * 60, 7))
    }

    @Test fun fractionIsBounded() {
        assertEquals(0f, Rules.fraction(1, 0), 0f)
        assertEquals(1f, Rules.fraction(5, 3), 0f)
    }

    @Test fun richTextParsesBoldItalicAndBullets() {
        val spans = RichText.parse("- **bold** and *soft*")
        assertEquals("• bold and soft", spans.joinToString("") { it.text })
        assertTrue(spans.any { it.bold && it.text == "bold" })
        assertTrue(spans.any { it.italic && it.text == "soft" })
    }

    @Test fun coachHelpsWithMoneyWithoutPromising() {
        val r = LocalCoach.reply("I want to become financially independent")
        assertTrue("cannot guarantee" in r)
        assertEquals(2, LocalCoach.affirmationsIn(r).size)
    }

    @Test fun coachRedirectsCrisisToHumanHelp() {
        val r = LocalCoach.reply("I want to die")
        assertTrue("14416" in r)
        assertTrue(LocalCoach.affirmationsIn(r).isEmpty())
    }

    @Test fun coachReviewsGoals() =
        assertTrue("Run 5k: 40%" in LocalCoach.reply("review my progress", listOf(GoalSummary("Run 5k", 40, "Active"))))

    @Test fun formatting() {
        assertEquals("07:05", Rules.formatTime(425))
        assertEquals("1 Jan 1970", Rules.formatDay(0))
    }
}
