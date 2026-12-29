package com.goalpulse.app.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class FixtureStatus {
    LIVE, HALFTIME, UPCOMING, FINISHED
}

@Serializable
enum class MatchEventType {
    GOAL, OWN_GOAL, PENALTY, YELLOW_CARD, RED_CARD, SUBSTITUTION, VAR
}

@Serializable
enum class NewsRegion(val code: String, val label: String) {
    ALL("ALL", "All"),
    UK("UK", "UK"),
    US("US", "US"),
    EU("EU", "EU"),
    KSA("KSA", "KSA"),
    GLOBAL("GLOBAL", "Global")
}

@Serializable
enum class PollVote(val dbValue: String, val label: String) {
    HOME("home", "Home"),
    DRAW("draw", "Draw"),
    AWAY("away", "Away")
}

@Serializable
enum class ReactionEmoji(val symbol: String, val dbValue: String) {
    GOAL("⚽", "⚽"),
    FIRE("🔥", "🔥"),
    ANGRY("😡", "😡"),
    VAR("VAR?", "VAR?")
}

@Serializable
enum class AppLanguage(val code: String, val displayName: String, val isRtl: Boolean) {
    EN_GB("en", "English (UK • Football)", false),
    EN_US("en-US", "English (US • Soccer)", false),
    AR("ar", "العربية (RTL)", true)
}

@Serializable
enum class AppThemeMode(val label: String) {
    DARK("Pitch Night"),
    LIGHT("Stadium Daylight"),
    SYSTEM("System")
}

@Serializable
data class LeagueInfo(
    val id: Int,
    val name: String,
    val shortName: String,
    val country: String,
    val accentColor: String,
    val secondaryColor: String = "#17222E",
    val season: Int = 2026
)

@Serializable
data class TeamInfo(
    val id: Int,
    val name: String,
    val shortName: String,
    val primaryColor: String = "#00E676",
    val secondaryColor: String = "#17222E",
    val logoUrl: String? = null
)

@Serializable
data class MatchScore(
    val home: Int = 0,
    val away: Int = 0,
    val halftimeHome: Int? = null,
    val halftimeAway: Int? = null
)

@Serializable
data class MatchEvent(
    val minute: Int,
    val extraMinute: Int? = null,
    val type: MatchEventType,
    val teamSide: String, // "home" or "away"
    val player: String,
    val detail: String = ""
)

@Serializable
data class MatchStats(
    val possessionHome: Int = 50,
    val shotsHome: Int = 0,
    val shotsAway: Int = 0,
    val onTargetHome: Int = 0,
    val onTargetAway: Int = 0,
    val xgHome: Double = 0.0,
    val xgAway: Double = 0.0,
    val cornersHome: Int = 0,
    val cornersAway: Int = 0,
    val foulsHome: Int = 0,
    val foulsAway: Int = 0,
    val offsidesHome: Int = 0,
    val offsidesAway: Int = 0,
    val passAccuracyHome: Int = 80,
    val passAccuracyAway: Int = 80
)

@Serializable
data class PlayerLineup(
    val number: Int,
    val name: String,
    val position: String, // GK, DEF, MID, FWD
    val rating: Double = 7.0,
    val xPercent: Float = 0.5f, // 0..1 across pitch width
    val yPercent: Float = 0.5f  // 0..1 from own goal to halfway
)

@Serializable
data class InjuryItem(
    val playerName: String,
    val teamSide: String,
    val reason: String,
    val status: String // "Out", "Doubtful"
)

@Serializable
data class LineupData(
    val homeFormation: String = "4-3-3",
    val awayFormation: String = "4-2-3-1",
    val confirmed: Boolean = true,
    val homeStarting: List<PlayerLineup> = emptyList(),
    val awayStarting: List<PlayerLineup> = emptyList(),
    val homeBench: List<PlayerLineup> = emptyList(),
    val awayBench: List<PlayerLineup> = emptyList(),
    val injuries: List<InjuryItem> = emptyList()
)

@Serializable
data class H2HMatch(
    val dateLabel: String,
    val competition: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeGoals: Int,
    val awayGoals: Int
)

@Serializable
data class BroadcasterInfo(
    val countryCode: String,
    val network: String,
    val channelNote: String
)

@Serializable
data class HighlightClip(
    val id: String,
    val title: String,
    val competition: String,
    val duration: String,
    val source: String,
    val officialUrl: String,
    val thumbnailUrl: String? = null,
    val tag: String = "Highlights"
)

