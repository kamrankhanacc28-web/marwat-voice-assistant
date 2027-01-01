package com.example.data.local

import com.example.domain.ActionCategory
import kotlinx.coroutines.flow.Flow

class HistoryRepository(
    private val historyDao: CommandHistoryDao,
    private val reminderDao: ReminderDao
) {
    val history: Flow<List<CommandHistoryEntity>> = historyDao.getAllHistory()
    val reminders: Flow<List<ReminderEntity>> = reminderDao.getAllReminders()

    suspend fun logCommand(command: String, reply: String, category: ActionCategory) {
        if (command.isBlank()) return
        historyDao.insertHistory(
            CommandHistoryEntity(
                commandText = command.trim(),
                replyText = reply.trim(),
                category = category.name
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun saveReminder(label: String, hour24: Int, minute: Int, isTomorrow: Boolean) {
        reminderDao.insertReminder(
            ReminderEntity(
                label = label.ifBlank { "Marwat Alarm" },
                hour24 = hour24,
                minute = minute,
                isTomorrow = isTomorrow
            )
        )
    }

    suspend fun deleteReminder(id: Long) {
        reminderDao.deleteById(id)
    }
}
