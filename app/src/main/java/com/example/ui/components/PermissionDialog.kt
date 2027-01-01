package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.PermissionRequestReason

@Composable
fun PermissionExplanationDialog(
    reason: PermissionRequestReason,
    language: AppLanguage,
    onAllowClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val isUrdu = language == AppLanguage.ROMAN_URDU

    val (icon, title, body) = when (reason) {
        PermissionRequestReason.RecordAudio -> Triple(
            Icons.Rounded.Mic,
            if (isUrdu) "Microphone ki Ijazat" else "Microphone Permission",
            if (isUrdu) {
                "Taake Marwat Voice Assistant aap ki awaaz sun kar call, WhatsApp, alarm, torch aur sawalon ke jawab de sake. Aap ki awaaz kahin save nahi ki jati."
            } else {
                "Needed so Marwat Voice Assistant can hear your spoken commands for calls, WhatsApp, alarms, torch, and questions."
            }
        )
        PermissionRequestReason.ReadContacts -> Triple(
            Icons.Rounded.Contacts,
            if (isUrdu) "Contacts ki Ijazat" else "Contacts Permission",
            if (isUrdu) {
                "Jab aap kahen 'Ali ko call karo', to sahi number dhoondhne ke liye phone ke contacts parhne ki ijazat chahiye. Koi contact kisi ko nahi bheja jata."
            } else {
                "Needed to match spoken names like 'Call Ali' to your real phone contacts. Your contacts stay private on your device."
            }
        )
        PermissionRequestReason.CallPhone -> Triple(
            Icons.Rounded.Call,
            if (isUrdu) "Call karne ki Ijazat" else "Phone Call Permission",
            if (isUrdu) {
                "Aap ki tasdeeq ke baad direct call milane ke liye phone call permission chahiye. Hum kabhi bhi pooche bagair call nahi milate."
            } else {
                "Needed to place direct calls after you confirm the recipient and SIM. We never call without your confirmation."
            }
        )
        PermissionRequestReason.ReadPhoneState -> Triple(
            Icons.Rounded.SimCard,
            if (isUrdu) "SIM Card ki Maloomat" else "SIM Card Info",
            if (isUrdu) {
                "SIM 1 aur SIM 2 ke naam aur choice dikhane ke liye phone state permission chahiye."
            } else {
                "Needed to detect SIM 1 and SIM 2 names so you can pick your preferred SIM for calls."
            }
        )
        PermissionRequestReason.PostNotifications -> Triple(
            Icons.Rounded.Notifications,
            if (isUrdu) "Notifications ki Ijazat" else "Notification Permission",
            if (isUrdu) {
                "Reminders aur zaroori ittilaat dikhane ke liye notifications ki ijazat di jati hai."
            } else {
                "Optional permission to show reminders and helpful status alerts."
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onOpenSettingsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("permission_open_settings_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(if (isUrdu) "App Settings Kholein" else "Open App Settings")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAllowClick,
                modifier = Modifier
                    .height(52.dp)
                    .padding(horizontal = 4.dp)
                    .testTag("permission_allow_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (isUrdu) "Ijazat Dein" else "Allow",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(52.dp)
            ) {
                Text(
                    text = if (isUrdu) "Baad Mein" else "Later",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    )
}
