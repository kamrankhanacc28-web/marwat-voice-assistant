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

/**
 * Offline Roman Urdu + English rule-based voice command parser.
 *
 * Example parses:
 * - "aminjan ko call kro" -> ParsedCommand.Call(target = "aminjan", simSlotHint = null)
 * - "Ali ko SIM 2 se call karo" -> ParsedCommand.Call(target = "Ali", simSlotHint = 1)
 * - "Zain ko pehli sim se phone kro" -> ParsedCommand.Call(target = "Zain", simSlotHint = 0)
 * - "Ami ko WhatsApp par message bhejo ke main aa raha hoon" ->
 *     ParsedCommand.WhatsAppMessage(target = "Ami", message = "main aa raha hoon")
 * - "Bilal ko SMS bejo ke main pahunch gaya" ->
 *     ParsedCommand.SmsMessage(target = "Bilal", message = "main pahunch gaya")
 * - "Ameen ko call milao" -> ParsedCommand.Call(target = "Ameen", simSlotHint = null)
 * - "Subah 7 baje alarm lagao" -> ParsedCommand.SetAlarm(hour24 = 7, minute = 0, ...)
 * - "Torch on karo" -> ParsedCommand.ToggleTorch(turnOn = true)
 * - "Facebook kholo" -> ParsedCommand.OpenApp(QuickAppTarget.FACEBOOK)
 */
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

    // Multi-word phrases removed before token-level cleanup (longest first)
    private val SIM_PHRASE_PATTERNS = listOf(
        Regex("\\b(?:pehli|first|1st)\\s*sim\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:doosri|dusri|second|2nd)\\s*sim\\b", RegexOption.IGNORE_CASE),
        Regex("\\bsim\\s*(?:number\\s*)?(?:1|2|one|two|ek|aik|do)\\s*(?:se|say|sy)?\\b", RegexOption.IGNORE_CASE),
        Regex("\\bsim\\s*se\\b", RegexOption.IGNORE_CASE),
        Regex("\\bsim[12]\\b", RegexOption.IGNORE_CASE)
    )

    private val CALL_PHRASE_PATTERNS = listOf(
        Regex("\\bko\\s+(?:call|kal|phone|fone)\\s+(?:karo|kro|kardo|krdo|kar\\s+do|kr\\s+do|lagao|laga\\s+do|milao|mila\\s+do)\\b", RegexOption.IGNORE_CASE),
        Regex("\\bse\\s+(?:call|kal|phone|fone)\\s+(?:karo|kro|kardo|krdo|kar\\s+do|kr\\s+do|lagao|milao)\\b", RegexOption.IGNORE_CASE),
        Regex("\\bko\\s+(?:mila\\s+do|milado|milao|laga\\s+do|lagao)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:call|kal|phone|fone)\\s+(?:karo|kro|kardo|krdo|kar\\s+do|kr\\s+do|lagao|laga\\s+do|milao|mila\\s+do)\\b", RegexOption.IGNORE_CASE),
        Regex("\\bse\\s+(?:call|kal|phone|fone)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:kar\\s+do|kr\\s+do|mila\\s+do|laga\\s+do)\\b", RegexOption.IGNORE_CASE)
    )

    private val CALL_STOP_WORDS = setOf(
        "call", "kal", "dial", "phone", "fone", "ring", "rabta",
        "mila", "milao", "milado", "lagao", "laga", "lagado",
        "karo", "kro", "kr", "kar", "do", "kardo", "krdo", "kijiye", "krein", "karein",
        "ko", "to", "se", "say", "sy", "from", "via", "on", "par", "pe", "per",
        "sim", "one", "two", "ek", "aik", "pehli", "doosri", "dusri", "first", "second", "1", "2",
        "please", "plz", "zara", "number", "num", "abhi", "foran", "bhai", "ji", "yaar", "ya"
    )

    private val WHATSAPP_STOP_WORDS = setOf(
        "whatsapp", "whats", "app", "watsap", "watsapp", "whatsup", "whatsap", "wa",
        "par", "pe", "per", "on", "via", "in", "mein", "me",
        "message", "msg", "massage", "mesg", "sms", "text",
        "bhejo", "bejo", "bhej", "bhejdo", "bejdoh", "send", "likho",
        "karo", "kro", "kr", "kar", "do", "kardo", "krdo",
        "ko", "to", "a", "an", "open", "kholo",
        "please", "plz", "zara", "bhai", "ji", "abhi"
    )

    private val SMS_STOP_WORDS = setOf(
        "sms", "message", "msg", "massage", "mesg", "text",
        "bhejo", "bejo", "bhej", "bhejdo", "send", "likho",
        "karo", "kro", "kr", "kar", "do", "kardo", "krdo",
        "ko", "to", "a", "an", "on", "via", "par", "pe", "per",
        "please", "plz", "zara", "bhai", "ji", "abhi"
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

        // 3. Alarm / Reminder (before call/kal so "kal 6 baje alarm" stays Alarm)
        if (isAlarmIntent(lower)) {
            parseAlarm(cleaned, lower)?.let { return it }
        }

        // 4. WhatsApp message
        if (isWhatsAppIntent(lower)) {
            parseWhatsApp(cleaned)?.let { return it }
            return ParsedCommand.OpenApp(QuickAppTarget.WHATSAPP)
        }

        // 5. SMS message
        if (isSmsIntent(lower)) {
            parseSms(cleaned)?.let { return it }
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
        return matchesAny(lower, "whatsapp", "whats app", "watsap", "watsapp", "whatsup", "whatsap")
    }

    private fun parseWhatsApp(original: String): ParsedCommand.WhatsAppMessage? {
        val (header, message) = splitMessageHeaderAndBody(original)
        val target = extractRecipientName(header, WHATSAPP_STOP_WORDS, preferBeforeKo = true)
        if (target.isBlank()) return null
        return ParsedCommand.WhatsAppMessage(
            target = resolveSpokenNumberIfAny(target),
            message = message
        )
    }

    private fun isSmsIntent(lower: String): Boolean {
        return matchesAny(
            lower,
            "sms", "text message",
            "message bhejo", "message bejo", "msg bhejo", "msg bejo",
            "send message", "send sms",
            "message karo", "message kro", "msg karo", "msg kro"
        ) && !isWhatsAppIntent(lower)
    }

    private fun parseSms(original: String): ParsedCommand.SmsMessage? {
        val (header, message) = splitMessageHeaderAndBody(original)
        val target = extractRecipientName(header, SMS_STOP_WORDS, preferBeforeKo = true)
        if (target.isBlank()) return null
        return ParsedCommand.SmsMessage(
            target = resolveSpokenNumberIfAny(target),
            message = message
        )
    }

    private fun splitMessageHeaderAndBody(original: String): Pair<String, String> {
        val parts = Regex(
            "\\b(?:ke|k|keh|batao|btao|kaho|bol|saying|say|likho|text)\\b",
            RegexOption.IGNORE_CASE
        ).split(original, limit = 2)
        val header = parts.firstOrNull().orEmpty().trim()
        val body = parts.getOrNull(1)?.trim().orEmpty()
        return header to body
    }

    private fun isCallIntent(lower: String): Boolean {
        if (matchesAny(lower, "call", "dial", "phone", "fone", "ring", "mila", "milao", "milado", "rabta")) {
            return true
        }
        // Variant spelling: "kal" used as "call" in phrases like "Ali ko kal karo/kro"
        return Regex("\\bkal\\s+(?:karo|kro|kardo|krdo|kar\\s+do|kr\\s+do|lagao|milao)\\b").containsMatchIn(lower) ||
            Regex("\\bko\\s+kal\\b").containsMatchIn(lower)
    }

    private fun parseCall(original: String, lower: String): ParsedCommand.Call? {
        val simSlotHint = when {
            Regex("\\b(?:sim\\s*(?:1|one|ek|aik)|pehli\\s*sim|first\\s*sim|1st\\s*sim|sim1)\\b").containsMatchIn(lower) -> 0
            Regex("\\b(?:sim\\s*(?:2|two|do)|doosri\\s*sim|dusri\\s*sim|second\\s*sim|2nd\\s*sim|sim2)\\b").containsMatchIn(lower) -> 1
            else -> null
        }

        var working = original
        // Strip SIM phrases first so digits like "1"/"2" never leak into contact name
        for (pattern in SIM_PHRASE_PATTERNS) {
            working = working.replace(pattern, " ")
        }
        // If user said "<name> ko ...", preserve the name before "ko" cleanly
        val beforeKo = extractBeforeKoIfMeaningful(working, CALL_STOP_WORDS)
        if (!beforeKo.isNullOrBlank()) {
            return ParsedCommand.Call(
                target = resolveSpokenNumberIfAny(beforeKo),
                simSlotHint = simSlotHint
            )
        }

        for (pattern in CALL_PHRASE_PATTERNS) {
            working = working.replace(pattern, " ")
        }
        val target = extractRecipientName(working, CALL_STOP_WORDS, preferBeforeKo = false)
        if (target.isBlank()) return null

        return ParsedCommand.Call(
            target = resolveSpokenNumberIfAny(target),
            simSlotHint = simSlotHint
        )
    }

    private fun parseOpenApp(lower: String): ParsedCommand.OpenApp? {
        val wantsOpen = matchesAny(lower, "kholo", "khol", "open", "chala", "chalao", "start", "launch", "shuru", "on karo", "on kro")
        if (!wantsOpen) return null

        for (target in QuickAppTarget.entries) {
            if (target.keywords.any { kw -> lower.contains(kw) }) {
                return ParsedCommand.OpenApp(target)
            }
        }
        return null
    }

    private fun extractBeforeKoIfMeaningful(text: String, stopWords: Set<String>): String? {
        val koMatch = Regex("\\bko\\b", RegexOption.IGNORE_CASE).find(text) ?: return null
        val before = text.substring(0, koMatch.range.first).trim()
        val cleaned = cleanTokens(before, stopWords)
        return cleaned.takeIf { it.isNotBlank() }
    }

    private fun extractRecipientName(text: String, stopWords: Set<String>, preferBeforeKo: Boolean): String {
        if (preferBeforeKo) {
            extractBeforeKoIfMeaningful(text, stopWords)?.let { return it }
        }
        var working = text
        for (pattern in SIM_PHRASE_PATTERNS) {
            working = working.replace(pattern, " ")
        }
        for (pattern in CALL_PHRASE_PATTERNS) {
            working = working.replace(pattern, " ")
        }
        return cleanTokens(working, stopWords)
    }

    private fun cleanTokens(text: String, stopWords: Set<String>): String {
        return text
            .replace(Regex("[,.;:!?\"'()\\[\\]]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { token ->
                token.isNotBlank() && token.lowercase(Locale.ROOT) !in stopWords
            }
            .joinToString(" ")
            .trim()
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
