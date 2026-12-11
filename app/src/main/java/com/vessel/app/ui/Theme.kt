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
    // Pure AMOLED Obsidian & Smoked Glass Palette (Lumen x Horizon)
    val Bg = Color(0xFF04060A)
    val BgDeep = Color(0xFF020306)
    val SurfaceCard = Color(0xFF0C1017)
    val SurfaceElevated = Color(0xFF111620)
    val SurfaceBronze = Color(0xFF1A140C)
    val SurfaceEmerald = Color(0xFF0B1813)
    val BorderHairline = Color(0x16FFFFFF)
    val BorderGold = Color(0x40EAB84E)
    val BorderEmerald = Color(0x3D1EE091)
    val NavBg = Color(0xFF070A0F)

    // Luminous Accents
    val Gold = Color(0xFFEAB84E)
    val GoldDeep = Color(0xFFC98B22)
    val GoldSoft = Color(0x24EAB84E)
    val GoldText = Color(0xFFF6D98E)

    val Emerald = Color(0xFF1EE091)
    val EmeraldDeep = Color(0xFF0EA56B)
    val EmeraldSoft = Color(0x221EE091)
    val EmeraldText = Color(0xFF6EF5BC)

    // Typography
    val TextPrimary = Color(0xFFF5F4F0)
    val TextSecondary = Color(0xFF8D96A5)
    val TextMuted = Color(0xFF5A6373)
}

private val VesselDarkScheme = darkColorScheme(
    primary = VesselColors.Gold,
    onPrimary = Color(0xFF07080A),
    secondary = VesselColors.Emerald,
    onSecondary = Color(0xFF04130C),
    background = VesselColors.Bg,
    onBackground = VesselColors.TextPrimary,
    surface = VesselColors.SurfaceCard,
    onSurface = VesselColors.TextPrimary,
    surfaceVariant = VesselColors.SurfaceElevated,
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

        val launchIntent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(launchIntent)
                return
            } catch (_: Exception) {}
        }

        try {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        } catch (_: Exception) {}
    }
}
