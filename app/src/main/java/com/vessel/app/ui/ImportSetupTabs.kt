package com.vessel.app.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.ParsedImportResult
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore

fun applyParsedImport(context: Context, parsed: ParsedImportResult): VesselState {
    val updated = VesselStore.update(context) { s ->
        s.copy(
            tasks = parsed.tasks + s.tasks,
            anchors = s.anchors + parsed.anchors,
            promises = s.promises + parsed.promises,
            vault = parsed.vault + s.vault
        )
    }
    parsed.tasks.forEach { AlarmScheduler.scheduleTask(context, it) }
    parsed.anchors.forEach { AlarmScheduler.scheduleAnchorNext(context, it) }
    return updated
}

@Composable
fun ImportTab(
    context: Context,
    state: VesselState,
    importText: String,
    onImportTextChange: (String) -> Unit,
    onImportComplete: (VesselState, Int) -> Unit
) {
    Surface(
        color = VesselColors.TrustCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.TrustBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ZERO-API GEMINI BRIDGE", color = VesselColors.EmeraldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(
                "Works with ANY regular Gemini chat or Custom Gem. Tap below to copy the organizer prompt & open Gemini, voice-dump everything in your head, then copy or Share Gemini's reply right back here.",
                color = VesselColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Button(
                onClick = {
                    DeviceHelpers.copyToClipboard(context, "VESSEL Organizer Prompt", VesselStore.universalGeminiPrompt())
                    Toast.makeText(context, "Prompt copied! Paste in Gemini & voice-dump.", Toast.LENGTH_LONG).show()
                    DeviceHelpers.openGemini(context, state.gemUrl)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF06130E))
            ) {
                Text("🎙 Copy Prompt & Open Gemini to Brain-Dump", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }

    Surface(
        color = VesselColors.Card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PASTE FROM GEMINI", color = VesselColors.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Paste Clipboard",
                        color = VesselColors.EmeraldText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            val clip = DeviceHelpers.readClipboardText(context)
                            if (!clip.isNullOrBlank()) onImportTextChange(clip)
                            else Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                        }
                    )
                    Text(
                        "Sample",
                        color = VesselColors.GoldText,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable {
                            onImportTextChange(
                                """
                                BOSS | 3:00 PM | Call pharmacy — check med manufacturer stock
                                QUEST | 5:30 PM | 5-min desk clear
                                ANCHOR | 7:30 AM | Morning Calm: Slow down, breathe, pick 1 tiny step
                                PROMISE | 5 Pull-Ups | Day-3 fallback: do just 2 pull-ups
                                VAULT | Sort Instagram saved folders (10-min Lore Raid)
                                """.trimIndent()
                            )
                        }
                    )
                }
            }

            OutlinedTextField(
                value = importText,
                onValueChange = onImportTextChange,
                minLines = 6,
                maxLines = 10,
                placeholder = {
                    Text(
                        "BOSS | 3:00 PM | Call pharmacy\nQUEST | 5:30 PM | 5-min room reset\nANCHOR | 7:30 AM | Calm morning niyyah\nPROMISE | 5 Pull-Ups | Fallback: 2 pull-ups\nVAULT | Instagram saved folders",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = VesselColors.TextMuted
                    )
                },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = VesselColors.TextPrimary
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Button(
                onClick = {
                    val parsed = GeminiParser.parse(importText)
                    if (parsed.totalCount == 0) {
                        Toast.makeText(context, "No valid lines found. Use BOSS | Time | Task", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val updated = applyParsedImport(context, parsed)
                    onImportComplete(updated, parsed.totalCount)
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF0B0C0E))
            ) {
                Text("⇣ Parse & Schedule All Into VESSEL", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }

    Surface(
        color = VesselColors.Card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("WEEKLY PULSE → GEMINI", color = VesselColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(
                "Copies your real local stats (wins, skips, fallbacks, blockers) so Gemini adapts to your real behavior with zero hallucination.",
                color = VesselColors.TextSecondary,
                fontSize = 12.sp
            )
            OutlinedButton(
                onClick = {
                    val pulse = VesselStore.buildWeeklyPulse(state)
                    DeviceHelpers.copyToClipboard(context, "VESSEL Weekly Pulse", pulse)
                    Toast.makeText(context, "Weekly Pulse copied! Paste into Gemini.", Toast.LENGTH_LONG).show()
                    DeviceHelpers.openGemini(context, state.gemUrl)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VesselColors.TrustBorder)
            ) {
                Text("Copy Weekly Pulse & Open Gemini", color = VesselColors.EmeraldText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun SetupTab(
    context: Context,
    state: VesselState,
    onRequestNotifPermission: () -> Unit,
    onStateChanged: (VesselState) -> Unit
) {
    var gemUrlInput by remember(state.gemUrl) { mutableStateOf(state.gemUrl) }

    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    val fullScreenGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).canUseFullScreenIntent()
    } else true

    val overlayGranted = Settings.canDrawOverlays(context)
    val exactGranted = AlarmScheduler.canScheduleExact(context)
    val batteryUnrestricted = (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
        .isIgnoringBatteryOptimizations(context.packageName)

    Surface(
        color = VesselColors.Card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BossBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("SAMSUNG GALAXY A15 ONE UI CHECKLIST", color = VesselColors.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(
                "Flip these toggles once so Samsung One UI never silences or kills your full-screen pop-ups.",
                color = VesselColors.TextSecondary,
                fontSize = 12.sp
            )

            PermissionRow(
                title = "1. Notifications",
                subtitle = "Required on Android 13+ to fire alerts",
                granted = notifGranted,
                onClick = onRequestNotifPermission
            )
            PermissionRow(
                title = "2. Full-Screen Notifications",
                subtitle = "Wakes your lock screen like Samsung Strong alert",
                granted = fullScreenGranted,
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                    } else {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    try { context.startActivity(intent) } catch (_: Exception) {}
                }
            )
            PermissionRow(
                title = "3. Appear on Top",
                subtitle = "Hijacks screen over Instagram / YouTube when unlocked",
                granted = overlayGranted,
                onClick = {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    try { context.startActivity(intent) } catch (_: Exception) {}
                }
            )
            PermissionRow(
                title = "4. Alarms & Reminders",
                subtitle = "Exact-minute alarm firing immune to Doze",
                granted = exactGranted,
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                        } catch (_: Exception) {}
                    }
                }
            )
            PermissionRow(
                title = "5. Battery → Unrestricted",
                subtitle = "Stops Samsung from putting VESSEL into Deep Sleep",
                granted = batteryUnrestricted,
                onClick = {
                    try {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        try { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Exception) {}
                    }
                }
            )
        }
    }

    // Live 5-Second Lock-Screen Alarm Test
    Surface(
        color = VesselColors.BossCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BossBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("LIVE SAMSUNG A15 TEST", color = VesselColors.GoldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(
                "Tap below, then immediately lock your phone or open another app — VESSEL will hijack your screen in 5 seconds.",
                color = VesselColors.TextSecondary,
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val target = state.tasks.firstOrNull { !it.done }
                        if (target == null) {
                            Toast.makeText(context, "Add an active task first!", Toast.LENGTH_SHORT).show()
                        } else {
                            AlarmScheduler.scheduleTestInSeconds(context, "task", target.id, 5)
                            Toast.makeText(context, "Lock your phone now! Strong Alarm in 5s...", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF0B0C0E))
                ) {
                    Text("Test Strong (5s)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val target = state.anchors.firstOrNull()
                        if (target != null) {
                            AlarmScheduler.scheduleTestInSeconds(context, "anchor", target.id, 5)
                            Toast.makeText(context, "Firing Gentle Anchor in 5s...", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VesselColors.AnchorBorder)
                ) {
                    Text("Test Anchor (5s)", color = VesselColors.GoldText, fontSize = 12.sp)
                }
            }
        }
    }

    // Morning First-Open Toggle + Optional Custom Gem URL
    Surface(
        color = VesselColors.Card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Morning Calm First-Open Anchor", color = VesselColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Greets you calmly once each morning before showing tasks", color = VesselColors.TextSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = state.morningFirstOpenEnabled,
                    onCheckedChange = { on ->
                        val updated = VesselStore.update(context) { it.copy(morningFirstOpenEnabled = on) }
                        onStateChanged(updated)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = VesselColors.Gold, checkedTrackColor = VesselColors.GoldSoft)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Optional Custom Gem URL", color = VesselColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Leave blank to open your regular Gemini app directly. Paste a Gem link anytime if you create one.",
                    color = VesselColors.TextSecondary,
                    fontSize = 11.sp
                )
                OutlinedTextField(
                    value = gemUrlInput,
                    onValueChange = { gemUrlInput = it },
                    placeholder = { Text("https://gemini.google.com/gem/... (optional)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        val updated = VesselStore.update(context) { it.copy(gemUrl = gemUrlInput.trim()) }
                        onStateChanged(updated)
                        Toast.makeText(context, "Gemini link saved", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF0B0C0E))
                ) {
                    Text("Save Gemini Link", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0x45000000),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (granted) VesselColors.TrustBorder else VesselColors.CardBorder),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, color = VesselColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = VesselColors.TextSecondary, fontSize = 11.sp)
            }
            Surface(
                color = if (granted) VesselColors.EmeraldSoft else VesselColors.GoldSoft,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (granted) "ON" else "Enable",
                    color = if (granted) VesselColors.EmeraldText else VesselColors.GoldText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
