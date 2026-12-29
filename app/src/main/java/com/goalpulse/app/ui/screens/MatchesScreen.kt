package com.goalpulse.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalpulse.app.core.model.Fixture
import com.goalpulse.app.core.util.TimeAndRegionUtils
import com.goalpulse.app.data.monetization.GoalPulseBannerAd
import com.goalpulse.app.data.monetization.GoalPulseNativeAdCard
import com.goalpulse.app.ui.components.LeagueBadgeDot
import com.goalpulse.app.ui.components.LivePulseDot
import com.goalpulse.app.ui.components.MatchCard
import com.goalpulse.app.ui.theme.LiveCoral
import com.goalpulse.app.ui.theme.TrophyGold
import com.goalpulse.app.ui.viewmodel.GoalPulseUiState
import java.time.LocalDate

@Composable
fun MatchesScreen(
    state: GoalPulseUiState,
    onSelectDate: (LocalDate) -> Unit,
    onSelectLeague: (Int?) -> Unit,
    onToggleLiveOnly: () -> Unit,
    onToggleFollowingOnly: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleFavoriteMatch: (Int) -> Unit,
    onRefresh: () -> Unit,
    onMatchClick: (Int) -> Unit,
    onUpgradeClick: () -> Unit
) {
    var showSearch by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val dateOptions = remember(today) { (-1L..4L).map { today.plusDays(it) } }
    val liveCount = remember(state.fixtures) { state.fixtures.count { it.isLive } }

    val filteredFixtures = remember(
        state.fixtures, state.selectedDate, state.selectedLeagueFilterId,
        state.liveOnly, state.followingOnly, state.prefs.favoriteTeamIds,
        state.prefs.favoriteLeagueIds, state.searchQuery
    ) {
        TimeAndRegionUtils.filterMatches(
            fixtures = state.fixtures,
            selectedDate = state.selectedDate,
            selectedLeagueId = state.selectedLeagueFilterId,
            liveOnly = state.liveOnly,
            followingOnly = state.followingOnly,
            favoriteTeamIds = state.prefs.favoriteTeamIds,
            favoriteLeagueIds = state.prefs.favoriteLeagueIds,
            searchQuery = state.searchQuery
        )
    }

    val grouped = remember(filteredFixtures) {
        filteredFixtures.groupBy { it.leagueId }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.SportsSoccer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "GoalPulse",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (state.isSupabaseLive) "Live Supabase Sync" else "Interactive Live Feed • ${TimeAndRegionUtils.localizedSportWord(state.prefs.language)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showSearch = !showSearch; if (!showSearch) onSearchChange("") }) {
                    Icon(
                        if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onRefresh) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }

        // Expandable search bar
        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search teams or leagues...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Date strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(dateOptions) { date ->
                val selected = !state.liveOnly && state.selectedDate == date
                val label = TimeAndRegionUtils.formatRelativeDateLabel(date, today)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectDate(date) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                    )
                }
            }
        }

        // Quick filters: LIVE, Following, Leagues
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            if (state.liveOnly) LiveCoral.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            1.dp,
                            if (state.liveOnly) LiveCoral else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { onToggleLiveOnly() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LivePulseDot()
                    Text(
                        text = "LIVE ($liveCount)",
                        color = if (state.liveOnly) LiveCoral else MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            if (state.followingOnly) TrophyGold.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            1.dp,
                            if (state.followingOnly) TrophyGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { onToggleFollowingOnly() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.Star,
                        null,
                        tint = if (state.followingOnly) TrophyGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        "Following",
                        color = if (state.followingOnly) TrophyGold else MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                val allSelected = state.selectedLeagueFilterId == null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (allSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
                        .border(
                            1.dp,
                            if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { onSelectLeague(null) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        "All Leagues",
                        color = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            items(state.leagues, key = { it.id }) { league ->
                val selected = state.selectedLeagueFilterId == league.id
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
                        .border(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            RoundedCornerShape(99.dp)
                        )
                        .clickable { onSelectLeague(if (selected) null else league.id) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    LeagueBadgeDot(league.accentColor, league.shortName, size = 18.dp)
                    Text(
                        league.name,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Match List
        if (state.isLoading) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (filteredFixtures.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.SportsSoccer, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No matches for this filter", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "Try switching dates or tapping All Leagues to see today's schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            val flatEntries = buildList<Any> {
                var cardCounter = 0
                grouped.forEach { (leagueId, list) ->
                    val info = state.leagues.firstOrNull { it.id == leagueId }
                    add(LeagueHeaderItem(leagueId, list.first().leagueName, list.first().leagueCountry, info?.accentColor ?: "#00E676", info?.shortName ?: "PRO"))
                    list.forEach { fx ->
                        add(fx)
                        cardCounter += 1
                        if (!state.prefs.isPro && cardCounter % 6 == 0) {
                            add(NativeAdSlotItem)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(flatEntries) { _, item ->
                    when (item) {
                        is LeagueHeaderItem -> Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LeagueBadgeDot(item.accentHex, item.shortName, size = 24.dp)
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = item.country,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is Fixture -> MatchCard(
                            fixture = item,
                            isFavorite = item.fixtureId in state.prefs.favoriteMatchIds,
                            onToggleFavorite = { onToggleFavoriteMatch(item.fixtureId) },
                            onClick = { onMatchClick(item.fixtureId) }
                        )
                        is NativeAdSlotItem -> GoalPulseNativeAdCard(isPro = state.prefs.isPro, onUpgradeClick = onUpgradeClick)
                    }
                }
                item { Spacer(Modifier.height(10.dp)) }
            }
        }

        // Bottom AdMob Banner (hidden for Pro users)
        GoalPulseBannerAd(isPro = state.prefs.isPro)
    }
}

private data class LeagueHeaderItem(
    val id: Int,
    val name: String,
    val country: String,
    val accentHex: String,
    val shortName: String
)

private object NativeAdSlotItem

