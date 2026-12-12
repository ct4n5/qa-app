package com.ct4n5.ccqa

import android.content.Context
import org.json.JSONObject

data class QaItem(
    val q: String,
    val a: String,
    val tags: List<String>,
    val categoryId: String,
    val categoryTitle: String,
)

data class Category(
    val id: String,
    val title: String,
    val summary: String,
    val items: List<QaItem>,
)

data class QaBook(
    val version: String,
    val source: String,
    val categories: List<Category>,
) {
    val allItems: List<QaItem> get() = categories.flatMap { it.items }

    /** 質問・回答・タグを対象にした単純な部分一致検索（スペース区切りはAND） */
    fun search(query: String): List<QaItem> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return allItems.filter { item ->
            val hay = (item.q + "\n" + item.a + "\n" + item.tags.joinToString(" ")).lowercase()
            words.all { hay.contains(it) }
        }
    }
}

object QaRepository {
    fun load(context: Context, fileName: String = "qa.json"): QaBook {
        val text = context.assets.open(fileName).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(text)
        val cats = root.getJSONArray("categories")
        val categories = (0 until cats.length()).map { i ->
            val c = cats.getJSONObject(i)
            val id = c.getString("id")
            val title = c.getString("title")
            val arr = c.getJSONArray("items")
            val items = (0 until arr.length()).map { j ->
                val o = arr.getJSONObject(j)
                val tagsArr = o.optJSONArray("tags")
                val tags = if (tagsArr == null) emptyList()
                else (0 until tagsArr.length()).map { tagsArr.getString(it) }
                QaItem(o.getString("q"), o.getString("a"), tags, id, title)
            }
            Category(id, title, c.optString("summary"), items)
        }
        return QaBook(root.optString("version"), root.optString("source"), categories)
    }
}
