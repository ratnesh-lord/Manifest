package com.manifest.app.domain

import java.time.LocalDate
import java.time.LocalDateTime

/* Pure Kotlin: no Android imports, so it is unit-testable on any JVM. */

object Catalog {
    val areas = listOf(
        "Wealth and financial freedom", "Career and success", "Love and relationships", "Health and fitness",
        "Confidence and self-concept", "Happiness and peace", "Travel and lifestyle", "Spiritual growth",
    )
    val practices = listOf("Affirmations", "369 writing", "Scripting", "Gratitude", "Visualization", "Daily actions")
    val boardCategories = listOf("Dream lifestyle", "Wealth", "Career", "Love", "Health", "Travel", "Personal development")
    val affirmationCategories = listOf(
        "Money mindset", "Confidence", "Self-worth", "Career", "Love",
        "Health", "Discipline", "Abundance", "Success", "Inner peace",
    )
    val goalStates = listOf("Active", "In progress", "Achieved", "Paused")
    val moods = listOf("Calm", "Hopeful", "Joyful", "Focused", "Tired", "Anxious")

    val affirmations: List<Pair<String, String>> = listOf(
        "Money mindset" to "I make thoughtful choices with my money.",
        "Money mindset" to "I am learning to build financial security step by step.",
        "Confidence" to "I can feel nervous and still act with courage.",
        "Confidence" to "I speak with clarity and I am allowed to take up space.",
        "Self-worth" to "My worth is not measured by today's output.",
        "Self-worth" to "I treat myself with the respect I offer others.",
        "Career" to "I am building skills that open doors for me.",
        "Career" to "I show up prepared and ask for what I need.",
        "Love" to "I give and receive care with honesty.",
        "Love" to "I set boundaries that protect the connections I value.",
        "Health" to "I care for my body with patience and consistency.",
        "Health" to "Rest is part of how I grow stronger.",
        "Discipline" to "I keep small promises to myself.",
        "Discipline" to "I begin before I feel completely ready.",
        "Abundance" to "I notice the good that is already here.",
        "Abundance" to "I am open to opportunities and willing to work for them.",
        "Success" to "Every honest attempt teaches me something useful.",
        "Success" to "I define success in a way that feels true to me.",
        "Inner peace" to "I can let this moment be exactly as it is.",
        "Inner peace" to "I breathe, soften and return to what matters.",
    )

    val journalPrompts = listOf(
        "Describe an ordinary day in your ideal future.",
        "What would make you feel proud of yourself today?",
        "What are you grateful for right now?",
        "What action can you take today toward your desired future?",
        "Which belief about yourself are you ready to question?",
        "What did you handle well this week?",
    )

    val journalTemplates: List<Pair<String, String>> = listOf(
        "Ideal day" to "It is a morning in my ideal future. I wake up and...\n\nMy work feels...\n\nThe people around me...\n\nOne thing I did to get here was...",
        "Letter from future me" to "Dear present me,\n\nThe thing that mattered most was...\n\nKeep going with...",
        "Goal achieved" to "I have just reached my goal. I feel...\n\nThe hardest part was...\n\nWhat I do next is...",
    )

    val guidedSteps = listOf(
        "Where are you, in this future? Describe what you see.",
        "Who is with you, and how do you treat each other?",
        "What are you doing, and why does it matter to you?",
        "How does your body feel?",
        "What is one action you can take today to move toward this?",
    )

