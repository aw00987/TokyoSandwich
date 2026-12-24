package com.github.aw00987.tokyosandwich.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.github.aw00987.tokyosandwich.TokyoSandwichApp
import com.github.aw00987.tokyosandwich.weather.data.WEATHER_MAX_AGE_MS
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Keeps the widget right without the app open. A periodic job fetches the current weather every half hour while there
 * is a network; this is the app's only background work, and it stops when the last widget is removed. An alarm that
 * does not wake the device redraws the widget when what it shows ends: at midnight (holidays) and when the weather gets
 * too old.
 */
object WidgetUpdates {
    const val PERIOD_MS = 30 * 60 * 1000L
    private const val JOB_ID = 1

    fun schedule(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        if (scheduler.getPendingJob(JOB_ID) != null) return
        scheduler.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, WeatherJobService::class.java))
                .setPeriodic(PERIOD_MS)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build()
        )
    }

    fun cancel(context: Context) {
        context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
        context.getSystemService(AlarmManager::class.java).cancel(redrawIntent(context))
    }

    /** Draws every widget from what is saved; does nothing when there is none. */
    suspend fun redraw(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = TimeWeatherWidget.component(context)
        if (manager.getAppWidgetIds(component).isEmpty()) return
        val repository = (context.applicationContext as TokyoSandwichApp).weatherRepository
        val weather = repository.shownNow()
        val today = LocalDate.now()
        manager.updateAppWidget(
            component,
            TimeWeatherWidget.views(context, today, repository.currentConfig(), weather),
        )

        val midnight =
            today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val expiry = weather?.current?.let { it.at + WEATHER_MAX_AGE_MS } ?: Long.MAX_VALUE
        context.getSystemService(AlarmManager::class.java)
            .set(AlarmManager.RTC, minOf(midnight, expiry), redrawIntent(context))
    }

    private fun redrawIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, TimeWeatherWidget::class.java).setAction(TimeWeatherWidget.ACTION_REDRAW),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

/** The periodic job of [WidgetUpdates]: fetches the selected place's current weather, which redraws the widget. */
class WeatherJobService : JobService() {
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as TokyoSandwichApp
        work = app.appScope.launch {
            try {
                app.weatherRepository.refreshCurrent()
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        return false
    }
}
