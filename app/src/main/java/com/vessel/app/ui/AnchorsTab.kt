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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.MicroPromise
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore
import java.util.UUID

@Composable
fun AnchorsTab(
    context: Context,
    state: VesselState,
    onStateChanged: (VesselState) -> Unit,
    onLaunchPopup: (String, String) -> Unit
) {
    var newPromiseTitle by remember { mutableStateOf("") }
    var newPromiseFallback by remember { mutableStateOf("") }

    // 1-Tap Instant Calm / De-Overthink Button
    val morningAnchor = state.anchors.firstOrNull()
    if (morningAnchor != null) {
        Button(
            onClick = { onLaunchPopup("anchor", morningAnchor.id) },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = VesselColors.GoldSoft,
                contentColor = VesselColors.GoldText
            ),
            border = BorderStroke(1.dp, VesselColors.AnchorBorder)
        ) {
            Text("✦ Calm Down / Stop Overthinking Now (5s Anchor)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }

    // Self-Trust Micro-Promises Ledger
    Text("◆ SELF-TRUST MICRO-PROMISES", color = VesselColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Text(
        "100% forward-framed. Every kept word—including Day-3 fallbacks—compounds Self-Trust.",
        color = VesselColors.TextSecondary,
        fontSize = 12.sp
    )

    state.promises.forEach { p ->
        val keptToday = p.lastStatus != "pending" && p.lastDoneDate == VesselStore.todayKey()
        Surface(
            color = VesselColors.TrustCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VesselColors.TrustBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(p.title, color = VesselColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("If-Then Fallback: ${p.fallback}", color = VesselColors.EmeraldText, fontSize = 11.sp)
                    }
                    Surface(color = VesselColors.EmeraldSoft, shape = RoundedCornerShape(99.dp)) {
                        Text(
                            "${p.streak}d",
                            color = VesselColors.EmeraldText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (keptToday) {
                    Surface(color = VesselColors.EmeraldSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "✓ Word Kept Today (${if (p.lastStatus == "full") "Full Rep" else "Day-3 Fallback Rep"})",
                            color = VesselColors.EmeraldText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val updated = VesselStore.update(context) { s ->
                                    VesselStore.awardRewards(
                                        s.copy(
                                            promises = s.promises.map {
                                                if (it.id == p.id) it.copy(
                                                    streak = it.streak + 1,
                                                    lastStatus = "full",
                                                    lastDoneDate = VesselStore.todayKey()
                                                ) else it
                                            }
                                        ),
                                        30,
                                        1
                                    )
                                }
                                onStateChanged(updated)
                                Toast.makeText(context, "Word Kept! +30 XP · +1 Trust", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF06130E))
                        ) {
                            Text("✓ Kept Full (+30)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val updated = VesselStore.update(context) { s ->
                                    VesselStore.awardRewards(
                                        s.copy(
                                            promises = s.promises.map {
                                                if (it.id == p.id) it.copy(
                                                    streak = it.streak + 1,
                                                    lastStatus = "fallback",
                                                    lastDoneDate = VesselStore.todayKey()
                                                ) else it
                                            },
                                            stats = s.stats.copy(fallbacksUsed = s.stats.fallbacksUsed + 1)
                                        ),
                                        15,
                                        1
                                    )
                                }
                                onStateChanged(updated)
                                Toast.makeText(context, "Day-3 Excuse Beaten! +15 XP · +1 Trust", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VesselColors.TrustBorder)
                        ) {
                            Text("↺ Fallback (+15)", color = VesselColors.EmeraldText, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    // Add Micro-Promise
    Surface(
        color = VesselColors.Card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VesselColors.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newPromiseTitle,
                    onValueChange = { newPromiseTitle = it },
                    placeholder = { Text("New micro-promise (e.g. 5 Pull-Ups)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                )
                Button(
                    onClick = {
                        val t = newPromiseTitle.trim()
                        if (t.isEmpty()) return@Button
                        val fb = newPromiseFallback.trim().ifEmpty { "Do 20% version — zero zero-days" }
                        val updated = VesselStore.update(context) { s ->
                            s.copy(promises = s.promises + MicroPromise("p_${UUID.randomUUID().toString().take(8)}", t, fb))
                        }
                        onStateChanged(updated)
                        newPromiseTitle = ""
                        newPromiseFallback = ""
                        Toast.makeText(context, "Micro-Promise locked in", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF06130E))
                ) { Text("+ Add", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
            OutlinedTextField(
                value = newPromiseFallback,
                onValueChange = { newPromiseFallback = it },
                placeholder = { Text("Optional Day-3 If-Then fallback...", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
        }
    }

    // Daily Consciousness Anchors
    Spacer(Modifier.height(4.dp))
    Text("✦ DAILY CONSCIOUSNESS ANCHORS", color = VesselColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

    state.anchors.forEach { a ->
        Surface(
            color = VesselColors.AnchorCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VesselColors.AnchorBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(a.label, color = VesselColors.GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (a.alertStyle == "strong") VesselColors.GoldSoft else Color(0x14FFFFFF),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable {
                                val nextStyle = if (a.alertStyle == "strong") "gentle" else "strong"
                                val updated = VesselStore.update(context) { s ->
                                    s.copy(anchors = s.anchors.map { if (it.id == a.id) it.copy(alertStyle = nextStyle) else it })
                                }
                                onStateChanged(updated)
                            }
                        ) {
                            Text(
                                if (a.alertStyle == "strong") "Strong" else "Gentle",
                                color = if (a.alertStyle == "strong") VesselColors.GoldText else VesselColors.TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(a.displayTime, color = VesselColors.TextSecondary, fontSize = 12.sp)
                    }
                }
                Text("\"${a.prompt}\"", color = VesselColors.TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(a.tradition.uppercase(), color = VesselColors.TextMuted, fontSize = 10.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onLaunchPopup("anchor", a.id) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VesselColors.AnchorBorder)
                        ) { Text("Preview", color = VesselColors.GoldText, fontSize = 11.sp) }

                        Switch(
                            checked = a.enabled,
                            onCheckedChange = { on ->
                                val updated = VesselStore.update(context) { s ->
                                    s.copy(anchors = s.anchors.map { if (it.id == a.id) it.copy(enabled = on) else it })
                                }
                                updated.anchors.firstOrNull { it.id == a.id }?.let {
                                    if (on) AlarmScheduler.scheduleAnchorNext(context, it) else AlarmScheduler.cancelAnchor(context, it.id)
                                }
                                onStateChanged(updated)
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = VesselColors.Gold, checkedTrackColor = VesselColors.GoldSoft)
                        )
                    }
                }
            }
        }
    }
}
