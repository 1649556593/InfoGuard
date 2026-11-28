package com.infoguard.app.core.action

import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.data.db.LocationEntity
import com.infoguard.app.core.model.ArchiveCategories
import com.infoguard.app.core.model.ReminderType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class ActionSuggestion(
    val key: String,
    val type: ReminderType,
    val title: String,
    val reason: String,
    val triggerAt: Long,
    val confidence: Float
)

object ActionSuggestionEngine {

    fun suggest(
        document: DocumentEntity,
        fields: List<FieldEntity>,
        location: LocationEntity?
    ): List<ActionSuggestion> {
        val values = fields.associate { it.key to it.value }
        val locationText = listOfNotNull(location?.room, location?.container, location?.detail)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { "未记录" }
        val now = System.currentTimeMillis()
        val result = linkedMapOf<String, ActionSuggestion>()

        fun date(key: String): LocalDate? =
            values[key]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        fun add(
            key: String,
            type: ReminderType,
            date: LocalDate?,
            days: Long,
            after: Boolean,
            label: String,
            reason: String,
            confidence: Float
        ) {
            date ?: return
            val target = if (after) date.plusDays(days) else date.minusDays(days)
            val trigger = target.atTime(LocalTime.of(9, 0))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            if (trigger <= now) return
            result[key] = ActionSuggestion(
                key = key,
                type = type,
                title = "${document.title}：$label",
                reason = "$date · $reason｜原件位置：$locationText",
                triggerAt = trigger,
                confidence = confidence
            )
        }

        when (document.category ?: ArchiveCategories.OTHER) {
            ArchiveCategories.CONTRACT -> add(
                "contract_expiry",
                ReminderType.TIME,
                date("endDate"),
                30,
                after = false,
                label = "合同到期前 30 天",
                reason = "确认是否续租、搬离或重新签约",
                confidence = 0.92f
            )

            ArchiveCategories.DEVICE -> {
                add(
                    "device_unbox",
                    ReminderType.ACTION,
                    date("purchaseDate"),
                    7,
                    after = true,
                    label = "开箱录像与验机（购买后 7 天）",
                    reason = "新设备开箱录像、检查外观和序列号",
                    confidence = 0.86f
                )
                add(
                    "device_warranty",
                    ReminderType.RIGHT,
                    date("warrantyEnd"),
                    30,
                    after = false,
                    label = "保修到期前 30 天",
                    reason = "检查保修范围，考虑延保或送修",
                    confidence = 0.9f
                )
            }

            ArchiveCategories.RIGHTS -> add(
                "rights_expiry",
                ReminderType.RIGHT,
                date("endDate"),
                7,
                after = false,
                label = "权益截止前 7 天",
                reason = "确认退换货、价保或售后是否需要使用",
                confidence = 0.88f
            )

            ArchiveCategories.NOTICE -> add(
                "notice_deadline",
                ReminderType.ACTION,
                date("deadline"),
                1,
                after = false,
                label = "材料提交截止前 1 天",
                reason = "检查报名/提交材料是否齐全",
                confidence = 0.9f
            )

            ArchiveCategories.ID -> add(
                "id_expiry",
                ReminderType.TIME,
                date("validTo"),
                30,
                after = false,
                label = "证件到期前 30 天",
                reason = "准备换证材料",
                confidence = 0.9f
            )

            ArchiveCategories.STUDY -> add(
                "study_exam",
                ReminderType.ACTION,
                date("examDate"),
                1,
                after = false,
                label = "考试前 1 天",
                reason = "复习重点、准备证件和考场用品",
                confidence = 0.82f
            )

            ArchiveCategories.OTHER -> add(
                "other_date",
                ReminderType.TIME,
                date("date"),
                1,
                after = false,
                label = "事项前 1 天",
                reason = "确认时间、地点和需要带的东西",
                confidence = 0.7f
            )
        }

        return result.values.toList()
    }
}
