package com.vessel.app.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.VaultItem
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore
import com.vessel.app.data.VesselTask
import java.util.UUID

@Composable
fun FocusTab(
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
    var quickTitle by remember { mutableStateOf("") }
    var quickTime by remember { mutableStateOf("in 30m") }
    var quickType by remember { mutableStateOf("quest") }
    var vaultExpanded by remember { mutableStateOf(false) }

    if (voiceCapturedText.isNotBlank()) {
        quickTitle = voiceCapturedText
        onVoiceConsumed()
    }

    if (!detectedClipboardImport.isNullOrBlank()) {
        val previewCount = remember(detectedClipboardImport) {
            GeminiParser.parse(detectedClipboardImport).totalCount
        }
        if (previewCount > 0) {
            Surface(
                color = VesselColors.TrustCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, VesselColors.TrustBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gemini Import Ready", color = VesselColors.EmeraldText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("$previewCount items detected on clipboard", color = VesselColors.TextSecondary, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { onQuickImportClipboard(detectedClipboardImport) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF06130E))
                        ) {
                            Text("Import", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "✕",
                            color = VesselColors.TextSecondary,
                            modifier = Modifier.clickable { onDismissClipboardBanner() }.padding(8.dp)
                        )
                    }
                }
            }
        }
    }

    // Quick Capture Bar with Android Voice-to-Text
    Surface(
        color = VesselColors.Card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = quickTitle,
                    onValueChange = { quickTitle = it },
                    placeholder = { Text("Quick task or voice capture...", fontSize = 12.sp, color = VesselColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VesselColors.Gold,
                        unfocusedBorderColor = VesselColors.CardBorder,
                        focusedTextColor = VesselColors.TextPrimary,
                        unfocusedTextColor = VesselColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedButton(
                    onClick = onRequestVoiceInput,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VesselColors.CardBorder)
                ) {
                    Text("🎙", fontSize = 16.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("quest" to "⚡ 5m", "boss" to "⚔ Boss", "vault" to "📦 Vault").forEach { (key, label) ->
                    val selected = quickType == key
                    Surface(
                        color = if (selected) VesselColors.GoldSoft else Color(0x0DFFFFFF),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) VesselColors.Gold else VesselColors.CardBorder),
                        modifier = Modifier.clickable { quickType = key }
                    ) {
                        Text(
                            label,
                            color = if (selected) VesselColors.GoldText else VesselColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                if (quickType != "vault") {
                    OutlinedTextField(
                        value = quickTime,
                        onValueChange = { quickTime = it },
                        singleLine = true,
                        modifier = Modifier.width(84.dp),
                        textStyle = TextStyle(fontSize = 11.sp, color = VesselColors.TextPrimary),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VesselColors.Gold,
                            unfocusedBorderColor = VesselColors.CardBorder
                        )
                    )
                }

                Button(
                    onClick = {
                        val title = quickTitle.trim()
                        if (title.isEmpty()) return@Button
                        if (quickType == "vault") {
                            val updated = VesselStore.update(context) { s ->
                                s.copy(vault = listOf(VaultItem("v_${UUID.randomUUID().toString().take(8)}", title)) + s.vault)
                            }
                            onStateChanged(updated)
                            Toast.makeText(context, "Hidden in The Vault", Toast.LENGTH_SHORT).show()
                        } else {
                            val (millis, disp) = GeminiParser.parseTimeSpec(quickTime)
                            val newTask = VesselTask(
                                id = "t_${UUID.randomUUID().toString().take(8)}",
                                title = title,
                                type = quickType,
                                displayTime = disp,
                                scheduledMillis = millis,
                                xp = if (quickType == "boss") 120 else 40,
                                alertStyle = "strong"
                            )
                            val updated = VesselStore.update(context) { s -> s.copy(tasks = listOf(newTask) + s.tasks) }
                            AlarmScheduler.scheduleTask(context, newTask)
                            onStateChanged(updated)
                            Toast.makeText(context, "Scheduled for $disp", Toast.LENGTH_SHORT).show()
                        }
                        quickTitle = ""
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF0B0C0E))
                ) {
                    Text("Add", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }

    // Active Boss Battle (Max 1 shown to prevent overwhelm)
    val activeBosses = state.tasks.filter { it.type == "boss" && !it.done }
    val featuredBoss = activeBosses.firstOrNull()

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("⚔ ACTIVE BOSS BATTLE", color = VesselColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        if (activeBosses.size > 1) {
            Text("+${activeBosses.size - 1} queued", color = VesselColors.TextMuted, fontSize = 11.sp)
        }
    }

    if (featuredBoss != null) {
        Surface(
            color = VesselColors.BossCard,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VesselColors.BossBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(featuredBoss.title, color = VesselColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
                Text(
                    "${featuredBoss.displayTime}  ·  +${featuredBoss.xp} XP  ·  ${if (state.quietMode) "Gentle" else "Strong Alarm"}" +
                        if (featuredBoss.skips > 0) "  ·  Skipped ${featuredBoss.skips}x" else "",
                    color = VesselColors.GoldText,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onLaunchPopup("task", featuredBoss.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF0B0C0E))
                    ) {
                        Text("⚡ Pop-Up / 5m", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            AlarmScheduler.cancelTask(context, featuredBoss.id)
                            val updated = VesselStore.update(context) { s ->
                                VesselStore.awardRewards(
                                    s.copy(
                                        tasks = s.tasks.map { if (it.id == featuredBoss.id) it.copy(done = true) else it },
                                        stats = s.stats.copy(completed = s.stats.completed + 1)
                                    ),
                                    featuredBoss.xp,
                                    1
                                )
                            }
                            onStateChanged(updated)
                            Toast.makeText(context, "Boss Cleared! +${featuredBoss.xp} XP · +1 Trust", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VesselColors.CardBorder)
                    ) {
                        Text("✓ Mark Done", color = VesselColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }
    } else {
        Surface(
            color = VesselColors.Card,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VesselColors.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Boss Arena Cleared", color = VesselColors.EmeraldText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Zero looming boss battles. Brain-dump in Gemini when ready.", color = VesselColors.TextSecondary, fontSize = 12.sp)
            }
        }
    }

    // 5-Min Micro-Quests (Max 3 visible)
    val activeQuests = state.tasks.filter { it.type == "quest" && !it.done }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("⚡ 5-MIN MICRO-QUESTS", color = VesselColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("Max 3 visible", color = VesselColors.TextMuted, fontSize = 11.sp)
    }

    if (activeQuests.isEmpty()) {
        Surface(
            color = VesselColors.Card,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VesselColors.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("All micro-quests cleared!", color = VesselColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(14.dp))
        }
    } else {
        activeQuests.take(3).forEach { q ->
            Surface(
                color = VesselColors.Card,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, VesselColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(q.title, color = VesselColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("${q.displayTime} · +${q.xp} XP", color = VesselColors.TextSecondary, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { onLaunchPopup("task", q.id) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VesselColors.BossBorder)
                    ) {
                        Text("Pop-Up", color = VesselColors.GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Hidden Vault Drawer
    Surface(
        color = VesselColors.Card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VesselColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { vaultExpanded = !vaultExpanded }.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📦 The Vault (${state.vault.size} hidden out of sight)", color = VesselColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(if (vaultExpanded) "Hide ▲" else "Open ▼", color = VesselColors.TextMuted, fontSize = 12.sp)
            }
            if (vaultExpanded) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tucked away so big piles never trigger overwhelm. Promote 1 item only when you choose a 10-min raid.",
                        color = VesselColors.TextMuted,
                        fontSize = 11.sp
                    )
                    state.vault.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                item.title,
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
                                    val (millis, disp) = GeminiParser.parseTimeSpec("in 30m")
                                    val promoted = VesselTask(
                                        id = "t_${UUID.randomUUID().toString().take(8)}",
                                        title = item.title,
                                        type = "quest",
                                        displayTime = disp,
                                        scheduledMillis = millis,
                                        xp = 50
                                    )
                                    val updated = VesselStore.update(context) { s ->
                                        s.copy(
                                            vault = s.vault.filterNot { it.id == item.id },
                                            tasks = listOf(promoted) + s.tasks
                                        )
                                    }
                                    AlarmScheduler.scheduleTask(context, promoted)
                                    onStateChanged(updated)
                                    Toast.makeText(context, "Promoted to 5-Min Quest!", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("Promote", color = VesselColors.GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
