package com.vessel.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object VesselStore {

    private const val FILE_NAME = "vessel_state.json"
    private val lock = Any()

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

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
        } catch (e: Exception) {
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

    fun awardRewards(state: VesselState, xpGain: Int, trustGain: Int): VesselState {
        var xp = state.xp + xpGain
        var level = state.level
        while (xp >= 100 + level * 50) {
            xp -= (100 + level * 50)
            level += 1
        }
        return state.copy(
            xp = xp,
            level = level,
            selfTrust = state.selfTrust + trustGain
        )
    }

    fun buildWeeklyPulse(state: VesselState): String {
        val activeBoss = state.tasks.firstOrNull { it.type == "boss" && !it.done }
        val topExcuse = state.stats.excuses.entries.maxByOrNull { it.value }
        val keptToday = state.promises.count { it.lastStatus != "pending" }
        return buildString {
            appendLine("VESSEL WEEKLY PULSE (Local Zero-Hallucination Telemetry):")
            appendLine("• Level ${state.level} (${state.rankTitle()}) | Self-Trust Score: ${state.selfTrust}")
            appendLine("• Quests Done: ${state.stats.completed} | 5-Min Lock-Ins: ${state.stats.lockIns} | Skips: ${state.stats.skipped}")
            appendLine("• Micro-Promises Today: $keptToday/${state.promises.size} kept (Day-3 fallbacks used: ${state.stats.fallbacksUsed})")
            appendLine("• Consciousness Anchors Received: ${state.stats.anchorsReceived}")
            appendLine("• Top Resistance Blocker: ${if (topExcuse != null) "${topExcuse.key} (${topExcuse.value}x)" else "None logged yet"}")
            appendLine("• Active Boss Battle: ${activeBoss?.title ?: "Arena Cleared!"}")
            append("Using my context, give me 1 sharp shadow insight and 3 tiny upgrades for next week (plus any updated VESSEL import lines).")
        }
    }

    fun universalGeminiPrompt(): String = """
Sort everything I'm about to brain-dump into a clean VESSEL app import block (no walls of text).
Output ONLY a code block using these exact pipe-separated lines:
BOSS | <Time e.g. 2:00 PM> | <1-2 high-stakes tasks max>
QUEST | <Time e.g. 5:30 PM> | <5-minute micro-tasks>
ANCHOR | <Time e.g. 7:30 AM> | <Short 5-second calm / Kabbalah / Islamic intention reminder>
PROMISE | <Small daily habit> | <Day-3 If-Then fallback>
VAULT | <Big backlog items to keep hidden out of sight>

Here is my brain dump:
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

        return VesselState(
            xp = 0,
            level = 1,
            selfTrust = 1,
            quietMode = false,
            morningFirstOpenEnabled = true,
            lastMorningAnchorDate = "",
            gemUrl = "",
            tasks = listOf(
                VesselTask(
                    id = "t_starter_boss",
                    title = "Brain-dump today's tasks in Gemini & paste into VESSEL",
                    type = "boss",
                    displayTime = GeminiParser.formatTime(in1Hr),
                    scheduledMillis = in1Hr,
                    xp = 120,
                    alertStyle = "strong"
                ),
                VesselTask(
                    id = "t_starter_quest",
                    title = "5-min room reset (stop at zero guilt-free)",
                    type = "quest",
                    displayTime = GeminiParser.formatTime(in2Hr),
                    scheduledMillis = in2Hr,
                    xp = 40,
                    alertStyle = "strong"
                )
            ),
            vault = listOf(
                VaultItem("v_ig", "Instagram Saved Folders — 10-min Lore Raid (hidden until chosen)"),
                VaultItem("v_edu", "Educational backlog & saved videos")
            ),
            promises = listOf(
                MicroPromise(
                    id = "p_pullups",
                    title = "5 Pull-Ups",
                    fallback = "Day-3 excuse hits → do just 2 pull-ups (zero zero-days)",
                    streak = 0
                ),
                MicroPromise(
                    id = "p_fajr",
                    title = "Fajr Presence Micro-Step",
                    fallback = "Set alarm across room + 10s sincere niyyah before sleep",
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
                    prompt = "Slow down. You don't have to solve the whole day or force Yoga Nidra right now. Take 1 deep breath, set 1 calm niyyah, and choose presence over autopilot.",
                    tradition = "Morning · De-Overthink",
                    alertStyle = "gentle",
                    enabled = true
                ),
                ConsciousnessAnchor(
                    id = "a_kabbalah_pause",
                    label = "Midday Restriction Pause",
                    hour = 13,
                    minute = 30,
                    displayTime = "1:30 PM",
                    prompt = "Pause 3 seconds before reacting or grabbing your feed. Restriction expands your vessel and invites higher destiny.",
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
                    prompt = "3-second pause before eating — Bismillah, calm gratitude, and full presence before the first bite.",
                    tradition = "Islam · Presence",
                    alertStyle = "gentle",
                    enabled = true
                )
            ),
            stats = VesselStats()
        )
    }

    private fun saveInternal(file: File, state: VesselState) {
        val json = toJson(state).toString(2)
        val tmp = File(file.parentFile, "${FILE_NAME}.tmp")
        tmp.writeText(json)
        tmp.renameTo(file)
    }

    private fun toJson(s: VesselState): JSONObject = JSONObject().apply {
        put("xp", s.xp)
        put("level", s.level)
        put("selfTrust", s.selfTrust)
        put("quietMode", s.quietMode)
        put("morningFirstOpenEnabled", s.morningFirstOpenEnabled)
        put("lastMorningAnchorDate", s.lastMorningAnchorDate)
        put("gemUrl", s.gemUrl)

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

        put("stats", JSONObject().apply {
            put("completed", s.stats.completed)
            put("lockIns", s.stats.lockIns)
            put("fallbacksUsed", s.stats.fallbacksUsed)
            put("skipped", s.stats.skipped)
            put("anchorsReceived", s.stats.anchorsReceived)
            put("excuses", JSONObject().apply {
                s.stats.excuses.forEach { (k, v) -> put(k, v) }
            })
        })
    }

    private fun fromJson(o: JSONObject): VesselState {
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
                    done = t.optBoolean("done", false)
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

        val stObj = o.optJSONObject("stats") ?: JSONObject()
        val exObj = stObj.optJSONObject("excuses") ?: JSONObject()
        val excuses = mutableMapOf<String, Int>()
        exObj.keys().forEach { k -> excuses[k] = exObj.optInt(k, 0) }

        return VesselState(
            xp = o.optInt("xp", 0),
            level = o.optInt("level", 1),
            selfTrust = o.optInt("selfTrust", 0),
            quietMode = o.optBoolean("quietMode", false),
            morningFirstOpenEnabled = o.optBoolean("morningFirstOpenEnabled", true),
            lastMorningAnchorDate = o.optString("lastMorningAnchorDate", ""),
            gemUrl = o.optString("gemUrl", ""),
            tasks = tasks,
            vault = vault,
            promises = promises,
            anchors = anchors,
            stats = VesselStats(
                completed = stObj.optInt("completed", 0),
                lockIns = stObj.optInt("lockIns", 0),
                fallbacksUsed = stObj.optInt("fallbacksUsed", 0),
                skipped = stObj.optInt("skipped", 0),
                anchorsReceived = stObj.optInt("anchorsReceived", 0),
                excuses = excuses
            )
        )
    }
}
