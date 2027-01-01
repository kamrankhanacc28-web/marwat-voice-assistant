package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.DeviceContact
import com.example.domain.PendingConfirmation
import com.example.domain.SimOption
import com.example.ui.theme.AlarmAmber
import com.example.ui.theme.AlarmSoft
import com.example.ui.theme.CallGreen
import com.example.ui.theme.CallGreenSoft
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsSoft
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmationSheet(
    pending: PendingConfirmation,
    simOptions: List<SimOption>,
    language: AppLanguage,
    onSelectContact: (DeviceContact) -> Unit,
    onSelectSim: (Int) -> Unit,
    onMessageChanged: (String) -> Unit,
    onConfirmCall: (PendingConfirmation.Call) -> Unit,
    onConfirmWhatsApp: (PendingConfirmation.WhatsApp) -> Unit,
    onConfirmSms: (PendingConfirmation.Sms) -> Unit,
    onConfirmAlarm: (PendingConfirmation.Alarm) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isUrdu = language == AppLanguage.ROMAN_URDU

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (pending) {
                is PendingConfirmation.Call -> {
                    SheetTitleRow(
                        icon = Icons.Rounded.Call,
                        iconTint = CallGreen,
                        iconBg = CallGreenSoft,
                        title = if (isUrdu) "Call ki Tasdeeq" else "Confirm Call"
                    )
                    if (pending.matches.size > 1) {
                        ContactPickerSection(
                            matches = pending.matches,
                            selected = pending.selectedContact,
                            isUrdu = isUrdu,
                            onSelect = onSelectContact
                        )
                    } else {
                        SelectedContactBanner(pending.selectedContact)
                    }

                    Text(
                        text = if (isUrdu) "SIM muntakhib karein:" else "Choose SIM:",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        simOptions.take(2).forEach { sim ->
                            val selected = pending.selectedSimSlot == sim.slotIndex
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectSim(sim.slotIndex) }
                                    .testTag("sim_select_${sim.slotIndex}"),
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) CallGreenSoft else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) CallGreen else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SimCard,
                                        contentDescription = sim.displayName,
                                        tint = if (selected) CallGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = sim.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) CallGreen else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = sim.carrierName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ActionButtonsRow(
                        confirmLabel = if (isUrdu) "Call Karein" else "Call Now",
                        cancelLabel = if (isUrdu) "Cancel" else "Cancel",
                        confirmColor = CallGreen,
                        confirmIcon = Icons.Rounded.Call,
                        onConfirm = { onConfirmCall(pending) },
                        onCancel = onDismiss,
                        confirmTag = "confirm_call_button"
                    )
                }

                is PendingConfirmation.WhatsApp -> {
                    SheetTitleRow(
                        icon = Icons.Rounded.Chat,
                        iconTint = WhatsAppTeal,
                        iconBg = WhatsAppSoft,
                        title = if (isUrdu) "WhatsApp Message" else "WhatsApp Message"
                    )
                    if (pending.matches.size > 1) {
                        ContactPickerSection(pending.matches, pending.selectedContact, isUrdu, onSelectContact)
                    } else {
                        SelectedContactBanner(pending.selectedContact)
                    }
                    OutlinedTextField(
                        value = pending.message,
                        onValueChange = onMessageChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whatsapp_message_input"),
                        label = { Text(if (isUrdu) "Message" else "Message") },
                        placeholder = { Text(if (isUrdu) "Message likhein..." else "Type your message...") },
                        minLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        textStyle = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = if (isUrdu) {
                            "WhatsApp khul jayega — wahan Send button daba kar bhej dein."
                        } else {
                            "WhatsApp will open with your message ready. Tap Send inside WhatsApp."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ActionButtonsRow(
                        confirmLabel = if (isUrdu) "WhatsApp Kholein" else "Open WhatsApp",
                        cancelLabel = if (isUrdu) "Cancel" else "Cancel",
                        confirmColor = WhatsAppTeal,
                        confirmIcon = Icons.Rounded.Chat,
                        onConfirm = { onConfirmWhatsApp(pending) },
                        onCancel = onDismiss,
                        confirmTag = "confirm_whatsapp_button"
                    )
                }

                is PendingConfirmation.Sms -> {
                    SheetTitleRow(
                        icon = Icons.Rounded.Sms,
                        iconTint = SmsBlue,
                        iconBg = SmsSoft,
                        title = if (isUrdu) "SMS Message" else "SMS Message"
                    )
                    if (pending.matches.size > 1) {
                        ContactPickerSection(pending.matches, pending.selectedContact, isUrdu, onSelectContact)
                    } else {
                        SelectedContactBanner(pending.selectedContact)
                    }
                    OutlinedTextField(
                        value = pending.message,
                        onValueChange = onMessageChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sms_message_input"),
                        label = { Text(if (isUrdu) "SMS Message" else "SMS Message") },
                        placeholder = { Text(if (isUrdu) "Message likhein..." else "Type your message...") },
                        minLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        textStyle = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = if (isUrdu) {
                            "Aap ke phone ki SMS app tayyar message ke saath khulegi — wahan Send dabayein."
                        } else {
                            "Your phone's SMS app will open prefilled — tap Send to deliver securely."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ActionButtonsRow(
                        confirmLabel = if (isUrdu) "SMS Kholein" else "Open SMS",
                        cancelLabel = if (isUrdu) "Cancel" else "Cancel",
                        confirmColor = SmsBlue,
                        confirmIcon = Icons.Rounded.Sms,
                        onConfirm = { onConfirmSms(pending) },
                        onCancel = onDismiss,
                        confirmTag = "confirm_sms_button"
                    )
                }

                is PendingConfirmation.Alarm -> {
                    val period = if (pending.hour24 >= 12) "PM" else "AM"
                    val hour12 = when {
                        pending.hour24 == 0 -> 12
                        pending.hour24 > 12 -> pending.hour24 - 12
                        else -> pending.hour24
                    }
                    val formatted = String.format(Locale.getDefault(), "%d:%02d %s", hour12, pending.minute, period)

                    SheetTitleRow(
                        icon = Icons.Rounded.Alarm,
                        iconTint = AlarmAmber,
                        iconBg = AlarmSoft,
                        title = if (isUrdu) "Alarm ki Tasdeeq" else "Confirm Alarm"
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = AlarmSoft
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.displayLarge,
                                color = AlarmAmber,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = pending.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (pending.isTomorrow) {
                                    if (isUrdu) "Kal ke liye" else "Tomorrow"
                                } else {
                                    if (isUrdu) "Aaj / Agla waqt" else "Next occurrence"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = AlarmAmber
                            )
                        }
                    }

                    ActionButtonsRow(
                        confirmLabel = if (isUrdu) "Alarm Lagayein" else "Set Alarm",
                        cancelLabel = if (isUrdu) "Cancel" else "Cancel",
                        confirmColor = AlarmAmber,
                        confirmIcon = Icons.Rounded.Alarm,
                        onConfirm = { onConfirmAlarm(pending) },
                        onCancel = onDismiss,
                        confirmTag = "confirm_alarm_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetTitleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SelectedContactBanner(contact: DeviceContact) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ContactPickerSection(
    matches: List<DeviceContact>,
    selected: DeviceContact,
    isUrdu: Boolean,
    onSelect: (DeviceContact) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (isUrdu) "Sahi contact muntakhib karein:" else "Select the right contact:",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        matches.forEach { contact ->
            val isSelected = contact.id == selected.id
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(contact) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = contact.phoneNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButtonsRow(
    confirmLabel: String,
    cancelLabel: String,
    confirmColor: Color,
    confirmIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    confirmTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .weight(1f)
                .height(58.dp)
                .testTag("confirm_cancel_button"),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = cancelLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onConfirm,
            modifier = Modifier
                .weight(1.35f)
                .height(58.dp)
                .testTag(confirmTag),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = confirmColor, contentColor = Color.White)
        ) {
            Icon(confirmIcon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = confirmLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
