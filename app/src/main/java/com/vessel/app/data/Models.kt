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
    val done: Boolean = false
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
    val lastDoneDate: String = "" // yyyy-MM-dd
)

data class ConsciousnessAnchor(
    val id: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val displayTime: String,
    val prompt: String,
    val tradition: String,
    val alertStyle: String = "gentle", // "gentle" | "strong"
    val enabled: Boolean = true
)

data class VesselStats(
    val completed: Int = 0,
    val lockIns: Int = 0,
    val fallbacksUsed: Int = 0,
    val skipped: Int = 0,
    val anchorsReceived: Int = 0,
    val excuses: Map<String, Int> = emptyMap()
)

data class VesselState(
    val xp: Int = 0,
    val level: Int = 1,
    val selfTrust: Int = 0,
    val quietMode: Boolean = false,
    val morningFirstOpenEnabled: Boolean = true,
    val lastMorningAnchorDate: String = "",
    val gemUrl: String = "",
    val tasks: List<VesselTask> = emptyList(),
    val vault: List<VaultItem> = emptyList(),
    val promises: List<MicroPromise> = emptyList(),
    val anchors: List<ConsciousnessAnchor> = emptyList(),
    val stats: VesselStats = VesselStats()
) {
    fun xpForNextLevel(): Int = 100 + level * 50

    fun rankTitle(): String {
        val ranks = listOf(
            "Awakening",
            "Spark Keeper",
            "Vessel Builder",
            "Pattern Breaker",
            "Steady Flame",
            "Sovereign Mind"
        )
        return ranks[(level - 1).coerceIn(0, ranks.lastIndex)]
    }
}

data class ParsedImportResult(
    val tasks: List<VesselTask>,
    val anchors: List<ConsciousnessAnchor>,
    val promises: List<MicroPromise>,
    val vault: List<VaultItem>
) {
    val totalCount: Int get() = tasks.size + anchors.size + promises.size + vault.size
}
