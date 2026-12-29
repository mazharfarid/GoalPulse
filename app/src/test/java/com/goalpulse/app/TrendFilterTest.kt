package com.goalpulse.app

import com.goalpulse.app.core.model.NewsItem
import com.goalpulse.app.core.model.NewsRegion
import com.goalpulse.app.core.util.FootballTrendFilter
import com.goalpulse.app.core.util.NewsDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendFilterTest {

    @Test
    fun acceptsRealFootballAndSoccerTrends() {
        assertTrue(FootballTrendFilter.isRelevantFootballTopic("Arsenal vs Liverpool Premier League"))
        assertTrue(FootballTrendFilter.isRelevantFootballTopic("Mbappe Champions League goal"))
        assertTrue(FootballTrendFilter.isRelevantFootballTopic("Saudi Pro League transfer news"))
        assertTrue(FootballTrendFilter.isRelevantFootballTopic("MLS Inter Miami Messi highlight"))
        assertTrue(FootballTrendFilter.isRelevantFootballTrend("spurs vs brighton", "", "GB"))
        assertTrue(FootballTrendFilter.isRelevantFootballTrend("everton vs man city", "", "GB"))
    }

    @Test
    fun acceptsPlayerTrendUsingEmbeddedSoccerContext() {
        assertTrue(
            FootballTrendFilter.isRelevantFootballTrend(
                trendQuery = "julian quiñones",
                contextText = "wife of Mexican soccer star Julian Quinones dies Al-Qadsiah Liga MX",
                region = "US"
            )
        )
    }

    @Test
    fun rejectsAmericanFootballCollegeBowlsAndOtherSportsNoise() {
        assertFalse(FootballTrendFilter.isRelevantFootballTopic("NFL touchdown highlights Sunday"))
        assertFalse(FootballTrendFilter.isRelevantFootballTopic("Quarterback Super Bowl prediction"))
        assertFalse(
            FootballTrendFilter.isRelevantFootballTrend(
                trendQuery = "jj mccarthy",
                contextText = "jj mccarthy injury vikings quarterback michigan",
                region = "US"
            )
        )
        assertFalse(
            FootballTrendFilter.isRelevantFootballTrend(
                trendQuery = "east carolina vs south carolina",
                contextText = "ecu football matchup Birmingham Bowl",
                region = "US"
            )
        )
        assertFalse(FootballTrendFilter.isRelevantFootballTopic("NBA all star voting"))
        assertFalse(FootballTrendFilter.isRelevantFootballTopic("MLB World Series recap"))
        assertFalse(FootballTrendFilter.isRelevantFootballTopic("Weather forecast London tomorrow"))
    }

    @Test
    fun newsDeduplicator_blocksTrackingUrlsAndPublisherSuffixDuplicates() {
        val items = listOf(
            NewsItem(
                id = "1",
                title = "Arsenal beat Liverpool in Premier League thriller - BBC Sport",
                summary = "Summary A",
                sourceName = "BBC Sport",
                sourceUrl = "https://www.bbc.com/sport/football/123?utm_source=twitter",
                region = NewsRegion.UK,
                publishedAtUtc = "2026-12-29T12:00:00Z"
            ),
            NewsItem(
                id = "2",
                title = "Arsenal beat Liverpool in Premier League thriller | Sky Sports",
                summary = "Summary B",
                sourceName = "Sky Sports",
                sourceUrl = "https://bbc.com/sport/football/123/",
                region = NewsRegion.UK,
                publishedAtUtc = "2026-12-29T12:05:00Z"
            ),
            NewsItem(
                id = "3",
                title = "Arsenal beat Liverpool in Premier League thriller today",
                summary = "Near duplicate reworded",
                sourceName = "Goal.com",
                sourceUrl = "https://goal.com/story/999",
                region = NewsRegion.UK,
                publishedAtUtc = "2026-12-29T12:10:00Z"
            ),
            NewsItem(
                id = "4",
                title = "Real Madrid sign rising midfield star ahead of January window",
                summary = "Distinct story",
                sourceName = "ESPN Soccer",
                sourceUrl = "https://espn.com/soccer/story/456",
                region = NewsRegion.EU,
                publishedAtUtc = "2026-12-29T12:15:00Z"
            )
        )

        val deduped = NewsDeduplicator.deduplicateNews(items)
        assertEquals(2, deduped.size)
        assertEquals("1", deduped[0].id)
        assertEquals("4", deduped[1].id)
    }
}
