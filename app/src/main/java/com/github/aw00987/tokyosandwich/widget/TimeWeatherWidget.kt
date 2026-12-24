package com.github.aw00987.tokyosandwich.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.github.aw00987.tokyosandwich.MainActivity
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.TokyoSandwichApp
import com.github.aw00987.tokyosandwich.calendar.data.JapaneseHolidays
import com.github.aw00987.tokyosandwich.weather.data.PlaceWeather
import com.github.aw00987.tokyosandwich.weather.data.WeatherConfig
import com.github.aw00987.tokyosandwich.weather.ui.drawable
import com.github.aw00987.tokyosandwich.weather.ui.formatDegrees
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/**
 * The home screen widget, two columns by one row: time and date on the left (they open the calendar), the selected
 * place's weather on the right (it opens the forecast). The clock and the date are `TextClock`s, which the home screen
 * keeps right by itself, in the system's language. On a Japanese holiday its name takes the weekday's place, in red.
 * There is no background: everything is light with a shadow, to be readable on any wallpaper. What else changes is
 * redrawn by [WidgetUpdates].
 */
class TimeWeatherWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REDRAW,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED -> work(context) { WidgetUpdates.redraw(context) }

            else -> super.onReceive(context, intent)
        }
    }

    /** Placed, or the device or the app has restarted: draw what is saved, then fetch if that is old. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdates.schedule(context)
        work(context) { app ->
            WidgetUpdates.redraw(context)
            app.weatherRepository.refreshCurrent(maxAge = WidgetUpdates.PERIOD_MS)
        }
    }

    override fun onDisabled(context: Context) = WidgetUpdates.cancel(context)

    /** Runs [block] after `onReceive` has returned, within the time a broadcast has. */
    private fun work(context: Context, block: suspend (TokyoSandwichApp) -> Unit) {
        val app = context.applicationContext as TokyoSandwichApp
        val pending = goAsync()
        app.appScope.launch {
            try {
                withTimeoutOrNull(BROADCAST_MS) { block(app) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REDRAW = "com.github.aw00987.tokyosandwich.REDRAW_WIDGET"
        private const val BROADCAST_MS = 8_000L

        fun component(context: Context) = ComponentName(context, TimeWeatherWidget::class.java)

        /** The widget on [today] with the fresh part of the [weather] of [config]'s selected place. */
        fun views(
            context: Context,
            today: LocalDate,
            config: WeatherConfig,
            weather: PlaceWeather?,
        ): RemoteViews = RemoteViews(context.packageName, R.layout.widget_time_weather).apply {
            val holiday = JapaneseHolidays.on(today)
            setViewVisibility(R.id.widget_date, if (holiday == null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.widget_holiday, if (holiday == null) View.GONE else View.VISIBLE)
            if (holiday != null) {
                setTextViewText(
                    R.id.widget_holiday,
                    "${today.monthValue}/${today.dayOfMonth} ${holiday.name}",
                )
            }

            val place = config.selected
            val current = weather?.current
            when {
                place == null ->
                    setImageViewBitmap(R.id.widget_icon, widgetIcon(context, R.drawable.ic_weather_partly))

                current != null ->
                    setImageViewBitmap(R.id.widget_icon, widgetIcon(context, current.icon.drawable))
            }
            setViewVisibility(
                R.id.widget_icon,
                if (place == null || current != null) View.VISIBLE else View.GONE,
            )
            setViewVisibility(
                R.id.widget_temperature,
                if (place == null) View.GONE else View.VISIBLE
            )
            setTextViewText(
                R.id.widget_temperature,
                current?.let { formatDegrees(it.temperature) } ?: "--°",
            )
            setTextViewText(
                R.id.widget_place,
                place?.name ?: context.getString(R.string.widget_add_place),
            )

            setContentDescription(
                R.id.widget_time_area,
                context.getString(R.string.widget_open_calendar),
            )
            setContentDescription(
                R.id.widget_weather_area,
                listOfNotNull(
                    place?.name,
                    current?.description,
                    current?.let { formatDegrees(it.temperature) },
                    context.getString(R.string.widget_open_weather),
                ).joinToString(" "),
            )
            setOnClickPendingIntent(
                R.id.widget_time_area,
                open(context, MainActivity.ACTION_OPEN_CALENDAR)
            )
            setOnClickPendingIntent(
                R.id.widget_weather_area,
                open(context, MainActivity.ACTION_OPEN_WEATHER)
            )
        }

        private fun open(context: Context, action: String): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).setAction(action).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                ),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}