@Serializable
data class Fixture(
    val fixtureId: Int,
    val leagueId: Int,
    val leagueName: String,
    val leagueCountry: String,
    val season: Int = 2026,
    val roundName: String,
    val venueName: String,
    val kickoffUtc: String, // ISO-8601 Instant
    val status: FixtureStatus,
    val rawStatusCode: String = "NS",
    val elapsed: Int = 0,
    val homeTeam: TeamInfo,
    val awayTeam: TeamInfo,
    val score: MatchScore,
    val events: List<MatchEvent> = emptyList(),
    val stats: MatchStats = MatchStats(),
    val lineups: LineupData = LineupData(),
    val h2h: List<H2HMatch> = emptyList(),
    val homeForm: List<String> = emptyList(), // e.g. ["W","W","D","L","W"]
    val awayForm: List<String> = emptyList(),
    val broadcasters: List<BroadcasterInfo> = emptyList(),
    val highlights: List<HighlightClip> = emptyList(),
    val momentum: List<Int> = emptyList() // Positive = home pressure, Negative = away pressure
) {
    val isLive: Boolean get() = status == FixtureStatus.LIVE || status == FixtureStatus.HALFTIME
}

@Serializable
data class StandingRow(
    val rank: Int,
    val team: TeamInfo,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int,
    val form: List<String> = emptyList(),
    val zone: String = "" // "UCL", "UEL", "REL", ""
) {
    val goalDifference: Int get() = goalsFor - goalsAgainst
}

@Serializable
data class TopPlayerStat(
    val rank: Int,
    val name: String,
    val teamName: String,
    val teamColor: String,
    val value: Int,
    val secondaryStat: String
)

@Serializable
data class LeagueStandingTable(
    val league: LeagueInfo,
    val rows: List<StandingRow>,
    val topScorers: List<TopPlayerStat> = emptyList(),
    val topAssists: List<TopPlayerStat> = emptyList(),
    val updatedLabel: String = "Updated just now"
)

@Serializable
data class NewsItem(
    val id: String,
    val title: String,
    val summary: String,
    val imageUrl: String? = null,
    val sourceName: String,
    val sourceUrl: String,
    val trendKeyword: String? = null,
    val approxTraffic: String? = null,
    val region: NewsRegion = NewsRegion.GLOBAL,
    val isTrending: Boolean = false,
    val trendScore: Int = 0,
    val publishedAtUtc: String
)

@Serializable
data class PollSummary(
    val fixtureId: Int,
    val homeVotes: Int = 0,
    val drawVotes: Int = 0,
    val awayVotes: Int = 0,
    val userVote: PollVote? = null
) {
    val totalVotes: Int get() = homeVotes + drawVotes + awayVotes
}

@Serializable
data class ReactionCounts(
    val goal: Int = 0,
    val fire: Int = 0,
    val angry: Int = 0,
    val varCheck: Int = 0
) {
    fun countFor(emoji: ReactionEmoji): Int = when (emoji) {
        ReactionEmoji.GOAL -> goal
        ReactionEmoji.FIRE -> fire
        ReactionEmoji.ANGRY -> angry
        ReactionEmoji.VAR -> varCheck
    }

    fun incremented(emoji: ReactionEmoji): ReactionCounts = when (emoji) {
        ReactionEmoji.GOAL -> copy(goal = goal + 1)
        ReactionEmoji.FIRE -> copy(fire = fire + 1)
        ReactionEmoji.ANGRY -> copy(angry = angry + 1)
        ReactionEmoji.VAR -> copy(varCheck = varCheck + 1)
    }
}

@Serializable
data class LeaderboardEntry(
    val rank: Int = 0,
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("country_code") val countryCode: String,
    @SerialName("prediction_points") val predictionPoints: Int,
    @SerialName("prediction_streak") val predictionStreak: Int
)

@Serializable
data class NotificationPreferences(
    val lineup: Boolean = true,
    val kickoff: Boolean = true,
    val goal: Boolean = true,
    val redCard: Boolean = true,
    val fulltime: Boolean = true,
    val breakingNews: Boolean = true
)

@Serializable
data class UserProfile(
    val id: String,
    val email: String? = null,
    val displayName: String,
    val countryCode: String = "GB",
    val isGuest: Boolean = true,
    val isPro: Boolean = false,
    val predictionPoints: Int = 0,
    val predictionStreak: Int = 0
)

@Serializable
data class WidgetMatchSnapshot(
    val fixtureId: Int,
    val leagueName: String,
    val homeShort: String,
    val awayShort: String,
    val homeScore: Int,
    val awayScore: Int,
    val statusText: String,
    val isLive: Boolean
)

