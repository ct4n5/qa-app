package com.ct4n5.ccqa

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

data class QaItem(
    val q: String,
    val a: String,
    val tags: List<String>,
    val categoryId: String,
    val categoryTitle: String,
    /** 最後に内容を確認した日（YYYY-MM-DD）。空なら不明 */
    val checked: String,
    /** 根拠にした公式ドキュメントのURL */
    val source: String,
) {
    /** 確認日からの経過日数。不明なら null */
    fun ageDays(today: LocalDate = LocalDate.now()): Long? = try {
        ChronoUnit.DAYS.between(LocalDate.parse(checked), today)
    } catch (e: DateTimeParseException) {
        null
    }

    /** 確認から一定期間たった（または確認日が不明な）項目 */
    fun isStale(today: LocalDate = LocalDate.now()): Boolean =
        (ageDays(today) ?: Long.MAX_VALUE) > QaRepository.STALE_DAYS
}

data class Category(
    val id: String,
    val title: String,
    val summary: String,
    val items: List<QaItem>,
)

/** データの出どころ。画面下に表示する */
enum class DataOrigin(val label: String) {
    BUNDLED("アプリ同梱版"),
    CACHE("前回GitHubから取得した版"),
    REMOTE("GitHubから取得した最新版"),
}

data class QaBook(
    val schema: Int,
    /** データ全体の更新日（YYYY-MM-DD）。新旧の比較に使う */
    val updated: String,
    val source: String,
    val categories: List<Category>,
    val origin: DataOrigin = DataOrigin.BUNDLED,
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
    /** 取得先。リポジトリの同梱JSONと同じファイルを読むので、更新はこの1か所で済む */
    const val REMOTE_URL =
        "https://raw.githubusercontent.com/ct4n5/qa-app/main/app/src/main/assets/qa.json"

    /** このアプリが読める JSON の形式。これより新しい形式は無視して手元の版を使う */
    const val SUPPORTED_SCHEMA = 2

    /** 確認日からこの日数を過ぎた項目は「要再確認」として表示する */
    const val STALE_DAYS = 90L

    private const val ASSET_NAME = "qa.json"
    private const val CACHE_NAME = "qa-cache.json"

    /** 起動直後に使う版：同梱版とキャッシュのうち新しいほう */
    fun loadLocal(context: Context): QaBook {
        val bundled = parse(
            context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() },
            DataOrigin.BUNDLED,
        )
        val cached = cacheFile(context).takeIf { it.exists() }?.let { f ->
            runCatching { parse(f.readText(Charsets.UTF_8), DataOrigin.CACHE) }.getOrNull()
        }
        return if (cached != null && isUsable(cached) && cached.updated > bundled.updated) cached else bundled
    }

    /**
     * GitHub から最新版を取りに行く（メインスレッドでは呼ばない）。
     * 手元より新しければキャッシュに保存して返す。取れない・古い・形式が合わないときは null。
     */
    fun fetchRemote(context: Context, current: QaBook): QaBook? {
        val text = runCatching { download(REMOTE_URL) }.getOrNull() ?: return null
        val remote = runCatching { parse(text, DataOrigin.REMOTE) }.getOrNull() ?: return null
        if (!isUsable(remote)) return null
        if (remote.updated < current.updated) return null
        if (remote.updated > current.updated) {
            runCatching { cacheFile(context).writeText(text, Charsets.UTF_8) }
        }
        return remote
    }

    private fun isUsable(book: QaBook) =
        book.schema <= SUPPORTED_SCHEMA && book.categories.isNotEmpty()

    private fun cacheFile(context: Context) = File(context.filesDir, CACHE_NAME)

    private fun download(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 5_000
            conn.readTimeout = 10_000
            conn.useCaches = false
            if (conn.responseCode != HttpURLConnection.HTTP_OK) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun parse(text: String, origin: DataOrigin): QaBook {
        val root = JSONObject(text)
        val bookSource = root.optString("source")
        // 旧形式（schema なし）は "version" だけを持っていたので、それを更新日として扱う
        val updated = root.optString("updated").ifEmpty { root.optString("version") }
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
                QaItem(
                    q = o.getString("q"),
                    a = o.getString("a"),
                    tags = tags,
                    categoryId = id,
                    categoryTitle = title,
                    checked = o.optString("checked"),
                    source = o.optString("source").ifEmpty { bookSource },
                )
            }
            Category(id, title, c.optString("summary"), items)
        }
        return QaBook(root.optInt("schema", 1), updated, bookSource, categories, origin)
    }
}
