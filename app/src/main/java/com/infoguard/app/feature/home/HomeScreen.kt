package com.infoguard.app.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.infoguard.app.BuildConfig
import com.infoguard.app.core.field.ExpiryState
import com.infoguard.app.core.model.ArchiveCategories
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

@Composable
fun HomeScreen(
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: HomeViewModel = viewModel()
    val documentItems by viewModel.items.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var searchText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("全部") }

    LaunchedEffect(documentItems.size) {
        listState.scrollToItem(0)
    }

    val filtered = remember(documentItems, selectedCategory) {
        if (selectedCategory == "全部") {
            documentItems
        } else {
            documentItems.filter { it.document.category == selectedCategory }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text("重要信息档案", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = searchText,
            onValueChange = {
                searchText = it
                viewModel.setQuery(it)
            },
            label = { Text("搜索：合同放哪、书房、押金…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (BuildConfig.DEBUG) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                items(listOf("合同放哪", "软创", "学习", "发票", "身份证", "书房", "设备")) { preset ->
                    TextButton(
                        onClick = {
                            searchText = preset
                            viewModel.setQuery(preset)
                        }
                    ) {
                        Text("搜：$preset")
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "共 ${filtered.size} 份",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            item {
                TextButton(onClick = { selectedCategory = "全部" }) {
                    Text(if (selectedCategory == "全部") "✓ 全部" else "全部")
                }
            }
            items(ArchiveCategories.all) { category ->
                val count = documentItems.count { it.document.category == category }
                TextButton(onClick = { selectedCategory = category }) {
                    val prefix = if (selectedCategory == category) "✓ " else ""
                    val suffix = if (count > 0) " ($count)" else ""
                    Text("$prefix$category$suffix")
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Text(
                when {
                    searchText.isNotBlank() -> "没有找到“$searchText”。试试“合同放哪”“书房”“押金”。"
                    documentItems.isEmpty() -> "还没有档案。去“采集”拍照或导入。"
                    else -> "这个分类下还没有档案。"
                },
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.document.id }) { item ->
                    DocumentCard(item = item, onClick = { onOpen(item.document.id) })
                }
            }
        }
    }
}

@Composable
private fun DocumentCard(item: DocumentItem, onClick: () -> Unit) {
    val document = item.document
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(document.title, style = MaterialTheme.typography.titleMedium)
            if (item.headline.isNotBlank() && item.headline != document.title) {
                Text(
                    item.headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                "${document.category ?: "未分类"} · ${document.docType.name} · ${formatTime(document.updatedAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.status.state == ExpiryState.EXPIRING || item.status.state == ExpiryState.EXPIRED) {
                Text(
                    item.status.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.status.state == ExpiryState.EXPIRED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            item.location?.let { location ->
                val detail = location.detail?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                Text(
                    "存放：${location.room} · ${location.container}$detail",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(timeFormatter)
