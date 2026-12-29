package com.goalpulse.app

import com.goalpulse.app.core.model.BroadcasterInfo
import com.goalpulse.app.core.util.TimeAndRegionUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class TimeAndRegionUtilsTest {

    private fun localeOf(lang: String, region: String): Locale =
        Locale.Builder().setLanguage(lang).setRegion(region).build()

    @Test
    fun detectUserCountryCode_mapsCommonMarkets() {
        assertEquals("GB", TimeAndRegionUtils.detectUserCountryCode(localeOf("en", "GB")))
        assertEquals("US", TimeAndRegionUtils.detectUserCountryCode(localeOf("en", "US")))
        assertEquals("SA", TimeAndRegionUtils.detectUserCountryCode(localeOf("ar", "SA")))
        assertEquals("ES", TimeAndRegionUtils.detectUserCountryCode(localeOf("es", "ES")))
    }

    @Test
    fun formatLocalKickoffTime_convertsUtcToTargetZone() {
        val kickoffUtc = "2026-12-29T19:00:00Z"
        assertEquals("19:00", TimeAndRegionUtils.formatLocalKickoffTime(kickoffUtc, ZoneId.of("UTC")))
        assertEquals("22:00", TimeAndRegionUtils.formatLocalKickoffTime(kickoffUtc, ZoneId.of("Asia/Riyadh")))
        assertEquals("14:00", TimeAndRegionUtils.formatLocalKickoffTime(kickoffUtc, ZoneId.of("America/New_York")))
    }

    @Test
    fun formatLocalKickoffTime_parsesPostgresOffsetTimestamps() {
        val pgTimestamp = "2026-12-29T16:29:52.135925+00:00"
        assertEquals("16:29", TimeAndRegionUtils.formatLocalKickoffTime(pgTimestamp, ZoneId.of("UTC")))
        assertEquals("19:29", TimeAndRegionUtils.formatLocalKickoffTime(pgTimestamp, ZoneId.of("Asia/Riyadh")))
        assertEquals(
            LocalDate.of(2026, 12, 29),
            TimeAndRegionUtils.fixtureLocalDate(pgTimestamp, ZoneId.of("UTC"))
        )
    }

    @Test
    fun formatRelativeDateLabel_identifiesYesterdayTodayTomorrow() {
        val today = LocalDate.of(2026, 12, 29)
        assertEquals("Yesterday", TimeAndRegionUtils.formatRelativeDateLabel(today.minusDays(1), today))
        assertEquals("Today", TimeAndRegionUtils.formatRelativeDateLabel(today, today))
        assertEquals("Tomorrow", TimeAndRegionUtils.formatRelativeDateLabel(today.plusDays(1), today))
    }

    @Test
    fun formatRelativeTimestamp_formatsMinutesAndHours() {
        val now = Instant.parse("2026-12-29T12:00:00Z")
        assertEquals("Just now", TimeAndRegionUtils.formatRelativeTimestamp("2026-12-29T11:59:30Z", now))
        assertEquals("35m ago", TimeAndRegionUtils.formatRelativeTimestamp("2026-12-29T11:25:00Z", now))
        assertEquals("3h ago", TimeAndRegionUtils.formatRelativeTimestamp("2026-12-29T09:00:00Z", now))
    }

    @Test
    fun prioritizedBroadcasters_putsUserCountryFirst() {
        val list = listOf(
            BroadcasterInfo("GB", "Sky Sports", "UK"),
            BroadcasterInfo("US", "Peacock", "USA"),
            BroadcasterInfo("SA", "SSC 1", "KSA")
        )
        val sorted = TimeAndRegionUtils.prioritizedBroadcasters(list, "SA")
        assertEquals("SA", sorted.first().countryCode)
        assertTrue(sorted.size == 3)
    }
}
