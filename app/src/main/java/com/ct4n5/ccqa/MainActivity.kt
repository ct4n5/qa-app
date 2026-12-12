package com.ct4n5.ccqa

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val local = QaRepository.loadLocal(this)
        setContent {
            AppTheme {
                var book by remember { mutableStateOf(local) }
                val ctx = LocalContext.current.applicationContext
                // 起動時に一度だけ GitHub の最新版を確認する。取れなければ手元の版のまま
                LaunchedEffect(Unit) {
                    withContext(Dispatchers.IO) { QaRepository.fetchRemote(ctx, book) }?.let { book = it }
                }
                App(book)
            }
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = Color(0xFFE08A6C))
        else -> lightColorScheme(primary = Color(0xFFC96442))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(book: QaBook) {
    // 画面状態：null = ホーム、それ以外 = カテゴリID
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val category = book.categories.firstOrNull { it.id == categoryId }

    BackHandler(enabled = category != null || query.isNotEmpty()) {
        if (category != null) categoryId = null else query = ""
    }

    val onTag: (String) -> Unit = { tag -> categoryId = null; query = tag }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(category?.title ?: "Claude Code Q&A") },
                navigationIcon = {
                    if (category != null) {
                        IconButton(onClick = { categoryId = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                        }
                    }
                },
            )
        },
    ) { pad ->
        if (category != null) {
            QaList(category.items, PaddingValues(top = pad.calculateTopPadding()), showCategory = false, onTag = onTag)
        } else {
            Column(Modifier.padding(top = pad.calculateTopPadding()).fillMaxSize()) {
                SearchBox(query) { query = it }
                if (query.isBlank()) {
                    CategoryList(book, onOpen = { categoryId = it })
                } else {
                    val hits = remember(query) { book.search(query) }
                    if (hits.isEmpty()) {
                        Text(
                            "「$query」に該当するQ&Aはありません",
                            Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        QaList(hits, PaddingValues(0.dp), showCategory = true, onTag = onTag)
                    }
                }
            }
        }
    }
}

@Composable
fun SearchBox(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        singleLine = true,
        placeholder = { Text("キーワードで探す（例：フック）") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "クリア")
                }
            }
        },
    )
}

@Composable
fun CategoryList(book: QaBook, onOpen: (String) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(book.categories, key = { it.id }) { c ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(c.id) }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            c.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${c.items.size}問",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        item {
            Text(
                "データ：${book.updated} 更新（${book.origin.label}）\n" +
                    "公式ドキュメントの要約です。確認日から${QaRepository.STALE_DAYS}日を過ぎた項目は「要再確認」と表示します。\n" +
                    book.source,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
            )
        }
    }
}

@Composable
fun QaList(items: List<QaItem>, padding: PaddingValues, showCategory: Boolean, onTag: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.categoryId + it.q }) { item ->
            QaCard(item, showCategory, onTag)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QaCard(item: QaItem, showCategory: Boolean, onTag: (String) -> Unit) {
    var open by rememberSaveable(item.q) { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize().clickable { open = !open },
        colors = CardDefaults.cardColors(
            containerColor = if (open) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (showCategory) {
                Text(
                    item.categoryTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(2.dp))
            }
            Row(verticalAlignment = Alignment.Top) {
                Text("Q. ", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(item.q, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Icon(
                    if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (open) "閉じる" else "開く",
                )
            }
            if (open) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Text("A. ", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                    Text(item.a, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                SourceLine(item)
                if (item.tags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.tags.forEach { t ->
                            AssistChip(onClick = { onTag(t) }, label = { Text("#$t") })
                        }
                    }
                }
            }
        }
    }
}

/** 確認日と出典。古い項目は色を変えて目立たせる */
@Composable
fun SourceLine(item: QaItem) {
    val stale = item.isStale()
    val uri = LocalUriHandler.current
    val dateText = if (item.checked.isEmpty()) "確認日：不明" else "確認日：${item.checked}"
    Column {
        Text(
            if (stale) "$dateText（要再確認）" else dateText,
            style = MaterialTheme.typography.labelSmall,
            color = if (stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (stale) FontWeight.Bold else FontWeight.Normal,
        )
        if (item.source.isNotEmpty()) {
            Text(
                "出典：${item.source}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable { runCatching { uri.openUri(item.source) } },
            )
        }
    }
}
