package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.domain.ActionCategory
import com.example.domain.AppLanguage
import com.example.domain.DeviceContact
import com.example.domain.VoiceStage
import com.example.ui.components.LargeQuickActionCard
import com.example.ui.components.MarwatGradientHeader
import com.example.ui.components.PremiumMicStage
import com.example.ui.theme.AlarmAmber
import com.example.ui.theme.AlarmSoft
import com.example.ui.theme.AppsIndigo
import com.example.ui.theme.AppsSoft
import com.example.ui.theme.CallGreen
import com.example.ui.theme.CallGreenSoft
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldSoft
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsSoft
import com.example.ui.theme.TorchGold
import com.example.ui.theme.TorchSoft
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal
import com.example.viewmodel.AssistantUiState

@Composable
fun HomeScreen(
    state: AssistantUiState,
    onMicClick: () -> Unit,
    onTypedCommandChanged: (String) -> Unit,
    onSubmitTypedCommand: () -> Unit,
    onExampleClick: (String) -> Unit,
    onReplayVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onQuickCall: () -> Unit,
    onQuickWhatsApp: () -> Unit,
    onQuickSms: () -> Unit,
    onQuickAlarm: () -> Unit,
    onQuickTorch: () -> Unit,
    onQuickApps: () -> Unit,
    onSelectSuggestedContact: (DeviceContact) -> Unit,
    onDismissSuggestions: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val isUrdu = state.settings.language == AppLanguage.ROMAN_URDU
    val focusManager = LocalFocusManager.current

    val examples = remember(isUrdu) {
        if (isUrdu) {
            listOf(
                "Ali ko call karo",
                "Ami ko WhatsApp par message bhejo ke main aa raha hoon",
                "Subah 7 baje alarm lagao",
                "Torch on karo",
                "Facebook kholo"
            )
        } else {
            listOf(
                "Call Ali",
                "Send WhatsApp to Ami saying I am coming home",
                "Set alarm for 7 AM",
                "Turn torch on",
                "Open Facebook"
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "header") {
            MarwatGradientHeader(
                title = "Marwat Voice Assistant",
                subtitle = if (isUrdu) "Assalam-o-Alaikum Khan — aap ka asaan madadgaar" else "Assalam-o-Alaikum Khan — your everyday assistant",
                isOnline = state.isOnline,
                language = state.settings.language,
                showBrandMark = true
            )
        }

        item(key = "banner") {
            AnimatedVisibility(
                visible = !state.statusBanner.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = SaffronGoldSoft,
                    border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = if (isUrdu) "Band karein" else "Dismiss",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "mic_stage") {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PremiumMicStage(
                    voiceStage = state.voiceStage,
                    rmsLevel = state.rmsLevel,
                    language = state.settings.language,
                    onMicClick = onMicClick
                )
            }
        }

        item(key = "recognized_card") {
            AnimatedVisibility(
                visible = state.recognizedText.isNotBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isUrdu) "Aap ne kaha" else "You said",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "\"${state.recognizedText}\"",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item(key = "reply_card") {
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .animateContentSize(animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f)),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, EmeraldPrimary.copy(alpha = 0.24f)),
                shadowElevation = 4.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isUrdu) "Marwat ka Jawab" else "Assistant Reply",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val isSpeaking = state.voiceStage == VoiceStage.SPEAKING
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { if (isSpeaking) onStopVoice() else onReplayVoice() }
                                .testTag("replay_voice_button"),
                            shape = CircleShape,
                            color = if (isSpeaking) SaffronGoldSoft else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                    contentDescription = if (isSpeaking) "Stop speaking" else "Speak reply aloud",
                                    tint = if (isSpeaking) AlarmAmber else EmeraldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = state.assistantReply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item(key = "contact_suggestions_card") {
            val suggestionState = state.contactSuggestions
            AnimatedVisibility(
                visible = suggestionState != null && suggestionState.suggestions.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                suggestionState?.let { suggestions ->
                    val actionIcon = when (suggestions.actionCategory) {
                        ActionCategory.WHATSAPP -> Icons.Rounded.Chat
                        ActionCategory.SMS -> Icons.Rounded.Sms
                        else -> Icons.Rounded.Call
                    }
                    val actionTint = when (suggestions.actionCategory) {
                        ActionCategory.WHATSAPP -> WhatsAppTeal
                        ActionCategory.SMS -> SmsBlue
                        else -> CallGreen
                    }
                    val actionSoft = when (suggestions.actionCategory) {
                        ActionCategory.WHATSAPP -> WhatsAppSoft
                        ActionCategory.SMS -> SmsSoft
                        else -> CallGreenSoft
                    }

                    Surface(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 12.dp)
                            .testTag("contact_suggestions_card"),
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, SaffronGold.copy(alpha = 0.65f)),
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(SaffronGoldSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonSearch,
                                            contentDescription = null,
                                            tint = AlarmAmber,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = if (isUrdu) "Kya aap ka matlab ye hai?" else "Did you mean?",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isUrdu) {
                                                "\"${suggestions.queryName}\" se milte julte naam"
                                            } else {
                                                "Similar names for \"${suggestions.queryName}\""
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onDismissSuggestions,
                                    modifier = Modifier.testTag("dismiss_suggestions_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = if (isUrdu) "Band karein" else "Dismiss",
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            suggestions.suggestions.forEachIndexed { idx, contact ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onSelectSuggestedContact(contact) }
                                        .testTag("suggested_contact_$idx"),
                                    shape = RoundedCornerShape(18.dp),
                                    color = actionSoft.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, actionTint.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(actionTint),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = actionIcon,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = contact.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = contact.phoneNumber,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = actionTint,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "typed_input") {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.typedCommand,
                    onValueChange = onTypedCommandChanged,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("typed_command_input"),
                    placeholder = {
                        Text(
                            if (isUrdu) "Yahan likhein (maslan: Torch on karo)" else "Type a command (e.g., Open Facebook)",
                            maxLines = 1
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            focusManager.clearFocus()
                            onSubmitTypedCommand()
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )

                Surface(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable {
                            focusManager.clearFocus()
                            onSubmitTypedCommand()
                        }
                        .testTag("send_command_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = if (isUrdu) "Hukum bhejein" else "Send command",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        item(key = "quick_actions_title") {
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isUrdu) "Fauri Kaam" else "Quick Actions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EmeraldSoft
                ) {
                    Text(
                        text = if (isUrdu) "Offline Ready" else "Works Offline",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        item(key = "quick_actions_grid") {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LargeQuickActionCard(
                        title = if (isUrdu) "Call" else "Call",
                        subtitle = if (isUrdu) "SIM 1 / SIM 2" else "SIM 1 / SIM 2",
                        icon = Icons.Rounded.Call,
                        iconTint = CallGreen,
                        iconBackground = CallGreenSoft,
                        onClick = onQuickCall,
                        testTag = "quick_call_card",
                        modifier = Modifier.weight(1f)
                    )
                    LargeQuickActionCard(
                        title = "WhatsApp",
                        subtitle = if (isUrdu) "Message bhejein" else "Send message",
                        icon = Icons.Rounded.Chat,
                        iconTint = WhatsAppTeal,
                        iconBackground = WhatsAppSoft,
                        onClick = onQuickWhatsApp,
                        testTag = "quick_whatsapp_card",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LargeQuickActionCard(
                        title = "SMS",
                        subtitle = if (isUrdu) "Text message" else "Text message",
                        icon = Icons.Rounded.Sms,
                        iconTint = SmsBlue,
                        iconBackground = SmsSoft,
                        onClick = onQuickSms,
                        testTag = "quick_sms_card",
                        modifier = Modifier.weight(1f)
                    )
                    LargeQuickActionCard(
                        title = if (isUrdu) "Alarm" else "Alarm",
                        subtitle = if (isUrdu) "Yaad-dahani" else "Set reminder",
                        icon = Icons.Rounded.Alarm,
                        iconTint = AlarmAmber,
                        iconBackground = AlarmSoft,
                        onClick = onQuickAlarm,
                        testTag = "quick_alarm_card",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LargeQuickActionCard(
                        title = if (isUrdu) "Torch" else "Torch",
                        subtitle = if (state.isTorchOn) {
                            if (isUrdu) "ON hai (band karein)" else "ON (tap to off)"
                        } else {
                            if (isUrdu) "OFF hai (chalaein)" else "OFF (tap to on)"
                        },
                        icon = if (state.isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        iconTint = TorchGold,
                        iconBackground = TorchSoft,
                        onClick = onQuickTorch,
                        testTag = "quick_torch_card",
                        highlighted = state.isTorchOn,
                        modifier = Modifier.weight(1f)
                    )
                    LargeQuickActionCard(
                        title = if (isUrdu) "Apps" else "Apps",
                        subtitle = "FB, YT, Camera",
                        icon = Icons.Rounded.Apps,
                        iconTint = AppsIndigo,
                        iconBackground = AppsSoft,
                        onClick = onQuickApps,
                        testTag = "quick_apps_card",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "examples_title") {
            Text(
                text = if (isUrdu) "Aap ye bol sakte hain (tap karein)" else "Try saying (tap to run)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 10.dp)
            )
        }

        item(key = "examples_list") {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                examples.forEachIndexed { idx, sample ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onExampleClick(sample) }
                            .testTag("example_command_$idx"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(SaffronGold)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "\"$sample\"",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
