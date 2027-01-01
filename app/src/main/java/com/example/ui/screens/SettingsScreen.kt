package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppLanguage
import com.example.domain.PermissionRequestReason
import com.example.domain.SimChoice
import com.example.domain.VoicePreference
import com.example.ui.components.MarwatGradientHeader
import com.example.ui.theme.CallGreen
import com.example.ui.theme.CallGreenSoft
import com.example.ui.theme.EmeraldSoft
import com.example.viewmodel.AssistantUiState

@Composable
fun SettingsScreen(
    state: AssistantUiState,
    onSelectSim: (SimChoice) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectVoicePreference: (VoicePreference) -> Unit,
    onPreviewVoice: () -> Unit,
    onToggleVoiceReply: (Boolean) -> Unit,
    onToggleLargeText: (Boolean) -> Unit,
    onRequestPermission: (PermissionRequestReason) -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val isUrdu = state.settings.language == AppLanguage.ROMAN_URDU

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "settings_header") {
            MarwatGradientHeader(
                title = if (isUrdu) "Settings" else "Settings",
                subtitle = if (isUrdu) "SIM, zubaan, awaaz aur text size apni pasand se set karein" else "Customize default SIM, language, voice reply, and text size",
                isOnline = state.isOnline,
                language = state.settings.language
            )
        }

        // Default SIM section
        item(key = "sim_section") {
            SettingsCard(
                title = if (isUrdu) "Default SIM (Calls ke liye)" else "Default SIM for Calls",
                icon = Icons.Rounded.SimCard
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(SimChoice.SIM_1, SimChoice.SIM_2, SimChoice.ASK).forEach { choice ->
                        val selected = state.settings.defaultSim == choice
                        val bgColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            animationSpec = tween(200),
                            label = "sim_bg"
                        )
                        val inkColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            animationSpec = tween(200),
                            label = "sim_ink"
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectSim(choice) }
                                .testTag("settings_sim_${choice.name.lowercase()}"),
                            shape = RoundedCornerShape(16.dp),
                            color = bgColor,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = if (choice == SimChoice.ASK) {
                                        if (isUrdu) "Poochein" else "Ask"
                                    } else choice.labelEnglish,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = inkColor
                                )
                            }
                        }
                    }
                }
                if (state.simOptions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.simOptions.take(2).joinToString("  •  ") { "${it.displayName}: ${it.carrierName}" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Language section
        item(key = "language_section") {
            SettingsCard(
                title = if (isUrdu) "Zubaan / Language" else "Assistant Language",
                icon = Icons.Rounded.Language
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = state.settings.language == lang
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectLanguage(lang) }
                                .testTag("settings_lang_${lang.code}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = lang.displayLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Voice / Awaaz selection section
        item(key = "voice_section") {
            SettingsCard(
                title = if (isUrdu) "Awaaz / Reply Voice" else "Assistant Reply Voice",
                icon = Icons.Rounded.VolumeUp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoicePreference.entries.forEach { pref ->
                        val selected = state.settings.voicePreference == pref
                        val bgColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            animationSpec = tween(200),
                            label = "voice_bg"
                        )
                        val inkColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            animationSpec = tween(200),
                            label = "voice_ink"
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectVoicePreference(pref) }
                                .testTag("settings_voice_${pref.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = bgColor,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = if (isUrdu) pref.labelUrdu else pref.labelEnglish,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = inkColor
                                )
                            }
                        }
                    }
                }
                if (state.activeVoiceInfo.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isUrdu) {
                            "Active awaaz: ${state.activeVoiceInfo}"
                        } else {
                            "Active voice: ${state.activeVoiceInfo}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onPreviewVoice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("preview_voice_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isUrdu) "Awaaz Test Karein" else "Preview Voice",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Toggles section
        item(key = "toggles_section") {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsToggleRow(
                    title = if (isUrdu) "Bol kar jawab dein" else "Voice Replies",
                    subtitle = if (isUrdu) "Assistant apna jawab awaaz mein sunaye" else "Speak replies aloud with Text-to-Speech",
                    icon = Icons.Rounded.VolumeUp,
                    checked = state.settings.voiceReplyEnabled,
                    onCheckedChange = onToggleVoiceReply,
                    testTag = "toggle_voice_reply"
                )
                SettingsToggleRow(
                    title = if (isUrdu) "Bara Text (Aasaan Parhai)" else "Large Text Mode",
                    subtitle = if (isUrdu) "Buzurgon ke liye baray aur saaf huroof" else "Bigger, easier-to-read text everywhere",
                    icon = Icons.Rounded.FormatSize,
                    checked = state.settings.largeTextEnabled,
                    onCheckedChange = onToggleLargeText,
                    testTag = "toggle_large_text"
                )
            }
        }

        // Permissions overview section
        item(key = "permissions_section") {
            SettingsCard(
                title = if (isUrdu) "Permissions / Ijaazatein" else "App Permissions",
                icon = Icons.Rounded.Settings
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionRow(
                        label = if (isUrdu) "Microphone" else "Microphone",
                        icon = Icons.Rounded.Mic,
                        granted = state.hasAudioPermission,
                        isUrdu = isUrdu,
                        onClick = { onRequestPermission(PermissionRequestReason.RecordAudio) }
                    )
                    PermissionRow(
                        label = if (isUrdu) "Contacts" else "Contacts",
                        icon = Icons.Rounded.Contacts,
                        granted = state.hasContactsPermission,
                        isUrdu = isUrdu,
                        onClick = { onRequestPermission(PermissionRequestReason.ReadContacts) }
                    )
                    PermissionRow(
                        label = if (isUrdu) "Phone Calls" else "Phone Calls",
                        icon = Icons.Rounded.Call,
                        granted = state.hasCallPermission,
                        isUrdu = isUrdu,
                        onClick = { onRequestPermission(PermissionRequestReason.CallPhone) }
                    )
                    PermissionRow(
                        label = if (isUrdu) "SIM Card Info" else "SIM Card Info",
                        icon = Icons.Rounded.SimCard,
                        granted = state.hasPhoneStatePermission,
                        isUrdu = isUrdu,
                        onClick = { onRequestPermission(PermissionRequestReason.ReadPhoneState) }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isUrdu) "Phone App Settings Kholein" else "Open Device App Settings")
                    }
                }
            }
        }

        item(key = "footer_note") {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_marwat_logo),
                    contentDescription = "Marwat Voice Assistant emblem",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = "Marwat Voice Assistant • v1.0",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isUrdu) {
                        "Call, SMS, Alarm, Torch aur Apps bina internet kaam karte hain."
                    } else {
                        "Calls, SMS, Alarms, Torch, and Apps work offline."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(EmeraldSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(EmeraldSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    icon: ImageVector,
    granted: Boolean,
    isUrdu: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (granted) CallGreenSoft else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (granted) CallGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (granted) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = CallGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isUrdu) "Ijazat hai" else "Allowed",
                    style = MaterialTheme.typography.labelLarge,
                    color = CallGreen,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = if (isUrdu) "Allow karein" else "Tap to allow",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
