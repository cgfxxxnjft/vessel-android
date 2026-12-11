package com.vessel.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

object GeminiParser {

    private val tagRegex = Regex(
        "^(BOSS|QUEST|ANCHOR|REPLACE_ANCHORS|PROMISE|REPLACE_PROMISES|VAULT|BELIEF|RECEIPT|DELETE)\\s*\\|",
        RegexOption.IGNORE_CASE
    )

    fun looksLikeImportBlock(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        return text.lines().any { cleanLine(it).let { line -> tagRegex.containsMatchIn(line) } }
    }

    fun parse(rawText: String): ParsedImportResult {
        val tasks = mutableListOf<VesselTask>()
        val anchors = mutableListOf<ConsciousnessAnchor>()
        val promises = mutableListOf<MicroPromise>()
        val vault = mutableListOf<VaultItem>()
        val receipts = mutableListOf<BeliefReceipt>()
        val deleteKeywords = mutableListOf<String>()
        var replaceAnchors = false
        var replacePromises = false
        var updatedBelief: String? = null

        rawText.lines().forEach { rawLine ->
            val line = cleanLine(rawLine)
            if (line.isBlank() || !line.contains("|")) return@forEach

            val parts = line.split("|").map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size < 2) return@forEach

            when (parts[0].uppercase(Locale.US)) {
                "BOSS" -> {
                    val hasTime = parts.size >= 3
                    val timeRaw = if (hasTime) parts[1] else "in 45m"
                    val title = if (hasTime) parts.drop(2).joinToString(" | ") else parts[1]
                    val (millis, display) = parseTimeSpec(timeRaw)
                    tasks.add(
                        VesselTask(
                            id = "t_${UUID.randomUUID().toString().take(8)}",
                            title = title,
                            type = "boss",
                            displayTime = display,
                            scheduledMillis = millis,
                            xp = 120,
                            alertStyle = "strong"
                        )
                    )
                }

                "QUEST" -> {
                    val hasTime = parts.size >= 3
                    val timeRaw = if (hasTime) parts[1] else "in 30m"
                    val title = if (hasTime) parts.drop(2).joinToString(" | ") else parts[1]
                    val (millis, display) = parseTimeSpec(timeRaw)
                    tasks.add(
                        VesselTask(
                            id = "t_${UUID.randomUUID().toString().take(8)}",
                            title = title,
                            type = "quest",
                            displayTime = display,
                            scheduledMillis = millis,
                            xp = 40,
                            alertStyle = "strong"
                        )
                    )
                }

                "REPLACE_ANCHORS" -> {
                    replaceAnchors = true
                    if (parts.size >= 3) {
                        val (hour, minute, display) = parseHourMinute(parts[1])
                        anchors.add(makeAnchor(hour, minute, display, parts.drop(2).joinToString(" | ")))
                    }
                }

                "ANCHOR" -> {
                    val hasTime = parts.size >= 3
                    val timeRaw = if (hasTime) parts[1] else "7:30 AM"
                    val prompt = if (hasTime) parts.drop(2).joinToString(" | ") else parts[1]
                    val (hour, minute, display) = parseHourMinute(timeRaw)
                    anchors.add(makeAnchor(hour, minute, display, prompt))
                }

                "REPLACE_PROMISES" -> {
                    replacePromises = true
                    if (parts.size >= 2) {
                        val title = parts[1]
                        val fb = if (parts.size >= 3) parts.drop(2).joinToString(" | ").removePrefix("Fallback:").trim()
                        else "Do 20% version on hard days — zero zero-days"
                        promises.add(MicroPromise("p_${UUID.randomUUID().toString().take(8)}", title, fb))
                    }
                }

                "PROMISE" -> {
                    val title = parts[1]
                    val fallback = if (parts.size >= 3) {
                        parts.drop(2).joinToString(" | ").removePrefix("Fallback:").removePrefix("fallback:").trim()
                    } else {
                        "Shrink by 50% on hard days — zero zero-days"
                    }
                    promises.add(
                        MicroPromise(
                            id = "p_${UUID.randomUUID().toString().take(8)}",
                            title = title,
                            fallback = fallback
                        )
                    )
                }

                "VAULT" -> {
                    vault.add(VaultItem("v_${UUID.randomUUID().toString().take(8)}", parts.drop(1).joinToString(" | ")))
                }

                "BELIEF" -> {
                    updatedBelief = parts.drop(1).joinToString(" | ")
                }

                "RECEIPT" -> {
                    receipts.add(
                        BeliefReceipt(
                            id = "r_${UUID.randomUUID().toString().take(8)}",
                            text = parts.drop(1).joinToString(" | "),
                            dateKey = VesselStore.todayKey(),
                            timeLabel = formatTime(System.currentTimeMillis())
                        )
                    )
                }

                "DELETE" -> {
                    deleteKeywords.add(parts.drop(1).joinToString(" | "))
                }
            }
        }

