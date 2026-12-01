package sk.zelenadomacnostiam.monitor

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import sk.zelenadomacnostiam.monitor.data.MonitorDatabase
import sk.zelenadomacnostiam.monitor.parser.NewsParserRegistry
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var urlInput: EditText
    private lateinit var intervalInput: EditText
    private lateinit var statusText: TextView
    private lateinit var historyText: TextView
    private lateinit var articlesText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        createContent()
        urlInput.setText(MonitorSettings.url(this))
        intervalInput.setText(MonitorSettings.intervalHours(this).toString())
        MonitorSettings.ensureScheduled(this)
        statusText.text = "Kontrola je naplánovaná každých ${MonitorSettings.intervalHours(this)} hod."
        refreshHistory()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun createContent() {
        val padding = (16 * resources.displayMetrics.density).toInt()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }
        val scrollView = ScrollView(this).apply { addView(content) }

        content.addView(label("Monitor aktualít"))
        content.addView(label("URL stránky"))
        urlInput = EditText(this).apply {
            hint = MonitorSettings.DEFAULT_URL
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
            maxLines = 2
        }
        content.addView(urlInput, matchWidth())

        content.addView(label("Interval kontroly (hodiny; 1–168)"))
        intervalInput = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            maxLines = 1
        }
        content.addView(intervalInput, matchWidth())

        content.addView(button("Uložiť nastavenia") { saveSettings() })
        content.addView(button("Skontrolovať teraz") { runManualCheck() })
        content.addView(button("Obnoviť históriu") { refreshHistory() })

        statusText = label("")
        content.addView(statusText)
        content.addView(label("História kontrol"))
        historyText = label("Načítavam…")
        content.addView(historyText)
        content.addView(label("Posledné aktuality"))
        articlesText = label("")
        content.addView(articlesText)

        setContentView(scrollView)
    }

    private fun saveSettings() {
        val url = urlInput.text.toString().trim()
        val interval = intervalInput.text.toString().toLongOrNull()
        val parsedUri = runCatching { java.net.URI(url) }.getOrNull()
        if (parsedUri == null || parsedUri.scheme !in setOf("http", "https") ||
            parsedUri.host.isNullOrBlank()
        ) {
            Toast.makeText(this, "Zadajte platnú HTTP alebo HTTPS adresu.", Toast.LENGTH_LONG).show()
            return
        }
        if (interval == null || interval !in MonitorSettings.MIN_INTERVAL_HOURS..MonitorSettings.MAX_INTERVAL_HOURS) {
            Toast.makeText(this, "Interval musí byť od 1 do 168 hodín.", Toast.LENGTH_LONG).show()
            return
        }

        try {
            NewsParserRegistry().parserFor(url)
            MonitorSettings.save(this, url, interval)
            statusText.text = "Kontrola je naplánovaná každých $interval hod."
            Toast.makeText(this, "Nastavenia boli uložené.", Toast.LENGTH_SHORT).show()
        } catch (exception: IllegalArgumentException) {
            Toast.makeText(this, exception.message, Toast.LENGTH_LONG).show()
        }
    }

    private fun runManualCheck() {
        val url = urlInput.text.toString().trim()
        if (url != MonitorSettings.url(this)) {
            Toast.makeText(this, "Najprv uložte nastavenia URL.", Toast.LENGTH_SHORT).show()
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<NewsCheckWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniqueWork(
            "manual_news_check",
            ExistingWorkPolicy.REPLACE,
            request
        )
        statusText.text = "Kontrola bola zaradená do frontu."
    }

    private fun refreshHistory() {
        executor.execute {
            val database = MonitorDatabase(this)
            val (checks, articles) = try {
                database.recentChecks() to database.recentArticles(MonitorSettings.url(this))
            } finally {
                database.close()
            }
            runOnUiThread {
                historyText.text = if (checks.isEmpty()) {
                    "Zatiaľ neprebehla žiadna kontrola."
                } else {
                    checks.joinToString("\n\n") { check ->
                        val result = if (check.status == "success") "OK" else "CHYBA"
                        buildString {
                            append("$result • ${check.checkedAt}\n")
                            append("${check.message}\n")
                            append("Aktualít na stránke: ${check.articleCount}")
                            if (check.latestDate.isNotBlank()) append(" • najnovšia: ${check.latestDate}")
                        }
                    }
                }
                articlesText.text = if (articles.isEmpty()) {
                    "Zatiaľ nie sú uložené žiadne aktuality."
                } else {
                    articles.joinToString("\n\n") { "${it.date} • ${it.title}\n${it.url}" }
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST
            )
        }
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 16f
        setPadding(0, 12, 0, 6)
    }

    private fun button(text: String, action: () -> Unit) =
        Button(this).apply {
            this.text = text
            setOnClickListener { action() }
        }

    private fun matchWidth() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST = 10
    }
}
