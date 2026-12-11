package com.vessel.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object VesselColors {
    val Bg = Color(0xFF0D0F12)
    val BgDeep = Color(0xFF090A0D)
    val Card = Color(0xFF15181E)
    val CardBorder = Color(0x18FFFFFF)
    val BossCard = Color(0xFF1C1613)
    val BossBorder = Color(0x4AD97706)
    val TrustCard = Color(0xFF111B17)
    val TrustBorder = Color(0x3D10B981)
    val AnchorCard = Color(0xFF141816)
    val AnchorBorder = Color(0x38D4AF37)

    val Gold = Color(0xFFE5A93B)
    val GoldSoft = Color(0x28E5A93B)
    val GoldText = Color(0xFFF6D28B)
    val Emerald = Color(0xFF10B981)
    val EmeraldSoft = Color(0x2610B981)
    val EmeraldText = Color(0xFF6EE7B7)

    val TextPrimary = Color(0xFFF3F1EC)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
    val NavBg = Color(0xFF0B0D10)
}

private val VesselDarkScheme = darkColorScheme(
    primary = VesselColors.Gold,
    onPrimary = Color(0xFF0B0C0E),
    secondary = VesselColors.Emerald,
    onSecondary = Color(0xFF05140E),
    background = VesselColors.Bg,
    onBackground = VesselColors.TextPrimary,
    surface = VesselColors.Card,
    onSurface = VesselColors.TextPrimary,
    surfaceVariant = Color(0xFF1E222A),
    onSurfaceVariant = VesselColors.TextSecondary
)

@Composable
fun VesselTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VesselDarkScheme,
        content = content
    )
}

object DeviceHelpers {
    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(context: Context): String? {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            if (!cm.hasPrimaryClip()) return null
            val item = cm.primaryClip?.getItemAt(0) ?: return null
            item.coerceToText(context)?.toString()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Opens either the user's saved Custom Gem URL, or launches the Gemini Android app directly
     * (works with any regular Gemini chat!), falling back cleanly to gemini.google.com in browser.
     */
    fun openGemini(context: Context, customGemUrl: String) {
        val cleanUrl = customGemUrl.trim()
        if (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {}
        }

        // Try native Gemini Android app first
        val launchIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(launchIntent)
                return
            } catch (_: Exception) {}
        }

        // Fallback to Gemini web
        try {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        } catch (_: Exception) {}
    }
}
