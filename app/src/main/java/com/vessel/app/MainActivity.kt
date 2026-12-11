package com.vessel.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vessel.app.alarm.AlarmReceiver
import com.vessel.app.alarm.AlarmScheduler
import com.vessel.app.data.GeminiParser
import com.vessel.app.data.VesselState
import com.vessel.app.data.VesselStore
import com.vessel.app.ui.DeviceHelpers
import com.vessel.app.ui.PopupActivity
import com.vessel.app.ui.VesselAppRoot
import com.vessel.app.ui.VesselTheme
import java.util.Calendar

class MainActivity : ComponentActivity() {

    private var appState by mutableStateOf(VesselState())
    private var startTab by mutableIntStateOf(0)
    private var incomingSharedText by mutableStateOf("")
    private var clipboardCandidate by mutableStateOf<String?>(null)
    private var lastDismissedClipboard by mutableStateOf<String?>(null)
    private var spokenText by mutableStateOf("")

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val best = matches?.firstOrNull()?.trim()
            if (!best.isNullOrBlank()) {
                spokenText = best
            }
        }
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Toast.makeText(this, "Notifications enabled!", Toast.LENGTH_SHORT).show()
        }
        // Refresh state so Setup checklist re-checks live permissions
        appState = VesselStore.load(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AlarmReceiver.ensureChannels(this)
        appState = VesselStore.load(this)
        AlarmScheduler.rescheduleAll(this)

        handleIncomingIntent(intent)
        maybeTriggerMorningCalmAnchor()

        setContent {
            VesselTheme {
                VesselAppRoot(
                    state = appState,
                    startTab = startTab,
                    incomingSharedText = incomingSharedText,
                    clipboardCandidate = clipboardCandidate,
                    spokenText = spokenText,
                    onConsumeSpokenText = { spokenText = "" },
                    onHideClipboardBanner = {
                        lastDismissedClipboard = clipboardCandidate
                        clipboardCandidate = null
                    },
                    onStartVoiceCapture = { launchAndroidVoiceInput() },
                    onAskNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onUpdateState = { appState = it },
                    onOpenPopup = { kind, id ->
                        val popup = Intent(this, PopupActivity::class.java).apply {
                            putExtra(AlarmScheduler.EXTRA_KIND, kind)
                            putExtra(AlarmScheduler.EXTRA_ID, id)
                        }
                        startActivity(popup)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        appState = VesselStore.load(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            checkClipboardForGeminiImport()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!shared.isNullOrBlank()) {
                incomingSharedText = shared
                startTab = 2 // Jump straight to Import tab
                Toast.makeText(this, "Shared from Gemini — tap Parse & Schedule!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkClipboardForGeminiImport() {
        val clip = DeviceHelpers.readClipboardText(this)?.trim()
        if (!clip.isNullOrBlank() &&
            clip != lastDismissedClipboard &&
            GeminiParser.looksLikeImportBlock(clip)
        ) {
            clipboardCandidate = clip
        } else if (clip.isNullOrBlank() || !GeminiParser.looksLikeImportBlock(clip)) {
            clipboardCandidate = null
        }
    }

    private fun maybeTriggerMorningCalmAnchor() {
        val s = appState
        if (!s.morningFirstOpenEnabled) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val today = VesselStore.todayKey()
        if (hour in 5..11 && s.lastMorningAnchorDate != today) {
            val morningAnchor = s.anchors.firstOrNull { it.hour < 11 } ?: s.anchors.firstOrNull() ?: return
            val updated = VesselStore.update(this) { it.copy(lastMorningAnchorDate = today) }
            appState = updated
            val popup = Intent(this, PopupActivity::class.java).apply {
                putExtra(AlarmScheduler.EXTRA_KIND, "anchor")
                putExtra(AlarmScheduler.EXTRA_ID, morningAnchor.id)
            }
            startActivity(popup)
        }
    }

    private fun launchAndroidVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a task for VESSEL...")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Voice recognition unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
