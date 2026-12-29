package com.goalpulse.app.ui.viewmodel

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.goalpulse.app.core.model.AppLanguage
import com.goalpulse.app.core.model.AppThemeMode
import com.goalpulse.app.core.model.Fixture
import com.goalpulse.app.core.model.FixtureStatus
import com.goalpulse.app.core.model.LeaderboardEntry
import com.goalpulse.app.core.model.LeagueInfo
import com.goalpulse.app.core.model.LeagueStandingTable
import com.goalpulse.app.core.model.NewsItem
import com.goalpulse.app.core.model.NewsRegion
import com.goalpulse.app.core.model.NotificationPreferences
import com.goalpulse.app.core.model.PollSummary
import com.goalpulse.app.core.model.PollVote
import com.goalpulse.app.core.model.ReactionCounts
import com.goalpulse.app.core.model.ReactionEmoji
import com.goalpulse.app.core.model.TeamInfo
import com.goalpulse.app.core.model.WidgetMatchSnapshot
import com.goalpulse.app.core.util.TimeAndRegionUtils
import com.goalpulse.app.data.local.StoredPrefs
import com.goalpulse.app.data.local.UserPreferencesStore
import com.goalpulse.app.data.notifications.GoalPulseMessagingService
import com.goalpulse.app.data.remote.DemoFootballDataSource
import com.goalpulse.app.data.remote.FootballRepository
import com.goalpulse.app.widget.FavoriteTeamWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class GoalPulseUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isSupabaseLive: Boolean = false,
    val prefs: StoredPrefs = StoredPrefs(),
    val leagues: List<LeagueInfo> = DemoFootballDataSource.leagues,
    val teams: List<TeamInfo> = DemoFootballDataSource.teams,
    val fixtures: List<Fixture> = emptyList(),
    val standings: List<LeagueStandingTable> = emptyList(),
    val news: List<NewsItem> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val polls: Map<Int, PollSummary> = emptyMap(),
    val reactions: Map<Int, ReactionCounts> = emptyMap(),
    val selectedDate: LocalDate = LocalDate.now(),
    val selectedLeagueFilterId: Int? = null,
    val liveOnly: Boolean = false,
    val followingOnly: Boolean = false,
    val searchQuery: String = "",
    val selectedStandingsLeagueId: Int = 39,
    val selectedNewsRegion: NewsRegion = NewsRegion.ALL,
    val authFeedback: String? = null
)

