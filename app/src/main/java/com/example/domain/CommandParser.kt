package com.example.domain

import java.util.Calendar
import java.util.Locale

sealed interface ParsedCommand {
    data class Call(val target: String, val simSlotHint: Int? = null) : ParsedCommand
    data class WhatsAppMessage(val target: String, val message: String) : ParsedCommand
    data class SmsMessage(val target: String, val message: String) : ParsedCommand
    data class SetAlarm(
        val hour24: Int,
        val minute: Int,
        val label: String,
        val isTomorrow: Boolean
    ) : ParsedCommand
    data class ToggleTorch(val turnOn: Boolean?) : ParsedCommand
    data class OpenApp(val app: QuickAppTarget) : ParsedCommand
    data object TellTime : ParsedCommand
    data object TellDate : ParsedCommand
    data object Greeting : ParsedCommand
    data object OpenContacts : ParsedCommand
    data object OpenAppsScreen : ParsedCommand
    data object OpenHistory : ParsedCommand
    data object OpenSettings : ParsedCommand
    data object AskHelp : ParsedCommand
    data class AiQuestion(val question: String) : ParsedCommand
}

object CommandParser {

    private val URDU_DIGIT_WORDS = mapOf(
        "zero" to "0", "sifar" to "0", "oh" to "0", "o" to "0",
        "one" to "1", "ek" to "1", "aik" to "1",
        "two" to "2", "do" to "2",
        "three" to "3", "teen" to "3",
        "four" to "4", "char" to "4", "chaar" to "4",
        "five" to "5", "panch" to "5", "paanch" to "5",
        "six" to "6", "che" to "6", "chay" to "6", "chhe" to "6",
        "seven" to "7", "saat" to "7", "sat" to "7",
        "eight" to "8", "aath" to "8", "ath" to "8",
        "nine" to "9", "nau" to "9", "no" to "9"
    )

    private val URDU_HOUR_WORDS = mapOf(
        "ek" to 1, "aik" to 1, "one" to 1,
        "do" to 2, "two" to 2,
        "teen" to 3, "three" to 3,
        "char" to 4, "chaar" to 4, "four" to 4,
        "panch" to 5, "paanch" to 5, "five" to 5,
        "che" to 6, "chay" to 6, "chhe" to 6, "six" to 6,
        "saat" to 7, "sat" to 7, "seven" to 7,
        "aath" to 8, "ath" to 8, "eight" to 8,
        "nau" to 9, "nine" to 9,
        "das" to 10, "ten" to 10,
        "gyarah" to 11, "gyara" to 11, "eleven" to 11,
        "barah" to 12, "bara" to 12, "twelve" to 12
    )

    fun parse(rawInput: String): ParsedCommand {
        val cleaned = rawInput.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return ParsedCommand.AskHelp

        val lower = cleaned.lowercase(Locale.ROOT)

        // 1. Torch / Flashlight (highest clarity offline command)
        parseTorch(lower)?.let { return it }

        // 2. Greetings / Help / Time / Date / App Navigation
        if (matchesAny(lower, "assalam", "salam", "salaam", "hello", "hi marwat", "hey marwat", "aoa")) {
            return ParsedCommand.Greeting
        }
        if (matchesAny(lower, "help", "madad", "kya kar sakte", "what can you do", "commands")) {
            return ParsedCommand.AskHelp
        }
        if (matchesAny(lower, "time kya", "kitne baje", "waqt kya", "what time", "current time", "abhi time")) {
            return ParsedCommand.TellTime
        }
        if (matchesAny(lower, "aaj ki date", "aaj tareekh", "tareekh kya", "today date", "what date", "what day")) {
            return ParsedCommand.TellDate
        }
        if (matchesAny(lower, "contacts kholo", "open contacts", "contact list", "numbers dikhao")) {
            return ParsedCommand.OpenContacts
        }
        if (matchesAny(lower, "history kholo", "open history", "pichle command")) {
            return ParsedCommand.OpenHistory
        }
        if (matchesAny(lower, "settings kholo", "open settings", "marwat settings")) {
            return ParsedCommand.OpenSettings
        }
        if (matchesAny(lower, "apps kholo", "open apps", "saare apps", "all apps")) {
            return ParsedCommand.OpenAppsScreen
        }

        // 3. Alarm / Reminder (before general messaging so "alarm lagao" stays offline)
        if (isAlarmIntent(lower)) {
            parseAlarm(cleaned, lower)?.let { return it }
        }

        // 4. WhatsApp message
        if (isWhatsAppIntent(lower)) {
            parseWhatsApp(cleaned, lower)?.let { return it }
            return ParsedCommand.OpenApp(QuickAppTarget.WHATSAPP)
        }

        // 5. SMS message
        if (isSmsIntent(lower)) {
            parseSms(cleaned, lower)?.let { return it }
        }

        // 6. Call command
        if (isCallIntent(lower)) {
            parseCall(cleaned, lower)?.let { return it }
        }

        // 7. Open common apps
        parseOpenApp(lower)?.let { return it }

        // 8. Pure spoken phone number fallback -> treat as Call
        extractPhoneDigits(cleaned)?.takeIf { it.length >= 7 }?.let {
            return ParsedCommand.Call(target = it)
        }

        // 9. Otherwise send to Gemini AI online
        return ParsedCommand.AiQuestion(cleaned)
    }

