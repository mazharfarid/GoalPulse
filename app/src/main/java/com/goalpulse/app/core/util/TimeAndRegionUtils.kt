package com.goalpulse.app.core.util

import com.goalpulse.app.core.model.AppLanguage
import com.goalpulse.app.core.model.BroadcasterInfo
import com.goalpulse.app.core.model.Fixture
import com.goalpulse.app.core.model.FixtureStatus
import com.goalpulse.app.core.model.PollSummary
import com.goalpulse.app.core.model.NewsItem
import java.net.URI
import java.text.Normalizer
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class PollPercentages(
    val homePct: Int,
    val drawPct: Int,
    val awayPct: Int
)

object TimeAndRegionUtils {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val dayLabelFormatter = DateTimeFormatter.ofPattern("EEE d MMM")

    /**
     * Parses ISO-8601 UTC timestamps including PostgreSQL offsets like "+00:00".
     */
    fun parseUtcInstant(timestamp: String): Instant? {
        val trimmed = timestamp.trim()
        if (trimmed.isEmpty()) return null
        return runCatching { OffsetDateTime.parse(trimmed).toInstant() }
            .recoverCatching { Instant.parse(trimmed) }
            .getOrNull()
    }

    fun detectUserCountryCode(locale: Locale = Locale.getDefault()): String {
        val code = locale.country.uppercase(Locale.ROOT)
        return when (code) {
            "GB", "UK" -> "GB"
            "US" -> "US"
            "SA", "AE", "QA", "KW", "BH", "OM", "EG" -> "SA"
            "ES", "DE", "IT", "FR", "NL", "PT" -> code
            else -> if (code.length == 2) code else "GB"
        }
    }

