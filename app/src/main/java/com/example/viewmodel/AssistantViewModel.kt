package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ActionResult
import com.example.core.ContactsHelper
import com.example.core.NetworkHelper
import com.example.core.PhoneActionsHelper
import com.example.core.VoiceEngine
import com.example.data.ai.GeminiRepository
import com.example.data.ai.GeminiResult
import com.example.data.local.AppDatabase
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.HistoryRepository
import com.example.data.local.ReminderEntity
import com.example.data.local.SettingsRepository
import com.example.domain.ActionCategory
import com.example.domain.AppLanguage
import com.example.domain.AppSettings
import com.example.domain.CommandParser
import com.example.domain.ContactSuggestionState
import com.example.domain.DeviceContact
import com.example.domain.ParsedCommand
import com.example.domain.PendingConfirmation
import com.example.domain.PermissionRequestReason
import com.example.domain.QuickAppTarget
import com.example.domain.SimChoice
import com.example.domain.SimOption
import com.example.domain.VoicePreference
import com.example.domain.VoiceStage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class AssistantUiState(
    val voiceStage: VoiceStage = VoiceStage.IDLE,
    val recognizedText: String = "",
    val assistantReply: String = "Assalam-o-Alaikum Khan! Mic dabayein ya neeche likh kar hukum dein.",
    val typedCommand: String = "",
    val rmsLevel: Float = 0f,
    val isTorchOn: Boolean = false,
    val hasTorchHardware: Boolean = true,
    val isOnline: Boolean = true,
    val contacts: List<DeviceContact> = emptyList(),
    val contactsLoaded: Boolean = false,
    val isLoadingContacts: Boolean = false,
    val contactsSearchQuery: String = "",
    val hasContactsPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasCallPermission: Boolean = false,
    val hasPhoneStatePermission: Boolean = false,
    val simOptions: List<SimOption> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val history: List<CommandHistoryEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val installedApps: Set<String> = emptySet(),
    val pendingConfirmation: PendingConfirmation? = null,
    val contactSuggestions: ContactSuggestionState? = null,
    val activeVoiceInfo: String = "",
    val permissionRationale: PermissionRequestReason? = null,
    val statusBanner: String? = null
)

