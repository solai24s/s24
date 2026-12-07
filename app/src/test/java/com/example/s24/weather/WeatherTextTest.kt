package com.example.s24.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherTextTest {
    @Test
    fun readsOnePlusWeatherWidget() {
        val texts = listOf(
            "tv_city_name" to "Jayaprakash Narayan Nagar",
            "tv_temp" to "25",
            "tv_temp_unit" to "°",
            "tv_advice" to "Hourly forecast",
        )
        assertEquals(Weather("25°C", null, null), parse(texts))
    }

    @Test
    fun belowZero() {
        assertEquals("-3°C", parse(listOf("tv_temp" to "−3", "tv_temp_unit" to "°"))?.temperature)
    }

    @Test
    fun wholeTemperatureAsFallback() {
        assertEquals("18°F", parse(listOf("x" to "City", "y" to "18 °F"))?.temperature)
    }

    @Test
    fun nothingToRead() {
        assertNull(parse(listOf("tv_city_name" to "Somewhere", "tv_advice" to "15-day forecast")))
    }

    @Test
    fun iconNames() {
        assertEquals(Sky.Sun, skyOfName("ic_hour_sunny_day_card"))
        assertEquals(Sky.Moon, skyOfName("ic_hour_sunny_night"))
        assertEquals(Sky.PartlyCloudy, skyOfName("ic_hour_cloudy_day_dark"))
        assertEquals(Sky.CloudyNight, skyOfName("card_cloudy_night"))
        assertEquals(Sky.Cloud, skyOfName("ic_hour_overcast"))
        assertEquals(Sky.Rain, skyOfName("ic_hour_rain_storm"))
        assertEquals(Sky.Storm, skyOfName("ic_hour_thundershower"))
        assertEquals(Sky.Snow, skyOfName("ic_hour_snow_storm"))
        assertEquals(Sky.Snow, skyOfName("ic_hour_freez_rain"))
        assertEquals(Sky.Fog, skyOfName("ic_hour_sand_storm"))
    }
}
