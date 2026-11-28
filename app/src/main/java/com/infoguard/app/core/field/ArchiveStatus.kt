package com.infoguard.app.core.field

import com.infoguard.app.core.model.ArchiveCategories
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ExpiryState { ACTIVE, EXPIRING, EXPIRED, UNKNOWN }

data class ArchiveStatus(
    val state: ExpiryState,
    val daysRemaining: Long?,
    val date: LocalDate?,
    val label: String
)

object ArchiveStatusCalculator {

    fun compute(
        category: String?,
        fields: Map<String, String>,
        today: LocalDate = LocalDate.now()
    ): ArchiveStatus {
        val key = dateKey(category) ?: return unknown()
        val raw = fields[key]?.takeIf { it.isNotBlank() } ?: return unknown()
        val normalized = FieldNormalizer.normalize(FieldType.DATE, raw)
        if (normalized.error != null) return unknown()
        val date = runCatching { LocalDate.parse(normalized.value) }.getOrNull()
            ?: return unknown()

        val days = ChronoUnit.DAYS.between(today, date)
        val window = when (category) {
            ArchiveCategories.NOTICE -> 3L
            ArchiveCategories.STUDY -> 7L
            else -> 30L
        }
        return when {
            days < 0 -> ArchiveStatus(
                state = ExpiryState.EXPIRED,
                daysRemaining = days,
                date = date,
                label = "已过期 ${-days} 天"
            )

            days == 0L -> ArchiveStatus(
                state = ExpiryState.EXPIRING,
                daysRemaining = 0,
                date = date,
                label = "今天到期"
            )

            days <= window -> ArchiveStatus(
                state = ExpiryState.EXPIRING,
                daysRemaining = days,
                date = date,
                label = "还有 $days 天到期"
            )

            else -> ArchiveStatus(
                state = ExpiryState.ACTIVE,
                daysRemaining = days,
                date = date,
                label = "还有 $days 天"
            )
        }
    }

    fun dateKey(category: String?): String? = when (category) {
        ArchiveCategories.CONTRACT -> "endDate"
        ArchiveCategories.DEVICE -> "warrantyEnd"
        ArchiveCategories.RIGHTS -> "endDate"
        ArchiveCategories.NOTICE -> "deadline"
        ArchiveCategories.ID -> "validTo"
        ArchiveCategories.STUDY -> "examDate"
        ArchiveCategories.OTHER -> "date"
        ArchiveCategories.FINANCE -> "date"
        else -> null
    }

    private fun unknown() = ArchiveStatus(
        state = ExpiryState.UNKNOWN,
        daysRemaining = null,
        date = null,
        label = "未记录日期"
    )
}
