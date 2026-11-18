package com.jianzhang.app

import com.jianzhang.core.data.LedgerRepository
import com.jianzhang.core.data.ReminderRules
import com.jianzhang.core.model.AppSettings
import com.jianzhang.core.model.ReminderItem
import java.time.LocalTime

object ReminderEngine {
    suspend fun build(repository: LedgerRepository, settings: AppSettings): List<ReminderItem> =
        ReminderRules.build(repository, settings)

    fun parseTime(hour: Int, minute: Int): LocalTime =
        ReminderRules.parseTime(hour, minute)
}