class GoalPulseViewModel(
    private val appContext: Context,
    private val repository: FootballRepository,
    private val prefsStore: UserPreferencesStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        GoalPulseUiState(isSupabaseLive = repository.isSupabaseLive)
    )
    val uiState: StateFlow<GoalPulseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefsStore.prefsFlow.collect { stored ->
                _uiState.update { it.copy(prefs = stored) }
            }
        }
        viewModelScope.launch {
            repository.polls.collect { pollMap ->
                _uiState.update { it.copy(polls = pollMap) }
            }
        }
        viewModelScope.launch {
            repository.reactions.collect { reactMap ->
                _uiState.update { it.copy(reactions = reactMap) }
            }
        }
        refreshAll(initial = true)
        viewModelScope.launch {
            repository.observeRealtimeUpdates(
                onFixtureChanged = { refreshAll(initial = false) },
                onNewsInserted = { refreshNews() },
                onNotificationReceived = { event ->
                    val channel = if (event.eventType == "goal") {
                        GoalPulseMessagingService.CHANNEL_GOALS
                    } else {
                        GoalPulseMessagingService.CHANNEL_EVENTS
                    }
                    runCatching {
                        GoalPulseMessagingService.showLocalMatchNotification(
                            context = appContext,
                            title = event.title,
                            body = event.body,
                            fixtureId = event.fixtureId,
                            channelId = channel
                        )
                    }
                }
            )
        }
        viewModelScope.launch {
            repository.liveClockTicker().collect {
                advanceDemoLiveClock()
            }
        }
    }

    fun refreshAll(initial: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = initial, isRefreshing = !initial) }
            val fixtures = repository.loadFixtures()
            val standings = repository.loadStandings()
            val news = repository.loadNews()
            val leaderboard = repository.loadLeaderboard()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    fixtures = fixtures,
                    standings = standings,
                    news = news,
                    leaderboard = leaderboard
                )
            }
            pushFavoriteWidgetUpdate(fixtures)
        }
    }

    fun refreshNews() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val latestNews = repository.loadNews()
            _uiState.update { it.copy(news = latestNews, isRefreshing = false) }
        }
    }

    private fun advanceDemoLiveClock() {
        if (repository.isSupabaseLive) {
            refreshAll(initial = false)
            return
        }
        _uiState.update { state ->
            val updated = state.fixtures.map { fx ->
                if (fx.status == FixtureStatus.LIVE && fx.elapsed < 90) {
                    fx.copy(elapsed = fx.elapsed + 1)
                } else {
                    fx
                }
            }
            state.copy(fixtures = updated)
        }
    }

    private suspend fun pushFavoriteWidgetUpdate(fixtures: List<Fixture>) {
        val favTeams = _uiState.value.prefs.favoriteTeamIds
        val featured = fixtures.firstOrNull {
            it.isLive && (it.homeTeam.id in favTeams || it.awayTeam.id in favTeams)
        } ?: fixtures.firstOrNull { it.isLive } ?: fixtures.firstOrNull() ?: return

        val snapshot = WidgetMatchSnapshot(
            fixtureId = featured.fixtureId,
            leagueName = featured.leagueName,
            homeShort = featured.homeTeam.shortName,
            awayShort = featured.awayTeam.shortName,
            homeScore = featured.score.home,
            awayScore = featured.score.away,
            statusText = TimeAndRegionUtils.formatStatusBadge(featured),
            isLive = featured.isLive
        )
        prefsStore.saveWidgetSnapshot(snapshot)
        runCatching { FavoriteTeamWidget().updateAll(appContext) }
    }

    fun completeOnboarding(leagueIds: Set<Int>, teamIds: Set<Int>) {
        viewModelScope.launch {
            prefsStore.completeOnboarding(leagueIds, teamIds)
        }
    }

    fun selectDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date, liveOnly = false) }
    }

    fun selectLeagueFilter(leagueId: Int?) {
        _uiState.update { it.copy(selectedLeagueFilterId = leagueId) }
    }

    fun toggleLiveOnly() {
        _uiState.update { it.copy(liveOnly = !it.liveOnly) }
    }

    fun toggleFollowingOnly() {
        _uiState.update { it.copy(followingOnly = !it.followingOnly) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectStandingsLeague(leagueId: Int) {
        _uiState.update { it.copy(selectedStandingsLeagueId = leagueId) }
    }

    fun selectNewsRegion(region: NewsRegion) {
        _uiState.update { it.copy(selectedNewsRegion = region) }
    }

    fun toggleFavoriteMatch(fixtureId: Int) {
        viewModelScope.launch {
            val updated = prefsStore.toggleFavoriteMatch(fixtureId)
            repository.syncFavorite("match", fixtureId, fixtureId in updated)
        }
    }

    fun toggleFavoriteLeague(leagueId: Int) {
        viewModelScope.launch {
            val updated = prefsStore.toggleFavoriteLeague(leagueId)
            repository.syncFavorite("league", leagueId, leagueId in updated)
        }
    }

    fun toggleFavoriteTeam(teamId: Int) {
        viewModelScope.launch {
            val updated = prefsStore.toggleFavoriteTeam(teamId)
            repository.syncFavorite("team", teamId, teamId in updated)
        }
    }

    fun toggleMatchAlert(fixtureId: Int, enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.toggleMatchAlert(fixtureId, enabled)
        }
    }

    fun voteInPoll(fixtureId: Int, vote: PollVote) {
        viewModelScope.launch {
            repository.submitPollVote(fixtureId, vote)
            prefsStore.savePollVote(fixtureId, vote)
        }
    }

    fun reactToMatch(fixtureId: Int, emoji: ReactionEmoji) {
        viewModelScope.launch {
            repository.sendReaction(fixtureId, emoji)
        }
    }

    fun unlockDeepH2H(fixtureId: Int) {
        viewModelScope.launch {
            prefsStore.unlockH2HForFixture(fixtureId)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsStore.setLanguage(language)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            prefsStore.setThemeMode(mode)
        }
    }

    fun setPro(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setPro(enabled)
        }
    }

    fun updateNotificationPrefs(prefs: NotificationPreferences) {
        viewModelScope.launch {
            prefsStore.setNotificationPrefs(prefs)
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            val res = repository.signInWithEmail(email.trim(), password)
            res.onSuccess { name ->
                prefsStore.setLocalAuth(true, name, email.trim())
                _uiState.update { it.copy(authFeedback = "Welcome back, $name!") }
            }.onFailure { err ->
                _uiState.update { it.copy(authFeedback = err.message ?: "Sign-in failed") }
            }
        }
    }

    fun signUp(email: String, password: String) {
        viewModelScope.launch {
            val res = repository.signUpWithEmail(email.trim(), password)
            res.onSuccess { name ->
                prefsStore.setLocalAuth(true, name, email.trim())
                _uiState.update { it.copy(authFeedback = "Account created for $name!") }
            }.onFailure { err ->
                _uiState.update { it.copy(authFeedback = err.message ?: "Sign-up failed") }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            prefsStore.setLocalAuth(false, "Guest Fan", null)
            _uiState.update { it.copy(authFeedback = "Signed out. Continuing as Guest.") }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            repository.deleteAccount()
            prefsStore.clearAccountData()
            _uiState.update { it.copy(authFeedback = "Account & synced data permanently deleted.") }
        }
    }

    fun clearAuthFeedback() {
        _uiState.update { it.copy(authFeedback = null) }
    }

    class Factory(
        private val context: Context,
        private val repository: FootballRepository,
        private val prefsStore: UserPreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GoalPulseViewModel(context.applicationContext, repository, prefsStore) as T
        }
    }
}