    val visualizations: List<Pair<String, List<String>>> = listOf(
        "Ideal future self" to listOf("Settle in and let your shoulders drop.", "Picture yourself one year from now, living by your values.", "Notice how this person stands, speaks and decides.", "Ask them what habit made the biggest difference.", "Choose one small thing you can do today."),
        "Financial freedom" to listOf("Breathe slowly and evenly.", "Imagine your essential costs covered and a cushion saved.", "Notice what you choose to do with your time.", "See yourself reviewing your money calmly.", "Name one financial step for this week."),
        "Career confidence" to listOf("Feel your feet on the ground.", "See yourself walking into an important meeting, prepared.", "Hear yourself explain your ideas clearly.", "Picture a hard question, and you pausing before you answer.", "Decide what you will practise next."),
        "Healthy relationships" to listOf("Let your breathing slow.", "Recall a moment when you felt truly heard.", "Imagine offering that same attention to someone.", "See yourself stating a need kindly and clearly.", "Choose one person to reach out to."),
        "Self-confidence" to listOf("Sit tall and breathe.", "Remember something difficult you have already done.", "Notice the strengths you used.", "Picture carrying those strengths into today.", "Say to yourself: I can try."),
        "Inner peace" to listOf("Close your eyes if that feels comfortable.", "Breathe in for four, and out for six.", "Picture a quiet place where nothing is asked of you.", "Let thoughts pass like clouds.", "Carry a little of this calm with you."),
    )

    /** Background gradients for vision boards, as ARGB pairs. */
    val boardBackgrounds: List<Pair<Long, Long>> = listOf(
        0xFF090A12 to 0xFF4B347B, 0xFF111629 to 0xFF090A12, 0xFF4B347B to 0xFFB7A4E8,
        0xFFF6F2EA to 0xFFE8DCC0, 0xFF0E2A33 to 0xFF090A12, 0xFF3A1F38 to 0xFF111629,
    )
    val textColors: List<Long> = listOf(0xFFF6F2EA, 0xFFD8B66A, 0xFFB7A4E8, 0xFF090A12, 0xFF4B347B)
}

object Rules {
    /** Consecutive days ending today, or ending yesterday if today has no activity yet. */
    fun streak(days: Set<Long>, today: Long): Int {
        var d = if (today in days) today else today - 1
        var n = 0
        while (d in days) { n++; d-- }
        return n
    }

    fun greeting(hour: Int, name: String): String {
        val part = when (hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }
        return if (name.isBlank()) part else "$part, ${name.trim()}"
    }

    private val messages = listOf(
        "Clarity grows from small honest steps.", "Picture it, then take one action toward it.",
        "You do not need a perfect day to make progress.", "What you practise, you strengthen.",
        "Be as patient with yourself as you are ambitious.", "Start where you are, with what you have.",
        "Notice one thing that is already going right.",
    )

    fun dailyMessage(day: Long): String = messages[Math.floorMod(day, messages.size.toLong()).toInt()]

    fun <T> dailyPick(items: List<T>, day: Long): T? =
        if (items.isEmpty()) null else items[Math.floorMod(day, items.size.toLong()).toInt()]

    fun fraction(done: Int, total: Int): Float = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)

    /** Next time a reminder should fire. weekday: 1 = Monday .. 7 = Sunday, or 0 for daily. */
    fun nextTrigger(now: LocalDateTime, minutesOfDay: Int, weekday: Int = 0): LocalDateTime {
        var t = now.toLocalDate().atStartOfDay().plusMinutes(minutesOfDay.toLong())
        while (!t.isAfter(now) || (weekday != 0 && t.dayOfWeek.value != weekday)) t = t.plusDays(1)
        return t
    }

    fun formatTime(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    fun formatDay(day: Long): String = LocalDate.ofEpochDay(day).let {
        "${it.dayOfMonth} ${it.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)} ${it.year}"
    }
}

/** Lightweight formatting: **bold**, *italic*, and "- " bullets. */
data class Span(val text: String, val bold: Boolean = false, val italic: Boolean = false)

object RichText {
    private val token = Regex("\\*\\*(.+?)\\*\\*|\\*(.+?)\\*")

    fun parse(source: String): List<Span> {
        val text = source.lines().joinToString("\n") { if (it.startsWith("- ")) "• " + it.drop(2) else it }
        val out = mutableListOf<Span>()
        var last = 0
        for (m in token.findAll(text)) {
            if (m.range.first > last) out += Span(text.substring(last, m.range.first))
            val bold = m.groups[1]
            out += if (bold != null) Span(bold.value, bold = true) else Span(m.groupValues[2], italic = true)
            last = m.range.last + 1
        }
        if (last < text.length) out += Span(text.substring(last))
        return out
    }
}

data class GoalSummary(val title: String, val progress: Int, val state: String)

