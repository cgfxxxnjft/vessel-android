package com.vessel.app.ui

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.ConsciousnessAnchor
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.VesselStore
import com.vessel.app.data.VesselTask
import kotlinx.coroutines.delay
import java.util.Calendar

class PopupActivity : ComponentActivity() {

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var notifIdToClear: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val kind = intent.getStringExtra(AlarmScheduler.EXTRA_KIND) ?: "task"
        val id = intent.getStringExtra(AlarmScheduler.EXTRA_ID) ?: ""
        notifIdToClear = AlarmScheduler.requestCode(kind, id)

        val state = VesselStore.load(this)

        when (kind) {
            "scroll_rescue" -> {
                triggerGentlePulse()
                setContent {
                    VesselTheme {
                        ScrollRescuePopup(
                            breakBoxItems = state.breakBoxItems,
                            onCompleteReset = { journalNote ->
                                stopAlerts()
                                VesselStore.update(this) { s ->
                                    VesselStore.awardRewards(
                                        s.copy(stats = s.stats.copy(scrollResets = s.stats.scrollResets + 1)),
                                        xpGain = 20,
                                        trustGain = 1
                                    )
                                }
                                if (journalNote.isNotBlank()) {
                                    DeviceHelpers.copyToClipboard(this, "Scroll Check-In", journalNote)
                                }
                                Toast.makeText(this, "Autopilot broken · +1 Self-Trust", Toast.LENGTH_SHORT).show()
                                finish()
                            },
                            onClose = { stopAlerts(); finish() }
                        )
                    }
                }
            }

            "anchor" -> {
                val anchor = state.anchors.firstOrNull { it.id == id } ?: state.anchors.firstOrNull()
                if (anchor == null) {
                    finish()
                    return
                }
                val isStrong = anchor.alertStyle == "strong" && !state.quietMode
                if (isStrong) startStrongAlert() else triggerGentlePulse()

                setContent {
                    VesselTheme {
                        AnchorPopupScreen(
                            anchor = anchor,
                            onAcknowledge = {
                                stopAlerts()
                                clearNotification()
                                VesselStore.update(this) { s -> VesselStore.completeAnchor(s, anchor) }
                                Toast.makeText(this, "Presence Anchored · Logged in Done", Toast.LENGTH_SHORT).show()
                                finish()
                            }
                        )
                    }
                }
            }

            else -> {
                val task = state.tasks.firstOrNull { it.id == id } ?: state.tasks.firstOrNull { !it.done }
                if (task == null) {
                    finish()
                    return
                }
                val isGentle = state.quietMode || task.alertStyle == "gentle"
                if (isGentle) triggerGentlePulse() else startStrongAlert()

                setContent {
                    VesselTheme {
                        TaskPopupFlow(
                            task = task,
                            isGentle = isGentle,
                            onSilence = { stopAlerts() },
                            onDidIt = { fromLockIn ->
                                stopAlerts()
                                clearNotification()
                                AlarmScheduler.cancelTask(this, task.id)
                                VesselStore.update(this) { s ->
                                    VesselStore.completeTask(s, task.id, method = if (fromLockIn) "lockin" else "done")
                                }
                                Toast.makeText(this, "Logged in Done · +1 Self-Trust", Toast.LENGTH_SHORT).show()
                                finish()
                            },
                            onSnooze = { minutes, tomorrowNineAm ->
                                stopAlerts()
                                clearNotification()
                                val newMillis = if (tomorrowNineAm) {
                                    Calendar.getInstance().apply {
                                        add(Calendar.DAY_OF_YEAR, 1)
                                        set(Calendar.HOUR_OF_DAY, 9)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                    }.timeInMillis
                                } else {
                                    System.currentTimeMillis() + minutes * 60_000L
                                }
                                val label = if (tomorrowNineAm) "Tomorrow 9:00 AM" else GeminiParser.formatTime(newMillis)
                                val updated = VesselStore.update(this) { s ->
                                    s.copy(tasks = s.tasks.map { if (it.id == task.id) it.copy(scheduledMillis = newMillis, displayTime = label) else it })
                                }
                                updated.tasks.firstOrNull { it.id == task.id }?.let { AlarmScheduler.scheduleTask(this, it) }
                                Toast.makeText(this, "Rescheduled → $label", Toast.LENGTH_SHORT).show()
                                finish()
                            },
                            onDropClean = {
                                stopAlerts()
                                clearNotification()
                                AlarmScheduler.cancelTask(this, task.id)
                                VesselStore.update(this) { s ->
                                    s.copy(tasks = s.tasks.filterNot { it.id == task.id })
                                }
                                Toast.makeText(this, "Plan changed — dropped cleanly", Toast.LENGTH_SHORT).show()
                                finish()
                            },
                            onLogSkip = {
                                stopAlerts()
                                VesselStore.update(this) { s ->
                                    s.copy(
                                        tasks = s.tasks.map { if (it.id == task.id) it.copy(skips = it.skips + 1) else it },
                                        stats = s.stats.copy(skipped = s.stats.skipped + 1)
                                    )
                                }
                            },
                            onOpenGeminiRescue = { blocker, briefing ->
                                stopAlerts()
                                clearNotification()
                                val updated = VesselStore.update(this) { s ->
                                    val map = s.stats.excuses.toMutableMap()
                                    map[blocker] = (map[blocker] ?: 0) + 1
                                    s.copy(stats = s.stats.copy(excuses = map))
                                }
                                DeviceHelpers.copyToClipboard(this, "VESSEL Rescue Briefing", briefing)
                                Toast.makeText(this, "Briefing copied — paste straight into Gemini.", Toast.LENGTH_LONG).show()
                                dismissKeyguardIfNeeded()
                                DeviceHelpers.openGemini(this, updated.gemUrl)
                                finish()
                            },
                            onClose = {
                                stopAlerts()
                                clearNotification()
                                finish()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        stopAlerts()
        super.onDestroy()
    }

    private fun clearNotification() {
        if (notifIdToClear >= 0) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notifIdToClear)
        }
    }

    private fun dismissKeyguardIfNeeded() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, null)
        }
    }

