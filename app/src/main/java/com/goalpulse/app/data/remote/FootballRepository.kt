package com.goalpulse.app.data.remote

import com.goalpulse.app.BuildConfig
import com.goalpulse.app.core.model.BroadcasterInfo
import com.goalpulse.app.core.model.Fixture
import com.goalpulse.app.core.model.FixtureStatus
import com.goalpulse.app.core.model.H2HMatch
import com.goalpulse.app.core.model.HighlightClip
import com.goalpulse.app.core.model.LeaderboardEntry
import com.goalpulse.app.core.model.LeagueInfo
import com.goalpulse.app.core.model.LeagueStandingTable
import com.goalpulse.app.core.model.LineupData
import com.goalpulse.app.core.model.MatchEvent
import com.goalpulse.app.core.model.MatchScore
import com.goalpulse.app.core.model.MatchStats
import com.goalpulse.app.core.model.NewsItem
import com.goalpulse.app.core.model.NewsRegion
import com.goalpulse.app.core.model.PollSummary
import com.goalpulse.app.core.model.PollVote
import com.goalpulse.app.core.model.ReactionCounts
import com.goalpulse.app.core.model.ReactionEmoji
import com.goalpulse.app.core.model.StandingRow
import com.goalpulse.app.core.model.TeamInfo
import com.goalpulse.app.core.model.TopPlayerStat
import com.goalpulse.app.core.util.NewsDeduplicator
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import java.security.SecureRandom

data class OtpSendResult(
    val email: String,
    val sentViaEmail: Boolean,
    val devPreviewCode: String? = null,
    val message: String
)

@Serializable
private data class OtpFunctionResponseDto(
    val ok: Boolean = false,
    val sentViaEmail: Boolean = false,
    val previewCode: String? = null,
    val message: String? = null,
    val error: String? = null,
    val verified: Boolean = false
)

data class RealtimeNotificationEvent(
    val title: String,
    val body: String,
    val fixtureId: Int?,
    val eventType: String
)

@Serializable
private data class FixtureRowDto(
    @SerialName("fixture_id") val fixtureId: Int,
    @SerialName("league_id") val leagueId: Int,
    @SerialName("league_name") val leagueName: String,
    @SerialName("league_country") val leagueCountry: String? = null,
    val season: Int = 2026,
    @SerialName("round_name") val roundName: String? = null,
    @SerialName("venue_name") val venueName: String? = null,
    @SerialName("kickoff_utc") val kickoffUtc: String,
    val status: String,
    val elapsed: Int = 0,
    @SerialName("home_team") val homeTeam: TeamInfo,
    @SerialName("away_team") val awayTeam: TeamInfo,
    @SerialName("score_json") val scoreJson: MatchScore,
    @SerialName("events_json") val eventsJson: JsonElement? = null,
    @SerialName("stats_json") val statsJson: JsonElement? = null,
    @SerialName("lineups_json") val lineupsJson: JsonElement? = null,
    @SerialName("h2h_json") val h2hJson: JsonElement? = null,
    @SerialName("broadcasters_json") val broadcastersJson: JsonElement? = null,
    @SerialName("highlights_json") val highlightsJson: JsonElement? = null,
    @SerialName("momentum_json") val momentumJson: JsonElement? = null
)

@Serializable
private data class StandingsRowDto(
    @SerialName("league_id") val leagueId: Int,
    val season: Int = 2026,
    @SerialName("league_name") val leagueName: String,
    @SerialName("league_country") val leagueCountry: String? = null,
    @SerialName("table_json") val tableJson: JsonElement? = null,
    @SerialName("top_scorers_json") val topScorersJson: JsonElement? = null,
    @SerialName("top_assists_json") val topAssistsJson: JsonElement? = null
)

@Serializable
private data class NewsRowDto(
    val id: String,
    val title: String,
    val summary: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("source_name") val sourceName: String,
    @SerialName("source_url") val sourceUrl: String,
    @SerialName("trend_keyword") val trendKeyword: String? = null,
    @SerialName("approx_traffic") val approxTraffic: String? = null,
    val region: String = "GLOBAL",
    @SerialName("is_trending") val isTrending: Boolean = false,
    @SerialName("trend_score") val trendScore: Int = 0,
    @SerialName("published_at") val publishedAt: String? = null
)

