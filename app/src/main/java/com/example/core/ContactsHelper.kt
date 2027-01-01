package com.example.core

import android.content.Context
import android.provider.ContactsContract
import com.example.domain.DeviceContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class ContactSearchResult(
    val confidentMatches: List<DeviceContact>,
    val suggestions: List<DeviceContact>
)

object ContactsHelper {

    suspend fun loadContacts(context: Context): List<DeviceContact> = withContext(Dispatchers.IO) {
        val result = mutableListOf<DeviceContact>()
        val seenKeys = HashSet<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    val number = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                    if (name.isEmpty() || number.isEmpty()) continue

                    val normalized = normalizePhone(number)
                    val dedupeKey = "${name.lowercase(Locale.ROOT)}|$normalized"
                    if (seenKeys.add(dedupeKey)) {
                        result.add(
                            DeviceContact(
                                id = "${id}_$normalized",
                                name = name,
                                phoneNumber = number,
                                normalizedNumber = normalized
                            )
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        result
    }

    fun normalizePhone(number: String): String {
        return number.filter { it.isDigit() || it == '+' }
    }

    fun normalizeForWhatsApp(number: String): String {
        val digitsOnly = number.filter { it.isDigit() }
        return when {
            digitsOnly.startsWith("00") -> digitsOnly.drop(2)
            digitsOnly.startsWith("0") && digitsOnly.length == 11 -> "92${digitsOnly.drop(1)}"
            digitsOnly.startsWith("3") && digitsOnly.length == 10 -> "92$digitsOnly"
            else -> digitsOnly
        }
    }

    /**
     * Multi-signal Roman Urdu / English contact matcher:
     * Handles exact, starts-with, contains, joined vs split words ("aminjan" vs "Amin Jan"),
     * Roman Urdu phonetic equivalents ("aminjan" vs "Ameen Jan"), token overlap, and edit distance.
     *
     * Returns confidentMatches (score >= 70) when clear, or closest suggestions (score >= 38)
     * so the UI can ask "Kya aap ka matlab ye hai?" with big tappable buttons.
     */
    fun searchContacts(
        contacts: List<DeviceContact>,
        query: String,
        maxResults: Int = 5
    ): ContactSearchResult {
        val cleanQuery = normalizeText(query)
        if (cleanQuery.isEmpty()) return ContactSearchResult(emptyList(), emptyList())

        val queryCompact = cleanQuery.replace(" ", "")
        val queryPhonetic = phoneticKey(queryCompact)
        val queryTokens = cleanQuery.split(" ").filter { it.isNotBlank() }
        val queryDigits = query.filter { it.isDigit() }

        val scored = contacts.mapNotNull { contact ->
            val score = scoreContact(contact, cleanQuery, queryCompact, queryPhonetic, queryTokens, queryDigits)
            if (score >= 38) contact to score else null
        }.sortedWith(compareByDescending<Pair<DeviceContact, Int>> { it.second }.thenBy { it.first.name })

        val confident = scored.filter { it.second >= 70 }.take(maxResults).map { it.first }
        val suggestions = scored.take(4).map { it.first }

        return if (confident.isNotEmpty()) {
            ContactSearchResult(confidentMatches = confident, suggestions = emptyList())
        } else {
            ContactSearchResult(confidentMatches = emptyList(), suggestions = suggestions)
        }
    }

    fun fuzzyMatch(contacts: List<DeviceContact>, query: String, maxResults: Int = 5): List<DeviceContact> {
        val result = searchContacts(contacts, query, maxResults)
        return result.confidentMatches.ifEmpty { result.suggestions }
    }

    private fun scoreContact(
        contact: DeviceContact,
        query: String,
        queryCompact: String,
        queryPhonetic: String,
        queryTokens: List<String>,
        queryDigits: String
    ): Int {
        val nameNorm = normalizeText(contact.name)
        if (nameNorm.isEmpty()) return 0

        val nameCompact = nameNorm.replace(" ", "")
        val namePhonetic = phoneticKey(nameCompact)
        val nameTokens = nameNorm.split(" ").filter { it.isNotBlank() }
        val nameTokenPhonetics = nameTokens.map { phoneticKey(it) }

        // Direct exact/prefix/compact/phonetic tiers
        var bestScore = when {
            nameNorm == query -> 100
            nameCompact == queryCompact -> 96
            nameNorm.startsWith(query) || nameCompact.startsWith(queryCompact) -> 93
            queryPhonetic.length >= 3 && namePhonetic == queryPhonetic -> 92
            nameTokens.any { it == query } -> 88
            queryPhonetic.length >= 3 && namePhonetic.startsWith(queryPhonetic) -> 85
            nameTokens.any { it.startsWith(query) } -> 82
            queryPhonetic.length >= 3 && nameTokenPhonetics.any { it == queryPhonetic } -> 81
            nameNorm.contains(query) || nameCompact.contains(queryCompact) -> 76
            queryPhonetic.length >= 4 && namePhonetic.contains(queryPhonetic) -> 74
            queryDigits.length >= 4 && contact.normalizedNumber.contains(queryDigits) -> 70
            else -> 0
        }

        // Token overlap bonus (handles reversed/partial names like "Jan Amin" vs "Amin Jan")
        if (bestScore < 80 && queryTokens.size > 1) {
            val matchedTokens = queryTokens.count { qt ->
                val qtPh = phoneticKey(qt)
                nameTokens.any { nt ->
                    nt.startsWith(qt) || (qtPh.length >= 3 && phoneticKey(nt) == qtPh)
                }
            }
            if (matchedTokens == queryTokens.size) {
                bestScore = max(bestScore, 84)
            } else if (matchedTokens > 0) {
                bestScore = max(bestScore, 52 + matchedTokens * 10)
            }
        }

        // Edit distance & similarity ratio across full, compact, phonetic, and individual words
        val compactSim = similarityScore(queryCompact, nameCompact)
        val phoneticSim = if (queryPhonetic.length >= 3 && namePhonetic.length >= 3) {
            similarityScore(queryPhonetic, namePhonetic)
        } else 0
        val tokenSim = max(
            nameTokens.maxOfOrNull { similarityScore(queryCompact, it) } ?: 0,
            nameTokenPhonetics.maxOfOrNull {
                if (queryPhonetic.length >= 3) similarityScore(queryPhonetic, it) else 0
            } ?: 0
        )

        val simBest = maxOf(compactSim, phoneticSim, tokenSim)
        val mappedSimScore = when {
            simBest >= 88 -> 82
            simBest >= 76 -> 72
            simBest >= 62 -> 56
            simBest >= 50 -> 44
            else -> 0
        }
        return max(bestScore, mappedSimScore)
    }

    private fun normalizeText(raw: String): String {
        return raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Lightweight Roman Urdu phonetic normalizer so "aminjan" matches "Ameen Jan", "AminJaan", etc.
     */
    fun phoneticKey(input: String): String {
        if (input.isEmpty()) return ""
        var s = input.lowercase(Locale.ROOT)
            .replace("ee", "i")
            .replace("ea", "i")
            .replace("ie", "i")
            .replace("oo", "u")
            .replace("ou", "u")
            .replace("aa", "a")
            .replace("ae", "e")
            .replace("ph", "f")
            .replace("kh", "k")
            .replace("gh", "g")
            .replace("zh", "z")
            .replace("th", "t")
            .replace("dh", "d")
            .replace("q", "k")
            .replace("w", "v")
            .replace("z", "z")
            .replace(Regex("[^a-z0-9]"), "")

        // Collapse repeated adjacent letters ("ammeen" -> "amen", "jaan" -> "jan")
        val collapsed = StringBuilder(s.length)
        var last = '\u0000'
        for (ch in s) {
            if (ch != last) {
                collapsed.append(ch)
                last = ch
            }
        }
        return collapsed.toString()
    }

    private fun similarityScore(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        val dist = levenshtein(a, b)
        val maxLen = max(a.length, b.length)
        return (((maxLen - dist).toFloat() / maxLen.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }
}