    private fun getVibrator(): Vibrator {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    private fun startStrongAlert() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(applicationContext, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        } catch (_: Exception) {}

        try {
            vibrator = getVibrator()
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 450, 350, 450, 900), 0))
        } catch (_: Exception) {}
    }

    private fun triggerGentlePulse() {
        try {
            vibrator = getVibrator()
            vibrator?.vibrate(VibrationEffect.createOneShot(140L, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {}
    }

    private fun stopAlerts() {
        try { ringtone?.stop() } catch (_: Exception) {}
        ringtone = null
        try { vibrator?.cancel() } catch (_: Exception) {}
    }
}

private enum class PopupStage { ALERT, LOCKIN, LOCKIN_DONE, RESCUE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskPopupFlow(
    task: VesselTask,
    isGentle: Boolean,
    onSilence: () -> Unit,
    onDidIt: (Boolean) -> Unit,
    onSnooze: (Int, Boolean) -> Unit,
    onDropClean: () -> Unit,
    onLogSkip: () -> Unit,
    onOpenGeminiRescue: (String, String) -> Unit,
    onClose: () -> Unit
) {
    var stage by remember { mutableStateOf(PopupStage.ALERT) }
    var showReschedule by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1A140B), VesselColors.Bg, VesselColors.BgDeep))
            )
            .padding(24.dp)
    ) {
        when (stage) {
            PopupStage.ALERT -> {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (task.type == "boss") VesselColors.GoldSoft else VesselColors.EmeraldSoft,
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                text = if (task.type == "boss") "PRIORITY FOCUS" else "5-MIN QUEST",
                                color = if (task.type == "boss") VesselColors.GoldText else VesselColors.EmeraldText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Text(
                            text = "${if (isGentle) "Gentle" else "Strong Alarm"} · ${task.displayTime}",
                            color = VesselColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(80.dp).clip(CircleShape).background(VesselColors.GoldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            VesselIcon(VesselGlyph.BOLT, color = VesselColors.GoldText, size = 34.dp)
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = task.title,
                            color = VesselColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            lineHeight = 31.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Lights up your daily ring · +1 Self-Trust" +
                                if (task.skips > 0) " · Skipped ${task.skips}x" else "",
                            color = VesselColors.GoldText,
                            fontSize = 12.sp
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onSilence(); stage = PopupStage.LOCKIN },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                        ) { Text("Start 5-Min Lock-In (No More, No Less)", fontWeight = FontWeight.Bold, fontSize = 14.sp) }

                        Button(
                            onClick = { onDidIt(false) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
                        ) { Text("Completed — Log to Done", fontWeight = FontWeight.Bold, fontSize = 14.sp) }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onSilence(); showReschedule = !showReschedule },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, VesselColors.BorderHairline)
                            ) { Text("Snooze / Plan", color = VesselColors.TextPrimary, fontSize = 12.sp) }

                            OutlinedButton(
                                onClick = { onLogSkip(); stage = PopupStage.RESCUE },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, VesselColors.BorderGold)
                            ) { Text("Didn't Do It", color = VesselColors.GoldText, fontSize = 12.sp) }
                        }

                        if (showReschedule) {
                            Surface(
                                color = VesselColors.SurfaceCard,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, VesselColors.BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Zero guilt — choose the honest move:", color = VesselColors.TextSecondary, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(onClick = { onSnooze(15, false) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                                            Text("+15m", fontSize = 12.sp, color = VesselColors.TextPrimary)
                                        }
                                        OutlinedButton(onClick = { onSnooze(60, false) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                                            Text("+1h", fontSize = 12.sp, color = VesselColors.TextPrimary)
                                        }
                                        OutlinedButton(onClick = { onSnooze(0, true) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                                            Text("Tomorrow", fontSize = 11.sp, color = VesselColors.TextPrimary)
                                        }
                                    }
                                    OutlinedButton(onClick = onDropClean, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                        Text("Plan Changed — Drop Cleanly", fontSize = 12.sp, color = VesselColors.TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PopupStage.LOCKIN -> {
                var remaining by remember { mutableIntStateOf(300) }
                LaunchedEffect(Unit) {
                    while (remaining > 0) {
                        delay(1000L)
                        remaining -= 1
                    }
                    stage = PopupStage.LOCKIN_DONE
                }

                val progress = (300 - remaining) / 300f
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("5-MIN LOCK-IN", color = VesselColors.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                        Text("Exit", color = VesselColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.clickable { onClose() }.padding(6.dp))
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Stop at zero guilt-free.", color = VesselColors.TextSecondary, fontSize = 13.sp)
                        Spacer(Modifier.height(22.dp))
                        Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                            Canvas(modifier = Modifier.size(220.dp)) {
                                val sw = 12.dp.toPx()
                                drawArc(
                                    color = Color(0x18FFFFFF),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = sw, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(listOf(VesselColors.Gold, VesselColors.Emerald, VesselColors.Gold)),
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = Stroke(width = sw, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "%d:%02d".format(remaining / 60, remaining % 60),
                                color = VesselColors.TextPrimary,
                                fontSize = 52.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = task.title,
                            color = VesselColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = { stage = PopupStage.LOCKIN_DONE },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
                    ) { Text("Finished Early — Complete Lock-In", fontWeight = FontWeight.Bold) }
                }
            }

            PopupStage.LOCKIN_DONE -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(12.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Box(
                            modifier = Modifier.size(84.dp).clip(CircleShape).background(VesselColors.EmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            VesselIcon(VesselGlyph.CHECK, color = VesselColors.Emerald, size = 38.dp)
                        }
                        Spacer(Modifier.height(22.dp))
                        Text("5 Minutes Complete.", color = VesselColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "You kept your word and broke the wall. You have 100% permission to stop right here — or keep rolling if momentum kicked in.",
                            color = VesselColors.TextSecondary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 21.sp
                        )
                    }
                    Button(
                        onClick = { onDidIt(true) },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
                    ) { Text("Log Win & Close", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }

            PopupStage.RESCUE -> {
                val blockers = listOf("Feels too big", "Overthinking", "Low energy", "Perfectionism", "Scroll trance", "Emotional friction")
                var selectedBlocker by remember { mutableStateOf(blockers[0]) }
                var vizRunning by remember { mutableStateOf(false) }
                var vizSecs by remember { mutableIntStateOf(20) }

                LaunchedEffect(vizRunning) {
                    if (vizRunning) {
                        while (vizSecs > 0) {
                            delay(1000L)
                            vizSecs -= 1
                        }
                        vizRunning = false
                    }
                }

                val briefing = "I skipped [${task.title}] (skip #${task.skips + 1}, blocker: $selectedBlocker). Ask me 1 sharp shadow question using my context and shrink my next move to 5 minutes."

                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("FRICTION RESCUE · ZERO GUILT", color = VesselColors.GoldText, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
                        Text("Close", color = VesselColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.clickable { onClose() }.padding(6.dp))
                    }

                    Spacer(Modifier.height(14.dp))

                    Surface(
                        color = VesselColors.SurfaceCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, VesselColors.BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("STEP 1 · 20s FIRST-PERSON REHEARSAL", color = VesselColors.Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text("${vizSecs}s", color = VesselColors.GoldText, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            }
                            Text(
                                "Close your eyes and see the first 60 seconds through your own eyes (hands starting \"${task.title}\"). Do not picture finishing — just starting.",
                                color = VesselColors.TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                            LinearProgressIndicator(
                                progress = { (20 - vizSecs) / 20f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                                color = VesselColors.Gold,
                                trackColor = Color(0x1AFFFFFF)
                            )
                            OutlinedButton(
                                onClick = { vizSecs = 20; vizRunning = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VesselColors.BorderGold)
                            ) {
                                Text(
                                    text = when {
                                        vizRunning -> "Eyes closed — picture your hands starting..."
                                        vizSecs == 0 -> "Rehearsal Complete — Ready for 5 Min?"
                                        else -> "Run 20-Second Guided Rehearsal"
                                    },
                                    color = VesselColors.GoldText,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Surface(
                        color = VesselColors.SurfaceCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, VesselColors.BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("STEP 2 · NAME THE RESISTANCE (WOOP)", color = VesselColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                blockers.forEach { b ->
                                    val selected = b == selectedBlocker
                                    Surface(
                                        color = if (selected) VesselColors.GoldSoft else Color(0x0DFFFFFF),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (selected) VesselColors.Gold else VesselColors.BorderHairline),
                                        modifier = Modifier.clickable { selectedBlocker = b }
                                    ) {
                                        Text(
                                            b,
                                            color = if (selected) VesselColors.GoldText else VesselColors.TextSecondary,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = VesselColors.Bg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VesselColors.BorderHairline)
                            ) {
                                Text(
                                    briefing,
                                    color = VesselColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { stage = PopupStage.LOCKIN },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
                        ) { Text("That Shifted It — Start 5-Min Lock-In", fontWeight = FontWeight.Bold, fontSize = 13.sp) }

                        OutlinedButton(
                            onClick = { onOpenGeminiRescue(selectedBlocker, briefing) },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, VesselColors.BorderEmerald)
                        ) { Text("Copy Briefing & Open Gemini Coach", color = VesselColors.EmeraldText, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnchorPopupScreen(
    anchor: ConsciousnessAnchor,
    onAcknowledge: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF151912), VesselColors.Bg, VesselColors.BgDeep)))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = VesselColors.GoldSoft, shape = RoundedCornerShape(99.dp)) {
                    Text(
                        "CONSCIOUSNESS ANCHOR",
                        color = VesselColors.GoldText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(anchor.tradition, color = VesselColors.TextSecondary, fontSize = 12.sp)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                Box(
                    modifier = Modifier.size(96.dp).clip(CircleShape).background(VesselColors.GoldSoft),
                    contentAlignment = Alignment.Center
                ) {
                    VesselIcon(VesselGlyph.SPARKLE, color = VesselColors.GoldText, size = 40.dp)
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    anchor.label.uppercase(),
                    color = VesselColors.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "\"${anchor.prompt}\"",
                    color = VesselColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 29.sp
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Take one slow breath. Not a chore — just calm presence.",
                    color = VesselColors.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = onAcknowledge,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Gold, contentColor = Color(0xFF07080A))
            ) { Text("Received — Back to Presence", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
}

/**
 * Module 3: Emergency "Stuck Scrolling" 10-Second Kabbalistic Restriction + Micro-Journal + Break Box.
 */
@Composable
private fun ScrollRescuePopup(
    breakBoxItems: List<String>,
    onCompleteReset: (String) -> Unit,
    onClose: () -> Unit
) {
    var secs by remember { mutableIntStateOf(10) }
    var running by remember { mutableStateOf(false) }
    var microNote by remember { mutableStateOf("") }

    LaunchedEffect(running) {
        if (running) {
            while (secs > 0) {
                delay(1000L)
                secs -= 1
            }
            running = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14181E), VesselColors.Bg, VesselColors.BgDeep)))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SCROLL INTERRUPT · ZERO SHAME", color = VesselColors.GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Close", color = VesselColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.clickable { onClose() }.padding(6.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 18.dp)) {
                Surface(
                    color = VesselColors.SurfaceCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, VesselColors.BorderGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("10-SECOND RESTRICTION REP", color = VesselColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text("${secs}s", color = VesselColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "Put your phone face-down for 10 seconds and shift your body (stand up or stretch). Overriding reactivity expands your vessel.",
                            color = VesselColors.TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                        OutlinedButton(
                            onClick = { secs = 10; running = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VesselColors.BorderGold)
                        ) {
                            Text(
                                if (running) "Phone down — breathe slowly..." else if (secs == 0) "Restriction Rep Complete!" else "Start 10-Second Pause",
                                color = VesselColors.GoldText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Surface(
                    color = VesselColors.SurfaceCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, VesselColors.BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("1-LINE MICRO-JOURNAL", color = VesselColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                        OutlinedTextField(
                            value = microNote,
                            onValueChange = { microNote = it },
                            placeholder = { Text("What am I feeling or avoiding right now?", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Surface(
                    color = VesselColors.SurfaceEmerald,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, VesselColors.BorderEmerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("BREAK BOX · ZERO-FRICTION DOPAMINE SWAP", color = VesselColors.EmeraldText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                        breakBoxItems.forEach { item ->
                            Text("· $item", color = VesselColors.TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                    }
                }
            }

            Button(
                onClick = { onCompleteReset(microNote.trim()) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VesselColors.Emerald, contentColor = Color(0xFF04140D))
            ) { Text("Autopilot Broken — Back to Presence (+1 Trust)", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        }
    }
}
