package sk.zelenadomacnostiam.monitor.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.DateFormat
import java.util.Date

data class CheckRecord(
    val checkedAt: String,
    val status: String,
    val message: String,
    val latestDate: String,
    val articleCount: Int
)

data class ArticleRecord(
    val title: String,
    val date: String,
    val url: String
)

class MonitorDatabase(context: Context) :
    SQLiteOpenHelper(context, "monitor.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE articles (
                source_url TEXT NOT NULL,
                article_url TEXT NOT NULL,
                title TEXT NOT NULL,
                article_date TEXT NOT NULL,
                article_date_iso TEXT NOT NULL,
                first_seen TEXT NOT NULL,
                PRIMARY KEY (source_url, article_url)
            )"""
        )
        db.execSQL(
            """CREATE TABLE checks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                source_url TEXT NOT NULL,
                checked_at TEXT NOT NULL,
                status TEXT NOT NULL,
                message TEXT NOT NULL,
                latest_date TEXT NOT NULL,
                article_count INTEGER NOT NULL
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun knownArticleUrls(sourceUrl: String): Set<String> {
        val result = mutableSetOf<String>()
        readableDatabase.query(
            "articles",
            arrayOf("article_url"),
            "source_url = ?",
            arrayOf(sourceUrl),
            null,
            null,
            null
        ).use { cursor ->
            while (cursor.moveToNext()) result += cursor.getString(0)
        }
        return result
    }

    fun hasSuccessfulCheck(sourceUrl: String): Boolean {
        readableDatabase.rawQuery(
            "SELECT EXISTS(SELECT 1 FROM checks WHERE status = 'success' AND source_url = ?)",
            arrayOf(sourceUrl)
        ).use { cursor ->
            return cursor.moveToFirst() && cursor.getInt(0) == 1
        }
    }

    fun recordSuccess(
        sourceUrl: String,
        items: List<NewsItem>,
        message: String
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val firstSeen = DateFormat.getDateTimeInstance().format(Date())
            items.forEach { item ->
                val values = ContentValues().apply {
                    put("source_url", sourceUrl)
                    put("article_url", item.url)
                    put("title", item.title)
                    put("article_date", item.date)
                    put("article_date_iso", item.dateIso)
                    put("first_seen", firstSeen)
                }
                db.insertWithOnConflict("articles", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }

            val latestDate = items.maxByOrNull { it.dateIso }?.date.orEmpty()
            val check = ContentValues().apply {
                put("source_url", sourceUrl)
                put("checked_at", firstSeen)
                put("status", "success")
                put("message", message)
                put("latest_date", latestDate)
                put("article_count", items.size)
            }
            db.insertOrThrow("checks", null, check)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun recordFailure(sourceUrl: String, message: String) {
        val values = ContentValues().apply {
            put("source_url", sourceUrl)
            put("checked_at", DateFormat.getDateTimeInstance().format(Date()))
            put("status", "error")
            put("message", message)
            put("latest_date", "")
            put("article_count", 0)
        }
        writableDatabase.insertOrThrow("checks", null, values)
    }

    fun recentChecks(limit: Int = 50): List<CheckRecord> {
        val records = mutableListOf<CheckRecord>()
        readableDatabase.query(
            "checks",
            arrayOf("checked_at", "status", "message", "latest_date", "article_count"),
            null,
            null,
            null,
            null,
            "id DESC",
            limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                records += CheckRecord(
                    checkedAt = cursor.getString(0),
                    status = cursor.getString(1),
                    message = cursor.getString(2),
                    latestDate = cursor.getString(3),
                    articleCount = cursor.getInt(4)
                )
            }
        }
        return records
    }

    fun recentArticles(sourceUrl: String, limit: Int = 20): List<ArticleRecord> {
        val articles = mutableListOf<ArticleRecord>()
        readableDatabase.query(
            "articles",
            arrayOf("title", "article_date", "article_url"),
            "source_url = ?",
            arrayOf(sourceUrl),
            null,
            null,
            "article_date_iso DESC, title COLLATE NOCASE ASC",
            limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                articles += ArticleRecord(
                    title = cursor.getString(0),
                    date = cursor.getString(1),
                    url = cursor.getString(2)
                )
            }
        }
        return articles
    }
}
