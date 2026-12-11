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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.MicroPromise
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore
import java.util.UUID

/**
 * Consciousness, Anti-Scroll Pattern Interrupt, Self-Trust Micro-Promises & Daily Anchors.
 */
@Composable
fun MindTab(
    context: Context,
    state: VesselState,
    onStateChanged: (VesselState) -> Unit,
    onLaunchPopup: (String, String) -> Unit
) {
    var newPromiseTitle by remember { mutableStateOf("") }
    var newPromiseFallback by remember { mutableStateOf("") }
    var newBreakItem by remember { mutableStateOf("") }
    var breakBoxExpanded by remember { mutableStateOf(false) }

    // 1) EMERGENCY ANTI-SCROLL & CALM RESET CARD (Module 3)
    Surface(
        color = VesselColors.SurfaceBronze,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, VesselColors.BorderGold),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(VesselColors.GoldSoft),
                    contentAlignment = Alignment.Center
                ) {
                    VesselIcon(VesselGlyph.RESET, color = VesselColors.GoldText, size = 18.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("PATTERN INTERRUPT", color = VesselColors.GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Text("Break autopilot without shame", color = VesselColors.TextSecondary, fontSize = 12.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onLaunchPopup("scroll_rescue", "now") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                ) {
                    Text("Stuck Scrolling (10s)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                val calmAnchor = state.anchors.firstOrNull()
                if (calmAnchor != null) {
                    OutlinedButton(
                        onClick = { onLaunchPopup("anchor", calmAnchor.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VesselColors.BorderGold)
                    ) {
                        Text("Calm Reset (5s)", color = VesselColors.GoldText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }

            // Collapsible Break Box (Dopamine Swap Menu)
            Row(
                modifier = Modifier.fillMaxWidth().clickable { breakBoxExpanded = !breakBoxExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Break Box Swap Menu (${state.breakBoxItems.size} zero-friction off-ramps)",
                    color = VesselColors.TextSecondary,
                    fontSize = 11.sp
                )
                Text(if (breakBoxExpanded) "Hide" else "Edit", color = VesselColors.GoldText, fontSize = 11.sp)
            }

            if (breakBoxExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.breakBoxItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("· $item", color = VesselColors.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(
                                "Remove",
                                color = VesselColors.TextMuted,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable {
                                    val updated = VesselStore.update(context) { s ->
                                        s.copy(breakBoxItems = s.breakBoxItems.filterNot { it == item })
                                    }
                                    onStateChanged(updated)
                                }.padding(4.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newBreakItem,
                            onValueChange = { newBreakItem = it },
                            placeholder = { Text("Add dopamine off-ramp...", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Button(
                            onClick = {
                                val v = newBreakItem.trim()
                                if (v.isEmpty()) return@Button
                                val updated = VesselStore.update(context) { s -> s.copy(breakBoxItems = s.breakBoxItems + v) }
                                onStateChanged(updated)
                                newBreakItem = ""
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                        ) { Text("Add", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }

    // 2) SELF-TRUST MICRO-PROMISES (Forward-framed + Day-3 Fallbacks)
    Text(
        "SELF-TRUST MICRO-PROMISES",
        color = VesselColors.EmeraldText,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp
    )

    state.promises.forEach { p ->
        val keptToday = p.lastStatus != "pending" && p.lastDoneDate == VesselStore.todayKey()
        Surface(
            color = VesselColors.SurfaceEmerald,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VesselColors.BorderEmerald),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (keptToday) {
                    Surface(color = VesselColors.EmeraldSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VesselIcon(VesselGlyph.CHECK, color = VesselColors.EmeraldText, size = 14.dp)
                            Text(
                                "Word Kept Today (${if (p.lastStatus == "full") "Full Rep" else "Day-3 Save"})",
                                color = VesselColors.EmeraldText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val updated = VesselStore.update(context) { s -> VesselStore.completePromise(s, p.id, "full") }
                                onStateChanged(updated)
                                Toast.makeText(context, "Word Kept · Logged in Done tab", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
                        ) { Text("Kept Full", fontSize = 12.sp, fontWeight = FontWeight.Bold) }

                        OutlinedButton(
                            onClick = {
                                val updated = VesselStore.update(context) { s -> VesselStore.completePromise(s, p.id, "fallback") }
                                onStateChanged(updated)
                                Toast.makeText(context, "Day-3 Excuse Beaten · Chain Protected", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VesselColors.BorderGold)
                        ) { Text("Day-3 Save", color = VesselColors.GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }

    // Add Micro-Promise
    Surface(
        color = VesselColors.SurfaceCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VesselColors.BorderHairline),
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
                    shape = RoundedCornerShape(12.dp)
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
                        Toast.makeText(context, "Micro-Promise added", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
                ) { Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
            OutlinedTextField(
                value = newPromiseFallback,
                onValueChange = { newPromiseFallback = it },
                placeholder = { Text("Pre-wired Day-3 If-Then fallback (optional)...", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }

    // 3) DAILY CONSCIOUSNESS ANCHORS (Kabbalah, Presence, Meal, Morning)
    Spacer(Modifier.height(4.dp))
    Text(
        "DAILY CONSCIOUSNESS ANCHORS",
        color = VesselColors.GoldText,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp
    )

    state.anchors.forEach { a ->
        Surface(
            color = VesselColors.SurfaceCard,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, VesselColors.BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(a.label, color = VesselColors.GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (a.alertStyle == "strong") VesselColors.GoldSoft else Color(0x10FFFFFF),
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
                    Text(a.tradition.uppercase(), color = VesselColors.TextMuted, fontSize = 10.sp, letterSpacing = 0.7.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onLaunchPopup("anchor", a.id) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VesselColors.BorderGold)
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
