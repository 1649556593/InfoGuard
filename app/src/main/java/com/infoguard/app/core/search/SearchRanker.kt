package com.infoguard.app.core.search

import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.FieldEntity
import com.infoguard.app.core.data.db.LocationEntity

data class SearchEntry(
    val document: DocumentEntity,
    val fields: List<FieldEntity>,
    val location: LocationEntity?
)

object SearchRanker {

    fun rank(entries: List<SearchEntry>, rawQuery: String): List<DocumentEntity> {
        val terms = QueryNormalizer.expand(rawQuery)
        return entries
            .map { entry -> entry to score(entry, terms) }
            .filter { it.second > 0 }
            .sortedWith(
                compareByDescending<Pair<SearchEntry, Int>> { it.second }
                    .thenByDescending { it.first.document.updatedAt }
            )
            .map { it.first.document }
    }

    fun score(entry: SearchEntry, terms: List<String>): Int {
        val title = entry.document.title
        val ocr = entry.document.ocrText.orEmpty()
        val fieldText = entry.fields.joinToString(" ") { "${it.label} ${it.value}" }
        val locationText = listOfNotNull(
            entry.location?.room,
            entry.location?.container,
            entry.location?.detail
        ).joinToString(" ")
        val category = entry.document.category.orEmpty()

        var score = 0
        for (term in terms) {
            if (term.isBlank()) continue
            if (title.contains(term)) {
                score += 100
            } else if (term.length >= 2 && QueryNormalizer.isSubsequence(term, title)) {
                score += 40
            }
            if (fieldText.contains(term)) score += 50
            if (locationText.contains(term)) score += 50
            if (category.contains(term)) score += 30
            if (ocr.contains(term)) score += 20
        }
        return score
    }
}