/** Offline, rule-based coach. Used when no backend is configured or the request fails. */
object LocalCoach {
    private data class Topic(val keys: List<String>, val name: String, val questions: List<String>, val lines: List<String>, val steps: List<String>)

    private val topics = listOf(
        Topic(listOf("money", "financ", "wealth", "rich", "debt", "income"), "financial independence",
            listOf("What monthly amount would cover the life you mean?", "What do you currently save or owe?"),
            listOf("I look at my money honestly and calmly.", "I am building security one decision at a time."),
            listOf("Write down last month's spending.", "Choose one amount to set aside this week.", "Pick one skill or option that could raise your income.")),
        Topic(listOf("career", "job", "work", "business", "promotion"), "your career",
            listOf("Which role or kind of work are you aiming for?", "What is the biggest gap between you and it today?"),
            listOf("I am building skills that open doors.", "I can ask clearly for opportunities."),
            listOf("Read three descriptions of the role and list the shared skills.", "Spend 30 minutes on the weakest one.", "Ask one person in that field a question.")),
        Topic(listOf("love", "relationship", "partner", "friend", "dating"), "your relationships",
            listOf("What does a healthy connection look like to you?", "What can you offer, and what do you need?"),
            listOf("I offer care and I am allowed to ask for it.", "I choose connections where respect goes both ways."),
            listOf("Message someone you value.", "Write down two boundaries that matter.", "Join one activity where you can meet people.")),
        Topic(listOf("health", "fit", "weight", "sleep", "exercise"), "your wellbeing",
            listOf("How do you want to feel day to day?", "What has been realistic for you before?"),
            listOf("I care for my body with patience.", "I value consistency over intensity."),
            listOf("Take a short walk on three days.", "Set a regular wind-down time.", "For medical concerns, speak with a clinician.")),
        Topic(listOf("confiden", "doubt", "afraid", "fear", "not good enough", "anxious"), "your confidence",
            listOf("What exactly is the doubt saying?", "What evidence do you have against it?"),
            listOf("I can be unsure and still act.", "I am allowed to learn in public."),
            listOf("Write down three hard things you have already done.", "Do one slightly uncomfortable thing today.", "Speak to yourself as you would to a friend.")),
    )

    private val crisis = listOf("suicide", "kill myself", "end my life", "self harm", "self-harm", "hurt myself", "want to die")

    fun reply(message: String, goals: List<GoalSummary> = emptyList()): String {
        val m = message.lowercase()
        if (crisis.any { it in m }) {
            return "I am really glad you said this. You deserve support from a person right now. If you might act on these thoughts, call your local emergency number. In India you can call Tele-MANAS on 14416. Please also tell someone you trust that you need them with you."
        }
        if (listOf("progress", "review", "reflect", "week").any { it in m }) {
            if (goals.isEmpty()) return "You have no goals saved yet. Tell me one thing you want, and we will make it concrete."
            val list = goals.joinToString("\n") { "• ${it.title}: ${it.progress}% (${it.state})" }
            return "Here is where you are:\n$list\n\nWhat moved forward this week? What got in the way? What is the smallest next step for one of these?"
        }
        val t = topics.firstOrNull { topic -> topic.keys.any { it in m } }
        if (t == null) {
            return "Let's make this clearer.\n• What would be different in an ordinary day if you had it?\n• Why does it matter to you?\n• What could you do about it this week?\n\nA journal prompt: \"Describe the first moment you would know it was working.\""
        }
        return buildString {
            append("Let's define ${t.name} in your own terms.\n\n")
            t.questions.forEach { append("$it\n") }
            append("\nAffirmations\n")
            t.lines.forEach { append("• $it\n") }
            append("\nSteps for this week\n")
            t.steps.forEach { append("– $it\n") }
            append("\nVisualize: see yourself completing the first step, including one obstacle and how you handle it.")
            append("\n\nThese support your effort. They cannot guarantee an outcome.")
        }
    }

    fun affirmationsIn(reply: String): List<String> =
        reply.lines().map { it.trim() }.filter { it.startsWith("• I ") }.map { it.removePrefix("• ") }
}
