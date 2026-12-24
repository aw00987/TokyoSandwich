package com.github.aw00987.tokyosandwich.weather.ui

import androidx.annotation.DrawableRes
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.weather.data.WeatherIcon
import kotlin.math.roundToInt

@get:DrawableRes
val WeatherIcon.drawable: Int
    get() = when (this) {
        WeatherIcon.Clear -> R.drawable.ic_weather_clear
        WeatherIcon.ClearNight -> R.drawable.ic_weather_clear_night
        WeatherIcon.Partly -> R.drawable.ic_weather_partly
        WeatherIcon.PartlyNight -> R.drawable.ic_weather_partly_night
        WeatherIcon.Cloudy -> R.drawable.ic_weather_cloudy
        WeatherIcon.Rain -> R.drawable.ic_weather_rain
        WeatherIcon.Snow -> R.drawable.ic_weather_snow
        WeatherIcon.Thunder -> R.drawable.ic_weather_thunder
        WeatherIcon.Fog -> R.drawable.ic_weather_fog
    }

/** Whole degrees; what rounds to minus zero is zero. */
fun formatDegrees(value: Double): String = "${value.roundToInt()}°"
