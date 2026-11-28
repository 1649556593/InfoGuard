package com.infoguard.app.core.reminder

import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.data.db.LocationEntity
import com.infoguard.app.core.model.ReminderType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object ReminderPlanner {

    data class Plan(
        val type: ReminderType,
        val title: String,
        val note: String,
        val triggerAt: Long
    )

    fun plan(
        document: DocumentEntity,
        fields: List<FieldEntity>,
        location: LocationEntity?
    ): List<Plan> {
        val locationText = listOfNotNull(location?.room, location?.container, location?.detail)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { "未记录" }
        val now = System.currentTimeMillis()
        val plans = mutableListOf<Plan>()

        fun dateValue(key: String): LocalDate? =
            fields.firstOrNull { it.key == key }?.value
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        fun add(type: ReminderType, key: String, daysBefore: Long, reason: String) {
            val date = dateValue(key) ?: return
            val trigger = date.minusDays(daysBefore)
                .atTime(LocalTime.of(9, 0))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            if (trigger <= now) return
            plans += Plan(
                type = type,
                title = "${document.title}：$reason",
                note = "${date} · $reason｜原件位置：$locationText",
                triggerAt = trigger
            )
        }

        add(ReminderType.TIME, "endDate", 30, "到期前 30 天")
        add(ReminderType.TIME, "deadline", 1, "截止前 1 天")
        add(ReminderType.TIME, "validTo", 30, "证件到期前 30 天")
        add(ReminderType.TIME, "examDate", 1, "考试前 1 天")
        add(ReminderType.RIGHT, "warrantyEnd", 30, "保修到期前 30 天")
        add(ReminderType.TIME, "expiryDate", 30, "证件到期前 30 天")
        return plans
    }
}
