package com.vessel.app.data

import java.util.Calendar
import java.util.Locale

/**
 * Local zero-AI natural-language time extractor for quick voice & text tasks.
 * Examples:
 * - "Hey at 2:30 call the clinic" -> Title: "Call the clinic", Time: 2:30 PM
 * - "In 20 minutes do 5 pull-ups" -> Title: "Do 5 pull-ups", Time: +20m
 * - "Tomorrow at 9am finish outline" -> Title: "Finish outline", Time: Tomorrow 9:00 AM
 * - "Tonight at 8 clear desk" -> Title: "Clear desk", Time: 8:00 PM
 */
object NaturalTaskParser {

    private val relRegex = Regex(
        "\\bin\\s+(\\d{1,3})\\s*(m|min|mins|minute|minutes|h|hr|hrs|hour|hours)\\b",
        RegexOption.IGNORE_CASE
    )
    private val absAmPmRegex = Regex(
        "(?:\\bat\\s+)?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)\\b",
        RegexOption.IGNORE_CASE
    )
    private val absAtOnlyRegex = Regex(
        "\\bat\\s+(\\d{1,2})(?::(\\d{2}))?\\b",
        RegexOption.IGNORE_CASE
    )
    private val fillerPrefixRegex = Regex(
        "^(hey|hi|ok|okay|um|uh|so|please|remind me to|remind me|i want to|i need to|i gotta|gotta|have to|let me)\\b[\\s,:-]*",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawInput: String, fallbackTimeSpec: String = "in 30m"): NaturalParsePreview {
        val original = rawInput.trim()
        if (original.isEmpty()) {
            val (m, d) = GeminiParser.parseTimeSpec(fallbackTimeSpec)
            return NaturalParsePreview("", d, m, detectedTime = false)
        }

        var working = original
        var detectedMillis: Long? = null
        var detectedLabel: String? = null

        val isTomorrow = Regex("\\btomorrow\\b", RegexOption.IGNORE_CASE).containsMatchIn(working)
        val isTonight = Regex("\\btonight\\b", RegexOption.IGNORE_CASE).containsMatchIn(working)
        val isMorning = Regex("\\b(this\\s+)?morning\\b", RegexOption.IGNORE_CASE).containsMatchIn(working)
        val isAfternoon = Regex("\\b(this\\s+)?afternoon\\b", RegexOption.IGNORE_CASE).containsMatchIn(working)
        val isEvening = Regex("\\b(this\\s+)?evening\\b", RegexOption.IGNORE_CASE).containsMatchIn(working)

        // 1) Relative time: "in 20 minutes", "in 2 hours"
        val relMatch = relRegex.find(working)
        if (relMatch != null) {
            val amount = relMatch.groupValues[1].toIntOrNull() ?: 15
            val unit = relMatch.groupValues[2].lowercase(Locale.US)
            val cal = Calendar.getInstance().apply {
                if (unit.startsWith("h")) add(Calendar.HOUR_OF_DAY, amount) else add(Calendar.MINUTE, amount)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            detectedMillis = cal.timeInMillis
            detectedLabel = GeminiParser.formatTime(cal.timeInMillis)
            working = working.removeRange(relMatch.range)
        }

        // 2) Absolute time with AM/PM: "2:30 pm", "at 9am"
        if (detectedMillis == null) {
            val m1 = absAmPmRegex.find(working)
            if (m1 != null) {
                var hour = m1.groupValues[1].toIntOrNull() ?: 9
                val minute = (m1.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
                val ap = m1.groupValues[3].lowercase(Locale.US)
                if (ap == "pm" && hour < 12) hour += 12
                if (ap == "am" && hour == 12) hour = 0
                val (ms, lbl) = buildCalendar(hour.coerceIn(0, 23), minute, isTomorrow)
                detectedMillis = ms
                detectedLabel = lbl
                working = working.removeRange(m1.range)
            }
        }

        // 3) Absolute time with "at": "at 2:30", "at 8"
        if (detectedMillis == null) {
            val m2 = absAtOnlyRegex.find(working)
            if (m2 != null) {
                var hour = m2.groupValues[1].toIntOrNull() ?: 9
                val minute = (m2.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
                val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                hour = when {
                    isTonight || isEvening -> if (hour in 1..11) hour + 12 else hour
                    isMorning -> if (hour == 12) 0 else hour
                    isAfternoon -> if (hour in 1..11) hour + 12 else hour
                    // Smart next-occurrence inference when AM/PM omitted
                    hour in 1..11 -> {
                        val pmHour = hour + 12
                        val amCal = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, hour)
                            set(Calendar.MINUTE, minute)
                        }
                        if (!isTomorrow && amCal.timeInMillis <= System.currentTimeMillis() + 60_000L && pmHour >= nowHour) {
                            pmHour
                        } else if (hour in 1..6 && !isMorning) {
                            pmHour
                        } else {
                            hour
                        }
                    }
                    else -> hour
                }
                val (ms, lbl) = buildCalendar(hour.coerceIn(0, 23), minute, isTomorrow)
                detectedMillis = ms
                detectedLabel = lbl
                working = working.removeRange(m2.range)
            }
        }

        // 4) Named day-parts if no clock time spoken: "tomorrow", "tonight", "this evening"
        if (detectedMillis == null) {
            when {
                isTomorrow && isMorning -> {
                    val (ms, lbl) = buildCalendar(8, 30, forceTomorrow = true)
                    detectedMillis = ms; detectedLabel = lbl
                }
                isTomorrow -> {
                    val (ms, lbl) = buildCalendar(9, 0, forceTomorrow = true)
                    detectedMillis = ms; detectedLabel = lbl
                }
                isTonight || isEvening -> {
                    val (ms, lbl) = buildCalendar(20, 0, forceTomorrow = false)
                    detectedMillis = ms; detectedLabel = lbl
                }
                isAfternoon -> {
                    val (ms, lbl) = buildCalendar(14, 30, forceTomorrow = false)
                    detectedMillis = ms; detectedLabel = lbl
                }
            }
        }

        // Clean day-part tokens and speech filler words
        if (detectedMillis != null) {
            working = working
                .replace(Regex("\\b(tomorrow|tonight|today|this\\s+morning|this\\s+afternoon|this\\s+evening)\\b", RegexOption.IGNORE_CASE), "")
        }
        repeat(3) {
            working = fillerPrefixRegex.replace(working.trim(), "")
        }
        working = working
            .replace(Regex("\\s{2,}"), " ")
            .trim(' ', ',', '-', '.', ':')

        val cleanedTitle = if (working.isNotEmpty()) {
            working.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        } else {
            original
        }

        return if (detectedMillis != null && detectedLabel != null) {
            NaturalParsePreview(
                cleanedTitle = cleanedTitle,
                displayTime = detectedLabel,
                scheduledMillis = detectedMillis,
                detectedTime = true
            )
        } else {
            val (ms, lbl) = GeminiParser.parseTimeSpec(fallbackTimeSpec)
            NaturalParsePreview(
                cleanedTitle = cleanedTitle,
                displayTime = lbl,
                scheduledMillis = ms,
                detectedTime = false
            )
        }
    }

    private fun buildCalendar(hour: Int, minute: Int, forceTomorrow: Boolean): Pair<Long, String> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceTomorrow || timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val todayCal = Calendar.getInstance()
        val isNextDay = cal.get(Calendar.DAY_OF_YEAR) != todayCal.get(Calendar.DAY_OF_YEAR) ||
            cal.get(Calendar.YEAR) != todayCal.get(Calendar.YEAR)
        val formatted = GeminiParser.formatTime(cal.timeInMillis)
        val label = if (isNextDay) "Tomorrow $formatted" else formatted
        return cal.timeInMillis to label
    }
}
