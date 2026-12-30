package com.goalpulse.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.goalpulse.app.core.model.AppLanguage
import com.goalpulse.app.core.model.AppThemeMode
import com.goalpulse.app.core.model.NotificationPreferences
import com.goalpulse.app.core.model.PollVote
import com.goalpulse.app.core.model.WidgetMatchSnapshot
import com.goalpulse.app.core.util.TimeAndRegionUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "goalpulse_prefs")

data class StoredPrefs(
    val onboardingCompleted: Boolean = false,
    val favoriteLeagueIds: Set<Int> = setOf(39, 2, 140),
    val favoriteTeamIds: Set<Int> = setOf(42, 541),
    val favoriteMatchIds: Set<Int> = setOf(1001),
    val language: AppLanguage = AppLanguage.EN_GB,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val countryCode: String = TimeAndRegionUtils.detectUserCountryCode(),
    val isPro: Boolean = false,
    val h2hUnlockedFixtures: Set<Int> = emptySet(),
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val matchAlertIds: Set<Int> = setOf(1001),
    val localPollVotes: Map<Int, PollVote> = emptyMap(),
    val localUserName: String = "Guest Fan",
    val localUserEmail: String? = null,
    val localSignedIn: Boolean = false,
    val isEmailVerified: Boolean = false,
    val pendingVerificationEmail: String? = null,
    val localPredictionPoints: Int = 120,
    val localPredictionStreak: Int = 3
)

class UserPreferencesStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val FAV_LEAGUES = stringSetPreferencesKey("fav_leagues")
        val FAV_TEAMS = stringSetPreferencesKey("fav_teams")
        val FAV_MATCHES = stringSetPreferencesKey("fav_matches")
        val MATCH_ALERTS = stringSetPreferencesKey("match_alerts")
        val H2H_UNLOCKED = stringSetPreferencesKey("h2h_unlocked")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val COUNTRY = stringPreferencesKey("country_code")
        val IS_PRO = booleanPreferencesKey("is_pro")
        val NOTIF_JSON = stringPreferencesKey("notif_prefs_json")
        val POLL_VOTES_JSON = stringPreferencesKey("poll_votes_json")
        val LOCAL_SIGNED_IN = booleanPreferencesKey("local_signed_in")
        val LOCAL_EMAIL_VERIFIED = booleanPreferencesKey("local_email_verified")
        val LOCAL_PENDING_EMAIL = stringPreferencesKey("local_pending_verification_email")
        val LOCAL_USER_NAME = stringPreferencesKey("local_user_name")
        val LOCAL_USER_EMAIL = stringPreferencesKey("local_user_email")
        val LOCAL_POINTS = stringPreferencesKey("local_points")
        val LOCAL_STREAK = stringPreferencesKey("local_streak")
        val WIDGET_SNAPSHOT = stringPreferencesKey("widget_snapshot_json")
        val FCM_TOKEN = stringPreferencesKey("fcm_token")
    }

    val prefsFlow: Flow<StoredPrefs> = context.dataStore.data.map { p ->
        val notif = p[Keys.NOTIF_JSON]?.let {
            runCatching { json.decodeFromString<NotificationPreferences>(it) }.getOrNull()
        } ?: NotificationPreferences()

        val votes = p[Keys.POLL_VOTES_JSON]?.let {
            runCatching { json.decodeFromString<Map<Int, PollVote>>(it) }.getOrNull()
        } ?: emptyMap()

        StoredPrefs(
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            favoriteLeagueIds = p[Keys.FAV_LEAGUES]?.mapNotNull { it.toIntOrNull() }?.toSet()
                ?: setOf(39, 2, 140),
            favoriteTeamIds = p[Keys.FAV_TEAMS]?.mapNotNull { it.toIntOrNull() }?.toSet()
                ?: setOf(42, 541),
            favoriteMatchIds = p[Keys.FAV_MATCHES]?.mapNotNull { it.toIntOrNull() }?.toSet()
                ?: setOf(1001),
            matchAlertIds = p[Keys.MATCH_ALERTS]?.mapNotNull { it.toIntOrNull() }?.toSet()
                ?: setOf(1001),
            h2hUnlockedFixtures = p[Keys.H2H_UNLOCKED]?.mapNotNull { it.toIntOrNull() }?.toSet()
                ?: emptySet(),
            language = p[Keys.LANGUAGE]?.let { code ->
                AppLanguage.entries.firstOrNull { it.code == code }
            } ?: AppLanguage.EN_GB,
            themeMode = p[Keys.THEME]?.let { name ->
                runCatching { AppThemeMode.valueOf(name) }.getOrNull()
            } ?: AppThemeMode.DARK,
            countryCode = p[Keys.COUNTRY] ?: TimeAndRegionUtils.detectUserCountryCode(),
            isPro = p[Keys.IS_PRO] ?: false,
            notificationPrefs = notif,
            localPollVotes = votes,
            localSignedIn = p[Keys.LOCAL_SIGNED_IN] ?: false,
            isEmailVerified = p[Keys.LOCAL_EMAIL_VERIFIED] ?: false,
            pendingVerificationEmail = p[Keys.LOCAL_PENDING_EMAIL],
            localUserName = p[Keys.LOCAL_USER_NAME] ?: "Guest Fan",
            localUserEmail = p[Keys.LOCAL_USER_EMAIL],
            localPredictionPoints = p[Keys.LOCAL_POINTS]?.toIntOrNull() ?: 120,
            localPredictionStreak = p[Keys.LOCAL_STREAK]?.toIntOrNull() ?: 3
        )
    }

    suspend fun completeOnboarding(leagueIds: Set<Int>, teamIds: Set<Int>) {
        context.dataStore.edit { p ->
            p[Keys.ONBOARDING_DONE] = true
            p[Keys.FAV_LEAGUES] = leagueIds.map { it.toString() }.toSet()
            p[Keys.FAV_TEAMS] = teamIds.map { it.toString() }.toSet()
        }
    }

    suspend fun toggleFavoriteLeague(id: Int): Set<Int> {
        var result = emptySet<Int>()
        context.dataStore.edit { p ->
            val current = p[Keys.FAV_LEAGUES]?.mapNotNull { it.toIntOrNull() }?.toMutableSet()
                ?: mutableSetOf(39, 2, 140)
            if (!current.add(id)) current.remove(id)
            p[Keys.FAV_LEAGUES] = current.map { it.toString() }.toSet()
            result = current
        }
        return result
    }

    suspend fun toggleFavoriteTeam(id: Int): Set<Int> {
        var result = emptySet<Int>()
        context.dataStore.edit { p ->
            val current = p[Keys.FAV_TEAMS]?.mapNotNull { it.toIntOrNull() }?.toMutableSet()
                ?: mutableSetOf(42, 541)
            if (!current.add(id)) current.remove(id)
            p[Keys.FAV_TEAMS] = current.map { it.toString() }.toSet()
            result = current
        }
        return result
    }

    suspend fun toggleFavoriteMatch(id: Int): Set<Int> {
        var result = emptySet<Int>()
        context.dataStore.edit { p ->
            val current = p[Keys.FAV_MATCHES]?.mapNotNull { it.toIntOrNull() }?.toMutableSet()
                ?: mutableSetOf(1001)
            if (!current.add(id)) current.remove(id)
            p[Keys.FAV_MATCHES] = current.map { it.toString() }.toSet()
            result = current
        }
        return result
    }

    suspend fun toggleMatchAlert(fixtureId: Int, enabled: Boolean) {
        context.dataStore.edit { p ->
            val current = p[Keys.MATCH_ALERTS]?.mapNotNull { it.toIntOrNull() }?.toMutableSet()
                ?: mutableSetOf()
            if (enabled) current.add(fixtureId) else current.remove(fixtureId)
            p[Keys.MATCH_ALERTS] = current.map { it.toString() }.toSet()
        }
    }

    suspend fun unlockH2HForFixture(fixtureId: Int) {
        context.dataStore.edit { p ->
            val current = p[Keys.H2H_UNLOCKED]?.mapNotNull { it.toIntOrNull() }?.toMutableSet()
                ?: mutableSetOf()
            current.add(fixtureId)
            p[Keys.H2H_UNLOCKED] = current.map { it.toString() }.toSet()
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { p ->
            p[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { p ->
            p[Keys.THEME] = mode.name
        }
    }

    suspend fun setPro(isPro: Boolean) {
        context.dataStore.edit { p ->
            p[Keys.IS_PRO] = isPro
        }
    }

    suspend fun setNotificationPrefs(prefs: NotificationPreferences) {
        context.dataStore.edit { p ->
            p[Keys.NOTIF_JSON] = json.encodeToString(prefs)
        }
    }

    suspend fun savePollVote(fixtureId: Int, vote: PollVote, bonusPoints: Int = 10) {
        context.dataStore.edit { p ->
            val votes = p[Keys.POLL_VOTES_JSON]?.let {
                runCatching { json.decodeFromString<Map<Int, PollVote>>(it) }.getOrNull()
            }?.toMutableMap() ?: mutableMapOf()
            val isNew = !votes.containsKey(fixtureId)
            votes[fixtureId] = vote
            p[Keys.POLL_VOTES_JSON] = json.encodeToString(votes)
            if (isNew) {
                val currentPts = p[Keys.LOCAL_POINTS]?.toIntOrNull() ?: 120
                val currentStreak = p[Keys.LOCAL_STREAK]?.toIntOrNull() ?: 3
                p[Keys.LOCAL_POINTS] = (currentPts + bonusPoints).toString()
                p[Keys.LOCAL_STREAK] = (currentStreak + 1).toString()
            }
        }
    }

    suspend fun setLocalAuth(signedIn: Boolean, displayName: String, email: String?) {
        context.dataStore.edit { p ->
            p[Keys.LOCAL_SIGNED_IN] = signedIn
            p[Keys.LOCAL_USER_NAME] = displayName
            if (email != null) p[Keys.LOCAL_USER_EMAIL] = email else p.remove(Keys.LOCAL_USER_EMAIL)
            if (!signedIn) {
                p[Keys.LOCAL_EMAIL_VERIFIED] = false
                p.remove(Keys.LOCAL_PENDING_EMAIL)
            }
        }
    }

    suspend fun setPendingVerification(email: String, displayName: String) {
        context.dataStore.edit { p ->
            p[Keys.LOCAL_SIGNED_IN] = false
            p[Keys.LOCAL_EMAIL_VERIFIED] = false
            p[Keys.LOCAL_PENDING_EMAIL] = email
            p[Keys.LOCAL_USER_NAME] = displayName
            p[Keys.LOCAL_USER_EMAIL] = email
        }
    }

    suspend fun markEmailVerified(displayName: String, email: String) {
        context.dataStore.edit { p ->
            p[Keys.LOCAL_SIGNED_IN] = true
            p[Keys.LOCAL_EMAIL_VERIFIED] = true
            p.remove(Keys.LOCAL_PENDING_EMAIL)
            p[Keys.LOCAL_USER_NAME] = displayName
            p[Keys.LOCAL_USER_EMAIL] = email
        }
    }

    suspend fun clearAccountData() {
        context.dataStore.edit { p ->
            p[Keys.LOCAL_SIGNED_IN] = false
            p[Keys.LOCAL_EMAIL_VERIFIED] = false
            p.remove(Keys.LOCAL_PENDING_EMAIL)
            p[Keys.LOCAL_USER_NAME] = "Guest Fan"
            p.remove(Keys.LOCAL_USER_EMAIL)
            p.remove(Keys.POLL_VOTES_JSON)
            p.remove(Keys.FCM_TOKEN)
            p[Keys.LOCAL_POINTS] = "0"
            p[Keys.LOCAL_STREAK] = "0"
            p[Keys.IS_PRO] = false
        }
    }

    suspend fun saveFcmToken(token: String) {
        context.dataStore.edit { it[Keys.FCM_TOKEN] = token }
    }

    suspend fun saveWidgetSnapshot(snapshot: WidgetMatchSnapshot) {
        context.dataStore.edit { p ->
            p[Keys.WIDGET_SNAPSHOT] = json.encodeToString(snapshot)
        }
    }

    suspend fun readWidgetSnapshot(): WidgetMatchSnapshot? {
        val raw = context.dataStore.data.first()[Keys.WIDGET_SNAPSHOT] ?: return null
        return runCatching { json.decodeFromString<WidgetMatchSnapshot>(raw) }.getOrNull()
    }
}

