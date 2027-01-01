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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AppLanguage
import com.example.domain.DeviceContact
import com.example.ui.components.MarwatGradientHeader
import com.example.ui.theme.CallGreen
import com.example.ui.theme.CallGreenSoft
import com.example.ui.theme.SmsBlue
import com.example.ui.theme.SmsSoft
import com.example.ui.theme.WhatsAppSoft
import com.example.ui.theme.WhatsAppTeal
import com.example.viewmodel.AssistantUiState

@Composable
fun ContactsScreen(
    state: AssistantUiState,
    onSearchChanged: (String) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onCallClick: (DeviceContact) -> Unit,
    onWhatsAppClick: (DeviceContact) -> Unit,
    onSmsClick: (DeviceContact) -> Unit
) {
    val isUrdu = state.settings.language == AppLanguage.ROMAN_URDU

    LaunchedEffect(state.hasContactsPermission) {
        if (state.hasContactsPermission && !state.contactsLoaded) {
            onRequestContactsPermission()
        }
    }

    val filteredContacts by remember(state.contacts, state.contactsSearchQuery) {
        derivedStateOf {
            val q = state.contactsSearchQuery.trim().lowercase()
            if (q.isEmpty()) {
                state.contacts
            } else {
                state.contacts.filter {
                    it.name.lowercase().contains(q) || it.normalizedNumber.contains(q)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MarwatGradientHeader(
            title = if (isUrdu) "Contacts" else "Contacts",
            subtitle = when {
                state.hasContactsPermission && state.contacts.isNotEmpty() ->
                    if (isUrdu) "${state.contacts.size} contacts tayyar — tap karein" else "${state.contacts.size} contacts ready — tap to connect"
                else ->
                    if (isUrdu) "Naam dhoondh kar foran call, WhatsApp ya SMS karein" else "Tap to call, WhatsApp, or SMS your real contacts"
            },
            isOnline = state.isOnline,
            language = state.settings.language
        )

        if (!state.hasContactsPermission) {
            PermissionEmptyCard(
                icon = Icons.Rounded.Contacts,
                title = if (isUrdu) "Contacts ki Ijazat Darkaar" else "Contacts Permission Needed",
                body = if (isUrdu) {
                    "Apne asli phone contacts dekhne aur naam se call milane ke liye ijazat dein."
                } else {
                    "Grant permission to display and search your real phone contacts."
                },
                allowText = if (isUrdu) "Contacts ki Ijazat Dein" else "Allow Contacts",
                settingsText = if (isUrdu) "App Settings Kholein" else "Open App Settings",
                onAllow = onRequestContactsPermission,
                onOpenSettings = onOpenSettings
            )
            return@Column
        }

        OutlinedTextField(
            value = state.contactsSearchQuery,
            onValueChange = onSearchChanged,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("contacts_search_input"),
            placeholder = { Text(if (isUrdu) "Naam ya number search karein..." else "Search name or number...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.contactsSearchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChanged("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        when {
            state.isLoadingContacts -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            filteredContacts.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.Contacts,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (state.contacts.isEmpty()) {
                                if (isUrdu) "Is phone mein koi contact mojood nahi mila." else "No contacts found on this device."
                            } else {
                                if (isUrdu) "Is naam se koi contact nahi mila." else "No matching contacts found."
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = filteredContacts,
                        key = { it.id },
                        contentType = { "contact" }
                    ) { contact ->
                        ContactCard(
                            contact = contact,
                            isUrdu = isUrdu,
                            onCall = { onCallClick(contact) },
                            onWhatsApp = { onWhatsAppClick(contact) },
                            onSms = { onSmsClick(contact) },
                            modifier = Modifier.animateItem()
                        )
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ContactCard(
    contact: DeviceContact,
    isUrdu: Boolean,
    onCall: () -> Unit,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initial = contact.name.firstOrNull()?.uppercase() ?: "#"
    val (avatarBg, avatarInk) = remember(contact.name) {
        val palettes = listOf(
            CallGreenSoft to CallGreen,
            WhatsAppSoft to WhatsAppTeal,
            SmsSoft to SmsBlue,
            com.example.ui.theme.SaffronGoldSoft to com.example.ui.theme.AlarmAmber,
            com.example.ui.theme.AppsSoft to com.example.ui.theme.AppsIndigo
        )
        val idx = (contact.name.hashCode() and 0x7FFFFFFF) % palettes.size
        palettes[idx]
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(avatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = avatarInk
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = contact.phoneNumber,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ContactActionPill(
                    label = if (isUrdu) "Call" else "Call",
                    icon = Icons.Rounded.Call,
                    tint = CallGreen,
                    bg = CallGreenSoft,
                    onClick = onCall,
                    modifier = Modifier.weight(1f)
                )
                ContactActionPill(
                    label = "WhatsApp",
                    icon = Icons.Rounded.Chat,
                    tint = WhatsAppTeal,
                    bg = WhatsAppSoft,
                    onClick = onWhatsApp,
                    modifier = Modifier.weight(1f)
                )
                ContactActionPill(
                    label = "SMS",
                    icon = Icons.Rounded.Sms,
                    tint = SmsBlue,
                    bg = SmsSoft,
                    onClick = onSms,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ContactActionPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tint,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PermissionEmptyCard(
    icon: ImageVector,
    title: String,
    body: String,
    allowText: String,
    settingsText: String,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onAllow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("contacts_allow_button"),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(allowText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(settingsText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
