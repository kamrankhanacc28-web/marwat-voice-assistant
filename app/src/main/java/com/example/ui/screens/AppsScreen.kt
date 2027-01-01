package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.QuickAppTarget
import com.example.ui.components.MarwatGradientHeader
import com.example.ui.theme.AlarmAmber
import com.example.ui.theme.AlarmSoft
import com.example.ui.theme.AppsIndigo
import com.example.ui.theme.AppsSoft
import com.example.ui.theme.CallGreen
import com.example.ui.theme.CallGreenSoft
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldBright
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsSoft
import com.example.ui.theme.TorchGold
import com.example.ui.theme.TorchSoft
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal
import com.example.viewmodel.AssistantUiState

@Composable
fun AppsScreen(
    state: AssistantUiState,
    onRefreshApps: () -> Unit,
    onOpenApp: (QuickAppTarget) -> Unit,
    onToggleTorch: () -> Unit,
    onDeleteReminder: (Long) -> Unit,
    formatTime: (Int, Int) -> String
) {
    val isUrdu = state.settings.language == AppLanguage.ROMAN_URDU
    LaunchedEffect(Unit) { onRefreshApps() }

    val appRows = remember { QuickAppTarget.entries.chunked(2) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "apps_header") {
            MarwatGradientHeader(
                title = if (isUrdu) "Apps & Tools" else "Apps & Tools",
                subtitle = if (isUrdu) "Aik tap se apps, torch aur alarms istemaal karein" else "One-tap launcher, torch switch, and saved reminders",
                isOnline = state.isOnline,
                language = state.settings.language
            )
        }

        // Big Master Torch Control
        item(key = "torch_control") {
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onToggleTorch)
                    .testTag("apps_torch_toggle"),
                shape = RoundedCornerShape(24.dp),
                color = if (state.isTorchOn) SaffronGoldBright.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (state.isTorchOn) 2.dp else 1.dp,
                    color = if (state.isTorchOn) SaffronGold else MaterialTheme.colorScheme.outlineVariant
                ),
                shadowElevation = if (state.isTorchOn) 6.dp else 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (state.isTorchOn) SaffronGold else TorchSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = "Torch",
                            tint = if (state.isTorchOn) Color.White else TorchGold,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isUrdu) "Flashlight / Torch" else "Flashlight / Torch",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.isTorchOn) {
                                if (isUrdu) "Abhi ON hai — band karne ke liye dabayein" else "Currently ON — tap to turn off"
                            } else {
                                if (isUrdu) "Abhi OFF hai — chalane ke liye dabayein" else "Currently OFF — tap to turn on"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.isTorchOn,
                        onCheckedChange = { onToggleTorch() }
                    )
                }
            }
        }

        item(key = "apps_grid_title") {
            Text(
                text = if (isUrdu) "Zaroori Apps" else "Common Apps",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 22.dp, bottom = 10.dp)
            )
        }

        items(appRows, key = { row -> row.joinToString("_") { it.id } }) { row ->
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                row.forEach { app ->
                    val installed = app.id in state.installedApps
                    val (icon, tint, bg) = appVisual(app)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onOpenApp(app) }
                            .testTag("app_card_${app.id}"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = app.labelEnglish, tint = tint, modifier = Modifier.size(26.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isUrdu) app.labelUrdu else app.labelEnglish,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (installed) {
                                        if (isUrdu) "Kholein" else "Ready"
                                    } else {
                                        if (isUrdu) "Install nahi" else "Not found"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (installed) CallGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        if (state.reminders.isNotEmpty()) {
            item(key = "reminders_title") {
                Text(
                    text = if (isUrdu) "Saved Alarms & Reminders" else "Saved Alarms & Reminders",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 18.dp, bottom = 10.dp)
                )
            }
            items(
                items = state.reminders,
                key = { "rem_${it.id}" },
                contentType = { "reminder" }
            ) { reminder ->
                Surface(
                    modifier = Modifier
                        .animateItem()
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(AlarmSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = AlarmAmber, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatTime(reminder.hour24, reminder.minute),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = AlarmAmber
                            )
                            Text(
                                text = reminder.label + if (reminder.isTomorrow) {
                                    if (isUrdu) " • Kal" else " • Tomorrow"
                                } else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteReminder(reminder.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete reminder",
                                tint = ErrorRed
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun appVisual(target: QuickAppTarget): Triple<ImageVector, Color, Color> = when (target) {
    QuickAppTarget.FACEBOOK -> Triple(Icons.Rounded.Public, Color(0xFF1877F2), Color(0xFFE0ECFF))
    QuickAppTarget.MESSENGER -> Triple(Icons.Rounded.Forum, Color(0xFF0078FF), Color(0xFFDFEEFF))
    QuickAppTarget.WHATSAPP -> Triple(Icons.Rounded.Chat, WhatsAppTeal, WhatsAppSoft)
    QuickAppTarget.YOUTUBE -> Triple(Icons.Rounded.PlayCircle, Color(0xFFD9261C), Color(0xFFFDE4E2))
    QuickAppTarget.CAMERA -> Triple(Icons.Rounded.CameraAlt, Color(0xFF334155), Color(0xFFE2E8F0))
    QuickAppTarget.GALLERY -> Triple(Icons.Rounded.PhotoLibrary, AppsIndigo, AppsSoft)
    QuickAppTarget.MAPS -> Triple(Icons.Rounded.Map, CallGreen, CallGreenSoft)
    QuickAppTarget.CHROME -> Triple(Icons.Rounded.Language, SmsBlue, SmsSoft)
    QuickAppTarget.GMAIL -> Triple(Icons.Rounded.Email, ErrorRed, Color(0xFFFDE4E4))
    QuickAppTarget.CLOCK -> Triple(Icons.Rounded.Alarm, AlarmAmber, AlarmSoft)
    QuickAppTarget.DIALER -> Triple(Icons.Rounded.Dialpad, CallGreen, CallGreenSoft)
    QuickAppTarget.SETTINGS -> Triple(Icons.Rounded.Settings, Color(0xFF475569), Color(0xFFE2E8F0))
}
