package com.infoguard.app.feature.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.infoguard.app.core.data.RepositoryProvider
import com.infoguard.app.core.data.db.DocumentEntity
import com.infoguard.app.core.data.db.LocationEntity
import com.infoguard.app.core.field.ArchivePresenter
import com.infoguard.app.core.field.ArchiveStatus
import com.infoguard.app.core.field.ArchiveStatusCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DocumentItem(
    val document: DocumentEntity,
    val location: LocationEntity?,
    val status: ArchiveStatus,
    val headline: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RepositoryProvider.documentRepository(application)
    private val migrations = application.getSharedPreferences("infoguard_migrations", 0)
    private val query = MutableStateFlow("")

    init {
        viewModelScope.launch {
            if (!migrations.getBoolean("category_reclassify_v1", false)) {
                repository.reclassifyAll()
                migrations.edit().putBoolean("category_reclassify_v1", true).apply()
            } else {
                repository.reclassifyUncategorized()
            }
        }
    }

    private val documents = query.flatMapLatest { keyword ->
        if (keyword.isBlank()) {
            repository.observeDocuments()
        } else {
            repository.search(keyword)
        }
    }

    val items: StateFlow<List<DocumentItem>> = combine(
        documents,
        repository.observeLocations(),
        repository.observeFields()
    ) { documents, locations, fields ->
        val locationsById = locations.associateBy { it.id }
        val fieldsByDocument = fields.groupBy { it.documentId }
        documents.map { document ->
            val documentFields = fieldsByDocument[document.id].orEmpty()
            val location = document.locationId?.let { locationsById[it] }
            val presentation = ArchivePresenter.present(
                document = document,
                fields = documentFields,
                location = location,
                actions = emptyList()
            )
            DocumentItem(
                document = document,
                location = location,
                status = presentation.status,
                headline = presentation.headline
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun setQuery(value: String) {
        query.value = value
    }
}
