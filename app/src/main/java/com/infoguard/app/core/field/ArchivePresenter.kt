package com.infoguard.app.core.field

import com.infoguard.app.core.action.ActionSuggestion
import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.data.db.LocationEntity
import com.infoguard.app.core.model.ArchiveCategories
import com.infoguard.app.core.model.CategoryTemplates
import java.time.LocalDate

enum class FieldGroup { TIME, MONEY, PARTY, IDENTIFIER, TERM, META }

enum class EventState { DONE, UPCOMING, OVERDUE, UNKNOWN }

data class KeyFact(
    val label: String,
    val display: String,
    val priority: Int
)

data class TimelineEvent(
    val label: String,
    val date: LocalDate?,
    val state: EventState
)

data class FieldSection(
    val title: String,
    val fields: List<KeyFact>
)

data class ArchivePresentation(
    val headline: String,
    val status: ArchiveStatus,
    val keyFacts: List<KeyFact>,
    val actions: List<ActionSuggestion>,
    val timeline: List<TimelineEvent>,
    val sections: List<FieldSection>,
    val collapsedFieldCount: Int
)

object ArchivePresenter {

    private val emptyValues = setOf("未填写", "未知", "无", "null", "-", "未识别")

    private fun usable(raw: String?): Boolean =
        !raw.isNullOrBlank() && raw.trim() !in emptyValues

    fun present(
        document: DocumentEntity,
        fields: List<FieldEntity>,
        location: LocationEntity?,
        actions: List<ActionSuggestion>,
        today: LocalDate = LocalDate.now()
    ): ArchivePresentation {
        val category = document.category ?: ArchiveCategories.OTHER
        val values = fields.associate { it.key to (it.normalizedValue ?: it.value) }
        val specs = CategoryTemplates.fields(category).associateBy { it.key }
        val status = ArchiveStatusCalculator.compute(category, values, today)

        val facts = fields.mapNotNull { field ->
            val spec = specs[field.key] ?: return@mapNotNull null
            if (!usable(field.normalizedValue ?: field.value)) return@mapNotNull null
            val display = displayFor(spec, field.normalizedValue ?: field.value)
            if (display.isBlank()) return@mapNotNull null
            KeyFact(spec.label, display, spec.priority) to spec
        }.sortedWith(compareBy({ it.first.priority }, { it.second.key }))

        val keyFacts = facts.take(5).map { it.first }
        val sections = facts
            .groupBy { it.second.group }
            .toSortedMap(compareBy { groupOrder(it) })
            .map { (group, list) ->
                FieldSection(groupLabel(group), list.map { it.first })
            }

        val headline = headlineFor(document, values, specs, status)
        val timeline = timelineFor(category, values, today)

        return ArchivePresentation(
            headline = headline,
            status = status,
            keyFacts = keyFacts,
            actions = actions,
            timeline = timeline,
            sections = sections,
            collapsedFieldCount = fields.size
        )
    }

    private fun headlineFor(
        document: DocumentEntity,
        values: Map<String, String>,
        specs: Map<String, CategoryTemplates.FieldDef>,
        status: ArchiveStatus
    ): String {
        fun display(key: String): String? {
            val raw = values[key]?.takeIf { usable(it) } ?: return null
            val spec = specs[key]
            val display = if (spec != null) displayFor(spec, raw) else raw
            return display.takeIf { it.isNotBlank() }
        }

        val parts = when (document.category ?: ArchiveCategories.OTHER) {
            ArchiveCategories.CONTRACT -> listOfNotNull(
                display("rentAmount")?.let { "房租 $it/月" },
                display("endDate")?.let { "$it 到期" }
            )

            ArchiveCategories.DEVICE -> listOfNotNull(
                display("deviceName"),
                display("warrantyEnd")?.let { "保修至 $it" }
            )

            ArchiveCategories.NOTICE -> listOfNotNull(
                display("issuer"),
                display("deadline")?.let { "$it 截止" }
            )

            ArchiveCategories.ID -> listOfNotNull(
                display("idType"),
                display("validTo")?.let { "$it 到期" }
            )

            ArchiveCategories.FINANCE -> listOfNotNull(
                display("purpose"),
                display("amount"),
                display("date")
            )

            ArchiveCategories.STUDY -> listOfNotNull(
                display("courseName"),
                display("examDate")?.let { "$it 考试" }
            )

            else -> listOfNotNull(
                display("subject"),
                display("date")
            )
        }

        if (parts.isNotEmpty()) return parts.joinToString(" · ")
        if (document.title.isNotBlank()) return document.title
        return status.label
    }

    private fun timelineFor(
        category: String,
        values: Map<String, String>,
        today: LocalDate
    ): List<TimelineEvent> {
        fun date(key: String): LocalDate? =
            values[key]?.let { FieldNormalizer.normalize(FieldType.DATE, it).value }
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        fun event(label: String, date: LocalDate?, deadline: Boolean): TimelineEvent {
            val state = when {
                date == null -> EventState.UNKNOWN
                date.isBefore(today) && deadline -> EventState.OVERDUE
                date.isAfter(today) -> EventState.UPCOMING
                else -> EventState.DONE
            }
            return TimelineEvent(label, date, state)
        }

        return when (category) {
            ArchiveCategories.CONTRACT -> listOf(
                event("签约", date("startDate"), false),
                event("到期", date("endDate"), true)
            )

            ArchiveCategories.DEVICE -> listOf(
                event("购买", date("purchaseDate"), false),
                event("保修到期", date("warrantyEnd"), true)
            )

            ArchiveCategories.NOTICE -> listOf(
                event("发布", date("noticeDate"), false),
                event("截止", date("deadline"), true)
            )

            ArchiveCategories.ID -> listOf(
                event("签发", date("validFrom"), false),
                event("到期", date("validTo"), true)
            )

            ArchiveCategories.STUDY -> listOf(
                event("考试", date("examDate"), true)
            )

            ArchiveCategories.FINANCE, ArchiveCategories.OTHER -> listOf(
                event("事项", date("date"), false)
            )

            else -> emptyList()
        }.filter { it.date != null }
    }

    private fun displayFor(spec: CategoryTemplates.FieldDef, raw: String): String {
        val normalized = when (spec.type) {
            FieldType.ENUM -> FieldNormalizer.normalizeEnum(raw, spec.options)
            else -> FieldNormalizer.normalize(spec.type, raw)
        }
        return if (normalized.error != null) raw else normalized.display
    }

    private fun groupOrder(group: FieldGroup): Int = when (group) {
        FieldGroup.TIME -> 0
        FieldGroup.MONEY -> 1
        FieldGroup.PARTY -> 2
        FieldGroup.IDENTIFIER -> 3
        FieldGroup.TERM -> 4
        FieldGroup.META -> 5
    }

    private fun groupLabel(group: FieldGroup): String = when (group) {
        FieldGroup.TIME -> "时间"
        FieldGroup.MONEY -> "金额"
        FieldGroup.PARTY -> "主体"
        FieldGroup.IDENTIFIER -> "凭证/编号"
        FieldGroup.TERM -> "条款"
        FieldGroup.META -> "其他"
    }
}
