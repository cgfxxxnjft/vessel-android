package com.vessel.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

object VesselStore {

    private const val FILE_NAME = "vessel_state.json"
    private val lock = Any()

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun dayKeyOffset(daysBack: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysBack) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun shortWeekdayHeader(): String = SimpleDateFormat("EEEE", Locale.US).format(Date())

    fun load(context: Context): VesselState = synchronized(lock) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) {
            val initial = createStarterState()
            saveInternal(file, initial)
            return initial
        }
        return try {
            val raw = file.readText()
            val state = fromJson(JSONObject(raw))
            refreshDailyPromises(state)
        } catch (_: Exception) {
            val fallback = createStarterState()
            saveInternal(file, fallback)
            fallback
        }
    }

    fun save(context: Context, state: VesselState) = synchronized(lock) {
        val file = File(context.filesDir, FILE_NAME)
        saveInternal(file, state)
    }

    fun update(context: Context, transform: (VesselState) -> VesselState): VesselState = synchronized(lock) {
        val current = load(context)
        val updated = transform(current)
        save(context, updated)
        updated
    }

    fun completeTask(state: VesselState, taskId: String, method: String = "done"): VesselState {
        val task = state.tasks.firstOrNull { it.id == taskId } ?: return state
        if (task.done) return state
        val now = System.currentTimeMillis()
        val today = todayKey()
        val timeLabel = GeminiParser.formatTime(now)

        val updatedTasks = state.tasks.map {
            if (it.id == taskId) {
                it.copy(
                    done = true,
                    completedAtMillis = now,
                    completedDate = today,
                    completionMethod = method
                )
            } else it
        }

        val entry = CompletionEntry(
            id = "c_${UUID.randomUUID().toString().take(8)}",
            taskId = task.id,
            title = task.title,
            category = task.type,
            method = method,
            dateKey = today,
            timeLabel = timeLabel,
            timestamp = now
        )

        val counts = state.stats.dailyCounts.toMutableMap()
        counts[today] = (counts[today] ?: 0) + 1

        val bumped = awardRewards(state, task.xp, 1)
        return bumped.copy(
            tasks = updatedTasks,
            completionLog = (listOf(entry) + state.completionLog).take(120),
            stats = state.stats.copy(
                completed = state.stats.completed + 1,
                lockIns = state.stats.lockIns + if (method == "lockin") 1 else 0,
                dailyCounts = counts
            )
        )
    }

    fun restoreTask(state: VesselState, taskId: String): VesselState {
        val target = state.tasks.firstOrNull { it.id == taskId } ?: return state
        if (!target.done) return state
        val counts = state.stats.dailyCounts.toMutableMap()
        val key = target.completedDate.ifBlank { todayKey() }
        val prev = counts[key] ?: 0
        if (prev > 0) counts[key] = prev - 1

        return state.copy(
            tasks = state.tasks.map {
                if (it.id == taskId) it.copy(done = false, completedAtMillis = 0L, completedDate = "", completionMethod = "") else it
            },
            completionLog = state.completionLog.filterNot { it.taskId == taskId && it.dateKey == key },
            stats = state.stats.copy(
                completed = (state.stats.completed - 1).coerceAtLeast(0),
                dailyCounts = counts
            )
        )
    }

    fun completePromise(state: VesselState, promiseId: String, mode: String): VesselState {
        val promise = state.promises.firstOrNull { it.id == promiseId } ?: return state
        val now = System.currentTimeMillis()
        val today = todayKey()
        val counts = state.stats.dailyCounts.toMutableMap()
        counts[today] = (counts[today] ?: 0) + 1

        val entry = CompletionEntry(
            id = "c_${UUID.randomUUID().toString().take(8)}",
            taskId = promise.id,
            title = if (mode == "fallback") "${promise.title} (Day-3 Save)" else promise.title,
            category = "promise",
            method = mode,
            dateKey = today,
            timeLabel = GeminiParser.formatTime(now),
            timestamp = now
        )

        val bumped = awardRewards(state, if (mode == "full") 30 else 15, 1)
        return bumped.copy(
            promises = state.promises.map {
                if (it.id == promiseId) {
                    it.copy(streak = it.streak + 1, lastStatus = mode, lastDoneDate = today)
                } else it
            },
            completionLog = (listOf(entry) + state.completionLog).take(120),
            stats = state.stats.copy(
                fallbacksUsed = state.stats.fallbacksUsed + if (mode == "fallback") 1 else 0,
                dailyCounts = counts
            )
        )
    }

    fun completeAnchor(state: VesselState, anchor: ConsciousnessAnchor): VesselState {
        val now = System.currentTimeMillis()
        val today = todayKey()
        val counts = state.stats.dailyCounts.toMutableMap()
        counts[today] = (counts[today] ?: 0) + 1

        val entry = CompletionEntry(
            id = "c_${UUID.randomUUID().toString().take(8)}",
            taskId = anchor.id,
            title = anchor.label,
            category = "anchor",
            method = "received",
            dateKey = today,
            timeLabel = GeminiParser.formatTime(now),
            timestamp = now
        )

        val bumped = awardRewards(state, 10, 0)
        return bumped.copy(
            lastMorningAnchorDate = if (anchor.hour < 11) today else state.lastMorningAnchorDate,
            completionLog = (listOf(entry) + state.completionLog).take(120),
            stats = state.stats.copy(
                anchorsReceived = state.stats.anchorsReceived + 1,
                dailyCounts = counts
            )
        )
    }

    fun awardRewards(state: VesselState, xpGain: Int, trustGain: Int): VesselState {
        var xp = state.xp + xpGain
        var level = state.level
        while (xp >= 100 + level * 50) {
            xp -= (100 + level * 50)
            level += 1
        }
        return state.copy(xp = xp, level = level, selfTrust = state.selfTrust + trustGain)
    }

    /**
     * Returns (doneToday, totalToday) combining active + today's completed tasks & daily promises.
     */
    fun todayTaskRatio(state: VesselState): Pair<Int, Int> {
        val today = todayKey()
        val doneTasksToday = state.tasks.count { it.done && it.completedDate == today }
        val activeTasks = state.tasks.count { !it.done }
        val donePromisesToday = state.promises.count { it.lastStatus != "pending" && it.lastDoneDate == today }
        val pendingPromises = state.promises.count { !(it.lastStatus != "pending" && it.lastDoneDate == today) }

        val done = doneTasksToday + donePromisesToday
        val total = (done + activeTasks + pendingPromises).coerceAtLeast(1)
        return done to total
    }

    /**
     * Returns 7-day Mon..Sun counts (label, count, isToday) for Horizon Energy Capsules & Lumen Wave.
     */
    fun weeklyCapsuleSeries(state: VesselState): List<Triple<String, Int, Boolean>> {
        val todayCal = Calendar.getInstance()
        val todayStr = todayKey()
        // Find Monday of current week
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            if (timeInMillis > todayCal.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, -7)
            }
        }
        val labels = listOf("M", "T", "W", "T", "F", "S", "S")
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return labels.mapIndexed { idx, lbl ->
            val d = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, idx) }
            val key = sdf.format(d.time)
            val count = state.stats.dailyCounts[key] ?: 0
            Triple(lbl, count, key == todayStr)
        }
    }

    fun weeklyDoneCount(state: VesselState): Int = weeklyCapsuleSeries(state).sumOf { it.second }

    fun buildWeeklyPulse(state: VesselState): String {
        val (dDone, dTotal) = todayTaskRatio(state)
        val wDone = weeklyDoneCount(state)
        val activeBoss = state.tasks.firstOrNull { it.type == "boss" && !it.done }
        val topExcuse = state.stats.excuses.entries.maxByOrNull { it.value }
        return buildString {
            appendLine("VESSEL WEEKLY PULSE (Local Zero-Hallucination Data):")
            appendLine("• Today: $dDone/$dTotal | This Week: $wDone/${state.weeklyGoal} | Self-Trust Score: ${state.selfTrust}")
            appendLine("• Quests Done: ${state.stats.completed} | 5-Min Lock-Ins: ${state.stats.lockIns} | Skips: ${state.stats.skipped}")
            appendLine("• Day-3 Fallbacks Saved: ${state.stats.fallbacksUsed} | Anchors: ${state.stats.anchorsReceived} | Scroll Resets: ${state.stats.scrollResets}")
            appendLine("• Active Belief: \"${state.activeBelief}\" (${state.beliefReceipts.size} receipts logged)")
            appendLine("• Top Resistance Blocker: ${if (topExcuse != null) "${topExcuse.key} (${topExcuse.value}x)" else "None logged yet"}")
            appendLine("• Active Boss Battle: ${activeBoss?.title ?: "Arena Cleared"}")
            append("Give me 1 sharp shadow insight and updated VESSEL sync lines (BOSS / QUEST / ANCHOR / PROMISE / BELIEF) for next week.")
        }
    }

    fun universalGeminiPrompt(): String = """
Talk through my day/goals with me, then output a clean VESSEL sync block (zero fluff, no long walls of text).
When ready to update my app, include a code block using these exact pipe-separated commands:
BOSS | <Time e.g. 2:30 PM> | <1-2 high-stakes tasks max>
QUEST | <Time e.g. 5:30 PM> | <5-minute micro-tasks>
ANCHOR | <Time e.g. 7:30 AM> | <Short 5-second calm / Kabbalah / Islamic presence anchor>
REPLACE_ANCHORS | <Time> | <Replaces old anchors with a fresh customized set>
PROMISE | <Small daily promise> | <Day-3 If-Then fallback>
BELIEF | <1 active identity belief to collect evidence for>
RECEIPT | <1 real win proving the belief today>
VAULT | <Big backlog item to keep hidden out of sight>
DELETE | <Keyword of any task to remove>

Here is what is on my mind:
""".trimIndent()

    private fun refreshDailyPromises(state: VesselState): VesselState {
        val today = todayKey()
        val updatedPromises = state.promises.map { p ->
            if (p.lastDoneDate != today && p.lastStatus != "pending") {
                p.copy(lastStatus = "pending")
            } else p
        }
        return state.copy(promises = updatedPromises)
    }

    private fun createStarterState(): VesselState {
        val in1Hr = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1); set(Calendar.SECOND, 0) }.timeInMillis
        val in2Hr = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 2); set(Calendar.SECOND, 0) }.timeInMillis
        val today = todayKey()

        return VesselState(
            xp = 0,
            level = 1,
            selfTrust = 1,
            weeklyGoal = 24,
            quietMode = false,
            morningFirstOpenEnabled = true,
            lastMorningAnchorDate = "",
            gemUrl = "",
            activeBelief = "When I give myself my word, it gets done.",
            tasks = listOf(
                VesselTask(
                    id = "t_starter_boss",
                    title = "Priority Focus — 5-minute start on top task",
                    type = "boss",
                    displayTime = GeminiParser.formatTime(in1Hr),
                    scheduledMillis = in1Hr,
                    xp = 120,
                    alertStyle = "strong"
                ),
                VesselTask(
                    id = "t_starter_quest",
                    title = "5-minute room & desk reset (stop at zero guilt-free)",
                    type = "quest",
                    displayTime = GeminiParser.formatTime(in2Hr),
                    scheduledMillis = in2Hr,
                    xp = 40,
                    alertStyle = "strong"
                )
            ),
            vault = listOf(
                VaultItem("v_saved", "Saved social folders — 10-min Lore Raid (hidden until chosen)"),
                VaultItem("v_edu", "Educational backlog & saved courses")
            ),
            promises = listOf(
                MicroPromise(
                    id = "p_pullups",
                    title = "5 Pull-Ups",
                    fallback = "Day-3 excuse hits → do just 2 pull-ups (zero zero-days)",
                    streak = 0
                ),
                MicroPromise(
                    id = "p_morning_prayer",
                    title = "Morning Prayer Presence Step",
                    fallback = "Alarm across room + 10s sincere intention before sleep",
                    streak = 0
                )
            ),
            anchors = listOf(
                ConsciousnessAnchor(
                    id = "a_morning_calm",
                    label = "Morning Calm & Intention",
                    hour = 7,
                    minute = 30,
                    displayTime = "7:30 AM",
                    prompt = "Slow down. You do not have to solve the whole day right now. Take one slow breath, set one calm intention, and choose presence over autopilot.",
                    tradition = "Morning · Presence",
                    alertStyle = "gentle",
                    enabled = true
                ),
                ConsciousnessAnchor(
                    id = "a_restriction",
                    label = "Midday Restriction Pause",
                    hour = 13,
                    minute = 30,
                    displayTime = "1:30 PM",
                    prompt = "Pause 3 seconds before reacting or grabbing a feed. Restriction expands your vessel and invites clarity.",
                    tradition = "Kabbalah · Restriction",
                    alertStyle = "gentle",
                    enabled = true
                ),
                ConsciousnessAnchor(
                    id = "a_meal",
                    label = "Pre-Meal Consciousness",
                    hour = 18,
                    minute = 30,
                    displayTime = "6:30 PM",
                    prompt = "Take a 3-second pause before eating — gratitude, intention, and full presence before the first bite.",
                    tradition = "Presence · Meal",
                    alertStyle = "gentle",
                    enabled = true
                )
            ),
            stats = VesselStats(dailyCounts = mapOf(today to 0))
        )
    }

    private fun saveInternal(file: File, state: VesselState) {
        val json = toJson(state).toString(2)
        val tmp = File(file.parentFile, "${FILE_NAME}.tmp")
        tmp.writeText(json)
        tmp.renameTo(file)
    }

    fun toJson(s: VesselState): JSONObject = JSONObject().apply {
        put("xp", s.xp)
        put("level", s.level)
        put("selfTrust", s.selfTrust)
        put("weeklyGoal", s.weeklyGoal)
        put("quietMode", s.quietMode)
        put("morningFirstOpenEnabled", s.morningFirstOpenEnabled)
        put("lastMorningAnchorDate", s.lastMorningAnchorDate)
        put("gemUrl", s.gemUrl)
        put("cloudSyncUrl", s.cloudSyncUrl)
        put("cloudSyncToken", s.cloudSyncToken)
        put("lastSyncLabel", s.lastSyncLabel)
        put("activeBelief", s.activeBelief)

        put("beliefReceipts", JSONArray().apply {
            s.beliefReceipts.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("text", r.text)
                    put("dateKey", r.dateKey)
                    put("timeLabel", r.timeLabel)
                })
            }
        })

        put("breakBoxItems", JSONArray().apply {
            s.breakBoxItems.forEach { put(it) }
        })

        put("tasks", JSONArray().apply {
            s.tasks.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("type", t.type)
                    put("displayTime", t.displayTime)
                    put("scheduledMillis", t.scheduledMillis)
                    put("xp", t.xp)
                    put("alertStyle", t.alertStyle)
                    put("skips", t.skips)
                    put("done", t.done)
                    put("completedAtMillis", t.completedAtMillis)
                    put("completedDate", t.completedDate)
                    put("completionMethod", t.completionMethod)
                })
            }
        })

        put("vault", JSONArray().apply {
            s.vault.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("title", v.title)
                })
            }
        })

        put("promises", JSONArray().apply {
            s.promises.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("fallback", p.fallback)
                    put("streak", p.streak)
                    put("lastStatus", p.lastStatus)
                    put("lastDoneDate", p.lastDoneDate)
                })
            }
        })

        put("anchors", JSONArray().apply {
            s.anchors.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("label", a.label)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("displayTime", a.displayTime)
                    put("prompt", a.prompt)
                    put("tradition", a.tradition)
                    put("alertStyle", a.alertStyle)
                    put("enabled", a.enabled)
                })
            }
        })

        put("completionLog", JSONArray().apply {
            s.completionLog.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("taskId", c.taskId)
                    put("title", c.title)
                    put("category", c.category)
                    put("method", c.method)
                    put("dateKey", c.dateKey)
                    put("timeLabel", c.timeLabel)
                    put("timestamp", c.timestamp)
                })
            }
        })

        put("stats", JSONObject().apply {
            put("completed", s.stats.completed)
            put("lockIns", s.stats.lockIns)
            put("fallbacksUsed", s.stats.fallbacksUsed)
            put("skipped", s.stats.skipped)
            put("anchorsReceived", s.stats.anchorsReceived)
            put("scrollResets", s.stats.scrollResets)
            put("excuses", JSONObject().apply { s.stats.excuses.forEach { (k, v) -> put(k, v) } })
            put("dailyCounts", JSONObject().apply { s.stats.dailyCounts.forEach { (k, v) -> put(k, v) } })
        })
    }

    fun fromJson(o: JSONObject): VesselState {
        val tasks = mutableListOf<VesselTask>()
        val tArr = o.optJSONArray("tasks") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val t = tArr.getJSONObject(i)
            tasks.add(
                VesselTask(
                    id = t.optString("id"),
                    title = t.optString("title"),
                    type = t.optString("type", "quest"),
                    displayTime = t.optString("displayTime", "Today"),
                    scheduledMillis = t.optLong("scheduledMillis", System.currentTimeMillis()),
                    xp = t.optInt("xp", 40),
                    alertStyle = t.optString("alertStyle", "strong"),
                    skips = t.optInt("skips", 0),
                    done = t.optBoolean("done", false),
                    completedAtMillis = t.optLong("completedAtMillis", 0L),
                    completedDate = t.optString("completedDate", ""),
                    completionMethod = t.optString("completionMethod", "")
                )
            )
        }

        val vault = mutableListOf<VaultItem>()
        val vArr = o.optJSONArray("vault") ?: JSONArray()
        for (i in 0 until vArr.length()) {
            val v = vArr.getJSONObject(i)
            vault.add(VaultItem(v.optString("id"), v.optString("title")))
        }

        val promises = mutableListOf<MicroPromise>()
        val pArr = o.optJSONArray("promises") ?: JSONArray()
        for (i in 0 until pArr.length()) {
            val p = pArr.getJSONObject(i)
            promises.add(
                MicroPromise(
                    id = p.optString("id"),
                    title = p.optString("title"),
                    fallback = p.optString("fallback", "Do 50% on hard days"),
                    streak = p.optInt("streak", 0),
                    lastStatus = p.optString("lastStatus", "pending"),
                    lastDoneDate = p.optString("lastDoneDate", "")
                )
            )
        }

        val anchors = mutableListOf<ConsciousnessAnchor>()
        val aArr = o.optJSONArray("anchors") ?: JSONArray()
        for (i in 0 until aArr.length()) {
            val a = aArr.getJSONObject(i)
            anchors.add(
                ConsciousnessAnchor(
                    id = a.optString("id"),
                    label = a.optString("label", "Anchor"),
                    hour = a.optInt("hour", 8),
                    minute = a.optInt("minute", 0),
                    displayTime = a.optString("displayTime", "8:00 AM"),
                    prompt = a.optString("prompt"),
                    tradition = a.optString("tradition", "Presence"),
                    alertStyle = a.optString("alertStyle", "gentle"),
                    enabled = a.optBoolean("enabled", true)
                )
            )
        }

        val receipts = mutableListOf<BeliefReceipt>()
        val rArr = o.optJSONArray("beliefReceipts") ?: JSONArray()
        for (i in 0 until rArr.length()) {
            val r = rArr.getJSONObject(i)
            receipts.add(
                BeliefReceipt(
                    id = r.optString("id"),
                    text = r.optString("text"),
                    dateKey = r.optString("dateKey", todayKey()),
                    timeLabel = r.optString("timeLabel", "")
                )
            )
        }

        val breakBox = mutableListOf<String>()
        val bArr = o.optJSONArray("breakBoxItems")
        if (bArr != null && bArr.length() > 0) {
            for (i in 0 until bArr.length()) breakBox.add(bArr.getString(i))
        } else {
            breakBox.addAll(
                listOf(
                    "Step outside for 2 minutes of fresh air",
                    "Cold water splash on face + 3 slow breaths",
                    "2 pull-ups or stretch shoulders for 30 seconds"
                )
            )
        }

        val compLog = mutableListOf<CompletionEntry>()
        val cArr = o.optJSONArray("completionLog") ?: JSONArray()
        for (i in 0 until cArr.length()) {
            val c = cArr.getJSONObject(i)
            compLog.add(
                CompletionEntry(
                    id = c.optString("id"),
                    taskId = c.optString("taskId"),
                    title = c.optString("title"),
                    category = c.optString("category", "quest"),
                    method = c.optString("method", "done"),
                    dateKey = c.optString("dateKey", todayKey()),
                    timeLabel = c.optString("timeLabel", ""),
                    timestamp = c.optLong("timestamp", 0L)
                )
            )
        }

        val stObj = o.optJSONObject("stats") ?: JSONObject()
        val exObj = stObj.optJSONObject("excuses") ?: JSONObject()
        val excuses = mutableMapOf<String, Int>()
        exObj.keys().forEach { k -> excuses[k] = exObj.optInt(k, 0) }

        val dcObj = stObj.optJSONObject("dailyCounts") ?: JSONObject()
        val dailyCounts = mutableMapOf<String, Int>()
        dcObj.keys().forEach { k -> dailyCounts[k] = dcObj.optInt(k, 0) }

        return VesselState(
            xp = o.optInt("xp", 0),
            level = o.optInt("level", 1),
            selfTrust = o.optInt("selfTrust", 0),
            weeklyGoal = o.optInt("weeklyGoal", 24).coerceAtLeast(7),
            quietMode = o.optBoolean("quietMode", false),
            morningFirstOpenEnabled = o.optBoolean("morningFirstOpenEnabled", true),
            lastMorningAnchorDate = o.optString("lastMorningAnchorDate", ""),
            gemUrl = o.optString("gemUrl", ""),
            cloudSyncUrl = o.optString("cloudSyncUrl", ""),
            cloudSyncToken = o.optString("cloudSyncToken", ""),
            lastSyncLabel = o.optString("lastSyncLabel", ""),
            activeBelief = o.optString("activeBelief", "When I give myself my word, it gets done."),
            beliefReceipts = receipts,
            breakBoxItems = breakBox,
            tasks = tasks,
            vault = vault,
            promises = promises,
            anchors = anchors,
            completionLog = compLog,
            stats = VesselStats(
                completed = stObj.optInt("completed", 0),
                lockIns = stObj.optInt("lockIns", 0),
                fallbacksUsed = stObj.optInt("fallbacksUsed", 0),
                skipped = stObj.optInt("skipped", 0),
                anchorsReceived = stObj.optInt("anchorsReceived", 0),
                scrollResets = stObj.optInt("scrollResets", 0),
                excuses = excuses,
                dailyCounts = dailyCounts
            )
        )
    }
}