    private fun parseTorch(lower: String): ParsedCommand.ToggleTorch? {
        val mentionsTorch = matchesAny(lower, "torch", "flashlight", "flash light", "light", "roshni", "batti", "tarch")
        if (!mentionsTorch) return null

        val turnOff = matchesAny(lower, "off", "band", "bujha", "close", "stop", "disable", "khatam")
        val turnOn = matchesAny(lower, "on", "chala", "jala", "khol", "open", "start", "enable", "laga")

        // Avoid catching generic "light" questions like "speed of light"
        if (lower.contains("light") && !lower.contains("flash") && !lower.contains("torch") && !turnOn && !turnOff) {
            return null
        }
        return when {
            turnOff -> ParsedCommand.ToggleTorch(false)
            turnOn -> ParsedCommand.ToggleTorch(true)
            else -> ParsedCommand.ToggleTorch(null)
        }
    }

    private fun isAlarmIntent(lower: String): Boolean {
        return matchesAny(lower, "alarm", "alaram", "reminder", "yaad dila", "jaga", "wake me", "baje ka", "baje alarm")
    }

    private fun parseAlarm(original: String, lower: String): ParsedCommand.SetAlarm? {
        val isTomorrow = matchesAny(lower, "kal", "tomorrow")
        val isMorning = matchesAny(lower, "subah", "morning", "fajr", "fajar", "am", "a.m")
        val isAfternoon = matchesAny(lower, "dopahar", "duphar", "afternoon", "zohr", "asr")
        val isEvening = matchesAny(lower, "shaam", "sham", "evening", "maghrib", "raat", "rat", "night", "isha", "pm", "p.m")

        // Relative duration: "10 minute baad reminder" / "in 5 minutes"
        val relativeMin = Regex("(\\d{1,3})\\s*(?:min|minute|minutes|mint)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        val relativeHr = Regex("(\\d{1,2})\\s*(?:hour|hours|ghanta|ghante)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        if ((relativeMin != null || relativeHr != null) && matchesAny(lower, "baad", "after", "in ")) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.HOUR_OF_DAY, relativeHr ?: 0)
            cal.add(Calendar.MINUTE, relativeMin ?: 0)
            return ParsedCommand.SetAlarm(
                hour24 = cal.get(Calendar.HOUR_OF_DAY),
                minute = cal.get(Calendar.MINUTE),
                label = extractAlarmLabel(original, lower),
                isTomorrow = false
            )
        }

        // Standard numeric time: "7:30", "7.30", "7 baje", "7 am", "7 pm"
        val colonMatch = Regex("\\b(\\d{1,2})[:.](\\d{2})\\s*(am|pm|a\\.m\\.?|p\\.m\\.?)?").find(lower)
        var hour: Int? = null
        var minute = 0
        var explicitMeridiem: String? = null

