package com.vessel.app.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vessel.app.data.CloudSyncClient
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.UpdateInfo
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore

@Composable
fun VesselAppRoot(
    state: VesselState,
    startTab: Int,
    incomingSharedText: String,
    clipboardCandidate: String?,
    spokenText: String,
    availableUpdate: UpdateInfo?,
    onUpdateFound: (UpdateInfo?) -> Unit,
    onConsumeSpokenText: () -> Unit,
    onHideClipboardBanner: () -> Unit,
    onStartVoiceCapture: () -> Unit,
    onAskNotificationPermission: () -> Unit,
    onUpdateState: (VesselState) -> Unit,
    onOpenPopup: (String, String) -> Unit
) {
    val ctx = LocalContext.current
    var selectedTab by remember(startTab) { mutableIntStateOf(startTab) }
    var pasteBuffer by remember(incomingSharedText) { mutableStateOf(incomingSharedText) }

    val (todayDone, todayTotal) = remember(state) { VesselStore.todayTaskRatio(state) }

    Scaffold(
        containerColor = VesselColors.Bg,
        topBar = {
            LumenTopBar(
                tab = selectedTab,
                todayDone = todayDone,
                todayTotal = todayTotal,
                state = state,
                availableUpdate = availableUpdate,
                onTapUpdate = { selectedTab = 3 },
                onSwitchMode = {
                    val next = VesselStore.update(ctx) { it.copy(quietMode = !it.quietMode) }
                    onUpdateState(next)
                    Toast.makeText(
                        ctx,
                        if (next.quietMode) "Gentle Mode ON" else "Strong Alarm Default ON",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        },
        bottomBar = {
            LumenBottomNav(current = selectedTab, onPick = { selectedTab = it })
        }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (selectedTab) {
                0 -> TodayTab(
                    context = ctx,
                    state = state,
                    detectedClipboardImport = clipboardCandidate,
                    voiceCapturedText = spokenText,
                    onVoiceConsumed = onConsumeSpokenText,
                    onRequestVoiceInput = onStartVoiceCapture,
                    onQuickImportClipboard = { raw ->
                        val parsed = GeminiParser.parse(raw)
                        if (parsed.totalCount > 0) {
                            val next = CloudSyncClient.applyParsedChanges(ctx, state, parsed)
                            onUpdateState(next)
                            onHideClipboardBanner()
                            Toast.makeText(ctx, "Synced ${parsed.totalCount} updates from Gemini!", Toast.LENGTH_LONG).show()
                        }
                    },
                    onDismissClipboardBanner = onHideClipboardBanner,
                    onStateChanged = onUpdateState,
                    onLaunchPopup = onOpenPopup
                )

                1 -> DoneTab(
                    context = ctx,
                    state = state,
                    onStateChanged = onUpdateState
                )

                2 -> MindTab(
                    context = ctx,
                    state = state,
                    onStateChanged = onUpdateState,
                    onLaunchPopup = onOpenPopup
                )

                else -> SyncSetupTab(
                    context = ctx,
                    state = state,
                    importText = pasteBuffer,
                    availableUpdate = availableUpdate,
                    onImportTextChange = { pasteBuffer = it },
                    onUpdateFound = onUpdateFound,
                    onRequestNotifPermission = onAskNotificationPermission,
                    onStateChanged = onUpdateState,
                    onImportComplete = { next, count ->
                        onUpdateState(next)
                        pasteBuffer = ""
                        selectedTab = 0
                        Toast.makeText(ctx, "Applied $count updates!", Toast.LENGTH_LONG).show()
                    }
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun LumenTopBar(
    tab: Int,
    todayDone: Int,
    todayTotal: Int,
    state: VesselState,
    availableUpdate: UpdateInfo?,
    onTapUpdate: () -> Unit,
    onSwitchMode: () -> Unit
) {
    val heading = when (tab) {
        0 -> "Today"
        1 -> "Done"
        2 -> "Mind"
        else -> "Sync"
    }
    val subtitle = when (tab) {
        0 -> "${VesselStore.shortWeekdayHeader()} · $todayDone of $todayTotal Complete"
        1 -> "${state.selfTrust} Self-Trust · Proof Wall"
        2 -> "Presence · Micro-Promises · Rescue"
        else -> if (state.cloudSyncUrl.isNotBlank()) "Cloud Sync & A15 Setup" else "Gemini Bridge & A15 Setup"
    }

    Surface(color = VesselColors.Bg, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = heading,
                        color = VesselColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = subtitle,
                        color = VesselColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (availableUpdate != null) {
                        Surface(
                            color = VesselColors.EmeraldSoft,
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, VesselColors.BorderEmerald),
                            modifier = Modifier.clickable { onTapUpdate() }
                        ) {
                            Text(
                                "v${availableUpdate.versionName}",
                                color = VesselColors.EmeraldText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        color = VesselColors.SurfaceCard,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, VesselColors.BorderHairline),
                        modifier = Modifier.clickable { onSwitchMode() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (state.quietMode) VesselColors.Emerald else VesselColors.Gold)
                            )
                            Text(
                                text = if (state.quietMode) "Gentle" else "Strong",
                                color = VesselColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LumenBottomNav(current: Int, onPick: (Int) -> Unit) {
    val items = listOf(
        Triple(0, VesselGlyph.TODAY, "Today"),
        Triple(1, VesselGlyph.CHECK, "Done"),
        Triple(2, VesselGlyph.SPARKLE, "Mind"),
        Triple(3, VesselGlyph.SYNC, "Sync")
    )

    Surface(
        color = VesselColors.NavBg,
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { (idx, glyph, label) ->
                val active = current == idx
                Surface(
                    color = if (active) VesselColors.GoldSoft else Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).clickable { onPick(idx) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VesselIcon(
                            glyph = glyph,
                            color = if (active) VesselColors.GoldText else VesselColors.TextMuted,
                            size = 18.dp
                        )
                        Text(
                            text = label,
                            color = if (active) VesselColors.GoldText else VesselColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
