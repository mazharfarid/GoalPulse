package com.goalpulse.app.data.remote

import com.goalpulse.app.core.model.BroadcasterInfo
import com.goalpulse.app.core.model.Fixture
import com.goalpulse.app.core.model.FixtureStatus
import com.goalpulse.app.core.model.H2HMatch
import com.goalpulse.app.core.model.HighlightClip
import com.goalpulse.app.core.model.InjuryItem
import com.goalpulse.app.core.model.LeaderboardEntry
import com.goalpulse.app.core.model.LeagueInfo
import com.goalpulse.app.core.model.LeagueStandingTable
import com.goalpulse.app.core.model.LineupData
import com.goalpulse.app.core.model.MatchEvent
import com.goalpulse.app.core.model.MatchEventType
import com.goalpulse.app.core.model.MatchScore
import com.goalpulse.app.core.model.MatchStats
import com.goalpulse.app.core.model.NewsItem
import com.goalpulse.app.core.model.NewsRegion
import com.goalpulse.app.core.model.PlayerLineup
import com.goalpulse.app.core.model.PollSummary
import com.goalpulse.app.core.model.ReactionCounts
import com.goalpulse.app.core.model.StandingRow
import com.goalpulse.app.core.model.TeamInfo
import com.goalpulse.app.core.model.TopPlayerStat
import java.time.Instant
import java.time.temporal.ChronoUnit

object DemoFootballDataSource {

    val leagues: List<LeagueInfo> = listOf(
        LeagueInfo(39, "Premier League", "EPL", "England", "#A855F7", "#2A124C"),
        LeagueInfo(2, "UEFA Champions League", "UCL", "Europe", "#38BDF8", "#0C2D57"),
        LeagueInfo(140, "La Liga", "LAL", "Spain", "#F97316", "#431407"),
        LeagueInfo(135, "Serie A", "SER", "Italy", "#22D3EE", "#083344"),
        LeagueInfo(78, "Bundesliga", "BUN", "Germany", "#EF4444", "#450A0A"),
        LeagueInfo(61, "Ligue 1", "L1", "France", "#10B981", "#064E3B"),
        LeagueInfo(307, "Saudi Pro League", "SPL", "Saudi Arabia", "#00E676", "#063D24"),
        LeagueInfo(253, "MLS", "MLS", "United States", "#3B82F6", "#172554")
    )

    val teams: List<TeamInfo> = listOf(
        TeamInfo(42, "Arsenal", "ARS", "#EF0107", "#7A0004"),
        TeamInfo(40, "Liverpool", "LIV", "#C8102E", "#5C0615"),
        TeamInfo(50, "Man City", "MCI", "#6CABDD", "#1C2C5B"),
        TeamInfo(49, "Chelsea", "CHE", "#034694", "#0B2447"),
        TeamInfo(33, "Man United", "MUN", "#DA291C", "#4B0B07"),
        TeamInfo(541, "Real Madrid", "RMA", "#FBBF24", "#1E293B"),
        TeamInfo(529, "Barcelona", "BAR", "#A50044", "#004D98"),
        TeamInfo(505, "Inter Milan", "INT", "#2563EB", "#0F172A"),
        TeamInfo(489, "AC Milan", "ACM", "#DC2626", "#18181B"),
        TeamInfo(157, "Bayern Munich", "FCB", "#DC052D", "#0066B2"),
        TeamInfo(165, "Dortmund", "BVB", "#FDE100", "#18181B"),
        TeamInfo(85, "PSG", "PSG", "#1D4ED8", "#991B1B"),
        TeamInfo(2932, "Al-Hilal", "HIL", "#2563EB", "#0B1F4B"),
        TeamInfo(2939, "Al-Nassr", "NAS", "#FACC15", "#1E3A8A"),
        TeamInfo(9568, "Inter Miami", "MIA", "#F472B6", "#111827"),
        TeamInfo(1613, "LAFC", "LAF", "#D4AF37", "#111827")
    )

    private fun team(id: Int): TeamInfo = teams.first { it.id == id }

    private fun defaultBroadcasters(uk: String, us: String, ksa: String, eu: String): List<BroadcasterInfo> = listOf(
        BroadcasterInfo("GB", uk, "Official UK broadcaster"),
        BroadcasterInfo("US", us, "Official USA broadcaster"),
        BroadcasterInfo("SA", ksa, "Official KSA / MENA broadcaster"),
        BroadcasterInfo("ES", eu, "Official EU broadcaster"),
        BroadcasterInfo("DE", eu, "Official EU broadcaster")
    )