        if (colonMatch != null) {
            hour = colonMatch.groupValues[1].toIntOrNull()
            minute = colonMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            explicitMeridiem = colonMatch.groupValues[3].ifBlank { null }
        } else {
            val bajeMatch = Regex("\\b(\\d{1,2})\\s*(?:baje|bja|bajy|am|pm|a\\.m\\.?|p\\.m\\.?)").find(lower)
            if (bajeMatch != null) {
                hour = bajeMatch.groupValues[1].toIntOrNull()
                if (lower.contains("sarhe") || lower.contains("sade") || lower.contains("half")) {
                    minute = 30
                }
            } else {
                // Urdu spoken word hour: "saat baje"
                for ((word, value) in URDU_HOUR_WORDS) {
                    if (Regex("\\b$word\\s*(?:baje|bja|am|pm)").containsMatchIn(lower)) {
                        hour = value
                        if (lower.contains("sarhe") || lower.contains("sade")) minute = 30
                        break
                    }
                }
            }
        }

        if (hour == null) {
            // Fallback single number 1..12 with alarm keyword
            val anyNum = Regex("\\b(1[0-2]|0?[1-9]|1[3-9]|2[0-3])\\b").find(lower)
            hour = anyNum?.groupValues?.get(1)?.toIntOrNull() ?: return null
        }

        var hour24 = hour.coerceIn(0, 23)
        val hasPm = explicitMeridiem?.startsWith("p") == true || Regex("\\bpm\\b|\\bp\\.m\\b").containsMatchIn(lower)
        val hasAm = explicitMeridiem?.startsWith("a") == true || Regex("\\bam\\b|\\ba\\.m\\b").containsMatchIn(lower)

        if (hour24 <= 12) {
            when {
                hasPm && hour24 < 12 -> hour24 += 12
                hasAm && hour24 == 12 -> hour24 = 0
                !hasAm && !hasPm && isEvening && hour24 in 1..11 -> hour24 += 12
                !hasAm && !hasPm && isAfternoon && hour24 in 1..7 -> hour24 += 12
                !hasAm && !hasPm && isMorning && hour24 == 12 -> hour24 = 0
            }
        }

