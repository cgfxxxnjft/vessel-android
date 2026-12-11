package com.vessel.app.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.NaturalTaskParser
import com.vessel.app.data.VaultItem
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore
import com.vessel.app.data.VesselTask
import java.util.UUID

@Composable
fun TodayTab(
    context: Context,
    state: VesselState,
    detectedClipboardImport: String?,
    voiceCapturedText: String,
    onVoiceConsumed: () -> Unit,
    onRequestVoiceInput: () -> Unit,
    onQuickImportClipboard: (String) -> Unit,
    onDismissClipboardBanner: () -> Unit,
    onStateChanged: (VesselState) -> Unit,
    onLaunchPopup: (String, String) -> Unit
) {
    var ringScope by remember { mutableStateOf("today") } // "today" | "week"
    var chartStyle by remember { mutableStateOf("capsules") } // "capsules" | "wave"
    var quickInput by remember { mutableStateOf("") }
    var quickKind by remember { mutableStateOf("quest") } // "quest" | "boss" | "vault"
    var manualTimeFallback by remember { mutableStateOf("in 30m") }
    var showManualOverride by remember { mutableStateOf(false) }
    var vaultExpanded by remember { mutableStateOf(false) }

    if (voiceCapturedText.isNotBlank()) {
        quickInput = voiceCapturedText
        onVoiceConsumed()
    }

    val (todayDone, todayTotal) = remember(state) { VesselStore.todayTaskRatio(state) }
    val weeklySeries = remember(state) { VesselStore.weeklyCapsuleSeries(state) }
    val weeklyDone = remember(weeklySeries) { weeklySeries.sumOf { it.second } }

    // 1) Smart Gemini Clipboard Banner
    if (!detectedClipboardImport.isNullOrBlank()) {
        val count = remember(detectedClipboardImport) { GeminiParser.parse(detectedClipboardImport).totalCount }
        if (count > 0) {
            Surface(
                color = VesselColors.SurfaceEmerald,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, VesselColors.BorderEmerald),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Gemini Sync Ready", color = VesselColors.EmeraldText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("$count updates ready to schedule", color = VesselColors.TextSecondary, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { onQuickImportClipboard(detectedClipboardImport) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
                        ) {
                            Text("Sync", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Text(
                            "Dismiss",
                            color = VesselColors.TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.clickable { onDismissClipboardBanner() }.padding(4.dp)
                        )
                    }
                }
            }
        }
    }

    // 2) LUMEN HALO HERO CENTERPIECE (Sculptural Glowing Segmented Ring)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LumenHeroRing(
            done = if (ringScope == "today") todayDone else weeklyDone,
            total = if (ringScope == "today") todayTotal else state.weeklyGoal,
            subtitle = if (ringScope == "today") "TODAY" else "THIS WEEK"
        )

        // Subtle Today / Week pill switcher
        Surface(
            color = VesselColors.SurfaceCard,
            shape = RoundedCornerShape(99.dp),
            border = BorderStroke(1.dp, VesselColors.BorderHairline)
        ) {
            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("today" to "Today", "week" to "This Week").forEach { (key, label) ->
                    val active = ringScope == key
                    Surface(
                        color = if (active) VesselColors.GoldSoft else Color.Transparent,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier.clickable { ringScope = key }
                    ) {
                        Text(
                            text = label,
                            color = if (active) VesselColors.GoldText else VesselColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }

    // 3) WEEKLY MOMENTUM CARD (Horizon Glowing Energy Capsules <-> Lumen Smooth Rising Wave)
    Surface(
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "WEEKLY MOMENTUM",
                        color = VesselColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        "$weeklyDone / ${state.weeklyGoal} DONE",
                        color = VesselColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Capsules | Wave Toggle
                Surface(
                    color = VesselColors.Bg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VesselColors.BorderHairline)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        listOf("capsules" to "Capsules", "wave" to "Wave").forEach { (k, lbl) ->
                            val sel = chartStyle == k
                            Surface(
                                color = if (sel) VesselColors.SurfaceElevated else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { chartStyle = k }
                            ) {
                                Text(
                                    lbl,
                                    color = if (sel) VesselColors.EmeraldText else VesselColors.TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (chartStyle == "capsules") {
                HorizonCapsulesChart(series = weeklySeries)
            } else {
                LumenWaveChart(series = weeklySeries)
            }
        }
    }

    // 4) CALM BRONZE CONSCIOUSNESS ANCHOR STRIP (Tap to enter 5-sec presence)
    val anchor = state.anchors.firstOrNull { it.enabled } ?: state.anchors.firstOrNull()
    if (anchor != null) {
        Surface(
            color = VesselColors.SurfaceBronze,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VesselColors.BorderGold),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onLaunchPopup("anchor", anchor.id) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(VesselColors.GoldSoft),
                    contentAlignment = Alignment.Center
                ) {
                    VesselIcon(VesselGlyph.SPARKLE, color = VesselColors.GoldText, size = 17.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(anchor.label, color = VesselColors.GoldText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        anchor.prompt,
                        color = VesselColors.TextPrimary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 17.sp
                    )
                }
            }
        }
    }

    // 5) HORIZON VERTICAL TIME SPINE (Active Scheduled Focus & Quests)
    val activeTasks = remember(state.tasks) {
        state.tasks.filter { !it.done }.sortedBy { it.scheduledMillis }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "UPCOMING TIMELINE",
            color = VesselColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
        Text(
            "${activeTasks.size} active",
            color = VesselColors.TextMuted,
            fontSize = 11.sp
        )
    }

    if (activeTasks.isEmpty()) {
        Surface(
            color = VesselColors.SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VesselColors.BorderEmerald),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Timeline Clear", color = VesselColors.EmeraldText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Speak a time & task below, or sync with Gemini.",
                    color = VesselColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            activeTasks.take(4).forEachIndexed { idx, task ->
                val isPrimary = idx == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Glowing Vertical Timeline Spine
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(16.dp).fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .size(if (isPrimary) 12.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPrimary) VesselColors.Emerald
                                    else if (task.type == "boss") VesselColors.Gold
                                    else VesselColors.TextMuted
                                )
                        )
                        if (idx < activeTasks.take(4).lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(1.5.dp)
                                    .weight(1f)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                if (isPrimary) Color(0x701EE091) else VesselColors.BorderHairline,
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }
                    }

                    // Focus Card
                    Surface(
                        color = if (isPrimary) VesselColors.SurfaceElevated else VesselColors.SurfaceCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isPrimary && task.type == "boss" -> VesselColors.BorderGold
                                isPrimary -> VesselColors.BorderEmerald
                                else -> VesselColors.BorderHairline
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Circular Check Button (Instant Complete -> logs into Done Tab!)
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x0DFFFFFF))
                                    .clickable {
                                        AlarmScheduler.cancelTask(context, task.id)
                                        val updated = VesselStore.update(context) { s ->
                                            VesselStore.completeTask(s, task.id, method = "done")
                                        }
                                        onStateChanged(updated)
                                        Toast.makeText(context, "Completed · Logged in Done tab", Toast.LENGTH_SHORT).show()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                VesselIcon(VesselGlyph.CHECK, color = VesselColors.TextMuted, size = 13.dp)
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = task.displayTime,
                                        color = if (isPrimary) VesselColors.GoldText else VesselColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (task.type == "boss") {
                                        Text(
                                            text = "PRIORITY",
                                            color = VesselColors.Gold,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                }
                                Text(
                                    text = task.title,
                                    color = VesselColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Medium,
                                    lineHeight = 19.sp
                                )
                            }

                            // 5m Lock-In Pill Button
                            Surface(
                                color = if (isPrimary) VesselColors.Gold else VesselColors.EmeraldSoft,
                                shape = RoundedCornerShape(99.dp),
                                border = if (isPrimary) null else BorderStroke(1.dp, VesselColors.BorderEmerald),
                                modifier = Modifier.clickable { onLaunchPopup("task", task.id) }
                            ) {
                                Text(
                                    text = "5m Lock-In",
                                    color = if (isPrimary) Color(0xFF07080A) else VesselColors.EmeraldText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (activeTasks.size > 4) {
                Text(
                    text = "+${activeTasks.size - 4} more scheduled later (kept quiet to prevent overwhelm)",
                    color = VesselColors.TextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 28.dp)
                )
            }
        }
    }

    // 6) NATURAL-LANGUAGE AUTO-TIME VOICE CAPTURE BAR
    val liveParse = remember(quickInput, manualTimeFallback) {
        NaturalTaskParser.parse(quickInput, manualTimeFallback)
    }

    Surface(
        color = VesselColors.SurfaceElevated,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, if (liveParse.detectedTime) VesselColors.BorderEmerald else VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (quickInput.isNotBlank() && quickKind != "vault") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VesselIcon(
                            VesselGlyph.CLOCK,
                            color = if (liveParse.detectedTime) VesselColors.Emerald else VesselColors.Gold,
                            size = 13.dp
                        )
                        Text(
                            text = if (liveParse.detectedTime) "Auto-Alarm: ${liveParse.displayTime}"
                            else "Default Alarm: ${liveParse.displayTime}",
                            color = if (liveParse.detectedTime) VesselColors.EmeraldText else VesselColors.GoldText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = if (showManualOverride) "Hide time" else "Change time",
                        color = VesselColors.TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { showManualOverride = !showManualOverride }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = VesselColors.GoldSoft,
                    shape = CircleShape,
                    modifier = Modifier.size(42.dp).clickable { onRequestVoiceInput() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        VesselIcon(VesselGlyph.MIC, color = VesselColors.GoldText, size = 19.dp)
                    }
                }

                OutlinedTextField(
                    value = quickInput,
                    onValueChange = { quickInput = it },
                    placeholder = {
                        Text(
                            "Speak or type: \"At 2:30 call clinic...\"",
                            fontSize = 12.sp,
                            color = VesselColors.TextMuted
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(fontSize = 13.sp, color = VesselColors.TextPrimary),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VesselColors.Gold,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = VesselColors.Bg,
                        unfocusedContainerColor = VesselColors.Bg
                    )
                )

                Button(
                    onClick = {
                        val raw = quickInput.trim()
                        if (raw.isEmpty()) return@Button
                        if (quickKind == "vault") {
                            val updated = VesselStore.update(context) { s ->
                                s.copy(vault = listOf(VaultItem("v_${UUID.randomUUID().toString().take(8)}", raw)) + s.vault)
                            }
                            onStateChanged(updated)
                            Toast.makeText(context, "Saved quietly to The Vault", Toast.LENGTH_SHORT).show()
                        } else {
                            val parsed = NaturalTaskParser.parse(raw, manualTimeFallback)
                            val newTask = VesselTask(
                                id = "t_${UUID.randomUUID().toString().take(8)}",
                                title = parsed.cleanedTitle,
                                type = quickKind,
                                displayTime = parsed.displayTime,
                                scheduledMillis = parsed.scheduledMillis,
                                xp = if (quickKind == "boss") 120 else 40,
                                alertStyle = "strong"
                            )
                            val updated = VesselStore.update(context) { s -> s.copy(tasks = listOf(newTask) + s.tasks) }
                            AlarmScheduler.scheduleTask(context, newTask)
                            onStateChanged(updated)
                            Toast.makeText(context, "Alarm auto-set for ${parsed.displayTime}", Toast.LENGTH_SHORT).show()
                        }
                        quickInput = ""
                        showManualOverride = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) {
                    Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            // Clean Mode Selector + Optional Manual Time Override
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("quest" to "5m Quest", "boss" to "Priority Boss", "vault" to "Hide in Vault").forEach { (k, lbl) ->
                    val sel = quickKind == k
                    Surface(
                        color = if (sel) VesselColors.GoldSoft else Color(0x08FFFFFF),
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, if (sel) VesselColors.BorderGold else VesselColors.BorderHairline),
                        modifier = Modifier.clickable { quickKind = k }
                    ) {
                        Text(
                            lbl,
                            color = if (sel) VesselColors.GoldText else VesselColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (showManualOverride && quickKind != "vault") {
                OutlinedTextField(
                    value = manualTimeFallback,
                    onValueChange = { manualTimeFallback = it },
                    placeholder = { Text("e.g. 3:30 PM, in 20m, tomorrow 9am", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = 12.sp, color = VesselColors.TextPrimary),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    }

    // 7) HIDDEN VAULT DRAWER (Keeps massive backlogs out of sight)
    Surface(
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vaultExpanded = !vaultExpanded }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VesselIcon(VesselGlyph.ARCHIVE, color = VesselColors.TextSecondary, size = 16.dp)
                    Text(
                        "The Vault (${state.vault.size} hidden)",
                        color = VesselColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(if (vaultExpanded) "Hide" else "Open", color = VesselColors.TextMuted, fontSize = 11.sp)
            }

            if (vaultExpanded) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Stored out of view so big piles never create overwhelm. Promote one item only when ready.",
                        color = VesselColors.TextMuted,
                        fontSize = 11.sp
                    )
                    state.vault.forEach { v ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                v.title,
                                color = VesselColors.TextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Surface(
                                color = VesselColors.GoldSoft,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable {
                                    val (ms, disp) = GeminiParser.parseTimeSpec("in 30m")
                                    val promoted = VesselTask(
                                        id = "t_${UUID.randomUUID().toString().take(8)}",
                                        title = v.title,
                                        type = "quest",
                                        displayTime = disp,
                                        scheduledMillis = ms,
                                        xp = 50
                                    )
                                    val updated = VesselStore.update(context) { s ->
                                        s.copy(
                                            vault = s.vault.filterNot { it.id == v.id },
                                            tasks = listOf(promoted) + s.tasks
                                        )
                                    }
                                    AlarmScheduler.scheduleTask(context, promoted)
                                    onStateChanged(updated)
                                    Toast.makeText(context, "Moved to Today's Timeline", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text(
                                    "Promote",
                                    color = VesselColors.GoldText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