sealed interface NavigationEvent {
    data class GoTo(val route: String) : NavigationEvent
}

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val historyRepository = HistoryRepository(database.commandHistoryDao(), database.reminderDao())
    private val settingsRepository = SettingsRepository(appContext)
    private val geminiRepository = GeminiRepository()

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val _navEvents = MutableSharedFlow<NavigationEvent>(extraBufferCapacity = 4)
    val navEvents: SharedFlow<NavigationEvent> = _navEvents.asSharedFlow()

    private var activeAiJob: Job? = null
    private var pendingCommandAfterPermission: ParsedCommand? = null
    private var pendingMicAfterPermission: Boolean = false
    private var pendingCallAfterPermission: PendingConfirmation.Call? = null

    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val torchCameraId: String? = PhoneActionsHelper.findTorchCameraId(appContext)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _uiState.update { it.copy(isTorchOn = enabled) }
            }
        }
    }

    private val voiceEngine: VoiceEngine = VoiceEngine(
        context = appContext,
        onPartialResult = { partial ->
            _uiState.update { it.copy(recognizedText = partial, voiceStage = VoiceStage.LISTENING) }
        },
        onFinalResult = { finalText ->
            _uiState.update { it.copy(recognizedText = finalText, rmsLevel = 0f) }
            processCommand(finalText)
        },
        onRmsChanged = { level ->
            _uiState.update { it.copy(rmsLevel = level) }
        },
        onListeningEnded = {
            _uiState.update { state ->
                if (state.voiceStage == VoiceStage.LISTENING) {
                    state.copy(voiceStage = VoiceStage.THINKING, rmsLevel = 0f)
                } else state
            }
        },
        onError = { urMsg, enMsg ->
            val msg = pick(urMsg, enMsg)
            _uiState.update {
                it.copy(
                    voiceStage = VoiceStage.ERROR,
                    assistantReply = msg,
                    rmsLevel = 0f
                )
            }
        },
        onSpeakingStateChanged = { speaking ->
            _uiState.update { state ->
                when {
                    speaking -> state.copy(voiceStage = VoiceStage.SPEAKING)
                    state.voiceStage == VoiceStage.SPEAKING -> state.copy(voiceStage = VoiceStage.IDLE)
                    else -> state
                }
            }
        },
        onVoiceInfoUpdated = { info ->
            _uiState.update { it.copy(activeVoiceInfo = info) }
        }
    )

    init {
        _uiState.update {
            it.copy(
                hasTorchHardware = torchCameraId != null,
                isOnline = NetworkHelper.isOnline(appContext)
            )
        }
        try {
            if (torchCameraId != null) {
                cameraManager?.registerTorchCallback(torchCallback, mainHandler)
            }
        } catch (_: Exception) {
        }

        refreshPermissionStates()
        refreshInstalledApps()

        viewModelScope.launch {
            settingsRepository.settings.collect { newSettings ->
                val oldSettings = _uiState.value.settings
                if (oldSettings.language != newSettings.language ||
                    oldSettings.voicePreference != newSettings.voicePreference
                ) {
                    voiceEngine.selectBestVoice(newSettings.language, newSettings.voicePreference)
                }
                _uiState.update { state ->
                    val shouldResetGreeting = oldSettings.language != newSettings.language &&
                        state.recognizedText.isBlank() &&
                        state.voiceStage == VoiceStage.IDLE
                    state.copy(
                        settings = newSettings,
                        assistantReply = if (shouldResetGreeting) defaultGreeting(newSettings.language) else state.assistantReply
                    )
                }
            }
        }
        viewModelScope.launch {
            historyRepository.history.collect { list ->
                _uiState.update { it.copy(history = list) }
            }
        }
        viewModelScope.launch {
            historyRepository.reminders.collect { list ->
                _uiState.update { it.copy(reminders = list) }
            }
        }
    }

    private fun defaultGreeting(language: AppLanguage): String =
        if (language == AppLanguage.ROMAN_URDU) {
            "Assalam-o-Alaikum Khan! Mic dabayein ya neeche likh kar hukum dein."
        } else {
            "Assalam-o-Alaikum Khan! Tap the microphone or type a command below."
        }

    fun refreshPermissionStates() {
        val hasAudio = isGranted(Manifest.permission.RECORD_AUDIO)
        val hasContacts = isGranted(Manifest.permission.READ_CONTACTS)
        val hasCall = isGranted(Manifest.permission.CALL_PHONE)
        val hasPhoneState = isGranted(Manifest.permission.READ_PHONE_STATE)
        val sims = PhoneActionsHelper.getSimOptions(appContext)
        val online = NetworkHelper.isOnline(appContext)

        _uiState.update {
            it.copy(
                hasAudioPermission = hasAudio,
                hasContactsPermission = hasContacts,
                hasCallPermission = hasCall,
                hasPhoneStatePermission = hasPhoneState,
                simOptions = sims,
                isOnline = online
            )
        }
        if (hasContacts && !_uiState.value.contactsLoaded) {
            loadContactsInternal()
        }
    }

    fun refreshInstalledApps() {
        val installed = QuickAppTarget.entries
            .filter { PhoneActionsHelper.isAppInstalled(appContext, it) }
            .map { it.id }
            .toSet()
        _uiState.update { it.copy(installedApps = installed) }
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun pick(urdu: String, english: String): String {
        return if (_uiState.value.settings.language == AppLanguage.ROMAN_URDU) urdu else english
    }

    fun onMicButtonClicked() {
        val stage = _uiState.value.voiceStage
        if (stage == VoiceStage.LISTENING) {
            voiceEngine.stopListening()
            return
        }
        if (stage == VoiceStage.SPEAKING) {
            voiceEngine.stopSpeaking()
            return
        }
        if (!isGranted(Manifest.permission.RECORD_AUDIO)) {
            pendingMicAfterPermission = true
            _uiState.update { it.copy(permissionRationale = PermissionRequestReason.RecordAudio) }
            return
        }
        startListeningNow()
    }

    private fun startListeningNow() {
        voiceEngine.stopSpeaking()
        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.LISTENING,
                recognizedText = "",
                contactSuggestions = null,
                statusBanner = null,
                isOnline = NetworkHelper.isOnline(appContext)
            )
        }
        voiceEngine.startListening(_uiState.value.settings.language)
    }

    fun onTypedCommandChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                typedCommand = value,
                voiceStage = if (state.voiceStage == VoiceStage.ERROR && value.isNotEmpty()) VoiceStage.IDLE else state.voiceStage
            )
        }
    }

    fun submitTypedCommand() {
        val text = _uiState.value.typedCommand.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(typedCommand = "", recognizedText = text) }
        processCommand(text)
    }

    fun runExampleOrHistoryCommand(command: String) {
        _uiState.update { it.copy(recognizedText = command) }
        processCommand(command)
    }

    fun processCommand(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        activeAiJob?.cancel()
        voiceEngine.stopSpeaking()

        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.THINKING,
                recognizedText = trimmed,
                contactSuggestions = null,
                isOnline = NetworkHelper.isOnline(appContext)
            )
        }

        val parsed = CommandParser.parse(trimmed)
        when (parsed) {
            is ParsedCommand.ToggleTorch -> handleTorchCommand(trimmed, parsed)
            is ParsedCommand.Greeting -> {
                val reply = pick(
                    "Wa-Alaikum-Assalam Khan! Ji bolein, kya madad karoon?",
                    "Wa-Alaikum-Assalam Khan! How can I help you?"
                )
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
            }
            is ParsedCommand.AskHelp -> {
                val reply = pick(
                    "Aap call, WhatsApp, SMS, alarm, torch ya koi bhi app kholne ko keh sakte hain.",
                    "Ask me to call, message on WhatsApp, send SMS, set an alarm, toggle torch, or open apps."
                )
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
            }
            is ParsedCommand.TellTime -> {
                val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                val reply = pick("Abhi waqt $now hai.", "The time right now is $now.")
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
            }
            is ParsedCommand.TellDate -> {
                val today = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date())
                val reply = pick("Aaj $today hai.", "Today is $today.")
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
            }
            is ParsedCommand.OpenContacts -> {
                val reply = pick("Contacts screen khol raha hoon.", "Opening your Contacts.")
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
                _navEvents.tryEmit(NavigationEvent.GoTo("contacts"))
            }
            is ParsedCommand.OpenAppsScreen -> {
                val reply = pick("Apps screen khol raha hoon.", "Opening the Apps screen.")
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
                _navEvents.tryEmit(NavigationEvent.GoTo("apps"))
            }
            is ParsedCommand.OpenHistory -> {
                val reply = pick("History dikha raha hoon.", "Opening your command history.")
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
                _navEvents.tryEmit(NavigationEvent.GoTo("history"))
            }
            is ParsedCommand.OpenSettings -> {
                val reply = pick("Settings khol raha hoon.", "Opening Settings.")
                finishAndRespond(trimmed, reply, ActionCategory.SYSTEM)
                _navEvents.tryEmit(NavigationEvent.GoTo("settings"))
            }
            is ParsedCommand.OpenApp -> handleOpenApp(trimmed, parsed.app)
            is ParsedCommand.SetAlarm -> handleAlarmCommand(trimmed, parsed)
            is ParsedCommand.Call -> handleCallCommand(trimmed, parsed)
            is ParsedCommand.WhatsAppMessage -> handleWhatsAppCommand(trimmed, parsed)
            is ParsedCommand.SmsMessage -> handleSmsCommand(trimmed, parsed)
            is ParsedCommand.AiQuestion -> handleAiQuestion(trimmed, parsed.question)
        }
    }

    private fun handleTorchCommand(raw: String, cmd: ParsedCommand.ToggleTorch) {
        val targetState = cmd.turnOn ?: !_uiState.value.isTorchOn
        val result = PhoneActionsHelper.setTorch(appContext, targetState)
        val reply = when (result) {
            is ActionResult.Success -> {
                _uiState.update { it.copy(isTorchOn = targetState) }
                if (targetState) {
                    pick("Torch on kar di hai.", "Flashlight is now on.")
                } else {
                    pick("Torch band kar di hai.", "Flashlight is now off.")
                }
            }
            is ActionResult.Failure -> pick(result.messageUrdu, result.messageEnglish)
            is ActionResult.Info -> pick(result.messageUrdu, result.messageEnglish)
        }
        finishAndRespond(raw, reply, ActionCategory.TORCH)
    }

    fun toggleTorchDirect() {
        val next = !_uiState.value.isTorchOn
        handleTorchCommand(if (next) "Torch on karo" else "Torch band karo", ParsedCommand.ToggleTorch(next))
    }

    private fun handleOpenApp(raw: String, app: QuickAppTarget) {
        val result = PhoneActionsHelper.openApp(appContext, app)
        val reply = when (result) {
            is ActionResult.Success -> pick("${app.labelUrdu} khol raha hoon.", "Opening ${app.labelEnglish}.")
            is ActionResult.Info -> pick(result.messageUrdu, result.messageEnglish)
            is ActionResult.Failure -> pick(result.messageUrdu, result.messageEnglish)
        }
        finishAndRespond(raw, reply, ActionCategory.APP)
    }

    fun openAppFromGrid(app: QuickAppTarget) {
        handleOpenApp("${app.labelEnglish} kholo", app)
    }

    private fun handleAlarmCommand(raw: String, cmd: ParsedCommand.SetAlarm) {
        val timeText = formatTime12(cmd.hour24, cmd.minute)
        val dayUrdu = if (cmd.isTomorrow) "kal " else ""
        val dayEn = if (cmd.isTomorrow) "tomorrow at " else "at "

        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.IDLE,
                pendingConfirmation = PendingConfirmation.Alarm(
                    hour24 = cmd.hour24,
                    minute = cmd.minute,
                    label = cmd.label,
                    isTomorrow = cmd.isTomorrow
                ),
                assistantReply = pick(
                    "${dayUrdu}$timeText ka alarm set karoon? Tasdeeq karein.",
                    "Set alarm for ${dayEn}$timeText? Please confirm."
                )
            )
        }
        speakIfEnabled(_uiState.value.assistantReply)
    }

    fun confirmAlarm(alarm: PendingConfirmation.Alarm) {
        _uiState.update { it.copy(pendingConfirmation = null) }
        val timeText = formatTime12(alarm.hour24, alarm.minute)

        viewModelScope.launch {
            historyRepository.saveReminder(alarm.label, alarm.hour24, alarm.minute, alarm.isTomorrow)
        }

        val result = PhoneActionsHelper.setAlarm(appContext, alarm.hour24, alarm.minute, alarm.label)
        val reply = when (result) {
            is ActionResult.Success -> pick(
                "Ji, $timeText ka alarm aur reminder mehfooz ho gaya hai.",
                "Alarm and reminder set for $timeText."
            )
            is ActionResult.Info -> pick(result.messageUrdu, result.messageEnglish)
            is ActionResult.Failure -> pick(result.messageUrdu, result.messageEnglish)
        }
        finishAndRespond("Alarm $timeText - ${alarm.label}", reply, ActionCategory.ALARM)
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            historyRepository.deleteReminder(id)
        }
    }

    private fun handleCallCommand(raw: String, cmd: ParsedCommand.Call) {
        val directNumber = CommandParser.extractPhoneDigits(cmd.target)
        val simSlot = cmd.simSlotHint ?: defaultSimSlotForNewCall()

        if (directNumber != null) {
            val tempContact = DeviceContact(
                id = "direct_$directNumber",
                name = directNumber,
                phoneNumber = directNumber,
                normalizedNumber = directNumber
            )
            showCallConfirmation(cmd.target, listOf(tempContact), tempContact, simSlot)
            return
        }

        if (!isGranted(Manifest.permission.READ_CONTACTS)) {
            pendingCommandAfterPermission = cmd
            _uiState.update {
                it.copy(
                    voiceStage = VoiceStage.IDLE,
                    permissionRationale = PermissionRequestReason.ReadContacts
                )
            }
            return
        }

        viewModelScope.launch {
            val contacts = ensureContactsLoaded()
            val result = ContactsHelper.searchContacts(contacts, cmd.target)
            when {
                result.confidentMatches.isNotEmpty() -> {
                    showCallConfirmation(cmd.target, result.confidentMatches, result.confidentMatches.first(), simSlot)
                }
                result.suggestions.isNotEmpty() -> {
                    showContactSuggestions(
                        raw = raw,
                        queryName = cmd.target,
                        category = ActionCategory.CALL,
                        suggestions = result.suggestions,
                        simSlot = simSlot
                    )
                }
                else -> {
                    val reply = pick(
                        "Maaf kijiye, ${cmd.target} contacts mein nahi mila.",
                        "Sorry, I could not find ${cmd.target} in your contacts."
                    )
                    finishAndRespond(raw, reply, ActionCategory.CALL)
                }
            }
        }
    }

    private fun showCallConfirmation(
        queryName: String,
        matches: List<DeviceContact>,
        selected: DeviceContact,
        simSlot: Int
    ) {
        val reply = pick(
            "${selected.name} ko call karoon?",
            "Call ${selected.name}?"
        )
        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.IDLE,
                contactSuggestions = null,
                pendingConfirmation = PendingConfirmation.Call(
                    queryName = queryName,
                    matches = matches,
                    selectedContact = selected,
                    selectedSimSlot = simSlot
                ),
                assistantReply = reply
            )
        }
        speakIfEnabled(reply)
    }

    private fun handleWhatsAppCommand(raw: String, cmd: ParsedCommand.WhatsAppMessage) {
        val directNumber = CommandParser.extractPhoneDigits(cmd.target)
        if (directNumber != null) {
            val temp = DeviceContact("wa_$directNumber", directNumber, directNumber, directNumber)
            showWhatsAppConfirmation(cmd.target, listOf(temp), temp, cmd.message)
            return
        }

        if (!isGranted(Manifest.permission.READ_CONTACTS)) {
            pendingCommandAfterPermission = cmd
            _uiState.update {
                it.copy(
                    voiceStage = VoiceStage.IDLE,
                    permissionRationale = PermissionRequestReason.ReadContacts
                )
            }
            return
        }

        viewModelScope.launch {
            val contacts = ensureContactsLoaded()
            val result = ContactsHelper.searchContacts(contacts, cmd.target)
            when {
                result.confidentMatches.isNotEmpty() -> {
                    showWhatsAppConfirmation(cmd.target, result.confidentMatches, result.confidentMatches.first(), cmd.message)
                }
                result.suggestions.isNotEmpty() -> {
                    showContactSuggestions(
                        raw = raw,
                        queryName = cmd.target,
                        category = ActionCategory.WHATSAPP,
                        suggestions = result.suggestions,
                        message = cmd.message
                    )
                }
                else -> {
                    val reply = pick(
                        "Maaf kijiye, ${cmd.target} contacts mein nahi mila.",
                        "Sorry, I could not find ${cmd.target} in your contacts."
                    )
                    finishAndRespond(raw, reply, ActionCategory.WHATSAPP)
                }
            }
        }
    }

    private fun showWhatsAppConfirmation(
        queryName: String,
        matches: List<DeviceContact>,
        selected: DeviceContact,
        message: String
    ) {
        val cleanMsg = message.ifBlank { "" }
        val reply = pick(
            "${selected.name} ko WhatsApp message bhejoon?",
            "Send WhatsApp to ${selected.name}?"
        )
        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.IDLE,
                contactSuggestions = null,
                pendingConfirmation = PendingConfirmation.WhatsApp(
                    queryName = queryName,
                    matches = matches,
                    selectedContact = selected,
                    message = cleanMsg
                ),
                assistantReply = reply
            )
        }
        speakIfEnabled(reply)
    }

    private fun handleSmsCommand(raw: String, cmd: ParsedCommand.SmsMessage) {
        val directNumber = CommandParser.extractPhoneDigits(cmd.target)
        if (directNumber != null) {
            val temp = DeviceContact("sms_$directNumber", directNumber, directNumber, directNumber)
            showSmsConfirmation(cmd.target, listOf(temp), temp, cmd.message)
            return
        }

        if (!isGranted(Manifest.permission.READ_CONTACTS)) {
            pendingCommandAfterPermission = cmd
            _uiState.update {
                it.copy(
                    voiceStage = VoiceStage.IDLE,
                    permissionRationale = PermissionRequestReason.ReadContacts
                )
            }
            return
        }

        viewModelScope.launch {
            val contacts = ensureContactsLoaded()
            val result = ContactsHelper.searchContacts(contacts, cmd.target)
            when {
                result.confidentMatches.isNotEmpty() -> {
                    showSmsConfirmation(cmd.target, result.confidentMatches, result.confidentMatches.first(), cmd.message)
                }
                result.suggestions.isNotEmpty() -> {
                    showContactSuggestions(
                        raw = raw,
                        queryName = cmd.target,
                        category = ActionCategory.SMS,
                        suggestions = result.suggestions,
                        message = cmd.message
                    )
                }
                else -> {
                    val reply = pick(
                        "Maaf kijiye, ${cmd.target} contacts mein nahi mila.",
                        "Sorry, I could not find ${cmd.target} in your contacts."
                    )
                    finishAndRespond(raw, reply, ActionCategory.SMS)
                }
            }
        }
    }

    private fun showSmsConfirmation(
        queryName: String,
        matches: List<DeviceContact>,
        selected: DeviceContact,
        message: String
    ) {
        val reply = pick(
            "${selected.name} ko SMS bhejoon?",
            "Send SMS to ${selected.name}?"
        )
        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.IDLE,
                contactSuggestions = null,
                pendingConfirmation = PendingConfirmation.Sms(
                    queryName = queryName,
                    matches = matches,
                    selectedContact = selected,
                    message = message
                ),
                assistantReply = reply
            )
        }
        speakIfEnabled(reply)
    }

    private fun showContactSuggestions(
        raw: String,
        queryName: String,
        category: ActionCategory,
        suggestions: List<DeviceContact>,
        message: String = "",
        simSlot: Int = defaultSimSlotForNewCall()
    ) {
        val reply = pick(
            "Kya aap ka matlab ye hai? Neeche se sahi naam chunein.",
            "Did you mean one of these? Tap the right contact below."
        )
        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.IDLE,
                contactSuggestions = ContactSuggestionState(
                    queryName = queryName,
                    actionCategory = category,
                    suggestions = suggestions,
                    message = message,
                    simSlot = simSlot
                ),
                assistantReply = reply
            )
        }
        viewModelScope.launch {
            historyRepository.logCommand(raw, reply, category)
        }
        speakIfEnabled(reply)
    }

    fun onContactSuggestionSelected(contact: DeviceContact) {
        val current = _uiState.value.contactSuggestions ?: return
        _uiState.update { it.copy(contactSuggestions = null) }
        when (current.actionCategory) {
            ActionCategory.CALL -> showCallConfirmation(contact.name, listOf(contact), contact, current.simSlot)
            ActionCategory.WHATSAPP -> showWhatsAppConfirmation(contact.name, listOf(contact), contact, current.message)
            ActionCategory.SMS -> showSmsConfirmation(contact.name, listOf(contact), contact, current.message)
            else -> Unit
        }
    }

    fun dismissContactSuggestions() {
        _uiState.update { it.copy(contactSuggestions = null) }
    }

    fun selectConfirmationContact(contact: DeviceContact) {
        _uiState.update { state ->
            when (val pending = state.pendingConfirmation) {
                is PendingConfirmation.Call -> state.copy(pendingConfirmation = pending.copy(selectedContact = contact))
                is PendingConfirmation.WhatsApp -> state.copy(pendingConfirmation = pending.copy(selectedContact = contact))
                is PendingConfirmation.Sms -> state.copy(pendingConfirmation = pending.copy(selectedContact = contact))
                else -> state
            }
        }
    }

    fun selectConfirmationSim(slotIndex: Int) {
        _uiState.update { state ->
            val pending = state.pendingConfirmation
            if (pending is PendingConfirmation.Call) {
                state.copy(pendingConfirmation = pending.copy(selectedSimSlot = slotIndex))
            } else state
        }
    }

    fun updateConfirmationMessage(newMessage: String) {
        _uiState.update { state ->
            when (val pending = state.pendingConfirmation) {
                is PendingConfirmation.WhatsApp -> state.copy(pendingConfirmation = pending.copy(message = newMessage))
                is PendingConfirmation.Sms -> state.copy(pendingConfirmation = pending.copy(message = newMessage))
                else -> state
            }
        }
    }

    fun dismissConfirmation() {
        _uiState.update { it.copy(pendingConfirmation = null) }
    }

    fun confirmCall(call: PendingConfirmation.Call) {
        if (!isGranted(Manifest.permission.CALL_PHONE)) {
            pendingCallAfterPermission = call
            _uiState.update {
                it.copy(
                    pendingConfirmation = null,
                    permissionRationale = PermissionRequestReason.CallPhone
                )
            }
            return
        }
        executeCall(call)
    }

    private fun executeCall(call: PendingConfirmation.Call) {
        _uiState.update { it.copy(pendingConfirmation = null) }
        val simOption = _uiState.value.simOptions.firstOrNull { it.slotIndex == call.selectedSimSlot }
        val result = PhoneActionsHelper.placeCall(appContext, call.selectedContact.phoneNumber, simOption)
        val simLabel = simOption?.displayName ?: "SIM ${call.selectedSimSlot + 1}"
        val reply = when (result) {
            is ActionResult.Success -> pick(
                "${call.selectedContact.name} ko $simLabel se call mila raha hoon.",
                "Calling ${call.selectedContact.name} using $simLabel."
            )
            is ActionResult.Info -> pick(result.messageUrdu, result.messageEnglish)
            is ActionResult.Failure -> pick(result.messageUrdu, result.messageEnglish)
        }
        finishAndRespond("Call ${call.selectedContact.name}", reply, ActionCategory.CALL)
    }

    fun confirmWhatsApp(wa: PendingConfirmation.WhatsApp) {
        _uiState.update { it.copy(pendingConfirmation = null) }
        val result = PhoneActionsHelper.openWhatsAppMessage(appContext, wa.selectedContact.phoneNumber, wa.message)
        val reply = when (result) {
            is ActionResult.Success -> pick(
                "WhatsApp khol diya hai. Send button daba kar message bhej dein.",
                "Opened WhatsApp with your message ready. Tap send to deliver."
            )
            is ActionResult.Info -> pick(result.messageUrdu, result.messageEnglish)
            is ActionResult.Failure -> pick(result.messageUrdu, result.messageEnglish)
        }
        finishAndRespond("WhatsApp ${wa.selectedContact.name}", reply, ActionCategory.WHATSAPP)
    }

    fun confirmSms(sms: PendingConfirmation.Sms) {
        _uiState.update { it.copy(pendingConfirmation = null) }
        val result = PhoneActionsHelper.openSmsComposer(appContext, sms.selectedContact.phoneNumber, sms.message)
        val reply = when (result) {
            is ActionResult.Success -> pick(
                "SMS app khol di hai. Send button daba kar message bhej dein.",
                "Opened your SMS app with the message ready. Tap send to deliver."
            )
            is ActionResult.Info -> pick(result.messageUrdu, result.messageEnglish)
            is ActionResult.Failure -> pick(result.messageUrdu, result.messageEnglish)
        }
        finishAndRespond("SMS ${sms.selectedContact.name}", reply, ActionCategory.SMS)
    }

    private fun handleAiQuestion(raw: String, question: String) {
        if (!NetworkHelper.isOnline(appContext)) {
            val offlineMsg = pick(
                "Abhi internet band hai, is liye online sawal ka jawab nahi de sakta. Call, SMS, Alarm, Torch aur Apps bina internet chalte hain.",
                "You are offline right now, so I cannot answer online questions. Calls, SMS, alarms, torch, and apps still work offline."
            )
            finishAndRespond(raw, offlineMsg, ActionCategory.AI_QUESTION)
            return
        }

        val currentLang = _uiState.value.settings.language
        activeAiJob = viewModelScope.launch {
            val result = geminiRepository.askQuestionStream(
                question = question,
                language = currentLang,
                onPartialText = { partial ->
                    _uiState.update { it.copy(assistantReply = partial, voiceStage = VoiceStage.THINKING) }
                }
            )
            when (result) {
                is GeminiResult.Success -> {
                    finishAndRespond(raw, result.text, ActionCategory.AI_QUESTION)
                }
                is GeminiResult.Failure -> {
                    val msg = pick(result.userMessageUrdu, result.userMessageEnglish)
                    _uiState.update { it.copy(voiceStage = VoiceStage.ERROR, assistantReply = msg) }
                    historyRepository.logCommand(raw, msg, ActionCategory.AI_QUESTION)
                    speakIfEnabled(msg)
                }
            }
        }
    }

    private fun finishAndRespond(command: String, reply: String, category: ActionCategory) {
        _uiState.update {
            it.copy(
                voiceStage = VoiceStage.IDLE,
                assistantReply = reply
            )
        }
        viewModelScope.launch {
            historyRepository.logCommand(command, reply, category)
        }
        speakIfEnabled(reply)
    }

    private fun speakIfEnabled(text: String) {
        val settings = _uiState.value.settings
        if (settings.voiceReplyEnabled && text.isNotBlank()) {
            voiceEngine.speak(text, settings.language, settings.voicePreference)
        }
    }

    fun speakCurrentReply() {
        val text = _uiState.value.assistantReply
        val settings = _uiState.value.settings
        if (text.isNotBlank()) {
            voiceEngine.speak(text, settings.language, settings.voicePreference)
        }
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    // Contacts screen helpers
    fun requestContactsLoad() {
        if (!isGranted(Manifest.permission.READ_CONTACTS)) {
            _uiState.update { it.copy(permissionRationale = PermissionRequestReason.ReadContacts) }
            return
        }
        loadContactsInternal()
    }

    private fun loadContactsInternal() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingContacts = true) }
            val list = ContactsHelper.loadContacts(appContext)
            _uiState.update {
                it.copy(
                    contacts = list,
                    contactsLoaded = true,
                    isLoadingContacts = false,
                    hasContactsPermission = true
                )
            }
        }
    }

    private suspend fun ensureContactsLoaded(): List<DeviceContact> {
        if (_uiState.value.contactsLoaded && _uiState.value.contacts.isNotEmpty()) {
            return _uiState.value.contacts
        }
        _uiState.update { it.copy(isLoadingContacts = true) }
        val loaded = ContactsHelper.loadContacts(appContext)
        _uiState.update { it.copy(contacts = loaded, contactsLoaded = true, isLoadingContacts = false) }
        return loaded
    }

    fun onContactsSearchChanged(query: String) {
        _uiState.update { it.copy(contactsSearchQuery = query) }
    }

    fun initiateCallForContact(contact: DeviceContact) {
        showCallConfirmation(contact.name, listOf(contact), contact, defaultSimSlotForNewCall())
    }

    fun initiateWhatsAppForContact(contact: DeviceContact) {
        showWhatsAppConfirmation(contact.name, listOf(contact), contact, "")
    }

    fun initiateSmsForContact(contact: DeviceContact) {
        showSmsConfirmation(contact.name, listOf(contact), contact, "")
    }

    private fun defaultSimSlotForNewCall(): Int {
        return when (_uiState.value.settings.defaultSim) {
            SimChoice.SIM_1 -> 0
            SimChoice.SIM_2 -> 1
            SimChoice.ASK -> _uiState.value.simOptions.firstOrNull()?.slotIndex ?: 0
        }
    }

    // Permission dialog handlers
    fun showPermissionRationale(reason: PermissionRequestReason) {
        _uiState.update { it.copy(permissionRationale = reason) }
    }

    fun dismissPermissionRationale() {
        pendingMicAfterPermission = false
        pendingCommandAfterPermission = null
        pendingCallAfterPermission = null
        _uiState.update { it.copy(permissionRationale = null) }
    }

    fun onPermissionResult(permission: String, granted: Boolean) {
        refreshPermissionStates()
        _uiState.update { it.copy(permissionRationale = null) }

        when (permission) {
            Manifest.permission.RECORD_AUDIO -> {
                if (granted && pendingMicAfterPermission) {
                    pendingMicAfterPermission = false
                    startListeningNow()
                } else if (!granted) {
                    pendingMicAfterPermission = false
                    _uiState.update {
                        it.copy(
                            statusBanner = pick(
                                "Mic ki ijazat nahi mili. Aap neeche type kar ke bhi istemaal kar sakte hain.",
                                "Microphone permission denied. You can still type commands below."
                            )
                        )
                    }
                }
            }
            Manifest.permission.READ_CONTACTS -> {
                val queued = pendingCommandAfterPermission
                pendingCommandAfterPermission = null
                if (granted) {
                    viewModelScope.launch {
                        ensureContactsLoaded()
                        if (queued != null) {
                            when (queued) {
                                is ParsedCommand.Call -> handleCallCommand(queued.target, queued)
                                is ParsedCommand.WhatsAppMessage -> handleWhatsAppCommand(queued.target, queued)
                                is ParsedCommand.SmsMessage -> handleSmsCommand(queued.target, queued)
                                else -> Unit
                            }
                        }
                    }
                } else if (queued != null) {
                    _uiState.update {
                        it.copy(
                            statusBanner = pick(
                                "Contacts ki ijazat nahi mili. Settings se allow kar sakte hain.",
                                "Contacts permission denied. You can enable it in App Settings."
                            )
                        )
                    }
                }
            }
            Manifest.permission.CALL_PHONE -> {
                val pendingCall = pendingCallAfterPermission
                pendingCallAfterPermission = null
                if (pendingCall != null) {
                    // executeCall gracefully falls back to ACTION_DIAL if denied
                    executeCall(pendingCall)
                }
            }
            Manifest.permission.READ_PHONE_STATE -> {
                refreshPermissionStates()
            }
        }
    }

    fun openAppSettings() {
        PhoneActionsHelper.openAppSettings(appContext)
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    // Settings mutations
    fun setDefaultSim(simChoice: SimChoice) {
        viewModelScope.launch { settingsRepository.setDefaultSim(simChoice) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setVoicePreference(preference: VoicePreference) {
        viewModelScope.launch { settingsRepository.setVoicePreference(preference) }
        voiceEngine.previewVoice(preference, _uiState.value.settings.language)
    }

    fun previewVoice() {
        val settings = _uiState.value.settings
        voiceEngine.previewVoice(settings.voicePreference, settings.language)
    }

    fun setVoiceReplyEnabled(enabled: Boolean) {
        if (!enabled) voiceEngine.stopSpeaking()
        viewModelScope.launch { settingsRepository.setVoiceReplyEnabled(enabled) }
    }

    fun setLargeTextEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setLargeTextEnabled(enabled) }
    }

    // History mutations
    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { historyRepository.deleteHistoryItem(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { historyRepository.clearHistory() }
    }

    // Helper quick-trigger from Home quick action cards
    fun triggerQuickAlarmPrompt() {
        val sample = ParsedCommand.SetAlarm(hour24 = 7, minute = 0, label = "Subah Alarm", isTomorrow = true)
        handleAlarmCommand("Subah 7 baje alarm lagao", sample)
    }

    fun formatTime12(hour24: Int, minute: Int): String {
        val period = if (hour24 >= 12) "PM" else "AM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, period)
    }

    override fun onCleared() {
        super.onCleared()
        activeAiJob?.cancel()
        voiceEngine.release()
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }
}