        return ParsedCommand.SetAlarm(
            hour24 = hour24,
            minute = minute,
            label = extractAlarmLabel(original, lower),
            isTomorrow = isTomorrow
        )
    }

    private fun extractAlarmLabel(original: String, lower: String): String {
        val labelHint = Regex("(?:for|ke liye|ka reminder|reminder)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(original)?.groupValues?.get(1)?.trim()
        if (!labelHint.isNullOrBlank() && labelHint.length <= 40) {
            return labelHint.replaceFirstChar { it.uppercase() }
        }
        return when {
            lower.contains("fajr") || lower.contains("fajar") -> "Fajr Namaz"
            lower.contains("namaz") -> "Namaz"
            lower.contains("dawa") || lower.contains("medicine") -> "Medicine Reminder"
            lower.contains("reminder") || lower.contains("yaad") -> "Reminder"
            else -> "Marwat Alarm"
        }
    }

    private fun isWhatsAppIntent(lower: String): Boolean {
        return matchesAny(lower, "whatsapp", "whats app", "watsap", "whatsup")
    }

    private fun parseWhatsApp(original: String, lower: String): ParsedCommand.WhatsAppMessage? {
        // Common Roman Urdu patterns:
        // "Ali ko WhatsApp par message bhejo ke main aa raha hoon"
        // "WhatsApp message to Ali saying hello"
        // "WhatsApp Ali hello how are you"
        val messageSplit = Regex("\\b(?:ke|k|keh|saying|say|likho|text)\\b", RegexOption.IGNORE_CASE)
            .split(original, limit = 2)

        val header = messageSplit.firstOrNull().orEmpty()
        val message = messageSplit.getOrNull(1)?.trim().orEmpty()

        val target = extractContactName(
            header,
            stripWords = listOf(
                "whatsapp", "whats app", "watsap", "whatsup", "par", "pe", "per",
                "message", "msg", "sms", "bhejo", "bhej", "send", "karo", "krdo",
                "kardo", "ko", "to", "a", "an", "on", "via", "open", "kholo", "likho",
                "please", "zara", "bhai", "ji", "mubarak"
            )
        )

        if (target.isBlank()) return null
        return ParsedCommand.WhatsAppMessage(
            target = resolveSpokenNumberIfAny(target),
            message = message
        )
    }

    private fun isSmsIntent(lower: String): Boolean {
        return matchesAny(lower, "sms", "text message", "message bhejo", "msg bhejo", "send message", "send sms", "message karo") &&
            !isWhatsAppIntent(lower)
    }

    private fun parseSms(original: String, lower: String): ParsedCommand.SmsMessage? {
        val messageSplit = Regex("\\b(?:ke|k|keh|saying|say|likho|text)\\b", RegexOption.IGNORE_CASE)
            .split(original, limit = 2)

        val header = messageSplit.firstOrNull().orEmpty()
        val message = messageSplit.getOrNull(1)?.trim().orEmpty()

        val target = extractContactName(
            header,
            stripWords = listOf(
                "sms", "message", "msg", "text", "bhejo", "bhej", "send", "karo",
                "kardo", "krdo", "ko", "to", "a", "an", "on", "via", "likho",
                "please", "zara", "par", "pe"
            )
        )
        if (target.isBlank()) return null
        return ParsedCommand.SmsMessage(
            target = resolveSpokenNumberIfAny(target),
            message = message
        )
    }

    private fun isCallIntent(lower: String): Boolean {
        return matchesAny(lower, "call", "dial", "phone karo", "fone karo", "ring", "mila", "rabta")
    }

    private fun parseCall(original: String, lower: String): ParsedCommand.Call? {
        val simSlotHint = when {
            matchesAny(lower, "sim 1", "sim one", "sim ek", "pehli sim", "sim1") -> 0
            matchesAny(lower, "sim 2", "sim two", "sim do", "doosri sim", "dusri sim", "sim2") -> 1
            else -> null
        }

        val cleanedForTarget = original
            .replace(Regex("sim\\s*(?:1|2|one|two|ek|do)", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("(?:pehli|doosri|dusri)\\s*sim", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\b(?:se|say|sy|from|via)\\b", RegexOption.IGNORE_CASE), " ")

        val target = extractContactName(
            cleanedForTarget,
            stripWords = listOf(
                "call", "dial", "phone", "fone", "ring", "mila", "milao",
                "karo", "kardo", "krdo", "lagao", "laga", "ko", "to", "please",
                "zara", "bhai", "ji", "number"
            )
        )

        if (target.isBlank()) return null
        return ParsedCommand.Call(
            target = resolveSpokenNumberIfAny(target),
            simSlotHint = simSlotHint
        )
    }

    private fun parseOpenApp(lower: String): ParsedCommand.OpenApp? {
        val wantsOpen = matchesAny(lower, "kholo", "khol", "open", "chala", "chalao", "start", "launch", "shuru", "on karo")
        if (!wantsOpen) return null

        for (target in QuickAppTarget.entries) {
            if (target.keywords.any { kw -> lower.contains(kw) }) {
                return ParsedCommand.OpenApp(target)
            }
        }
        return null
    }

    private fun extractContactName(text: String, stripWords: List<String>): String {
        val tokens = text
            .replace(Regex("[,.;:!?\"']"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val stripSet = stripWords.toSet()
        val kept = tokens.filterNot { token -> token.lowercase(Locale.ROOT) in stripSet }
        return kept.joinToString(" ").trim()
    }

    fun resolveSpokenNumberIfAny(text: String): String {
        val directDigits = extractPhoneDigits(text)
        if (directDigits != null && directDigits.length >= 7) {
            return directDigits
        }
        val words = text.lowercase(Locale.ROOT).split(Regex("\\s+"))
        val digitBuffer = StringBuilder()
        var wordHits = 0
        for (w in words) {
            val mapped = URDU_DIGIT_WORDS[w]
            if (mapped != null) {
                digitBuffer.append(mapped)
                wordHits++
            } else if (w.all { it.isDigit() }) {
                digitBuffer.append(w)
                wordHits++
            }
        }
        return if (digitBuffer.length >= 7 && wordHits >= 4) digitBuffer.toString() else text
    }

    fun extractPhoneDigits(text: String): String? {
        val hasLetters = text.any { it.isLetter() }
        val filtered = text.filter { it.isDigit() || it == '+' }
        if (filtered.count { it.isDigit() } >= 7 && (!hasLetters || filtered.length >= 10)) {
            return filtered
        }
        return null
    }

    private fun matchesAny(text: String, vararg phrases: String): Boolean {
        return phrases.any { phrase -> text.contains(phrase) }
    }
}
