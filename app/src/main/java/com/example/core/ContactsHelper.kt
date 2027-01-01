package com.example.core

import android.content.Context
import android.provider.ContactsContract
import com.example.domain.DeviceContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.min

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

    fun fuzzyMatch(contacts: List<DeviceContact>, query: String, maxResults: Int = 5): List<DeviceContact> {
        val cleanQuery = query.trim().lowercase(Locale.ROOT)
        if (cleanQuery.isEmpty()) return emptyList()

        val scored = contacts.mapNotNull { contact ->
            val nameLower = contact.name.lowercase(Locale.ROOT)
            val tokens = nameLower.split(Regex("\\s+")).filter { it.isNotBlank() }

            val score = when {
                nameLower == cleanQuery -> 100
                nameLower.startsWith(cleanQuery) -> 92
                tokens.any { it == cleanQuery } -> 88
                tokens.any { it.startsWith(cleanQuery) } -> 80
                nameLower.contains(cleanQuery) -> 72
                contact.normalizedNumber.contains(cleanQuery.filter { it.isDigit() }.ifEmpty { "___" }) -> 70
                else -> {
                    val bestWordDist = tokens.minOfOrNull { token -> levenshtein(token, cleanQuery) } ?: 99
                    val fullDist = levenshtein(nameLower, cleanQuery)
                    val best = min(bestWordDist, fullDist)
                    val maxAllowed = when {
                        cleanQuery.length <= 3 -> 1
                        cleanQuery.length <= 6 -> 2
                        else -> 3
                    }
                    if (best <= maxAllowed) 65 - (best * 12) else 0
                }
            }

            if (score > 0) contact to score else null
        }

        return scored
            .sortedWith(compareByDescending<Pair<DeviceContact, Int>> { it.second }.thenBy { it.first.name })
            .take(maxResults)
            .map { it.first }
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