@Serializable
private data class PollVoteUpsertDto(
    @SerialName("fixture_id") val fixtureId: Int,
    @SerialName("user_id") val userId: String,
    val vote: String
)

@Serializable
private data class PollTotalRowDto(
    @SerialName("fixture_id") val fixtureId: Int,
    @SerialName("home_votes") val homeVotes: Int = 0,
    @SerialName("draw_votes") val drawVotes: Int = 0,
    @SerialName("away_votes") val awayVotes: Int = 0
)

@Serializable
private data class ReactionInsertDto(
    @SerialName("fixture_id") val fixtureId: Int,
    @SerialName("user_id") val userId: String,
    val emoji: String
)

@Serializable
private data class FavoriteDto(
    @SerialName("user_id") val userId: String,
    @SerialName("entity_type") val entityType: String,
    @SerialName("entity_id") val entityId: Int
)

class FootballRepository {
    val isSupabaseLive: Boolean get() = SupabaseClientProvider.client != null

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val _polls = MutableStateFlow(DemoFootballDataSource.initialPolls())
    val polls: Flow<Map<Int, PollSummary>> = _polls.asStateFlow()

    private val _reactions = MutableStateFlow(DemoFootballDataSource.initialReactions())
    val reactions: Flow<Map<Int, ReactionCounts>> = _reactions.asStateFlow()

    // Debug-only fallback OTP cache when send-otp Edge Function is not yet deployed
    private val debugOtpCache = mutableMapOf<String, String>()

    private inline fun <reified T> decodeOrDefault(element: JsonElement?, fallback: T): T {
        if (element == null) return fallback
        return runCatching { lenientJson.decodeFromJsonElement<T>(element) }.getOrDefault(fallback)
    }