    private fun sampleArsenalLineup() = LineupData(
        homeFormation = "4-3-3",
        awayFormation = "4-2-3-1",
        confirmed = true,
        homeStarting = listOf(
            PlayerLineup(22, "Raya", "GK", 7.4, 0.50f, 0.12f),
            PlayerLineup(4, "White", "DEF", 7.2, 0.84f, 0.30f),
            PlayerLineup(2, "Saliba", "DEF", 7.8, 0.61f, 0.28f),
            PlayerLineup(6, "Gabriel", "DEF", 7.6, 0.39f, 0.28f),
            PlayerLineup(12, "Timber", "DEF", 7.3, 0.16f, 0.30f),
            PlayerLineup(8, "Odegaard", "MID", 8.6, 0.72f, 0.55f),
            PlayerLineup(41, "Rice", "MID", 8.1, 0.50f, 0.50f),
            PlayerLineup(23, "Merino", "MID", 7.1, 0.28f, 0.55f),
            PlayerLineup(7, "Saka", "FWD", 8.9, 0.79f, 0.80f),
            PlayerLineup(29, "Havertz", "FWD", 7.5, 0.50f, 0.84f),
            PlayerLineup(11, "Martinelli", "FWD", 7.4, 0.21f, 0.80f)
        ),
        awayStarting = listOf(
            PlayerLineup(1, "Alisson", "GK", 7.5, 0.50f, 0.12f),
            PlayerLineup(66, "Alexander-Arnold", "DEF", 7.6, 0.84f, 0.30f),
            PlayerLineup(5, "Konate", "DEF", 7.2, 0.61f, 0.28f),
            PlayerLineup(4, "Van Dijk", "DEF", 7.9, 0.39f, 0.28f),
            PlayerLineup(26, "Robertson", "DEF", 7.0, 0.16f, 0.30f),
            PlayerLineup(38, "Gravenberch", "MID", 7.4, 0.62f, 0.48f),
            PlayerLineup(10, "Mac Allister", "MID", 7.5, 0.38f, 0.48f),
            PlayerLineup(11, "Salah", "FWD", 8.4, 0.80f, 0.70f),
            PlayerLineup(8, "Szoboszlai", "MID", 7.2, 0.50f, 0.66f),
            PlayerLineup(7, "Diaz", "FWD", 7.3, 0.20f, 0.70f),
            PlayerLineup(9, "Nunez", "FWD", 6.9, 0.50f, 0.86f)
        ),
        homeBench = listOf(
            PlayerLineup(19, "Trossard", "FWD", 7.0),
            PlayerLineup(5, "Partey", "MID", 6.8),
            PlayerLineup(33, "Calafiori", "DEF", 6.9)
        ),
        awayBench = listOf(
            PlayerLineup(18, "Gakpo", "FWD", 7.0),
            PlayerLineup(20, "Jota", "FWD", 7.1),
            PlayerLineup(17, "Jones", "MID", 6.8)
        ),
        injuries = listOf(
            InjuryItem("T. Tomiyasu", "home", "Knee injury", "Out"),
            InjuryItem("H. Elliott", "away", "Match fitness", "Doubtful")
        )
    )

    private fun sampleGenericLineup(homePrefix: String, awayPrefix: String) = LineupData(
        homeFormation = "4-3-3",
        awayFormation = "4-2-3-1",
        confirmed = true,
        homeStarting = listOf(
            PlayerLineup(1, "GK $homePrefix", "GK", 7.1, 0.50f, 0.12f),
            PlayerLineup(2, "RB $homePrefix", "DEF", 7.0, 0.83f, 0.30f),
            PlayerLineup(4, "CB $homePrefix", "DEF", 7.4, 0.61f, 0.28f),
            PlayerLineup(5, "CB $homePrefix", "DEF", 7.3, 0.39f, 0.28f),
            PlayerLineup(3, "LB $homePrefix", "DEF", 7.1, 0.17f, 0.30f),
            PlayerLineup(8, "CM $homePrefix", "MID", 7.8, 0.72f, 0.55f),
            PlayerLineup(6, "CDM $homePrefix", "MID", 7.5, 0.50f, 0.50f),
            PlayerLineup(10, "CAM $homePrefix", "MID", 8.0, 0.28f, 0.55f),
            PlayerLineup(7, "RW $homePrefix", "FWD", 8.2, 0.78f, 0.80f),
            PlayerLineup(9, "ST $homePrefix", "FWD", 8.1, 0.50f, 0.84f),
            PlayerLineup(11, "LW $homePrefix", "FWD", 7.6, 0.22f, 0.80f)
        ),
        awayStarting = listOf(
            PlayerLineup(1, "GK $awayPrefix", "GK", 7.2, 0.50f, 0.12f),
            PlayerLineup(2, "RB $awayPrefix", "DEF", 7.1, 0.83f, 0.30f),
            PlayerLineup(4, "CB $awayPrefix", "DEF", 7.3, 0.61f, 0.28f),
            PlayerLineup(5, "CB $awayPrefix", "DEF", 7.2, 0.39f, 0.28f),
            PlayerLineup(3, "LB $awayPrefix", "DEF", 6.9, 0.17f, 0.30f),
            PlayerLineup(6, "DM $awayPrefix", "MID", 7.4, 0.62f, 0.48f),
            PlayerLineup(8, "DM $awayPrefix", "MID", 7.3, 0.38f, 0.48f),
            PlayerLineup(7, "RW $awayPrefix", "FWD", 7.8, 0.80f, 0.70f),
            PlayerLineup(10, "AM $awayPrefix", "MID", 7.6, 0.50f, 0.66f),
            PlayerLineup(11, "LW $awayPrefix", "FWD", 7.5, 0.20f, 0.70f),
            PlayerLineup(9, "ST $awayPrefix", "FWD", 8.3, 0.50f, 0.86f)
        )
    )

