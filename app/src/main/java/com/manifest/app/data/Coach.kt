package com.manifest.app.data

import com.manifest.app.domain.GoalSummary
import com.manifest.app.domain.LocalCoach
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class CoachReply(val text: String, val notice: String? = null)

interface CoachService {
    suspend fun reply(history: List<CoachMessage>, message: String, goals: List<GoalSummary>): CoachReply
}

const val DAILY_AI_LIMIT = 30

/** Uses your backend when enabled, and the offline coach otherwise. No API key lives in the app. */
@Singleton
class DefaultCoachService @Inject constructor(private val settings: SettingsRepository) : CoachService {
    override suspend fun reply(history: List<CoachMessage>, message: String, goals: List<GoalSummary>): CoachReply {
        val s = settings.settings.first()
        val local = LocalCoach.reply(message, goals)
        // Crisis messages are always answered on the device with human help lines.
        if ("14416" in local) return CoachReply(local)
        if (!s.remoteCoach || !s.coachUrl.startsWith("https://")) return CoachReply(local, "Offline coach")
        val used = if (s.coachDay == today()) s.coachCount else 0
        if (used >= DAILY_AI_LIMIT) return CoachReply(local, "Daily AI limit reached. Offline coach used.")
        return try {
            val text = request(s.coachUrl, history, message, goals)
            settings.change { it.copy(coachDay = today(), coachCount = used + 1) }
            CoachReply(text)
        } catch (e: java.io.IOException) {
            CoachReply(local, "Could not reach the AI service. Offline coach used.")
        } catch (e: org.json.JSONException) {
            CoachReply(local, "The AI service sent an unreadable reply. Offline coach used.")
        }
    }

    private suspend fun request(url: String, history: List<CoachMessage>, message: String, goals: List<GoalSummary>): String =
        withContext(Dispatchers.IO) {
            val messages = JSONArray()
            history.takeLast(10).forEach {
                messages.put(JSONObject().put("role", if (it.fromUser) "user" else "coach").put("text", it.text.take(2000)))
            }
            messages.put(JSONObject().put("role", "user").put("text", message.take(2000)))
            val context = goals.take(10).joinToString("\n") { "${it.title}: ${it.progress}% ${it.state}" }
            val body = JSONObject().put("messages", messages).put("context", context).toString()
            val connection = URL(url.trimEnd('/') + "/coach").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 45_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
                if (connection.responseCode != 200) throw java.io.IOException("HTTP ${connection.responseCode}")
                JSONObject(connection.inputStream.bufferedReader().readText()).getString("reply")
            } finally {
                connection.disconnect()
            }
        }
}