    suspend fun loadFixtures(): List<Fixture> {
        val client = SupabaseClientProvider.client
        if (client != null) {
            // Hydrate poll totals from Supabase in the same refresh cycle
            runCatching {
                val pollRows = client.from("match_poll_totals")
                    .select()
                    .decodeList<PollTotalRowDto>()
                if (pollRows.isNotEmpty()) {
                    _polls.update { current ->
                        val updated = current.toMutableMap()
                        pollRows.forEach { row ->
                            val existingVote = updated[row.fixtureId]?.userVote
                            updated[row.fixtureId] = PollSummary(
                                fixtureId = row.fixtureId,
                                homeVotes = row.homeVotes,
                                drawVotes = row.drawVotes,
                                awayVotes = row.awayVotes,
                                userVote = existingVote
                            )
                        }
                        updated
                    }
                }
            }

            val remote = runCatching {
                val rows = client.from("fixtures_cache")
                    .select { order("kickoff_utc", Order.ASCENDING) }
                    .decodeList<FixtureRowDto>()
                rows.map { dto ->
                    val statusEnum = when (dto.status.uppercase()) {
                        "1H", "2H", "ET", "P", "LIVE" -> FixtureStatus.LIVE
                        "HT" -> FixtureStatus.HALFTIME
                        "FT", "AET", "PEN" -> FixtureStatus.FINISHED
                        else -> FixtureStatus.UPCOMING
                    }
                    Fixture(
                        fixtureId = dto.fixtureId,
                        leagueId = dto.leagueId,
                        leagueName = dto.leagueName,
                        leagueCountry = dto.leagueCountry ?: "International",
                        season = dto.season,
                        roundName = dto.roundName ?: "",
                        venueName = dto.venueName ?: "",
                        kickoffUtc = dto.kickoffUtc,
                        status = statusEnum,
                        rawStatusCode = dto.status,
                        elapsed = dto.elapsed,
                        homeTeam = dto.homeTeam,
                        awayTeam = dto.awayTeam,
                        score = dto.scoreJson,
                        events = decodeOrDefault<List<MatchEvent>>(dto.eventsJson, emptyList()),
                        stats = decodeOrDefault(dto.statsJson, MatchStats()),
                        lineups = decodeOrDefault(dto.lineupsJson, LineupData()),
                        h2h = decodeOrDefault<List<H2HMatch>>(dto.h2hJson, emptyList()),
                        broadcasters = decodeOrDefault<List<BroadcasterInfo>>(dto.broadcastersJson, emptyList()),
                        highlights = decodeOrDefault<List<HighlightClip>>(dto.highlightsJson, emptyList()),
                        momentum = decodeOrDefault<List<Int>>(dto.momentumJson, emptyList())
                    )
                }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return remote
        }
        return DemoFootballDataSource.fixtures()
    }

    suspend fun loadStandings(): List<LeagueStandingTable> {
        val client = SupabaseClientProvider.client
        if (client != null) {
            val remote = runCatching {
                val rows = client.from("standings_cache")
                    .select { order("league_id", Order.ASCENDING) }
                    .decodeList<StandingsRowDto>()
                rows.map { dto ->
                    val known = DemoFootballDataSource.leagues.firstOrNull { it.id == dto.leagueId }
                    val info = known ?: LeagueInfo(
                        id = dto.leagueId,
                        name = dto.leagueName,
                        shortName = dto.leagueName.take(3).uppercase(),
                        country = dto.leagueCountry ?: "International",
                        accentColor = "#00E676",
                        season = dto.season
                    )
                    LeagueStandingTable(
                        league = info,
                        rows = decodeOrDefault<List<StandingRow>>(dto.tableJson, emptyList()),
                        topScorers = decodeOrDefault<List<TopPlayerStat>>(dto.topScorersJson, emptyList()),
                        topAssists = decodeOrDefault<List<TopPlayerStat>>(dto.topAssistsJson, emptyList()),
                        updatedLabel = "Live Supabase"
                    )
                }.filter { it.rows.isNotEmpty() }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return remote
        }
        return DemoFootballDataSource.standings()
    }

    suspend fun loadNews(): List<NewsItem> {
        val client = SupabaseClientProvider.client
        if (client != null) {
            val remote = runCatching {
                val rows = client.from("news_items")
                    .select {
                        order("is_trending", Order.DESCENDING)
                        order("trend_score", Order.DESCENDING)
                        limit(40)
                    }
                    .decodeList<NewsRowDto>()
                rows.map { row ->
                    val region = runCatching { NewsRegion.valueOf(row.region.uppercase()) }
                        .getOrDefault(NewsRegion.ALL)
                    NewsItem(
                        id = row.id,
                        title = row.title,
                        summary = row.summary ?: "",
                        imageUrl = row.imageUrl,
                        sourceName = row.sourceName,
                        sourceUrl = row.sourceUrl,
                        trendKeyword = row.trendKeyword,
                        approxTraffic = row.approxTraffic,
                        region = region,
                        isTrending = row.isTrending,
                        trendScore = row.trendScore,
                        publishedAtUtc = row.publishedAt ?: java.time.Instant.now().toString()
                    )
                }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return NewsDeduplicator.deduplicateNews(remote)
        }
        return NewsDeduplicator.deduplicateNews(DemoFootballDataSource.news())
    }

    suspend fun loadLeaderboard(): List<LeaderboardEntry> {
        val client = SupabaseClientProvider.client
        if (client != null) {
            val remote = runCatching {
                client.from("leaderboard_entries")
                    .select {
                        order("prediction_points", Order.DESCENDING)
                        limit(25)
                    }
                    .decodeList<LeaderboardEntry>()
                    .mapIndexed { index, entry -> entry.copy(rank = index + 1) }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return remote
        }
        return DemoFootballDataSource.leaderboard()
    }

    suspend fun observeRealtimeUpdates(
        onFixtureChanged: () -> Unit,
        onNewsInserted: () -> Unit,
        onNotificationReceived: (RealtimeNotificationEvent) -> Unit
    ) {
        val client = SupabaseClientProvider.client ?: return
        runCatching {
            val channel = client.channel("goalpulse-live-updates")
            val fixturesFlow = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
                table = "fixtures_cache"
            }
            val newsFlow = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
                table = "news_items"
            }
            val notifFlow = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
                table = "in_app_notifications"
            }
            channel.subscribe()

            kotlinx.coroutines.coroutineScope {
                val fixturesJob = launch {
                    fixturesFlow.collect { onFixtureChanged() }
                }
                val newsJob = launch {
                    newsFlow.collect { onNewsInserted() }
                }
                val notifJob = launch {
                    notifFlow.collect { action ->
                        val rec = action.record
                        val title = rec["title"]?.toString()?.trim('"') ?: "GoalPulse Alert"
                        val body = rec["body"]?.toString()?.trim('"') ?: ""
                        val eventType = rec["event_type"]?.toString()?.trim('"') ?: "goal"
                        val fixtureId = rec["fixture_id"]?.toString()?.toIntOrNull()
                        onNotificationReceived(
                            RealtimeNotificationEvent(title, body, fixtureId, eventType)
                        )
                    }
                }
                fixturesJob.join()
                newsJob.join()
                notifJob.join()
            }
        }
    }

    suspend fun submitPollVote(fixtureId: Int, vote: PollVote) {
        _polls.update { map ->
            val current = map[fixtureId] ?: PollSummary(fixtureId, 120, 45, 95)
            val updated = when (vote) {
                PollVote.HOME -> current.copy(homeVotes = current.homeVotes + 1, userVote = vote)
                PollVote.DRAW -> current.copy(drawVotes = current.drawVotes + 1, userVote = vote)
                PollVote.AWAY -> current.copy(awayVotes = current.awayVotes + 1, userVote = vote)
            }
            map + (fixtureId to updated)
        }

        val client = SupabaseClientProvider.client ?: return
        runCatching {
            val uid = client.auth.currentUserOrNull()?.id ?: return
            client.from("match_polls").upsert(
                PollVoteUpsertDto(fixtureId = fixtureId, userId = uid, vote = vote.dbValue)
            )
            val totals = client.from("match_poll_totals")
                .select { filter { eq("fixture_id", fixtureId) } }
                .decodeSingleOrNull<PollTotalRowDto>()
            if (totals != null) {
                _polls.update { map ->
                    map + (fixtureId to PollSummary(fixtureId, totals.homeVotes, totals.drawVotes, totals.awayVotes, vote))
                }
            }
        }
    }

    suspend fun sendReaction(fixtureId: Int, emoji: ReactionEmoji) {
        _reactions.update { map ->
            val current = map[fixtureId] ?: ReactionCounts(12, 24, 3, 5)
            map + (fixtureId to current.incremented(emoji))
        }

        val client = SupabaseClientProvider.client ?: return
        runCatching {
            val uid = client.auth.currentUserOrNull()?.id ?: return
            client.from("match_reactions").insert(
                ReactionInsertDto(fixtureId = fixtureId, userId = uid, emoji = emoji.dbValue)
            )
        }
    }

    suspend fun syncFavorite(entityType: String, entityId: Int, isFavorite: Boolean) {
        val client = SupabaseClientProvider.client ?: return
        runCatching {
            val uid = client.auth.currentUserOrNull()?.id ?: return
            if (isFavorite) {
                client.from("user_favorites").upsert(FavoriteDto(uid, entityType, entityId))
            } else {
                client.from("user_favorites").delete {
                    filter {
                        eq("user_id", uid)
                        eq("entity_type", entityType)
                        eq("entity_id", entityId)
                    }
                }
            }
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<String> {
        val client = SupabaseClientProvider.client
            ?: return Result.success(email.substringBefore("@").ifBlank { "GoalPulse Fan" })
        return runCatching {
            client.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
            val user = client.auth.currentUserOrNull()
            val metaName = user?.userMetadata?.get("full_name")?.toString()?.trim('"')
            metaName?.takeIf { it.isNotBlank() }
                ?: user?.email?.substringBefore("@")
                ?: "GoalPulse Fan"
        }
    }

    suspend fun signUpWithEmail(
        displayName: String,
        email: String,
        password: String
    ): Result<OtpSendResult> {
        val cleanName = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "GoalPulse Fan" } }
        val cleanEmail = email.trim().lowercase()
        val client = SupabaseClientProvider.client
        if (client != null) {
            val signUpAttempt = runCatching {
                client.auth.signUpWith(Email) {
                    this.email = cleanEmail
                    this.password = password
                    data = buildJsonObject { put("full_name", cleanName) }
                }
            }
            if (signUpAttempt.isFailure) {
                val msg = signUpAttempt.exceptionOrNull()?.message.orEmpty()
                // Ignore "already registered" only if not strictly fatal? Surface cleanly.
                if (msg.isNotBlank()) return Result.failure(signUpAttempt.exceptionOrNull()!!)
            }
        }
        return requestGoalPulseOtp(cleanEmail, cleanName, "email")
    }

    suspend fun requestGoalPulseOtp(
        email: String,
        displayName: String,
        authProvider: String
    ): Result<OtpSendResult> {
        val cleanEmail = email.trim().lowercase()
        val cleanName = displayName.trim().ifBlank { "GoalPulse Fan" }
        val client = SupabaseClientProvider.client

        if (client != null) {
            val remote = runCatching {
                val payload = buildJsonObject {
                    put("email", cleanEmail)
                    put("displayName", cleanName)
                    put("authProvider", authProvider)
                }
                val response = client.functions.invoke("send-otp", body = payload)
                val parsed = runCatching {
                    lenientJson.decodeFromString<OtpFunctionResponseDto>(response.bodyAsText())
                }.getOrNull()
                if (parsed?.ok == true) {
                    OtpSendResult(
                        email = cleanEmail,
                        sentViaEmail = parsed.sentViaEmail,
                        devPreviewCode = if (BuildConfig.DEBUG) parsed.previewCode else null,
                        message = parsed.message ?: "We sent a 4-digit verification code from GoalPulse to $cleanEmail."
                    )
                } else {
                    throw IllegalStateException(parsed?.error ?: "Could not send verification code right now.")
                }
            }
            if (remote.isSuccess) return remote
            if (!BuildConfig.DEBUG) return Result.failure(remote.exceptionOrNull()!!)
        }

        // Debug-only fallback so developers can test the full 4-digit OTP screen before deploying Resend/Brevo
        if (BuildConfig.DEBUG) {
            val generated = (1000 + SecureRandom().nextInt(9000)).toString()
            debugOtpCache[cleanEmail] = generated
            return Result.success(
                OtpSendResult(
                    email = cleanEmail,
                    sentViaEmail = false,
                    devPreviewCode = generated,
                    message = "Debug preview: Deploy send-otp with RESEND_API_KEY to send live GoalPulse emails."
                )
            )
        }
        return Result.failure(IllegalStateException("Verification service unavailable. Please try again."))
    }

    suspend fun verifyGoalPulseOtp(email: String, code: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val cleanCode = code.trim()
        val client = SupabaseClientProvider.client

        // Check debug fallback first when testing offline/pre-deploy
        if (BuildConfig.DEBUG && debugOtpCache[cleanEmail] != null) {
            return if (debugOtpCache[cleanEmail] == cleanCode) {
                debugOtpCache.remove(cleanEmail)
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException("Incorrect 4-digit code. Please check and try again."))
            }
        }

        if (client != null) {
            return runCatching {
                val payload = buildJsonObject {
                    put("email", cleanEmail)
                    put("code", cleanCode)
                }
                val response = client.functions.invoke("verify-otp", body = payload)
                val parsed = runCatching {
                    lenientJson.decodeFromString<OtpFunctionResponseDto>(response.bodyAsText())
                }.getOrNull()
                if (parsed?.ok == true || parsed?.verified == true) {
                    Unit
                } else {
                    throw IllegalArgumentException(parsed?.error ?: "Invalid or expired verification code.")
                }
            }
        }

        return Result.failure(IllegalStateException("Unable to verify code right now."))
    }

    suspend fun signOut() {
        val client = SupabaseClientProvider.client ?: return
        runCatching { client.auth.signOut() }
    }

    suspend fun deleteAccount(): Result<Unit> {
        val client = SupabaseClientProvider.client ?: return Result.success(Unit)
        return runCatching {
            client.functions.invoke("delete-account")
            client.auth.signOut()
        }
    }

    fun liveClockTicker(): Flow<Int> = flow {
        var tick = 0
        while (true) {
            delay(30_000L)
            tick += 1
            emit(tick)
        }
    }
}