    fun fixtures(now: Instant = Instant.now()): List<Fixture> = listOf(
        // LIVE 1 - Premier League
        Fixture(
            fixtureId = 1001,
            leagueId = 39,
            leagueName = "Premier League",
            leagueCountry = "England",
            roundName = "Matchweek 19",
            venueName = "Emirates Stadium, London",
            kickoffUtc = now.minus(67, ChronoUnit.MINUTES).toString(),
            status = FixtureStatus.LIVE,
            rawStatusCode = "2H",
            elapsed = 67,
            homeTeam = team(42),
            awayTeam = team(40),
            score = MatchScore(2, 1, 1, 1),
            events = listOf(
                MatchEvent(14, null, MatchEventType.GOAL, "home", "B. Saka", "Assist: M. Odegaard"),
                MatchEvent(24, null, MatchEventType.YELLOW_CARD, "away", "I. Konate", "Tactical foul"),
                MatchEvent(31, null, MatchEventType.GOAL, "away", "M. Salah", "Assist: T. Alexander-Arnold"),
                MatchEvent(44, null, MatchEventType.VAR, "home", "VAR Check", "Penalty appeal overturned"),
                MatchEvent(58, null, MatchEventType.GOAL, "home", "M. Odegaard", "Curled edge-of-box strike"),
                MatchEvent(63, null, MatchEventType.SUBSTITUTION, "away", "D. Jota", "Replaces D. Nunez")
            ),
            stats = MatchStats(
                possessionHome = 54, shotsHome = 14, shotsAway = 10,
                onTargetHome = 6, onTargetAway = 4, xgHome = 2.12, xgAway = 1.41,
                cornersHome = 7, cornersAway = 4, foulsHome = 8, foulsAway = 11,
                offsidesHome = 2, offsidesAway = 3, passAccuracyHome = 89, passAccuracyAway = 85
            ),
            lineups = sampleArsenalLineup(),
            h2h = listOf(
                H2HMatch("Oct 2026", "Premier League", "Liverpool", "Arsenal", 2, 2),
                H2HMatch("Feb 2026", "Premier League", "Arsenal", "Liverpool", 3, 1),
                H2HMatch("Jan 2026", "FA Cup", "Arsenal", "Liverpool", 0, 2),
                H2HMatch("Dec 2025", "Premier League", "Liverpool", "Arsenal", 1, 1),
                H2HMatch("Apr 2025", "Premier League", "Liverpool", "Arsenal", 2, 2)
            ),
            homeForm = listOf("W", "W", "D", "W", "W"),
            awayForm = listOf("W", "D", "W", "W", "L"),
            broadcasters = defaultBroadcasters("Sky Sports Premier League", "Peacock / USA Network", "beIN Sports MENA", "DAZN"),
            highlights = listOf(
                HighlightClip(
                    "hl-1001", "Extended Goals & Drama: Arsenal vs Liverpool", "Premier League",
                    "04:18", "Official League Channel", "https://www.premierleague.com/video",
                    "https://images.unsplash.com/photo-1522778119026-d647f0596c20?w=900", "Goals"
                )
            ),
            momentum = listOf(8, 22, 42, 30, 12, -16, -34, -18, 10, 24, 38, 16, -12, 46, 32, 20)
        ),
        // LIVE 2 - UEFA Champions League
        Fixture(
            fixtureId = 1002,
            leagueId = 2,
            leagueName = "UEFA Champions League",
            leagueCountry = "Europe",
            roundName = "League Phase • MD6",
            venueName = "Santiago Bernabeu, Madrid",
            kickoffUtc = now.minus(45, ChronoUnit.MINUTES).toString(),
            status = FixtureStatus.HALFTIME,
            rawStatusCode = "HT",
            elapsed = 45,
            homeTeam = team(541),
            awayTeam = team(50),
            score = MatchScore(1, 1, 1, 1),
            events = listOf(
                MatchEvent(19, null, MatchEventType.GOAL, "away", "E. Haaland", "Near-post header"),
                MatchEvent(29, null, MatchEventType.GOAL, "home", "K. Mbappe", "Solo run finish"),
                MatchEvent(41, null, MatchEventType.YELLOW_CARD, "home", "J. Bellingham", "Late challenge")
            ),
            stats = MatchStats(
                possessionHome = 47, shotsHome = 9, shotsAway = 8,
                onTargetHome = 4, onTargetAway = 3, xgHome = 1.24, xgAway = 1.09,
                cornersHome = 3, cornersAway = 5, foulsHome = 6, foulsAway = 5,
                offsidesHome = 1, offsidesAway = 2, passAccuracyHome = 90, passAccuracyAway = 92
            ),
            lineups = sampleGenericLineup("RMA", "MCI"),
            h2h = listOf(
                H2HMatch("Apr 2026", "Champions League", "Man City", "Real Madrid", 1, 1),
                H2HMatch("Apr 2026", "Champions League", "Real Madrid", "Man City", 3, 3),
                H2HMatch("May 2025", "Champions League", "Man City", "Real Madrid", 4, 0)
            ),
            homeForm = listOf("W", "W", "W", "D", "W"),
            awayForm = listOf("W", "L", "D", "W", "W"),
            broadcasters = defaultBroadcasters("TNT Sports 1", "Paramount+", "beIN Sports 1", "Movistar+"),
            highlights = listOf(
                HighlightClip(
                    "hl-1002", "Mbappe vs Haaland: First-Half Strikes", "Champions League",
                    "02:55", "UEFA.tv Official", "https://www.uefa.tv/",
                    "https://images.unsplash.com/photo-1574629810360-7efbbe195018?w=900", "Verified"
                )
            ),
            momentum = listOf(-10, -25, -42, -18, 22, 44, 34, 12, -8, 16)
        ),
        // LIVE 3 - Saudi Pro League
        Fixture(
            fixtureId = 1003,
            leagueId = 307,
            leagueName = "Saudi Pro League",
            leagueCountry = "Saudi Arabia",
            roundName = "Riyadh Derby • Rd 15",
            venueName = "Kingdom Arena, Riyadh",
            kickoffUtc = now.minus(74, ChronoUnit.MINUTES).toString(),
            status = FixtureStatus.LIVE,
            rawStatusCode = "2H",
            elapsed = 74,
            homeTeam = team(2932),
            awayTeam = team(2939),
            score = MatchScore(3, 2, 2, 1),
            events = listOf(
                MatchEvent(12, null, MatchEventType.GOAL, "home", "A. Mitrovic", "Powered header"),
                MatchEvent(26, null, MatchEventType.GOAL, "away", "C. Ronaldo", "Free-kick stunner"),
                MatchEvent(39, null, MatchEventType.GOAL, "home", "S. Al-Dawsari", "Low finish"),
                MatchEvent(61, null, MatchEventType.GOAL, "away", "S. Mane", "Back-post tap-in"),
                MatchEvent(71, null, MatchEventType.PENALTY, "home", "R. Neves", "Penalty goal")
            ),
            stats = MatchStats(
                possessionHome = 56, shotsHome = 15, shotsAway = 11,
                onTargetHome = 7, onTargetAway = 5, xgHome = 2.55, xgAway = 1.72,
                cornersHome = 6, cornersAway = 4, foulsHome = 9, foulsAway = 12,
                offsidesHome = 2, offsidesAway = 2, passAccuracyHome = 88, passAccuracyAway = 83
            ),
            lineups = sampleGenericLineup("HIL", "NAS"),
            h2h = listOf(
                H2HMatch("Nov 2026", "Saudi Pro League", "Al-Nassr", "Al-Hilal", 1, 1),
                H2HMatch("Aug 2026", "Saudi Super Cup", "Al-Hilal", "Al-Nassr", 4, 1)
            ),
            homeForm = listOf("W", "W", "W", "W", "D"),
            awayForm = listOf("W", "D", "W", "L", "W"),
            broadcasters = defaultBroadcasters("DAZN UK", "FOX Sports 2", "SSC 1 HD", "DAZN"),
            highlights = listOf(
                HighlightClip(
                    "hl-1003", "Riyadh Derby Five-Goal Thriller", "Saudi Pro League",
                    "05:02", "SPL Official", "https://spl.com.sa/",
                    "https://images.unsplash.com/photo-1508098682722-e99c643e7f76?w=900", "Derby"
                )
            ),
            momentum = listOf(18, 35, -24, -14, 30, 26, -20, -32, 40, 22)
        ),
        // UPCOMING TODAY - La Liga
        Fixture(
            fixtureId = 1004,
            leagueId = 140,
            leagueName = "La Liga",
            leagueCountry = "Spain",
            roundName = "Matchday 18",
            venueName = "Spotify Camp Nou, Barcelona",
            kickoffUtc = now.plus(2, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.UPCOMING,
            rawStatusCode = "NS",
            homeTeam = team(529),
            awayTeam = team(85),
            score = MatchScore(0, 0),
            lineups = sampleGenericLineup("BAR", "PSG"),
            h2h = listOf(
                H2HMatch("Apr 2026", "Champions League", "Barcelona", "PSG", 1, 4),
                H2HMatch("Apr 2026", "Champions League", "PSG", "Barcelona", 2, 3)
            ),
            homeForm = listOf("W", "W", "L", "W", "W"),
            awayForm = listOf("W", "D", "W", "W", "W"),
            broadcasters = defaultBroadcasters("Premier Sports 1", "ESPN+", "beIN Sports 3", "DAZN LaLiga")
        ),
        // UPCOMING TODAY - Serie A
        Fixture(
            fixtureId = 1005,
            leagueId = 135,
            leagueName = "Serie A",
            leagueCountry = "Italy",
            roundName = "Derby della Madonnina",
            venueName = "San Siro, Milan",
            kickoffUtc = now.plus(3, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.UPCOMING,
            rawStatusCode = "NS",
            homeTeam = team(505),
            awayTeam = team(489),
            score = MatchScore(0, 0),
            lineups = sampleGenericLineup("INT", "ACM"),
            homeForm = listOf("W", "W", "W", "D", "W"),
            awayForm = listOf("D", "W", "L", "W", "D"),
            broadcasters = defaultBroadcasters("TNT Sports 2", "Paramount+", "AD Sports Premium", "DAZN Italia")
        ),
        // UPCOMING TODAY - MLS
        Fixture(
            fixtureId = 1006,
            leagueId = 253,
            leagueName = "MLS",
            leagueCountry = "United States",
            roundName = "Showcase Match",
            venueName = "Chase Stadium, Fort Lauderdale",
            kickoffUtc = now.plus(4, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.UPCOMING,
            rawStatusCode = "NS",
            homeTeam = team(9568),
            awayTeam = team(1613),
            score = MatchScore(0, 0),
            lineups = sampleGenericLineup("MIA", "LAF"),
            homeForm = listOf("W", "W", "D", "W", "W"),
            awayForm = listOf("W", "L", "W", "W", "D"),
            broadcasters = defaultBroadcasters("MLS Season Pass", "Apple TV • MLS Season Pass", "Apple TV", "Apple TV")
        ),
        // FINISHED TODAY - Bundesliga
        Fixture(
            fixtureId = 1007,
            leagueId = 78,
            leagueName = "Bundesliga",
            leagueCountry = "Germany",
            roundName = "Der Klassiker • MD16",
            venueName = "Allianz Arena, Munich",
            kickoffUtc = now.minus(4, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.FINISHED,
            rawStatusCode = "FT",
            elapsed = 90,
            homeTeam = team(157),
            awayTeam = team(165),
            score = MatchScore(3, 1, 2, 0),
            events = listOf(
                MatchEvent(18, null, MatchEventType.GOAL, "home", "H. Kane", "Clinical finish"),
                MatchEvent(37, null, MatchEventType.GOAL, "home", "J. Musiala", "Dribble & shot"),
                MatchEvent(66, null, MatchEventType.GOAL, "away", "S. Guirassy", "Header from corner"),
                MatchEvent(88, null, MatchEventType.GOAL, "home", "M. Olise", "Breakaway goal")
            ),
            stats = MatchStats(
                possessionHome = 61, shotsHome = 18, shotsAway = 9,
                onTargetHome = 8, onTargetAway = 3, xgHome = 2.84, xgAway = 0.96,
                cornersHome = 8, cornersAway = 2, foulsHome = 7, foulsAway = 10,
                offsidesHome = 1, offsidesAway = 2, passAccuracyHome = 91, passAccuracyAway = 84
            ),
            lineups = sampleGenericLineup("FCB", "BVB"),
            homeForm = listOf("W", "W", "W", "W", "W"),
            awayForm = listOf("W", "L", "W", "D", "L"),
            broadcasters = defaultBroadcasters("Sky Sports Mix", "ESPN+", "Shahid / MBC", "Sky Sport DE"),
            highlights = listOf(
                HighlightClip(
                    "hl-1007", "Der Klassiker Highlights: Bayern 3-1 Dortmund", "Bundesliga",
                    "03:42", "Bundesliga Official", "https://www.bundesliga.com/en/bundesliga/videos",
                    "https://images.unsplash.com/photo-1518091043644-c1d4457512c6?w=900", "Full Highlights"
                )
            )
        ),
        // YESTERDAY
        Fixture(
            fixtureId = 1008,
            leagueId = 39,
            leagueName = "Premier League",
            leagueCountry = "England",
            roundName = "Matchweek 18",
            venueName = "Stamford Bridge, London",
            kickoffUtc = now.minus(26, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.FINISHED,
            rawStatusCode = "FT",
            elapsed = 90,
            homeTeam = team(49),
            awayTeam = team(33),
            score = MatchScore(2, 0, 1, 0),
            events = listOf(
                MatchEvent(23, null, MatchEventType.GOAL, "home", "C. Palmer", "Left-foot curler"),
                MatchEvent(79, null, MatchEventType.GOAL, "home", "N. Jackson", "Fast counter")
            ),
            homeForm = listOf("W", "W", "D", "W", "L"),
            awayForm = listOf("L", "D", "W", "L", "L"),
            broadcasters = defaultBroadcasters("Sky Sports Main Event", "USA Network", "beIN Sports 1", "DAZN")
        ),
        // TOMORROW
        Fixture(
            fixtureId = 1009,
            leagueId = 2,
            leagueName = "UEFA Champions League",
            leagueCountry = "Europe",
            roundName = "League Phase • MD6",
            venueName = "Parc des Princes, Paris",
            kickoffUtc = now.plus(25, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.UPCOMING,
            rawStatusCode = "NS",
            homeTeam = team(85),
            awayTeam = team(157),
            score = MatchScore(0, 0),
            homeForm = listOf("W", "W", "D", "W", "W"),
            awayForm = listOf("W", "W", "W", "L", "W"),
            broadcasters = defaultBroadcasters("TNT Sports 1", "Paramount+", "beIN Sports 1", "Canal+")
        ),
        Fixture(
            fixtureId = 1010,
            leagueId = 39,
            leagueName = "Premier League",
            leagueCountry = "England",
            roundName = "Matchweek 20",
            venueName = "Etihad Stadium, Manchester",
            kickoffUtc = now.plus(28, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.UPCOMING,
            rawStatusCode = "NS",
            homeTeam = team(50),
            awayTeam = team(49),
            score = MatchScore(0, 0),
            homeForm = listOf("W", "D", "W", "W", "W"),
            awayForm = listOf("W", "W", "D", "W", "L"),
            broadcasters = defaultBroadcasters("Sky Sports Premier League", "Peacock", "beIN Sports MENA", "DAZN")
        ),
        // DAY +2
        Fixture(
            fixtureId = 1011,
            leagueId = 140,
            leagueName = "La Liga",
            leagueCountry = "Spain",
            roundName = "El Clasico",
            venueName = "Santiago Bernabeu, Madrid",
            kickoffUtc = now.plus(50, ChronoUnit.HOURS).toString(),
            status = FixtureStatus.UPCOMING,
            rawStatusCode = "NS",
            homeTeam = team(541),
            awayTeam = team(529),
            score = MatchScore(0, 0),
            homeForm = listOf("W", "W", "W", "D", "W"),
            awayForm = listOf("W", "W", "L", "W", "W"),
            broadcasters = defaultBroadcasters("Premier Sports 1", "ESPN+", "beIN Sports 1", "DAZN LaLiga")
        )
    )

    fun standings(): List<LeagueStandingTable> = listOf(
        LeagueStandingTable(
            league = leagues[0],
            rows = listOf(
                StandingRow(1, team(42), 19, 13, 4, 2, 41, 17, 43, listOf("W", "W", "D", "W", "W"), "UCL"),
                StandingRow(2, team(40), 19, 12, 5, 2, 39, 18, 41, listOf("W", "D", "W", "W", "L"), "UCL"),
                StandingRow(3, team(50), 19, 12, 3, 4, 42, 22, 39, listOf("W", "L", "W", "D", "W"), "UCL"),
                StandingRow(4, team(49), 19, 10, 5, 4, 34, 21, 35, listOf("W", "W", "D", "L", "W"), "UCL"),
                StandingRow(5, team(33), 19, 8, 5, 6, 26, 24, 29, listOf("L", "W", "D", "W", "L"), "UEL")
            ),
            topScorers = listOf(
                TopPlayerStat(1, "E. Haaland", "Man City", "#6CABDD", 16, "19 Apps"),
                TopPlayerStat(2, "M. Salah", "Liverpool", "#C8102E", 14, "19 Apps"),
                TopPlayerStat(3, "B. Saka", "Arsenal", "#EF0107", 11, "18 Apps"),
                TopPlayerStat(4, "C. Palmer", "Chelsea", "#034694", 10, "19 Apps")
            ),
            topAssists = listOf(
                TopPlayerStat(1, "M. Odegaard", "Arsenal", "#EF0107", 9, "18 Apps"),
                TopPlayerStat(2, "B. Saka", "Arsenal", "#EF0107", 8, "18 Apps"),
                TopPlayerStat(3, "T. Alexander-Arnold", "Liverpool", "#C8102E", 7, "19 Apps")
            )
        ),
        LeagueStandingTable(
            league = leagues[1],
            rows = listOf(
                StandingRow(1, team(40), 6, 5, 1, 0, 14, 4, 16, listOf("W", "W", "W", "D", "W"), "UCL"),
                StandingRow(2, team(529), 6, 5, 0, 1, 18, 6, 15, listOf("W", "W", "L", "W", "W"), "UCL"),
                StandingRow(3, team(541), 6, 4, 1, 1, 13, 7, 13, listOf("W", "D", "W", "W", "W"), "UCL"),
                StandingRow(4, team(157), 6, 4, 0, 2, 15, 8, 12, listOf("W", "W", "L", "W", "W"), "UCL"),
                StandingRow(5, team(50), 6, 3, 2, 1, 12, 8, 11, listOf("D", "W", "W", "D", "L"), "UCL")
            ),
            topScorers = listOf(
                TopPlayerStat(1, "K. Mbappe", "Real Madrid", "#FBBF24", 7, "6 Apps"),
                TopPlayerStat(2, "E. Haaland", "Man City", "#6CABDD", 6, "6 Apps"),
                TopPlayerStat(3, "H. Kane", "Bayern Munich", "#DC052D", 6, "6 Apps")
            ),
            topAssists = listOf(
                TopPlayerStat(1, "L. Yamal", "Barcelona", "#A50044", 5, "6 Apps"),
                TopPlayerStat(2, "J. Bellingham", "Real Madrid", "#FBBF24", 4, "6 Apps")
            )
        ),
        LeagueStandingTable(
            league = leagues[6],
            rows = listOf(
                StandingRow(1, team(2932), 15, 13, 2, 0, 41, 11, 41, listOf("W", "W", "W", "W", "D"), "UCL"),
                StandingRow(2, team(2939), 15, 11, 3, 1, 36, 14, 36, listOf("W", "W", "D", "W", "W"), "UCL"),
                StandingRow(3, team(42), 15, 9, 3, 3, 28, 16, 30, listOf("W", "D", "L", "W", "W"), "")
            ),
            topScorers = listOf(
                TopPlayerStat(1, "C. Ronaldo", "Al-Nassr", "#FACC15", 15, "14 Apps"),
                TopPlayerStat(2, "A. Mitrovic", "Al-Hilal", "#2563EB", 14, "15 Apps")
            ),
            topAssists = listOf(
                TopPlayerStat(1, "S. Al-Dawsari", "Al-Hilal", "#2563EB", 8, "15 Apps"),
                TopPlayerStat(2, "S. Mane", "Al-Nassr", "#FACC15", 6, "14 Apps")
            )
        ),
        LeagueStandingTable(
            league = leagues[7],
            rows = listOf(
                StandingRow(1, team(9568), 20, 14, 4, 2, 48, 22, 46, listOf("W", "W", "D", "W", "W"), "UCL"),
                StandingRow(2, team(1613), 20, 12, 4, 4, 39, 25, 40, listOf("W", "L", "W", "W", "D"), "UCL")
            ),
            topScorers = listOf(
                TopPlayerStat(1, "L. Messi", "Inter Miami", "#F472B6", 17, "16 Apps")
            ),
            topAssists = listOf(
                TopPlayerStat(1, "L. Messi", "Inter Miami", "#F472B6", 12, "16 Apps")
            )
        )
    )

    fun news(now: Instant = Instant.now()): List<NewsItem> = listOf(
        NewsItem(
            id = "n1",
            title = "Premier League title showdown: Tactical breakdown as Arsenal edge ahead",
            summary = "High pressing and crisp wide rotations defined a captivating night in North London as Arsenal took control of the title race. Both sides still have major fixtures ahead in a packed winter run.",
            imageUrl = "https://images.unsplash.com/photo-1522778119026-d647f0596c20?w=1000",
            sourceName = "BBC Sport",
            sourceUrl = "https://www.bbc.com/sport/football",
            trendKeyword = "Premier League",
            region = NewsRegion.UK,
            isTrending = true,
            trendScore = 97,
            publishedAtUtc = now.minus(28, ChronoUnit.MINUTES).toString()
        ),
        NewsItem(
            id = "n2",
            title = "Mbappe vs Haaland: Champions League rivals trade sensational first-half strikes",
            summary = "Two of world football's brightest superstars lit up the Bernabeu under the European lights. Real Madrid and Manchester City remain locked in a thrilling tactical chess match.",
            imageUrl = "https://images.unsplash.com/photo-1574629810360-7efbbe195018?w=1000",
            sourceName = "The Guardian Football",
            sourceUrl = "https://www.theguardian.com/football/championsleague",
            trendKeyword = "Champions League",
            region = NewsRegion.EU,
            isTrending = true,
            trendScore = 95,
            publishedAtUtc = now.minus(52, ChronoUnit.MINUTES).toString()
        ),
        NewsItem(
            id = "n3",
            title = "Riyadh Derby delivers five-goal spectacle watched around the globe",
            summary = "Al-Hilal and Al-Nassr produced breathless end-to-end drama featuring a signature free-kick and a late decisive penalty. Saudi Pro League viewership hit fresh international highs.",
            imageUrl = "https://images.unsplash.com/photo-1508098682722-e99c643e7f76?w=1000",
            sourceName = "Goal.com",
            sourceUrl = "https://www.goal.com/en/saudi-pro-league",
            trendKeyword = "Saudi Pro League",
            region = NewsRegion.KSA,
            isTrending = true,
            trendScore = 91,
            publishedAtUtc = now.minus(90, ChronoUnit.MINUTES).toString()
        ),
        NewsItem(
            id = "n4",
            title = "MLS clubs prepare ambitious European signings ahead of winter transfer window",
            summary = "Contenders across both conferences are evaluating designated-player options from La Liga and the Premier League. Inter Miami leads the headline chatter ahead of the new campaign.",
            imageUrl = "https://images.unsplash.com/photo-1518091043644-c1d4457512c6?w=1000",
            sourceName = "ESPN Soccer",
            sourceUrl = "https://www.espn.com/soccer/",
            trendKeyword = "MLS Transfers",
            region = NewsRegion.US,
            isTrending = true,
            trendScore = 88,
            publishedAtUtc = now.minus(2, ChronoUnit.HOURS).toString()
        ),
        NewsItem(
            id = "n5",
            title = "Transfer wire: Top midfield targets monitored by Chelsea, Bayern and PSG",
            summary = "Scouts have ramped up late-autumn checks across Europe as several breakout youngsters draw Premier League and Champions League interest. Clubs expect decisive talks in January.",
            imageUrl = "https://images.unsplash.com/photo-1431324155629-1a6deb1dec8d?w=1000",
            sourceName = "Sky Sports",
            sourceUrl = "https://www.skysports.com/football/transfer-centre",
            trendKeyword = "Transfers",
            region = NewsRegion.UK,
            isTrending = true,
            trendScore = 84,
            publishedAtUtc = now.minus(3, ChronoUnit.HOURS).toString()
        ),
        NewsItem(
            id = "n6",
            title = "El Clasico buildup: Key midfield battles set to decide Madrid showdown",
            summary = "Barcelona's youthful pressing unit faces its sternest away test against Real Madrid's lethal counter-attack. Managers emphasized composure in the final third ahead of kickoff.",
            imageUrl = "https://images.unsplash.com/photo-1560272564-c83b66b1ad12?w=1000",
            sourceName = "ESPN Soccer",
            sourceUrl = "https://www.espn.com/soccer/league/_/name/esp.1",
            trendKeyword = "El Clasico",
            region = NewsRegion.EU,
            isTrending = true,
            trendScore = 82,
            publishedAtUtc = now.minus(4, ChronoUnit.HOURS).toString()
        ),
        NewsItem(
            id = "n7",
            title = "USMNT stars surge in European club form ahead of international window",
            summary = "Multiple American internationals posted goal contributions across Italy, Germany and England this week. Coaches hailed their growing consistency in top-five leagues.",
            imageUrl = "https://images.unsplash.com/photo-1579952363873-27f3bade9f55?w=1000",
            sourceName = "ESPN Soccer",
            sourceUrl = "https://www.espn.com/soccer/team/_/id/660/united-states",
            trendKeyword = "USMNT",
            region = NewsRegion.US,
            isTrending = false,
            trendScore = 76,
            publishedAtUtc = now.minus(5, ChronoUnit.HOURS).toString()
        ),
        NewsItem(
            id = "n8",
            title = "Der Klassiker reaction: Kane and Musiala keep Bayern flying atop Bundesliga",
            summary = "A blistering opening 40 minutes sealed three crucial points in Munich. Dortmund vowed to bounce back immediately on the European stage.",
            imageUrl = "https://images.unsplash.com/photo-1489944440615-453fc2b6a9a9?w=1000",
            sourceName = "The Guardian Football",
            sourceUrl = "https://www.theguardian.com/football/bundesligafootball",
            trendKeyword = "Bundesliga",
            region = NewsRegion.EU,
            isTrending = false,
            trendScore = 74,
            publishedAtUtc = now.minus(6, ChronoUnit.HOURS).toString()
        )
    )

    fun initialPolls(): Map<Int, PollSummary> = mapOf(
        1001 to PollSummary(1001, 4120, 1340, 2980),
        1002 to PollSummary(1002, 5680, 1920, 4410),
        1003 to PollSummary(1003, 3890, 910, 3420),
        1004 to PollSummary(1004, 2410, 1120, 1980),
        1005 to PollSummary(1005, 1940, 980, 1620),
        1006 to PollSummary(1006, 2240, 610, 1130),
        1011 to PollSummary(1011, 6150, 1890, 5840)
    )

    fun initialReactions(): Map<Int, ReactionCounts> = mapOf(
        1001 to ReactionCounts(goal = 1482, fire = 2341, angry = 289, varCheck = 412),
        1002 to ReactionCounts(goal = 1920, fire = 3104, angry = 198, varCheck = 156),
        1003 to ReactionCounts(goal = 1140, fire = 1785, angry = 322, varCheck = 201)
    )

    fun leaderboard(): List<LeaderboardEntry> = listOf(
        LeaderboardEntry(1, "u1", "Tariq_KSA", "SA", 1480, 9),
        LeaderboardEntry(2, "u2", "LiamGooner", "GB", 1410, 7),
        LeaderboardEntry(3, "u3", "SofiaMadrid", "ES", 1365, 6),
        LeaderboardEntry(4, "u4", "MikeMLS_US", "US", 1290, 5),
        LeaderboardEntry(5, "u5", "AmiraFooty", "SA", 1225, 4),
        LeaderboardEntry(6, "u6", "MarcoInter", "IT", 1190, 4)
    )
}

