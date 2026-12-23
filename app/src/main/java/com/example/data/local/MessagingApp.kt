package com.example.data.local

import androidx.compose.ui.graphics.Color

enum class MessagingApp(
    val id: String,
    val displayNameEn: String,
    val displayNameBn: String,
    val packageNames: List<String>,
    val accentColor: Color,
    val shortCode: String
) {
    WHATSAPP(
        id = "WHATSAPP",
        displayNameEn = "WhatsApp",
        displayNameBn = "হোয়াটসঅ্যাপ",
        packageNames = listOf("com.whatsapp"),
        accentColor = Color(0xFF25D366),
        shortCode = "WA"
    ),
    WHATSAPP_BUSINESS(
        id = "WHATSAPP_BUSINESS",
        displayNameEn = "WA Business",
        displayNameBn = "হোয়াটসঅ্যাপ বিজনেস",
        packageNames = listOf("com.whatsapp.w4b"),
        accentColor = Color(0xFF128C7E),
        shortCode = "WB"
    ),
    MESSENGER(
        id = "MESSENGER",
        displayNameEn = "Messenger",
        displayNameBn = "মেসেঞ্জার",
        packageNames = listOf("com.facebook.orca", "com.facebook.mlite"),
        accentColor = Color(0xFF0084FF),
        shortCode = "MS"
    ),
    INSTAGRAM(
        id = "INSTAGRAM",
        displayNameEn = "Instagram",
        displayNameBn = "ইনস্টাগ্রাম",
        packageNames = listOf("com.instagram.android"),
        accentColor = Color(0xFFE1306C),
        shortCode = "IG"
    ),
    TELEGRAM(
        id = "TELEGRAM",
        displayNameEn = "Telegram",
        displayNameBn = "টেলিগ্রাম",
        packageNames = listOf("org.telegram.messenger", "org.telegram.messenger.web"),
        accentColor = Color(0xFF26A5E4),
        shortCode = "TG"
    ),
    SMS(
        id = "SMS",
        displayNameEn = "Messages",
        displayNameBn = "এসএমএস",
        packageNames = listOf("com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging"),
        accentColor = Color(0xFF38BDF8),
        shortCode = "SMS"
    ),
    OTHER(
        id = "OTHER",
        displayNameEn = "Other App",
        displayNameBn = "অন্যান্য অ্যাপ",
        packageNames = emptyList(),
        accentColor = Color(0xFF8B5CF6),
        shortCode = "APP"
    );

    fun displayName(isBengali: Boolean): String = if (isBengali) displayNameBn else displayNameEn

    companion object {
        val primaryApps: List<MessagingApp> = listOf(
            WHATSAPP,
            WHATSAPP_BUSINESS,
            MESSENGER,
            INSTAGRAM,
            TELEGRAM,
            SMS
        )

        fun fromPackageName(packageName: String): MessagingApp {
            return primaryApps.firstOrNull { app -> packageName in app.packageNames } ?: OTHER
        }

        fun fromId(id: String): MessagingApp {
            return entries.firstOrNull { it.id == id } ?: OTHER
        }
    }
}
