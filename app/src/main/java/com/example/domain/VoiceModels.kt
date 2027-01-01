package com.example.domain

import android.telecom.PhoneAccountHandle
import androidx.compose.runtime.Immutable

enum class AppLanguage(val code: String, val displayLabel: String) {
    ROMAN_URDU("ur", "Roman Urdu"),
    ENGLISH("en", "English")
}

enum class VoicePreference(val id: String, val labelUrdu: String, val labelEnglish: String) {
    AUTO("auto", "Auto", "Auto"),
    URDU("ur", "Urdu", "Urdu"),
    ENGLISH("en", "English", "English")
}

enum class SimChoice(val slotIndex: Int, val labelUrdu: String, val labelEnglish: String) {
    ASK(-1, "Har baar poochein", "Ask every time"),
    SIM_1(0, "SIM 1", "SIM 1"),
    SIM_2(1, "SIM 2", "SIM 2")
}

enum class VoiceStage {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

enum class ActionCategory {
    CALL,
    WHATSAPP,
    SMS,
    ALARM,
    TORCH,
    APP,
    AI_QUESTION,
    SYSTEM
}

@Immutable
data class DeviceContact(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String
)

@Immutable
data class ContactSuggestionState(
    val queryName: String,
    val actionCategory: ActionCategory,
    val suggestions: List<DeviceContact>,
    val message: String = "",
    val simSlot: Int = 0
)

@Immutable
data class SimOption(
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val accountHandle: PhoneAccountHandle?
)

@Immutable
data class AppSettings(
    val defaultSim: SimChoice = SimChoice.ASK,
    val language: AppLanguage = AppLanguage.ROMAN_URDU,
    val voicePreference: VoicePreference = VoicePreference.AUTO,
    val voiceReplyEnabled: Boolean = true,
    val largeTextEnabled: Boolean = false
)

sealed interface PendingConfirmation {
    data class Call(
        val queryName: String,
        val matches: List<DeviceContact>,
        val selectedContact: DeviceContact,
        val selectedSimSlot: Int
    ) : PendingConfirmation

    data class WhatsApp(
        val queryName: String,
        val matches: List<DeviceContact>,
        val selectedContact: DeviceContact,
        val message: String
    ) : PendingConfirmation

    data class Sms(
        val queryName: String,
        val matches: List<DeviceContact>,
        val selectedContact: DeviceContact,
        val message: String
    ) : PendingConfirmation

    data class Alarm(
        val hour24: Int,
        val minute: Int,
        val label: String,
        val isTomorrow: Boolean
    ) : PendingConfirmation
}

sealed interface PermissionRequestReason {
    data object RecordAudio : PermissionRequestReason
    data object ReadContacts : PermissionRequestReason
    data object CallPhone : PermissionRequestReason
    data object ReadPhoneState : PermissionRequestReason
    data object PostNotifications : PermissionRequestReason
}

enum class QuickAppTarget(
    val id: String,
    val labelUrdu: String,
    val labelEnglish: String,
    val keywords: List<String>,
    val packages: List<String>
) {
    FACEBOOK(
        id = "facebook",
        labelUrdu = "Facebook",
        labelEnglish = "Facebook",
        keywords = listOf("facebook", "fb", "face book"),
        packages = listOf("com.facebook.katana", "com.facebook.lite")
    ),
    MESSENGER(
        id = "messenger",
        labelUrdu = "Messenger",
        labelEnglish = "Messenger",
        keywords = listOf("messenger", "messanger", "fb messenger"),
        packages = listOf("com.facebook.orca", "com.facebook.mlite")
    ),
    WHATSAPP(
        id = "whatsapp",
        labelUrdu = "WhatsApp",
        labelEnglish = "WhatsApp",
        keywords = listOf("whatsapp", "whats app", "watsap", "watsapp", "whatsup"),
        packages = listOf("com.whatsapp", "com.whatsapp.w4b")
    ),
    YOUTUBE(
        id = "youtube",
        labelUrdu = "YouTube",
        labelEnglish = "YouTube",
        keywords = listOf("youtube", "you tube", "yt"),
        packages = listOf("com.google.android.youtube")
    ),
    CAMERA(
        id = "camera",
        labelUrdu = "Camera",
        labelEnglish = "Camera",
        keywords = listOf("camera", "photo", "tasveer", "camra"),
        packages = emptyList()
    ),
    GALLERY(
        id = "gallery",
        labelUrdu = "Gallery",
        labelEnglish = "Gallery",
        keywords = listOf("gallery", "photos", "pictures", "tasveerein"),
        packages = emptyList()
    ),
    MAPS(
        id = "maps",
        labelUrdu = "Maps",
        labelEnglish = "Maps",
        keywords = listOf("maps", "google maps", "map", "raasta", "location"),
        packages = listOf("com.google.android.apps.maps")
    ),
    CHROME(
        id = "chrome",
        labelUrdu = "Chrome",
        labelEnglish = "Chrome",
        keywords = listOf("chrome", "browser", "internet", "google"),
        packages = listOf("com.android.chrome")
    ),
    GMAIL(
        id = "gmail",
        labelUrdu = "Gmail",
        labelEnglish = "Gmail",
        keywords = listOf("gmail", "email", "mail"),
        packages = listOf("com.google.android.gm")
    ),
    CLOCK(
        id = "clock",
        labelUrdu = "Clock / Alarm",
        labelEnglish = "Clock / Alarm",
        keywords = listOf("clock", "ghari", "alarm app", "timer"),
        packages = listOf("com.google.android.deskclock", "com.android.deskclock")
    ),
    DIALER(
        id = "dialer",
        labelUrdu = "Phone Dialer",
        labelEnglish = "Phone Dialer",
        keywords = listOf("dialer", "phone app", "keypad"),
        packages = emptyList()
    ),
    SETTINGS(
        id = "settings",
        labelUrdu = "Settings",
        labelEnglish = "Settings",
        keywords = listOf("settings", "setting", "tanzemat"),
        packages = emptyList()
    )
}
