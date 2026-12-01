package sk.zelenadomacnostiam.monitor

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object MonitorSettings {
    private const val PREFS = "monitor_settings"
    const val DEFAULT_URL = "https://zelenadomacnostiam.sk/aktuality/"
    const val DEFAULT_INTERVAL_HOURS = 24L
    const val MIN_INTERVAL_HOURS = 1L
    const val MAX_INTERVAL_HOURS = 168L
    private const val URL_KEY = "url"
    private const val INTERVAL_KEY = "interval_hours"
    private const val INITIALIZED_KEY = "initialized"
    private const val PERIODIC_WORK = "periodic_news_check"

    fun url(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(URL_KEY, DEFAULT_URL) ?: DEFAULT_URL

    fun intervalHours(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(INTERVAL_KEY, DEFAULT_INTERVAL_HOURS)

    fun ensureScheduled(context: Context) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!preferences.getBoolean(INITIALIZED_KEY, false)) {
            save(context, url(context), intervalHours(context))
        } else {
            enqueuePeriodicWork(context, intervalHours(context), ExistingPeriodicWorkPolicy.KEEP)
        }
    }

    fun save(context: Context, url: String, intervalHours: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(URL_KEY, url)
            .putLong(INTERVAL_KEY, intervalHours)
            .putBoolean(INITIALIZED_KEY, true)
            .apply()

        enqueuePeriodicWork(context, intervalHours, ExistingPeriodicWorkPolicy.UPDATE)
    }

    private fun enqueuePeriodicWork(
        context: Context,
        intervalHours: Long,
        policy: ExistingPeriodicWorkPolicy
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<NewsCheckWorker>(
            intervalHours,
            TimeUnit.HOURS
        ).setConstraints(constraints).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            policy,
            request
        )
    }
}
