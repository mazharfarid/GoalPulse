package com.goalpulse.app

import com.goalpulse.app.core.model.AppLanguage
import com.goalpulse.app.core.model.PollSummary
import com.goalpulse.app.core.util.TimeAndRegionUtils
import com.goalpulse.app.data.remote.DemoFootballDataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class PollAndFilterLogicTest {

    @Test
    fun calculatePollPercentages_sumsTo100() {
        val summary = PollSummary(fixtureId = 1001, homeVotes = 4120, drawVotes = 1340, awayVotes = 2980)
        val pct = TimeAndRegionUtils.calculatePollPercentages(summary)
        assertEquals(100, pct.homePct + pct.drawPct + pct.awayPct)
        assertEquals(49, pct.homePct)
    }

    @Test
    fun calculatePollPercentages_handlesZeroVotes() {
        val pct = TimeAndRegionUtils.calculatePollPercentages(PollSummary(999, 0, 0, 0))
        assertEquals(100, pct.homePct + pct.drawPct + pct.awayPct)
    }

    @Test
    fun filterMatches_liveOnlyReturnsOnlyLiveFixtures() {
        val now = Instant.now()
        val fixtures = DemoFootballDataSource.fixtures(now)
        val live = TimeAndRegionUtils.filterMatches(
            fixtures = fixtures,
            selectedDate = now.atZone(ZoneId.systemDefault()).toLocalDate(),
            selectedLeagueId = null,
            liveOnly = true,
            followingOnly = false,
            favoriteTeamIds = emptySet(),
            favoriteLeagueIds = emptySet(),
            searchQuery = ""
        )
        assertTrue(live.isNotEmpty())
        assertTrue(live.all { it.isLive })
    }

    @Test
    fun localizedSportWord_matchesTargetMarkets() {
        assertEquals("Football", TimeAndRegionUtils.localizedSportWord(AppLanguage.EN_GB))
        assertEquals("Soccer", TimeAndRegionUtils.localizedSportWord(AppLanguage.EN_US))
        assertEquals("كرة القدم", TimeAndRegionUtils.localizedSportWord(AppLanguage.AR))
    }
}

