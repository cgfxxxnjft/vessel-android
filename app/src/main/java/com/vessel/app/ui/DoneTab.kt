package com.vessel.app.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.BeliefReceipt
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore
import java.util.UUID

/**
 * Completed Checklist & Self-Trust Proof Wall + Belief Evidence Collector (Module 4).
 */
@Composable
fun DoneTab(
    context: Context,
    state: VesselState,
    onStateChanged: (VesselState) -> Unit
) {
    var receiptInput by remember { mutableStateOf("") }
    var editingBelief by remember { mutableStateOf(false) }
    var beliefDraft by remember(state.activeBelief) { mutableStateOf(state.activeBelief) }

    val (todayDone, todayTotal) = remember(state) { VesselStore.todayTaskRatio(state) }
    val weeklyDone = remember(state) { VesselStore.weeklyDoneCount(state) }
    val todayKey = remember { VesselStore.todayKey() }
    val todayEntries = remember(state.completionLog) { state.completionLog.filter { it.dateKey == todayKey } }
    val earlierEntries = remember(state.completionLog) { state.completionLog.filterNot { it.dateKey == todayKey } }

    // 1) Self-Trust Proof Metrics Strip
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProofStatTile("TODAY", "$todayDone / $todayTotal", VesselColors.EmeraldText, Modifier.weight(1f))
        ProofStatTile("THIS WEEK", "$weeklyDone / ${state.weeklyGoal}", VesselColors.GoldText, Modifier.weight(1f))
        ProofStatTile("SELF-TRUST", "${state.selfTrust}", VesselColors.Emerald, Modifier.weight(1f))
    }

    // 2) BELIEF EVIDENCE COLLECTOR (Real Receipts > Empty Affirmations)
    Surface(
        color = VesselColors.SurfaceBronze,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, VesselColors.BorderGold),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VesselIcon(VesselGlyph.SHIELD, color = VesselColors.GoldText, size = 16.dp)
                    Text(
                        "BELIEF EVIDENCE COLLECTOR",
                        color = VesselColors.GoldText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                }
                Text(
                    text = if (editingBelief) "Cancel" else "Edit",
                    color = VesselColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable { editingBelief = !editingBelief }
                )
            }

            if (editingBelief) {
                OutlinedTextField(
                    value = beliefDraft,
                    onValueChange = { beliefDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 13.sp, color = VesselColors.TextPrimary),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        val cleaned = beliefDraft.trim()
                        if (cleaned.isNotEmpty()) {
                            val updated = VesselStore.update(context) { it.copy(activeBelief = cleaned) }
                            onStateChanged(updated)
                            editingBelief = false
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) { Text("Lock Active Belief", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            } else {
                Text(
                    text = "\"${state.activeBelief}\"",
                    color = VesselColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 21.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = receiptInput,
                    onValueChange = { receiptInput = it },
                    placeholder = { Text("Log 1 real receipt proving this today...", fontSize = 12.sp, color = VesselColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(fontSize = 12.sp, color = VesselColors.TextPrimary),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VesselColors.Gold,
                        unfocusedBorderColor = VesselColors.BorderHairline,
                        focusedContainerColor = VesselColors.Bg,
                        unfocusedContainerColor = VesselColors.Bg
                    )
                )
                Button(
                    onClick = {
                        val txt = receiptInput.trim()
                        if (txt.isEmpty()) return@Button
                        val rec = BeliefReceipt(
                            id = "r_${UUID.randomUUID().toString().take(8)}",
                            text = txt,
                            dateKey = VesselStore.todayKey(),
                            timeLabel = GeminiParser.formatTime(System.currentTimeMillis())
                        )
                        val updated = VesselStore.update(context) { s ->
                            VesselStore.awardRewards(s.copy(beliefReceipts = listOf(rec) + s.beliefReceipts), 20, 1)
                        }
                        onStateChanged(updated)
                        receiptInput = ""
                        Toast.makeText(context, "Receipt banked · +1 Self-Trust", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) { Text("Bank", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }

            if (state.beliefReceipts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.beliefReceipts.take(4).forEach { r ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(VesselColors.Gold))
                            Text(
                                text = r.text,
                                color = VesselColors.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(r.timeLabel, color = VesselColors.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    // 3) COMPLETED TODAY CHECKLIST
    Text(
        "COMPLETED TODAY (${todayEntries.size})",
        color = VesselColors.EmeraldText,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp
    )

    if (todayEntries.isEmpty()) {
        Surface(
            color = VesselColors.SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VesselColors.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "No wins checked off yet today. Complete one 5-minute lock-in or anchor to start your proof wall.",
                color = VesselColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(16.dp)
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            todayEntries.forEach { entry ->
                val isFallback = entry.method == "fallback"
                val canUndo = state.tasks.any { it.id == entry.taskId && it.done }

                Surface(
                    color = VesselColors.SurfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isFallback) VesselColors.BorderGold else VesselColors.BorderEmerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Luminous Emerald/Gold Check Circle (tap to restore task if needed)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (isFallback) VesselColors.Gold else VesselColors.Emerald)
                                .clickable(enabled = canUndo) {
                                    val updated = VesselStore.update(context) { s ->
                                        VesselStore.restoreTask(s, entry.taskId)
                                    }
                                    updated.tasks.firstOrNull { it.id == entry.taskId }?.let {
                                        AlarmScheduler.scheduleTask(context, it)
                                    }
                                    onStateChanged(updated)
                                    Toast.makeText(context, "Moved back to Today's Timeline", Toast.LENGTH_SHORT).show()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            VesselIcon(VesselGlyph.CHECK, color = Color(0xFF04140D), size = 14.dp)
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = entry.title,
                                color = VesselColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            val badge = when (entry.method) {
                                "lockin" -> "5m Lock-In"
                                "fallback" -> "Day-3 Save"
                                "received" -> "Presence Anchor"
                                else -> "Completed"
                            }
                            Text(
                                text = "${entry.timeLabel} · $badge" + if (canUndo) " · Tap check to undo" else "",
                                color = if (isFallback) VesselColors.GoldText else VesselColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // 4) EARLIER THIS WEEK HISTORY
    if (earlierEntries.isNotEmpty()) {
        Text(
            "EARLIER PROOF (${earlierEntries.size})",
            color = VesselColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        Surface(
            color = VesselColors.SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VesselColors.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                earlierEntries.take(12).forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(VesselColors.EmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            VesselIcon(VesselGlyph.CHECK, color = VesselColors.EmeraldText, size = 11.dp)
                        }
                        Text(
                            entry.title,
                            color = VesselColors.TextPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(entry.dateKey.takeLast(5), color = VesselColors.TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProofStatTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = VesselColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
            Text(value, color = accent, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