        return ParsedImportResult(
            tasks = tasks,
            anchors = anchors,
            replaceAnchors = replaceAnchors,
            promises = promises,
            replacePromises = replacePromises,
            vault = vault,
            updatedBelief = updatedBelief,
            receipts = receipts,
            deleteTaskKeywords = deleteKeywords
        )
    }

    private fun makeAnchor(hour: Int, minute: Int, display: String, prompt: String): ConsciousnessAnchor {
        val label = when {
            hour < 11 -> "Morning Calm Anchor"
            hour < 17 -> "Midday Restriction Pause"
            else -> "Evening Presence Anchor"
        }
        return ConsciousnessAnchor(
            id = "a_${UUID.randomUUID().toString().take(8)}",
            label = label,
            hour = hour,
            minute = minute,
            displayTime = display,
            prompt = prompt,
            tradition = "Gemini · Custom",
            alertStyle = "gentle",
            enabled = true
        )
    }

    private fun cleanLine(raw: String): String {
        var s = raw.trim()
        if (s.startsWith("```")) return ""
        s = s.replace(Regex("^[-*•]+\\s*"), "")
        s = s.replace(Regex("^\\d+[.)]\\s*"), "")
        s = s.replace("**", "").replace("__", "").replace("`", "")
        return s.trim()
    }

    fun parseTimeSpec(spec: String): Pair<Long, String> {
        val clean = spec.trim().lowercase(Locale.US)
        val now = Calendar.getInstance()

        val relMin = Regex("(?:in\\s+|\\+)(\\d+)\\s*(m|min|mins|minute|minutes)").find(clean)
        if (relMin != null) {
            val mins = relMin.groupValues[1].toIntOrNull() ?: 15
            now.add(Calendar.MINUTE, mins)
            now.set(Calendar.SECOND, 0)
            return now.timeInMillis to formatTime(now.timeInMillis)
        }

        val relHr = Regex("(?:in\\s+|\\+)(\\d+)\\s*(h|hr|hrs|hour|hours)").find(clean)
        if (relHr != null) {
            val hrs = relHr.groupValues[1].toIntOrNull() ?: 1
            now.add(Calendar.HOUR_OF_DAY, hrs)
            now.set(Calendar.SECOND, 0)
            return now.timeInMillis to formatTime(now.timeInMillis)
        }

        val isTomorrow = clean.contains("tomorrow")
        val timePart = clean.replace("tomorrow", "").replace("today", "").trim()

        val (hour, minute, _) = parseHourMinute(timePart, fallbackPlusMinutes = 30)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (isTomorrow || timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val label = if (isTomorrow) "Tomorrow ${formatTime(cal.timeInMillis)}" else formatTime(cal.timeInMillis)
        return cal.timeInMillis to label
    }

    fun parseHourMinute(raw: String, fallbackPlusMinutes: Int = 0): Triple<Int, Int, String> {
        val s = raw.trim().lowercase(Locale.US)
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(s)
        if (match != null) {
            var h = match.groupValues[1].toIntOrNull() ?: 9
            val m = (match.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
            val ampm = match.groupValues[3]
            if (ampm == "pm" && h < 12) h += 12
            if (ampm == "am" && h == 12) h = 0
            h = h.coerceIn(0, 23)
            return Triple(h, m, formatHourMinute(h, m))
        }

        return when {
            s.contains("morning") -> Triple(7, 30, "7:30 AM")
            s.contains("noon") || s.contains("midday") -> Triple(12, 30, "12:30 PM")
            s.contains("afternoon") -> Triple(15, 0, "3:00 PM")
            s.contains("evening") || s.contains("tonight") -> Triple(20, 0, "8:00 PM")
            else -> {
                val cal = Calendar.getInstance().apply {
                    add(Calendar.MINUTE, if (fallbackPlusMinutes > 0) fallbackPlusMinutes else 60)
                }
                val h = cal.get(Calendar.HOUR_OF_DAY)
                val m = cal.get(Calendar.MINUTE)
                Triple(h, m, formatHourMinute(h, m))
            }
        }
    }

    fun formatTime(millis: Long): String {
        val sdf = SimpleDateFormat("h:mm a", Locale.US)
        return sdf.format(millis)
    }

    fun formatHourMinute(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
    }
}