    fun fixtureLocalDate(kickoffUtc: String, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate {
        return parseUtcInstant(kickoffUtc)?.atZone(zoneId)?.toLocalDate()
            ?: LocalDate.now(zoneId)
    }

    fun formatLocalKickoffTime(kickoffUtc: String, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return parseUtcInstant(kickoffUtc)?.atZone(zoneId)?.format(timeFormatter) ?: "--:--"
    }

    fun formatRelativeDateLabel(
        date: LocalDate,
        today: LocalDate = LocalDate.now()
    ): String = when (date) {
        today.minusDays(1) -> "Yesterday"
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.format(dayLabelFormatter)
    }

    fun formatRelativeTimestamp(
        publishedAtUtc: String,
        now: Instant = Instant.now()
    ): String {
        val instant = parseUtcInstant(publishedAtUtc) ?: return "Recently"
        val minutes = Duration.between(instant, now).toMinutes().coerceAtLeast(0)
        return when {
            minutes < 2 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 1440 -> "${minutes / 60}h ago"
            else -> "${minutes / 1440}d ago"
        }
    }

    fun formatStatusBadge(fixture: Fixture, zoneId: ZoneId = ZoneId.systemDefault()): String =
        when (fixture.status) {
            FixtureStatus.LIVE -> "${fixture.elapsed}'"
            FixtureStatus.HALFTIME -> "HT"
            FixtureStatus.FINISHED -> "FT"
            FixtureStatus.UPCOMING -> formatLocalKickoffTime(fixture.kickoffUtc, zoneId)
        }

    fun prioritizedBroadcasters(
        broadcasters: List<BroadcasterInfo>,
        countryCode: String
    ): List<BroadcasterInfo> {
        val normalized = if (countryCode.equals("UK", ignoreCase = true)) "GB" else countryCode.uppercase(Locale.ROOT)
        return broadcasters.sortedByDescending { it.countryCode.equals(normalized, ignoreCase = true) }
    }

    fun calculatePollPercentages(summary: PollSummary): PollPercentages {
        val total = summary.totalVotes
        if (total <= 0) return PollPercentages(34, 32, 34)
        val home = ((summary.homeVotes * 100.0) / total).roundToInt()
        val draw = ((summary.drawVotes * 100.0) / total).roundToInt()
        val away = (100 - home - draw).coerceAtLeast(0)
        return PollPercentages(home, draw, away)
    }

    fun localizedSportWord(language: AppLanguage): String = when (language) {
        AppLanguage.EN_GB -> "Football"
        AppLanguage.EN_US -> "Soccer"
        AppLanguage.AR -> "كرة القدم"
    }

    fun filterMatches(
        fixtures: List<Fixture>,
        selectedDate: LocalDate,
        selectedLeagueId: Int?,
        liveOnly: Boolean,
        followingOnly: Boolean,
        favoriteTeamIds: Set<Int>,
        favoriteLeagueIds: Set<Int>,
        searchQuery: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<Fixture> {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        return fixtures
            .filter { fx ->
                val matchesDate = liveOnly || q.isNotEmpty() || fixtureLocalDate(fx.kickoffUtc, zoneId) == selectedDate
                val matchesLive = !liveOnly || fx.isLive
                val matchesLeague = selectedLeagueId == null || fx.leagueId == selectedLeagueId
                val matchesFollowing = !followingOnly ||
                    fx.leagueId in favoriteLeagueIds ||
                    fx.homeTeam.id in favoriteTeamIds ||
                    fx.awayTeam.id in favoriteTeamIds
                val matchesQuery = q.isEmpty() ||
                    fx.homeTeam.name.lowercase(Locale.ROOT).contains(q) ||
                    fx.awayTeam.name.lowercase(Locale.ROOT).contains(q) ||
                    fx.leagueName.lowercase(Locale.ROOT).contains(q)
                matchesDate && matchesLive && matchesLeague && matchesFollowing && matchesQuery
            }
            .sortedWith(
                compareByDescending<Fixture> { it.isLive }
                    .thenBy { it.status == FixtureStatus.FINISHED }
                    .thenBy { it.kickoffUtc }
            )
    }
}

object FootballTrendFilter {
    private val defaultPositive = listOf(
        "premier league", "champions league", "europa league", "la liga", "serie a",
        "bundesliga", "ligue 1", "saudi pro league", "liga mx", "mls", "world cup",
        "arsenal", "liverpool", "man city", "manchester", "chelsea", "spurs",
        "brighton", "everton", "sunderland", "real madrid", "barcelona",
        "al-qadsiah", "al-hilal", "al-nassr", "haaland", "mbappe", "bellingham",
        "salah", "messi", "ronaldo", "transfer", "soccer star", "soccer",
        "football", "goal", "red card", "penalty", "var", "team news", "uefa", "fifa"
    )

    private val explicitSoccerSignals = listOf(
        "soccer", "premier league", "champions league", "la liga", "serie a",
        "bundesliga", "ligue 1", "liga mx", "saudi pro league", "mls",
        "al-qadsiah", "al-hilal", "al-nassr", "spurs", "brighton", "everton",
        "manchester united", "man city", "arsenal", "liverpool", "chelsea",
        "real madrid", "barcelona", "uefa", "fifa"
    )

    private val defaultNegative = listOf(
        "nfl", "touchdown", "quarterback", "super bowl", "ncaa", "college football",
        "birmingham bowl", "rose bowl", "sugar bowl", "cotton bowl", "orange bowl",
        "fiesta bowl", "bowl game", "heisman", "wide receiver", "linebacker",
        "field goal", "vikings", "chiefs", "cowboys", "49ers", "packers",
        "steelers", "patriots", "nba", "mlb", "nhl", "wwe", "ufc", "cricket",
        "tennis", "rugby"
    )

    fun isRelevantFootballTopic(
        query: String,
        positiveKeywords: List<String> = defaultPositive,
        negativeKeywords: List<String> = defaultNegative
    ): Boolean = isRelevantFootballTrend(
        trendQuery = query,
        contextText = "",
        region = "GB",
        positiveKeywords = positiveKeywords,
        negativeKeywords = negativeKeywords
    )

    /**
     * Context-aware trend classifier matching the Supabase sync-trending-news Edge Function.
     * Evaluates trend title + embedded news context so players like "julian quiñones"
     * with soccer context are accepted while US college/NFL noise like "jj mccarthy" is rejected.
     */
    fun isRelevantFootballTrend(
        trendQuery: String,
        contextText: String = "",
        region: String = "US",
        positiveKeywords: List<String> = defaultPositive,
        negativeKeywords: List<String> = defaultNegative
    ): Boolean {
        val combined = normalizePlain("$trendQuery $contextText")
        if (negativeKeywords.any { combined.contains(it.lowercase(Locale.ROOT)) }) {
            return false
        }
        val hasSoccerSignal = explicitSoccerSignals.any { combined.contains(it) }
        if (region.equals("US", ignoreCase = true) && combined.contains("football") && !hasSoccerSignal) {
            return false
        }
        return hasSoccerSignal || positiveKeywords.any { combined.contains(it.lowercase(Locale.ROOT)) }
    }

    internal fun normalizePlain(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
}

object NewsDeduplicator {
    private val publisherSuffixRegex = Regex(
        "\\s+[-|–—]\\s+(bbc sport|bbc|sky sports|espn soccer|espn|the guardian|guardian|goal\\.com|goal|nbc news|nbc sports|cbs sports|the athletic|marca|as|kicker)$",
        RegexOption.IGNORE_CASE
    )
    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "from", "over", "after", "into",
        "amid", "says", "will", "this", "have"
    )
    private val dropQueryParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "oc", "ref", "fbclid", "gclid", "s", "taid"
    )

    fun canonicalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return runCatching {
            val uri = URI(trimmed)
            val scheme = (uri.scheme ?: "https").lowercase(Locale.ROOT)
            val host = (uri.host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
            val path = (uri.rawPath ?: "").trimEnd('/')
            val keptQuery = uri.rawQuery
                ?.split("&")
                ?.mapNotNull { part ->
                    val key = part.substringBefore("=").lowercase(Locale.ROOT)
                    if (key.isBlank() || key in dropQueryParams) null else part
                }
                ?.sorted()
                ?.joinToString("&")
                .orEmpty()
            if (keptQuery.isEmpty()) "$scheme://$host$path" else "$scheme://$host$path?$keptQuery"
        }.getOrElse {
            trimmed.lowercase(Locale.ROOT).substringBefore("?").substringBefore("#").trimEnd('/')
        }
    }

    fun normalizeTitle(rawTitle: String): String =
        FootballTrendFilter.normalizePlain(rawTitle.replace(publisherSuffixRegex, ""))
            .replace(Regex("[^a-z0-9\\s]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun tokenize(normalizedTitle: String): Set<String> =
        normalizedTitle.split(" ")
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()

    fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.count { it in b }
        val union = a.size + b.size - intersection
        return if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
    }

    fun deduplicateNews(items: List<NewsItem>, similarityThreshold: Double = 0.72): List<NewsItem> {
        val seenUrls = mutableSetOf<String>()
        val seenTitles = mutableSetOf<String>()
        val seenTokens = mutableListOf<Set<String>>()
        val result = mutableListOf<NewsItem>()

        for (item in items) {
            val canonUrl = canonicalizeUrl(item.sourceUrl)
            val normTitle = normalizeTitle(item.title)
            val tokens = tokenize(normTitle)
            val fuzzyMatch = seenTokens.any { jaccardSimilarity(tokens, it) >= similarityThreshold }

            if (canonUrl in seenUrls || normTitle in seenTitles || fuzzyMatch) continue

            seenUrls.add(canonUrl)
            seenTitles.add(normTitle)
            seenTokens.add(tokens)
            result.add(item)
        }
        return result
    }
}

