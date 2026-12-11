package com.vessel.app.data

import android.content.Context
import com.vessel.app.alarm.AlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional live sync bridge for a personal VESSEL Cloud MCP Server (e.g., free Cloudflare Worker)
 * connected to the regular Gemini app via Settings -> Connected Apps -> Custom apps.
 */
object CloudSyncClient {

    suspend fun syncWithCloud(context: Context, state: VesselState): Result<VesselState> = withContext(Dispatchers.IO) {
        val baseUrl = state.cloudSyncUrl.trim().trimEnd('/')
        if (!baseUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalStateException("Cloud Sync URL not configured"))
        }

        try {
            // 1. Push latest local telemetry snapshot so Gemini (@VESSEL) always reads real data
            val pushConn = (URL("$baseUrl/api/sync").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Content-Type", "application/json")
                if (state.cloudSyncToken.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${state.cloudSyncToken.trim()}")
                }
            }
            OutputStreamWriter(pushConn.outputStream).use { it.write(VesselStore.toJson(state).toString()) }

            if (pushConn.responseCode !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Sync HTTP ${pushConn.responseCode}"))
            }

            val respText = pushConn.inputStream.bufferedReader().use { it.readText() }
            val respJson = JSONObject(respText)
            val syncBlock = respJson.optString("pendingCommands", "").trim()

            var updated = state
            if (syncBlock.isNotBlank()) {
                val parsed = GeminiParser.parse(syncBlock)
                if (parsed.totalCount > 0) {
                    updated = applyParsedChanges(context, updated, parsed)
                }
            }

            val timeLbl = GeminiParser.formatTime(System.currentTimeMillis())
            updated = VesselStore.update(context) {
                updated.copy(lastSyncLabel = "Synced $timeLbl")
            }
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun applyParsedChanges(context: Context, current: VesselState, parsed: ParsedImportResult): VesselState {
        val updated = VesselStore.update(context) { s ->
            var nextTasks = s.tasks
            if (parsed.deleteTaskKeywords.isNotEmpty()) {
                val toRemove = nextTasks.filter { t ->
                    parsed.deleteTaskKeywords.any { kw -> t.title.contains(kw, ignoreCase = true) }
                }
                toRemove.forEach { AlarmScheduler.cancelTask(context, it.id) }
                nextTasks = nextTasks.filterNot { rem -> toRemove.any { it.id == rem.id } }
            }
            nextTasks = parsed.tasks + nextTasks

            val nextAnchors = if (parsed.replaceAnchors && parsed.anchors.isNotEmpty()) {
                s.anchors.forEach { AlarmScheduler.cancelAnchor(context, it.id) }
                parsed.anchors
            } else {
                s.anchors + parsed.anchors
            }

            val nextPromises = if (parsed.replacePromises && parsed.promises.isNotEmpty()) {
                parsed.promises
            } else {
                s.promises + parsed.promises
            }

            s.copy(
                tasks = nextTasks,
                anchors = nextAnchors,
                promises = nextPromises,
                vault = parsed.vault + s.vault,
                activeBelief = parsed.updatedBelief ?: s.activeBelief,
                beliefReceipts = parsed.receipts + s.beliefReceipts
            )
        }

        updated.tasks.filter { !it.done }.forEach { AlarmScheduler.scheduleTask(context, it) }
        updated.anchors.filter { it.enabled }.forEach { AlarmScheduler.scheduleAnchorNext(context, it) }
        return updated
    }
}
