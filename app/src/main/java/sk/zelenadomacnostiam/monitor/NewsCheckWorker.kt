package sk.zelenadomacnostiam.monitor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.jsoup.Jsoup
import sk.zelenadomacnostiam.monitor.data.MonitorDatabase
import sk.zelenadomacnostiam.monitor.parser.NewsParserRegistry

class NewsCheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val url = MonitorSettings.url(applicationContext)
        val database = MonitorDatabase(applicationContext)
        return try {
            val parser = NewsParserRegistry().parserFor(url)
            val document = Jsoup.connect(url)
                .userAgent("AktualityMonitor/1.0")
                .timeout(20_000)
                .get()
            val items = parser.parse(document)
            val previousArticles = database.knownArticleUrls(url)
            val isFirstCheck = !database.hasSuccessfulCheck(url)
            val newItems = if (isFirstCheck) emptyList() else items.filter { it.url !in previousArticles }
            val message = when {
                isFirstCheck -> "Prvá kontrola: uložený východiskový stav."
                newItems.isEmpty() -> "Nenašla sa nová aktualita."
                else -> "Nové aktuality: ${newItems.joinToString { it.title }}"
            }

            database.recordSuccess(url, items, message)
            showNotification(
                if (newItems.isEmpty()) "Kontrola aktualít" else "Nová aktualita",
                when {
                    isFirstCheck -> "Nie je nová aktualita."
                    newItems.isEmpty() -> "Nie je nová aktualita."
                    else -> newItems.joinToString("\n") { "${it.date}: ${it.title}" }
                }
            )
            Result.success()
        } catch (exception: Exception) {
            val message = exception.message ?: exception.javaClass.simpleName
            Log.e(TAG, "Kontrola stránky zlyhala: $url", exception)
            database.recordFailure(url, message)
            Result.retry()
        } finally {
            database.close()
        }
    }

    private fun showNotification(title: String, message: String) {
        if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) {
            Log.w(TAG, "Notifikácie aplikácie sú vypnuté.")
            return
        }
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Kontrola aktualít", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val openAppIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val TAG = "NewsCheckWorker"
        private const val CHANNEL_ID = "news_checks"
        private const val NOTIFICATION_ID = 1001
    }
}
