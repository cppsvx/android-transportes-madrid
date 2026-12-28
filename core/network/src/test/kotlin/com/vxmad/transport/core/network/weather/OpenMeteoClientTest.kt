package com.vxmad.transport.core.network.weather

import com.vxmad.transport.core.common.GeoPoint
import com.vxmad.transport.core.common.weather.DayWeather
import com.vxmad.transport.core.common.weather.HourWeather
import com.vxmad.transport.core.common.weather.SkyCondition
import com.vxmad.transport.core.common.weather.Town
import com.vxmad.transport.core.common.weather.madrid
import com.vxmad.transport.core.network.TextFetcher
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** The answer was recorded on 2026-12-27, at 17:30 in Madrid. */
class OpenMeteoClientTest {
    private val recorded = checkNotNull(javaClass.getResource("/weather/madrid.json")).readText()
    private val requests = mutableListOf<String>()

    @Test
    fun `it reads what the weather is now`() {
        val now = read(recorded).now

        assertEquals(Instant.parse("2026-12-27T16:30:00Z"), now.time)
        assertEquals(11.9, now.temperature, 0.0)
        assertEquals(SkyCondition.OVERCAST, now.sky)
        assertTrue(now.isDaylight)
    }

    @Test
    fun `the next hours start after now`() {
        val hours = read(recorded).hoursAfter(Instant.parse("2026-12-27T16:30:00Z"), count = 3)

        val first = Instant.parse("2026-12-27T17:00:00Z")
        assertEquals(
            listOf(
                HourWeather(first, 11.1, SkyCondition.OVERCAST, isDaylight = false, rainChance = 0),
                HourWeather(first + 1.hours, 9.5, SkyCondition.OVERCAST, isDaylight = false, rainChance = 0),
                HourWeather(first + 2.hours, 8.3, SkyCondition.OVERCAST, isDaylight = false, rainChance = 0),
            ),
            hours,
        )
    }

    @Test
    fun `tomorrow has its summary, and a day that is not in the answer has none`() {
        val forecast = read(recorded)

        val tomorrow = DayWeather(LocalDate(2026, 12, 28), 1.6, 14.3, SkyCondition.OVERCAST, rainChance = 0)
        assertEquals(tomorrow, forecast.day(LocalDate(2026, 12, 28)))
        assertEquals(SkyCondition.FOG, forecast.day(LocalDate(2026, 12, 29))?.sky)
        assertNull(forecast.day(LocalDate(2026, 12, 30)))
    }

    @Test
    fun `it asks for the centre of the town and its time zone, without a key`() {
        val town = Town("Santa Cruz de Tenerife", GeoPoint(28.468, -16.255), TimeZone.of("Atlantic/Canary"))
        read(recorded, town)

        val url = requests.single()
        assertTrue(url, url.startsWith("https://api.open-meteo.com/v1/forecast?latitude=28.468&longitude=-16.255&"))
        assertTrue(url, "timezone=Atlantic%2FCanary" in url)
        assertTrue(url, "key" !in url)
    }

    @Test
    fun `an hour without a temperature is left out, and one without the rest is not`() {
        val threeHours = """"time":[0,3600,7200],"temperature_2m":[1.0,null,3.0],
            "precipitation_probability":[null,10,20],"weather_code":[null,0,0],"is_day":[1,1,1]"""
        val hours = read(answer(threeHours)).hours

        assertEquals(listOf(1.0, 3.0), hours.map { it.temperature })
        assertEquals(listOf(null, 20), hours.map { it.rainChance })
        assertEquals(listOf(null, SkyCondition.CLEAR), hours.map { it.sky })
    }

    @Test
    fun `the codes of the sky are those of the World Meteorological Organization`() {
        val codes = mapOf(
            SkyCondition.CLEAR to listOf(0),
            SkyCondition.PARTLY_CLOUDY to listOf(1, 2),
            SkyCondition.OVERCAST to listOf(3),
            SkyCondition.FOG to listOf(45, 48),
            SkyCondition.DRIZZLE to listOf(51, 53, 55, 56, 57),
            SkyCondition.RAIN to listOf(61, 63, 65, 66, 67, 80, 81, 82),
            SkyCondition.SNOW to listOf(71, 73, 75, 77, 85, 86),
            SkyCondition.STORM to listOf(95, 96, 99),
            null to listOf(-1, 4, 100),
        )
        codes.forEach { (sky, all) -> all.forEach { assertEquals("$it", sky, skyOf(it)) } }
    }

    @Test
    fun `an answer that is not the expected one is an error of the network`() {
        val incomplete = """"time":[0,3600],"temperature_2m":[1.0],
            "precipitation_probability":[0,0],"weather_code":[0,0],"is_day":[1,1]"""
        val refusal = """{"error":true,"reason":"Too many requests"}"""
        listOf("<html>", refusal, answer(incomplete)).forEach { text ->
            assertThrows(text, IOException::class.java) { read(text) }
        }
    }

    private fun answer(hours: String) = """{
        "current":{"time":0,"temperature_2m":1.0,"weather_code":0,"is_day":1},
        "hourly":{$hours},
        "daily":{"time":[],"weather_code":[],"temperature_2m_max":[],"temperature_2m_min":[],
            "precipitation_probability_max":[]}
    }"""

    private fun read(text: String, town: Town = madrid) = OpenMeteoClient(
        TextFetcher { url ->
            requests += url
            text
        },
    ).forecast(town)
}
