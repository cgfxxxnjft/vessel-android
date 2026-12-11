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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vessel.app.BuildConfig
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.AppUpdater
import com.vessel.app.data.CloudSyncClient
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.UpdateInfo
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore
import kotlinx.coroutines.launch

/**
 * Gemini Sync Hub + Live Cloud MCP Bridge + 1-Tap In-App Updater + Samsung A15 Permissions.
 */
@Composable
fun SyncSetupTab(
    context: Context,
    state: VesselState,
    importText: String,
    availableUpdate: UpdateInfo?,
    onImportTextChange: (String) -> Unit,
    onUpdateFound: (UpdateInfo?) -> Unit,
    onRequestNotifPermission: () -> Unit,
    onStateChanged: (VesselState) -> Unit,
    onImportComplete: (VesselState, Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var gemUrlInput by remember(state.gemUrl) { mutableStateOf(state.gemUrl) }
    var cloudUrlInput by remember(state.cloudSyncUrl) { mutableStateOf(state.cloudSyncUrl) }
    var cloudTokenInput by remember(state.cloudSyncToken) { mutableStateOf(state.cloudSyncToken) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var syncingCloud by remember { mutableStateOf(false) }

    // 1) 1-TAP IN-APP AUTO-UPDATER
    Surface(
        color = if (availableUpdate != null) VesselColors.SurfaceEmerald else VesselColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (availableUpdate != null) VesselColors.BorderEmerald else VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VesselIcon(VesselGlyph.DOWNLOAD, color = VesselColors.EmeraldText, size = 16.dp)
                    Column {
                        Text("IN-APP UPDATER", color = VesselColors.EmeraldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                        Text("Installed: v${BuildConfig.VERSION_NAME}", color = VesselColors.TextSecondary, fontSize = 11.sp)
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (checkingUpdate) return@OutlinedButton
                        checkingUpdate = true
                        scope.launch {
                            val found = AppUpdater.checkForUpdate()
                            checkingUpdate = false
                            onUpdateFound(found)
                            if (found == null) {
                                Toast.makeText(context, "You are on the latest version (v${BuildConfig.VERSION_NAME})", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, VesselColors.BorderHairline)
                ) {
                    Text(if (checkingUpdate) "Checking..." else "Check Now", color = VesselColors.TextPrimary, fontSize = 11.sp)
                }
            }

            if (availableUpdate != null) {
                Text(
                    "Update v${availableUpdate.versionName} is ready — tap below to download & update in-place without losing any local data.",
                    color = VesselColors.TextPrimary,
                    fontSize = 12.sp
                )
                if (downloadingUpdate) {
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp)),
                        color = VesselColors.Emerald,
                        trackColor = Color(0x1AFFFFFF)
                    )
                }
                Button(
                    onClick = {
                        if (downloadingUpdate) return@Button
                        downloadingUpdate = true
                        downloadProgress = 0f
                        scope.launch {
                            val res = AppUpdater.downloadAndInstall(context, availableUpdate.downloadUrl) { p ->
                                downloadProgress = p
                            }
                            downloadingUpdate = false
                            res.onFailure {
                                Toast.makeText(context, "Download failed: ${it.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
                ) {
                    Text(
                        if (downloadingUpdate) "Downloading ${(downloadProgress * 100).toInt()}%..." else "Install Update v${availableUpdate.versionName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    // 2) GEMINI FULL SYNC BRIDGE (Zero-API — works with Regular Chat or Custom Gem)
    Surface(
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BorderGold),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("GEMINI ORGANIZER SYNC", color = VesselColors.GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text(
                "Talk through your tasks, anchors, promises, and active belief in Gemini, then paste or Share Gemini's sync block back here.",
                color = VesselColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        DeviceHelpers.copyToClipboard(context, "VESSEL Organizer Prompt", VesselStore.universalGeminiPrompt())
                        Toast.makeText(context, "Prompt copied — paste in Gemini!", Toast.LENGTH_LONG).show()
                        DeviceHelpers.openGemini(context, state.gemUrl)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) { Text("Open Gemini", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                OutlinedButton(
                    onClick = {
                        val pulse = VesselStore.buildWeeklyPulse(state)
                        DeviceHelpers.copyToClipboard(context, "VESSEL Weekly Pulse", pulse)
                        Toast.makeText(context, "Weekly Pulse copied — paste in Gemini!", Toast.LENGTH_LONG).show()
                        DeviceHelpers.openGemini(context, state.gemUrl)
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VesselColors.BorderEmerald)
                ) { Text("Send Pulse", color = VesselColors.EmeraldText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PASTE SYNC BLOCK", color = VesselColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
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
            }

            OutlinedTextField(
                value = importText,
                onValueChange = onImportTextChange,
                minLines = 4,
                maxLines = 8,
                placeholder = {
                    Text(
                        "BOSS | 2:30 PM | Priority task\nQUEST | 5:30 PM | 5-min desk clear\nANCHOR | 7:30 AM | Calm intention\nPROMISE | 5 Pull-Ups | Day-3: 2 pull-ups\nBELIEF | When I give my word, it gets done",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = VesselColors.TextMuted
                    )
                },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = VesselColors.TextPrimary),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Button(
                onClick = {
                    val parsed = GeminiParser.parse(importText)
                    if (parsed.totalCount == 0) {
                        Toast.makeText(context, "No valid VESSEL lines found.", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val updated = CloudSyncClient.applyParsedChanges(context, state, parsed)
                    onImportComplete(updated, parsed.totalCount)
                },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
            ) { Text("Parse & Apply All Updates", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
    }

    // 3) OPTIONAL LIVE @VESSEL CLOUD MCP SERVER SYNC (Zero Copy/Paste Ready!)
    Surface(
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("LIVE @VESSEL CLOUD SYNC", color = VesselColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (state.lastSyncLabel.isNotBlank()) {
                    Text(state.lastSyncLabel, color = VesselColors.EmeraldText, fontSize = 11.sp)
                }
            }
            Text(
                "Connect a personal free Cloud MCP Server URL here so talking to @VESSEL inside regular Gemini updates this phone automatically.",
                color = VesselColors.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            OutlinedTextField(
                value = cloudUrlInput,
                onValueChange = { cloudUrlInput = it },
                placeholder = { Text("https://vessel-mcp.your-worker.workers.dev (optional)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            OutlinedTextField(
                value = cloudTokenInput,
                onValueChange = { cloudTokenInput = it },
                placeholder = { Text("Private sync token (optional)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val updated = VesselStore.update(context) {
                            it.copy(cloudSyncUrl = cloudUrlInput.trim(), cloudSyncToken = cloudTokenInput.trim())
                        }
                        onStateChanged(updated)
                        Toast.makeText(context, "Cloud Sync settings saved", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Save", color = VesselColors.TextPrimary, fontSize = 12.sp) }

                Button(
                    onClick = {
                        if (syncingCloud) return@Button
                        val saved = VesselStore.update(context) {
                            it.copy(cloudSyncUrl = cloudUrlInput.trim(), cloudSyncToken = cloudTokenInput.trim())
                        }
                        onStateChanged(saved)
                        syncingCloud = true
                        scope.launch {
                            val res = CloudSyncClient.syncWithCloud(context, saved)
                            syncingCloud = false
                            res.onSuccess { fresh ->
                                onStateChanged(fresh)
                                Toast.makeText(context, "Cloud sync complete!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Cloud sync unavailable", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) { Text(if (syncingCloud) "Syncing..." else "Sync Now", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
    }

    // 4) SAMSUNG GALAXY A15 PERMISSIONS + LIVE 5-SECOND TEST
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
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("SAMSUNG A15 ALARM SETUP", color = VesselColors.GoldText, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.1.sp)

            SetupPermissionRow("1. Notifications", "Allow alerts on Android 13+", notifGranted, onRequestNotifPermission)
            SetupPermissionRow("2. Full-Screen Alerts", "Wakes lock screen like Strong alert", fullScreenGranted) {
                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                } else {
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                try { context.startActivity(intent) } catch (_: Exception) {}
            }
            SetupPermissionRow("3. Appear on Top", "Pops over other apps when unlocked", overlayGranted) {
                try { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) } catch (_: Exception) {}
            }
            SetupPermissionRow("4. Alarms & Reminders", "Exact-minute firing immune to Doze", exactGranted) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) } catch (_: Exception) {}
                }
            }
            SetupPermissionRow("5. Battery Unrestricted", "Prevents One UI Deep Sleep kills", batteryUnrestricted) {
                try {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
                } catch (_: Exception) {
                    try { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Exception) {}
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val target = state.tasks.firstOrNull { !it.done }
                        if (target == null) Toast.makeText(context, "Add an active task first", Toast.LENGTH_SHORT).show()
                        else {
                            AlarmScheduler.scheduleTestInSeconds(context, "task", target.id, 5)
                            Toast.makeText(context, "Lock phone now — Strong Alarm in 5s!", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) { Text("Test Strong (5s)", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                OutlinedButton(
                    onClick = {
                        val target = state.anchors.firstOrNull()
                        if (target != null) {
                            AlarmScheduler.scheduleTestInSeconds(context, "anchor", target.id, 5)
                            Toast.makeText(context, "Gentle Anchor in 5s...", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VesselColors.BorderGold)
                ) { Text("Test Anchor (5s)", color = VesselColors.GoldText, fontSize = 12.sp) }
            }
        }
    }

    // 5) MORNING FIRST-OPEN & OPTIONAL CUSTOM GEM LINK
    Surface(
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Morning Calm First-Open", color = VesselColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Greets you gently once each morning before showing tasks", color = VesselColors.TextSecondary, fontSize = 11.sp)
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
                OutlinedTextField(
                    value = gemUrlInput,
                    onValueChange = { gemUrlInput = it },
                    placeholder = { Text("Leave blank for regular Gemini app", fontSize = 11.sp) },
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
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) { Text("Save Gem Link", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun SetupPermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = VesselColors.Bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (granted) VesselColors.BorderEmerald else VesselColors.BorderHairline),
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
