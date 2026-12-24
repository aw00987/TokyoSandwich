package com.github.aw00987.tokyosandwich.weather

import com.github.aw00987.tokyosandwich.weather.data.CurrentWeather
import com.github.aw00987.tokyosandwich.weather.data.FoundPlace
import com.github.aw00987.tokyosandwich.weather.data.GoogleWeatherApi
import com.github.aw00987.tokyosandwich.weather.data.PlaceSearch
import com.github.aw00987.tokyosandwich.weather.data.PlaceWeather
import com.github.aw00987.tokyosandwich.weather.data.WEATHER_MAX_AGE_MS
import com.github.aw00987.tokyosandwich.weather.data.WeatherConfig
import com.github.aw00987.tokyosandwich.weather.data.WeatherIcon
import com.github.aw00987.tokyosandwich.weather.data.weatherIconOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

// The JSON follows the API's published schema (its discovery document), with invented values.
class WeatherTest {
    @Test
    fun parsesCurrent() {
        val body = """{"currentTime":"2026-12-24T09:50:00Z","timeZone":{"id":"Asia/Tokyo"},
            "weatherCondition":{"iconBaseUri":"https://x/cloudy","description":{"text":"多云","languageCode":"zh"},
            "type":"CLOUDY"},"temperature":{"unit":"CELSIUS","degrees":8.4},"relativeHumidity":50}"""
        assertEquals(
            CurrentWeather(WeatherIcon.Cloudy, "多云", 8.4, 5),
            GoogleWeatherApi.parseCurrent(body, now = 5),
        )
    }

    @Test
    fun zeroDegreesMayBeLeftOut() {
        val body = """{"isDaytime":true,"weatherCondition":{"type":"CLEAR"},"temperature":{"unit":"CELSIUS"}}"""
        assertEquals(0.0, GoogleWeatherApi.parseCurrent(body, 0).temperature, 0.0)
    }

    @Test
    fun parsesHours() {
        val body = """{"forecastHours":[{"interval":{"startTime":"2026-12-24T15:00:00Z",
            "endTime":"2026-12-24T16:00:00Z"},"displayDateTime":{"year":2026,"month":12,"day":25,"utcOffset":"32400s"},
            "weatherCondition":{"type":"LIGHT_RAIN"},"temperature":{"degrees":6},
            "precipitation":{"probability":{"type":"RAIN","percent":70}}}]}"""
        val hour = GoogleWeatherApi.parseHours(body).single()
        assertEquals(0, hour.hour)
        assertEquals(WeatherIcon.Rain, hour.icon)
        assertEquals(70, hour.rainPercent)
        assertEquals(1_798_124_400_000, hour.start)
    }

    @Test
    fun parsesDays() {
        val body = """{"forecastDays":[
            {"displayDate":{"year":2026,"month":12,"day":24},"minTemperature":{"degrees":4},
            "maxTemperature":{"degrees":11},
            "fullDayForecast":{"weatherCondition":{"type":"CLOUDY_WITH_RAIN_LATER"}}},
            {"displayDate":{"year":2026,"month":12,"day":25},"minTemperature":{"degrees":1},
            "maxTemperature":{"degrees":9},"daytimeForecast":{"weatherCondition":{"type":"CLEAR"}}}]}"""
        val days = GoogleWeatherApi.parseDays(body)
        assertEquals(listOf("2026-12-24", "2026-12-25"), days.map { it.date })
        assertEquals(listOf(WeatherIcon.Rain, WeatherIcon.Clear), days.map { it.icon })
        assertEquals(11.0, days[0].max, 0.0)
    }

    @Test
    fun readsGooglesErrors() {
        assertEquals(
            "API key not valid.",
            GoogleWeatherApi.errorMessage("""{"error":{"code":400,"message":"API key not valid."}}"""),
        )
        assertNull(GoogleWeatherApi.errorMessage("<html>"))
    }

    @Test
    fun icons() {
        mapOf(
            "CLEAR" to WeatherIcon.Clear,
            "CLEAR_AFTER_FOG_IN_THE_MORNING" to WeatherIcon.Clear,
            "MOSTLY_CLEAR" to WeatherIcon.Partly,
            "CLOUDY_BUT_CLEAR_LATER" to WeatherIcon.Partly,
            "MOSTLY_CLOUDY" to WeatherIcon.Cloudy,
            "CLEAR_WITH_RAIN_LATER" to WeatherIcon.Rain,
            "RAIN_WITH_BRIEF_SNOW" to WeatherIcon.Rain,
            "RAINSNOW_MIX_RAIN_AS_MAIN" to WeatherIcon.Rain,
            "SNOWRAIN_MIX_SNOW_AS_MAIN" to WeatherIcon.Snow,
            "SNOW_LATER_RAIN" to WeatherIcon.Snow,
            "CLEAR_BUT_THUNDERSTORMS_LATER" to WeatherIcon.Thunder,
            "FOG" to WeatherIcon.Fog,
            "" to WeatherIcon.Cloudy,
        ).forEach { (type, icon) -> assertEquals(type, icon, weatherIconOf(type, daytime = true)) }
        assertEquals(WeatherIcon.ClearNight, weatherIconOf("CLEAR", daytime = false))
    }

    @Test
    fun oldWeatherIsNotShown() {
        val weather = PlaceWeather(CurrentWeather(WeatherIcon.Clear, "", 1.0, at = 1_000))
        assertNotNull(weather.freshAt(1_000 + WEATHER_MAX_AGE_MS - 1).current)
        assertNull(weather.freshAt(1_000 + WEATHER_MAX_AGE_MS).current)
    }

    @Test
    fun placesAndTheSelectedOne() {
        val two = WeatherConfig()
            .plus("家", FoundPlace("a", 1.0, 2.0))
            .plus("公司", FoundPlace("b", 3.0, 4.0))
        assertEquals("公司", two.selected?.name)
        assertEquals("家", two.select(1).selected?.name)
        assertEquals("家", two.minus(2).selected?.name)
        assertEquals("公司", two.minus(1).selected?.name)
        assertEquals(two, two.select(9))
        assertNull(two.minus(1).minus(2).selected)
        // An id is never used again, so a new place cannot inherit a deleted one's weather.
        assertEquals(3L, two.minus(2).plus("x", FoundPlace("c", 5.0, 6.0)).selected?.id)
    }

    @Test
    fun addressesAreShortened() {
        assertEquals("東京都渋谷区渋谷２丁目", PlaceSearch.shortAddress("日本、〒150-0002 東京都渋谷区渋谷２丁目"))
        assertEquals("渋谷駅", PlaceSearch.shortAddress("渋谷駅"))
    }
}
