package com.vessel.app.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore

@Composable
fun VesselAppRoot(
    state: VesselState,
    startTab: Int,
    incomingSharedText: String,
    clipboardCandidate: String?,
    spokenText: String,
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

    Scaffold(
        containerColor = VesselColors.Bg,
        topBar = {
            TopStatusBar(
                state = state,
                onSwitchMode = {
                    val next = VesselStore.update(ctx) { it.copy(quietMode = !it.quietMode) }
                    onUpdateState(next)
                    val label = if (next.quietMode) "Gentle Mode ON" else "Strong Alarm ON"
                    Toast.makeText(ctx, label, Toast.LENGTH_SHORT).show()
                }
            )
        },
        bottomBar = {
            BottomTabStrip(current = selectedTab, onPick = { selectedTab = it })
        }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> FocusTab(
                    context = ctx,
                    state = state,
                    detectedClipboardImport = clipboardCandidate,
                    voiceCapturedText = spokenText,
                    onVoiceConsumed = onConsumeSpokenText,
                    onRequestVoiceInput = onStartVoiceCapture,
                    onQuickImportClipboard = { raw ->
                        val parsed = GeminiParser.parse(raw)
                        if (parsed.totalCount > 0) {
                            val next = applyParsedImport(ctx, parsed)
                            onUpdateState(next)
                            onHideClipboardBanner()
                            Toast.makeText(ctx, "Scheduled ${parsed.totalCount} items!", Toast.LENGTH_LONG).show()
                        }
                    },
                    onDismissClipboardBanner = onHideClipboardBanner,
                    onStateChanged = onUpdateState,
                    onLaunchPopup = onOpenPopup
                )

                1 -> AnchorsTab(
                    context = ctx,
                    state = state,
                    onStateChanged = onUpdateState,
                    onLaunchPopup = onOpenPopup
                )

                2 -> ImportTab(
                    context = ctx,
                    state = state,
                    importText = pasteBuffer,
                    onImportTextChange = { pasteBuffer = it },
                    onImportComplete = { next, count ->
                        onUpdateState(next)
                        pasteBuffer = ""
                        selectedTab = 0
                        Toast.makeText(ctx, "Scheduled $count items!", Toast.LENGTH_LONG).show()
                    }
                )

                else -> SetupTab(
                    context = ctx,
                    state = state,
                    onRequestNotifPermission = onAskNotificationPermission,
                    onStateChanged = onUpdateState
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TopStatusBar(state: VesselState, onSwitchMode: () -> Unit) {
    val cap = state.xpForNextLevel()
    val ratio = (state.xp.toFloat() / cap.toFloat()).coerceIn(0f, 1f)

    Surface(color = Color(0xFF101216), shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("LVL ${state.level}", color = VesselColors.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("·", color = VesselColors.TextMuted)
                        Text(state.rankTitle(), color = VesselColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    Text("${state.xp} / $cap XP", color = VesselColors.TextSecondary, fontSize = 11.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (state.quietMode) VesselColors.EmeraldSoft else VesselColors.GoldSoft,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier.clickable { onSwitchMode() }
                    ) {
                        Text(
                            text = if (state.quietMode) "Gentle" else "Strong",
                            color = if (state.quietMode) VesselColors.EmeraldText else VesselColors.GoldText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        color = VesselColors.EmeraldSoft,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VesselColors.TrustBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("◆", color = VesselColors.Emerald, fontSize = 12.sp)
                            Text("Trust ${state.selfTrust}", color = VesselColors.EmeraldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(99.dp)),
                color = VesselColors.Gold,
                trackColor = Color(0x16FFFFFF)
            )
        }
    }
}

@Composable
private fun BottomTabStrip(current: Int, onPick: (Int) -> Unit) {
    val items = listOf(
        Triple(0, "⚔", "Focus"),
        Triple(1, "✦", "Anchors"),
        Triple(2, "⇣", "Import"),
        Triple(3, "⚙", "A15 Setup")
    )
    Surface(color = VesselColors.NavBg, border = BorderStroke(1.dp, VesselColors.CardBorder)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            items.forEach { (idx, glyph, name) ->
                val active = current == idx
                Surface(
                    color = if (active) VesselColors.GoldSoft else Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).clickable { onPick(idx) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(glyph, fontSize = 16.sp, color = if (active) VesselColors.GoldText else VesselColors.TextSecondary)
                        Text(
                            name,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) VesselColors.GoldText else VesselColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
