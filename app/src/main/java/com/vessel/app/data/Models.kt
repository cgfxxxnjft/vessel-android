package com.vessel.app.data

data class VesselTask(
    val id: String,
    val title: String,
    val type: String, // "boss" | "quest"
    val displayTime: String,
    val scheduledMillis: Long,
    val xp: Int,
    val alertStyle: String = "strong", // "strong" | "gentle"
    val skips: Int = 0,
    val done: Boolean = false,
    val completedAtMillis: Long = 0L,
    val completedDate: String = "",
    val completionMethod: String = "" // "done" | "lockin" | "fallback"
)

data class VaultItem(
    val id: String,
    val title: String
)

data class MicroPromise(
    val id: String,
    val title: String,
    val fallback: String,
    val streak: Int = 0,
    val lastStatus: String = "pending", // "pending" | "full" | "fallback"
    val lastDoneDate: String = ""
)

data class ConsciousnessAnchor(
    val id: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val displayTime: String,
    val prompt: String,
    val tradition: String,
    val alertStyle: String = "gentle",
    val enabled: Boolean = true
)

data class BeliefReceipt(
    val id: String,
    val text: String,
    val dateKey: String,
    val timeLabel: String
)

data class CompletionEntry(
    val id: String,
    val taskId: String,
    val title: String,
    val category: String, // "boss" | "quest" | "promise" | "anchor"
    val method: String,   // "done" | "lockin" | "fallback" | "received"
    val dateKey: String,
    val timeLabel: String,
    val timestamp: Long
)

data class VesselStats(
    val completed: Int = 0,
    val lockIns: Int = 0,
    val fallbacksUsed: Int = 0,
    val skipped: Int = 0,
    val anchorsReceived: Int = 0,
    val scrollResets: Int = 0,
    val excuses: Map<String, Int> = emptyMap(),
    val dailyCounts: Map<String, Int> = emptyMap() // yyyy-MM-dd -> count
)

data class VesselState(
    val xp: Int = 0,
    val level: Int = 1,
    val selfTrust: Int = 0,
    val weeklyGoal: Int = 24,
    val quietMode: Boolean = false,
    val morningFirstOpenEnabled: Boolean = true,
    val lastMorningAnchorDate: String = "",
    val gemUrl: String = "",
    val cloudSyncUrl: String = "",
    val cloudSyncToken: String = "",
    val lastSyncLabel: String = "",
    val activeBelief: String = "When I give myself my word, it gets done.",
    val beliefReceipts: List<BeliefReceipt> = emptyList(),
    val breakBoxItems: List<String> = listOf(
        "Step outside for 2 minutes of fresh air",
        "Cold water splash on face + 3 slow breaths",
        "2 pull-ups or stretch shoulders for 30 seconds"
    ),
    val tasks: List<VesselTask> = emptyList(),
    val vault: List<VaultItem> = emptyList(),
    val promises: List<MicroPromise> = emptyList(),
    val anchors: List<ConsciousnessAnchor> = emptyList(),
    val completionLog: List<CompletionEntry> = emptyList(),
    val stats: VesselStats = VesselStats()
)

data class ParsedImportResult(
    val tasks: List<VesselTask> = emptyList(),
    val anchors: List<ConsciousnessAnchor> = emptyList(),
    val replaceAnchors: Boolean = false,
    val promises: List<MicroPromise> = emptyList(),
    val replacePromises: Boolean = false,
    val vault: List<VaultItem> = emptyList(),
    val updatedBelief: String? = null,
    val receipts: List<BeliefReceipt> = emptyList(),
    val deleteTaskKeywords: List<String> = emptyList()
) {
    val totalCount: Int
        get() = tasks.size + anchors.size + promises.size + vault.size + receipts.size +
            (if (updatedBelief != null) 1 else 0) + deleteTaskKeywords.size
}

data class NaturalParsePreview(
    val cleanedTitle: String,
    val displayTime: String,
    val scheduledMillis: Long,
    val detectedTime: Boolean
)
