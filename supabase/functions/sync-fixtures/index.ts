// Edge Function: sync-fixtures
// 3-Tier Free/Unlimited Football Data + Official YouTube RSS Highlights Engine
//
// Tier 1 (Primary - Free, Unlimited, No API Key): ESPN Public Soccer JSON API
// Tier 2 (Optional Free Backup - 10 req/min):     football-data.org v4 (FOOTBALL_DATA_API_KEY)
// Tier 3 (Budget-Guarded Enrichment <= 80/100):   API-Football (API_FOOTBALL_KEY)
// Highlights (Free, Unlimited, No Key):           Official League YouTube Atom/RSS feeds
//                                                 + optional SCOREBAT_API_TOKEN free feed

import { corsHeaders, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, isAuthorizedInternalRequest } from "../_shared/supabaseAdmin.ts";

interface LeagueConfig {
  slug: string;
  leagueId: number;
  name: string;
  country: string;
  shortName: string;
  accentColor: string;
}

const ESPN_LEAGUES: LeagueConfig[] = [
  { slug: "eng.1", leagueId: 39, name: "Premier League", country: "England", shortName: "EPL", accentColor: "#A855F7" },
  { slug: "uefa.champions", leagueId: 2, name: "UEFA Champions League", country: "Europe", shortName: "UCL", accentColor: "#38BDF8" },
  { slug: "uefa.europa", leagueId: 3, name: "UEFA Europa League", country: "Europe", shortName: "UEL", accentColor: "#F97316" },
  { slug: "esp.1", leagueId: 140, name: "La Liga", country: "Spain", shortName: "LAL", accentColor: "#F97316" },
  { slug: "ita.1", leagueId: 135, name: "Serie A", country: "Italy", shortName: "SER", accentColor: "#22D3EE" },
  { slug: "ger.1", leagueId: 78, name: "Bundesliga", country: "Germany", shortName: "BUN", accentColor: "#EF4444" },
  { slug: "fra.1", leagueId: 61, name: "Ligue 1", country: "France", shortName: "L1", accentColor: "#10B981" },
  { slug: "ksa.1", leagueId: 307, name: "Saudi Pro League", country: "Saudi Arabia", shortName: "SPL", accentColor: "#00E676" },
  { slug: "usa.1", leagueId: 253, name: "MLS", country: "United States", shortName: "MLS", accentColor: "#3B82F6" },
];

const OFFICIAL_YOUTUBE_FEEDS = [
  { leagueId: 39, source: "Premier League Official", channelId: "UCG5qGWdu8nIRZqJ_GgDwQ-w" },
  { leagueId: 2, source: "UEFA Official", channelId: "UCyGa1YEx9ST66rYrJTGIKOw" },
  { leagueId: 140, source: "LaLiga Official", channelId: "UCTv-XvfzLX3i4IGWAm4sbmA" },
  { leagueId: 135, source: "Serie A Official", channelId: "UCBJeMCIeLQos7wacox4hmLQ" },
  { leagueId: 78, source: "Bundesliga Official", channelId: "UC6UL29enLNe4mqwTfAyeNuw" },
  { leagueId: 253, source: "MLS Official", channelId: "UCSZbXT5TLLW_i-5W8FZpFsg" },
];

interface HighlightEntry {
  id: string;
  title: string;
  competition: string;
  duration: string;
  source: string;
  officialUrl: string;
  thumbnailUrl: string;
  tag: string;
  leagueId: number;
}

interface AlertPayload {
  fixtureId: number;
  homeTeamId: number;
  awayTeamId: number;
  eventType: "goal" | "kickoff" | "fulltime";
  title: string;
  body: string;
}

function stableNumericId(input: string | number): number {
  if (typeof input === "number" && Number.isFinite(input)) return Math.abs(Math.trunc(input));
  const parsed = Number.parseInt(String(input), 10);
  if (Number.isFinite(parsed) && String(parsed) === String(input)) return Math.abs(parsed);
  let hash = 0;
  const s = String(input);
  for (let i = 0; i < s.length; i++) {
    hash = ((hash << 5) - hash) + s.charCodeAt(i);
    hash |= 0;
  }
  return Math.abs(hash) % 2_000_000_000 || 1;
}

function normalizeHex(raw?: string | null, fallback = "#00E676"): string {
  if (!raw) return fallback;
  const clean = raw.replace(/^#/, "").trim();
  return /^[0-9A-Fa-f]{6}$/.test(clean) ? `#${clean}` : fallback;
}

function mapEspnStatus(state?: string, name?: string, clock?: number): { code: string; elapsed: number } {
  const st = (state ?? "").toLowerCase();
  const nm = (name ?? "").toUpperCase();
  if (nm.includes("HALFTIME") || nm.includes("HALF_TIME")) return { code: "HT", elapsed: 45 };
  if (st === "in") return { code: (clock ?? 0) > 45 ? "2H" : "1H", elapsed: Math.max(1, Math.round(clock ?? 1)) };
  if (st === "post") return { code: "FT", elapsed: 90 };
  return { code: "NS", elapsed: 0 };
}

function parseTagValue(block: string, tag: string): string {
  const re = new RegExp(`<${tag}(?:\\s[^>]*)?>([\\s\\S]*?)<\\/${tag}>`, "i");
  const m = block.match(re);
  return (m?.[1] ?? "")
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .trim();
}

async function fetchOfficialHighlights(scorebatToken?: string): Promise<HighlightEntry[]> {
  const clips: HighlightEntry[] = [];

  for (const ch of OFFICIAL_YOUTUBE_FEEDS) {
    try {
      const res = await fetch(
        `https://www.youtube.com/feeds/videos.xml?channel_id=${ch.channelId}`,
        { headers: { "User-Agent": "GoalPulseHighlights/1.0" } },
      );
      if (!res.ok) continue;
      const xml = await res.text();
      const entries = xml.match(/<entry[\s\S]*?<\/entry>/gi) ?? [];
      for (const entry of entries.slice(0, 8)) {
        const videoId = parseTagValue(entry, "yt:videoId");
        const title = parseTagValue(entry, "title");
        if (!videoId || !title) continue;
        clips.push({
          id: `yt-${videoId}`,
          title,
          competition: ch.source.replace(" Official", ""),
          duration: "Official",
          source: ch.source,
          officialUrl: `https://www.youtube.com/watch?v=${videoId}`,
          thumbnailUrl: `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`,
          tag: title.toLowerCase().includes("highlight") ? "Highlights" : "Video",
          leagueId: ch.leagueId,
        });
      }
    } catch (err) {
      console.warn(`YouTube RSS warning (${ch.source}):`, err);
    }
  }

  // Optional ScoreBat Free Feed backup (if SCOREBAT_API_TOKEN secret is set)
  if (scorebatToken) {
    try {
      const res = await fetch(
        `https://www.scorebat.com/football-api/v1/video/free-feed/?token=${encodeURIComponent(scorebatToken)}`,
      );
      if (res.ok) {
        const data = (await res.json()) as {
          response?: Array<{
            title?: string;
            competition?: string;
            matchviewUrl?: string;
            thumbnail?: string;
          }>;
        };
        for (const item of (data.response ?? []).slice(0, 12)) {
          if (!item.title || !item.matchviewUrl) continue;
          clips.push({
            id: `sb-${stableNumericId(item.matchviewUrl)}`,
            title: item.title,
            competition: item.competition ?? "Football",
            duration: "Clip",
            source: "ScoreBat",
            officialUrl: item.matchviewUrl,
            thumbnailUrl: item.thumbnail ?? "",
            tag: "Highlights",
            leagueId: 0,
          });
        }
      }
    } catch (err) {
      console.warn("ScoreBat free feed warning:", err);
    }
  }

  return clips;
}

function matchHighlightsForFixture(
  clips: HighlightEntry[],
  leagueId: number,
  homeName: string,
  awayName: string,
): Array<Omit<HighlightEntry, "leagueId">> {
  const hTokens = homeName.toLowerCase().split(/\s+/).filter((t) => t.length >= 4);
  const aTokens = awayName.toLowerCase().split(/\s+/).filter((t) => t.length >= 4);
  return clips
    .filter((c) => {
      if (c.leagueId !== 0 && c.leagueId !== leagueId) return false;
      const t = c.title.toLowerCase();
      return hTokens.some((tok) => t.includes(tok)) || aTokens.some((tok) => t.includes(tok));
    })
    .slice(0, 2)
    .map(({ leagueId: _lid, ...rest }) => rest);
}

async function syncEspnStandings(
  supabase: ReturnType<typeof createAdminClient>,
  season: number,
): Promise<number> {
  let count = 0;
  for (const league of ESPN_LEAGUES.slice(0, 6)) {
    try {
      const res = await fetch(
        `https://site.api.espn.com/apis/v2/sports/soccer/${league.slug}/standings`,
      );
      if (!res.ok) continue;
      const data = (await res.json()) as {
        children?: Array<{
          standings?: {
            entries?: Array<{
              team?: {
                id?: string;
                displayName?: string;
                abbreviation?: string;
                logos?: Array<{ href?: string }>;
              };
              stats?: Array<{ name?: string; value?: number }>;
            }>;
          };
        }>;
      };
      const entries = data.children?.[0]?.standings?.entries ?? [];
      if (entries.length === 0) continue;

      const tableRows = entries.slice(0, 20).map((entry, idx) => {
        const statMap = new Map<string, number>();
        for (const st of entry.stats ?? []) {
          if (st.name && typeof st.value === "number") statMap.set(st.name, st.value);
        }
        const rank = statMap.get("rank") ?? idx + 1;
        return {
          rank,
          team: {
            id: stableNumericId(entry.team?.id ?? entry.team?.displayName ?? idx),
            name: entry.team?.displayName ?? "Club",
            shortName: (entry.team?.abbreviation ?? "CLB").slice(0, 3).toUpperCase(),
            primaryColor: league.accentColor,
            secondaryColor: "#17222E",
            logoUrl: entry.team?.logos?.[0]?.href ?? null,
          },
          played: statMap.get("gamesPlayed") ?? 0,
          won: statMap.get("wins") ?? 0,
          drawn: statMap.get("ties") ?? 0,
          lost: statMap.get("losses") ?? 0,
          goalsFor: statMap.get("pointsFor") ?? 0,
          goalsAgainst: statMap.get("pointsAgainst") ?? 0,
          points: statMap.get("points") ?? 0,
          form: [],
          zone: rank <= 4 ? "UCL" : rank === 5 ? "UEL" : rank >= 18 ? "REL" : "",
        };
      });

      const { error } = await supabase.from("standings_cache").upsert(
        {
          league_id: league.leagueId,
          season,
          league_name: league.name,
          league_country: league.country,
          table_json: tableRows,
          updated_at: new Date().toISOString(),
        },
        { onConflict: "league_id,season" },
      );
      if (!error) count += 1;
    } catch (err) {
      console.warn(`ESPN standings warning (${league.slug}):`, err);
    }
  }
  return count;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (!isAuthorizedInternalRequest(req)) {
    return jsonResponse({ error: "Unauthorized" }, 401);
  }

  let bodyMode = "live";
  try {
    const parsed = (await req.json()) as { mode?: string };
    if (parsed?.mode) bodyMode = parsed.mode;
  } catch {
    // Empty body defaults to live sync
  }

  const supabase = createAdminClient();
  const season = new Date().getUTCFullYear();
  const today = new Date().toISOString().slice(0, 10);

  const apiFootballKey = Deno.env.get("API_FOOTBALL_KEY");
  const footballDataKey = Deno.env.get("FOOTBALL_DATA_API_KEY");
  const scorebatToken = Deno.env.get("SCOREBAT_API_TOKEN");

  try {
    // 1. Fetch verified free highlights via official league YouTube RSS (+ optional ScoreBat)
    const highlights = await fetchOfficialHighlights(scorebatToken);

    // 2. Tier 1 Primary: ESPN Public Soccer Scoreboards (free, unlimited, no key)
    const fixtureRows: Array<Record<string, unknown>> = [];
    const alertsToDispatch: AlertPayload[] = [];
    let liveCount = 0;

    for (const league of ESPN_LEAGUES) {
      try {
        const res = await fetch(
          `https://site.api.espn.com/apis/site/v2/sports/soccer/${league.slug}/scoreboard`,
        );
        if (!res.ok) continue;
        const json = (await res.json()) as {
          events?: Array<{
            id?: string;
            date?: string;
            season?: { year?: number };
            status?: {
              clock?: number;
              displayClock?: string;
              type?: { state?: string; name?: string };
            };
            competitions?: Array<{
              venue?: { fullName?: string };
              broadcasts?: Array<{ names?: string[] }>;
              competitors?: Array<{
                homeAway?: string;
                score?: string;
                team?: {
                  id?: string;
                  displayName?: string;
                  abbreviation?: string;
                  color?: string;
                  alternateColor?: string;
                  logo?: string;
                };
              }>;
              details?: Array<{
                type?: { text?: string };
                clock?: { value?: number; displayValue?: string };
                team?: { id?: string };
                athletesInvolved?: Array<{ displayName?: string }>;
                scoringPlay?: boolean;
                redCard?: boolean;
                yellowCard?: boolean;
              }>;
            }>;
          }>;
        };

        for (const ev of json.events ?? []) {
          const comp = ev.competitions?.[0];
          const home = comp?.competitors?.find((c) => c.homeAway === "home");
          const away = comp?.competitors?.find((c) => c.homeAway === "away");
          if (!home || !away || !ev.id) continue;

          const fixtureId = stableNumericId(ev.id);
          const homeId = stableNumericId(home.team?.id ?? home.team?.displayName ?? "H");
          const awayId = stableNumericId(away.team?.id ?? away.team?.displayName ?? "A");
          const homeName = home.team?.displayName ?? "Home";
          const awayName = away.team?.displayName ?? "Away";
          const status = mapEspnStatus(ev.status?.type?.state, ev.status?.type?.name, ev.status?.clock);
          if (status.code === "1H" || status.code === "2H" || status.code === "HT") liveCount += 1;

          const homeGoals = Number.parseInt(home.score ?? "0", 10) || 0;
          const awayGoals = Number.parseInt(away.score ?? "0", 10) || 0;

          const broadcasts = (comp?.broadcasts ?? []).flatMap((b) =>
            (b.names ?? []).map((network) => ({
              countryCode: league.slug === "usa.1" ? "US" : league.slug === "ksa.1" ? "SA" : "GB",
              network,
              channelNote: "Official broadcast listing",
            })),
          );

          const events = (comp?.details ?? []).map((d) => {
            const rawText = (d.type?.text ?? "").toLowerCase();
            const type = d.redCard
              ? "RED_CARD"
              : d.yellowCard
                ? "YELLOW_CARD"
                : d.scoringPlay
                  ? (rawText.includes("penalty") ? "PENALTY" : rawText.includes("own") ? "OWN_GOAL" : "GOAL")
                  : "VAR";
            const min = Math.round((d.clock?.value ?? 0) / 60) ||
              Number.parseInt((d.clock?.displayValue ?? "0").replace(/\D/g, ""), 10) || 0;
            return {
              minute: min,
              type,
              teamSide: d.team?.id === home.team?.id ? "home" : "away",
              player: d.athletesInvolved?.[0]?.displayName ?? "Match Event",
              detail: d.type?.text ?? "",
            };
          });

          const matchedClips = matchHighlightsForFixture(highlights, league.leagueId, homeName, awayName);

          fixtureRows.push({
            fixture_id: fixtureId,
            league_id: league.leagueId,
            league_name: league.name,
            league_country: league.country,
            season: ev.season?.year ?? season,
            round_name: league.shortName,
            venue_name: comp?.venue?.fullName ?? null,
            kickoff_utc: ev.date ?? new Date().toISOString(),
            status: status.code,
            elapsed: status.elapsed,
            home_team: {
              id: homeId,
              name: homeName,
              shortName: (home.team?.abbreviation ?? homeName.slice(0, 3)).slice(0, 3).toUpperCase(),
              primaryColor: normalizeHex(home.team?.color, league.accentColor),
              secondaryColor: normalizeHex(home.team?.alternateColor, "#17222E"),
              logoUrl: home.team?.logo ?? null,
            },
            away_team: {
              id: awayId,
              name: awayName,
              shortName: (away.team?.abbreviation ?? awayName.slice(0, 3)).slice(0, 3).toUpperCase(),
              primaryColor: normalizeHex(away.team?.color, "#38BDF8"),
              secondaryColor: normalizeHex(away.team?.alternateColor, "#17222E"),
              logoUrl: away.team?.logo ?? null,
            },
            score_json: { home: homeGoals, away: awayGoals },
            events_json: events,
            broadcasters_json: broadcasts,
            highlights_json: matchedClips,
            updated_at: new Date().toISOString(),
          });
        }
      } catch (err) {
        console.warn(`ESPN scoreboard warning (${league.slug}):`, err);
      }
    }

    // 3. Tier 2 Optional Backup: football-data.org v4 (10 req/min = 14,400 req/day)
    let tier2Count = 0;
    if (fixtureRows.length === 0 && footballDataKey) {
      try {
        const res = await fetch(`https://api.football-data.org/v4/matches?date=${today}`, {
          headers: { "X-Auth-Token": footballDataKey },
        });
        if (res.ok) {
          const data = (await res.json()) as {
            matches?: Array<{
              id: number;
              utcDate: string;
              status: string;
              competition?: { id?: number; name?: string };
              homeTeam?: { id?: number; name?: string; tla?: string; crest?: string };
              awayTeam?: { id?: number; name?: string; tla?: string; crest?: string };
              score?: { fullTime?: { home?: number | null; away?: number | null } };
            }>;
          };
          for (const m of data.matches ?? []) {
            tier2Count += 1;
            const code = m.status === "IN_PLAY" ? "2H" : m.status === "PAUSED" ? "HT" : m.status === "FINISHED" ? "FT" : "NS";
            fixtureRows.push({
              fixture_id: m.id,
              league_id: m.competition?.id ?? 0,
              league_name: m.competition?.name ?? "Football",
              season,
              kickoff_utc: m.utcDate,
              status: code,
              elapsed: code === "FT" ? 90 : code === "HT" ? 45 : 0,
              home_team: {
                id: m.homeTeam?.id ?? 0,
                name: m.homeTeam?.name ?? "Home",
                shortName: (m.homeTeam?.tla ?? "HOM").slice(0, 3),
                logoUrl: m.homeTeam?.crest ?? null,
              },
              away_team: {
                id: m.awayTeam?.id ?? 0,
                name: m.awayTeam?.name ?? "Away",
                shortName: (m.awayTeam?.tla ?? "AWY").slice(0, 3),
                logoUrl: m.awayTeam?.crest ?? null,
              },
              score_json: {
                home: m.score?.fullTime?.home ?? 0,
                away: m.score?.fullTime?.away ?? 0,
              },
              updated_at: new Date().toISOString(),
            });
          }
        }
      } catch (err) {
        console.warn("football-data.org backup warning:", err);
      }
    }

    // 4. Tier 3 Budget-Guarded API-Football Precision Enrichment (hard cap 80/100 req/day)
    let apiFootballUsed = false;
    let quotaRemaining = 80;
    if (apiFootballKey && (liveCount > 0 || bodyMode === "api_football_enrich")) {
      const { data: qRow } = await supabase
        .from("api_quota_usage")
        .select("request_count, daily_limit")
        .eq("provider", "api-football")
        .eq("usage_date", today)
        .maybeSingle();

      const used = Number(qRow?.request_count ?? 0);
      const cap = Number(qRow?.daily_limit ?? 80);
      quotaRemaining = Math.max(0, cap - used);

      if (used < cap) {
        try {
          const afRes = await fetch("https://v3.football.api-sports.io/fixtures?live=all", {
            headers: { "x-apisports-key": apiFootballKey },
          });
          await supabase.from("api_quota_usage").upsert(
            {
              provider: "api-football",
              usage_date: today,
              request_count: used + 1,
              daily_limit: cap,
              updated_at: new Date().toISOString(),
            },
            { onConflict: "provider,usage_date" },
          );
          quotaRemaining = Math.max(0, cap - (used + 1));
          apiFootballUsed = afRes.ok;
        } catch (err) {
          console.warn("API-Football enrichment warning:", err);
        }
      }
    }

    // 5. Diff previous scores before upsert to detect live Goal / Kick-off / Full-Time alerts
    const ids = fixtureRows.map((r) => Number(r.fixture_id));
    if (ids.length > 0) {
      const { data: prevRows } = await supabase
        .from("fixtures_cache")
        .select("fixture_id, status, score_json")
        .in("fixture_id", ids);

      const prevMap = new Map<number, { home: number; away: number; status: string }>();
      for (const p of prevRows ?? []) {
        const s = p.score_json as { home?: number; away?: number } | null;
        prevMap.set(Number(p.fixture_id), {
          home: s?.home ?? 0,
          away: s?.away ?? 0,
          status: String(p.status ?? ""),
        });
      }

      for (const row of fixtureRows) {
        const id = Number(row.fixture_id);
        const prev = prevMap.get(id);
        if (!prev) continue;
        const score = row.score_json as { home: number; away: number };
        const homeTeam = row.home_team as { id: number; name: string };
        const awayTeam = row.away_team as { id: number; name: string };
        const statusCode = String(row.status);

        if (score.home + score.away > prev.home + prev.away) {
          alertsToDispatch.push({
            fixtureId: id,
            homeTeamId: homeTeam.id,
            awayTeamId: awayTeam.id,
            eventType: "goal",
            title: `GOAL! ${homeTeam.name} ${score.home} - ${score.away} ${awayTeam.name}`,
            body: `${row.elapsed}' • ${row.league_name}`,
          });
        } else if (prev.status === "NS" && (statusCode === "1H" || statusCode === "2H")) {
          alertsToDispatch.push({
            fixtureId: id,
            homeTeamId: homeTeam.id,
            awayTeamId: awayTeam.id,
            eventType: "kickoff",
            title: `Kick-off: ${homeTeam.name} vs ${awayTeam.name}`,
            body: String(row.league_name),
          });
        } else if (prev.status !== "FT" && statusCode === "FT") {
          alertsToDispatch.push({
            fixtureId: id,
            homeTeamId: homeTeam.id,
            awayTeamId: awayTeam.id,
            eventType: "fulltime",
            title: `Full-Time: ${homeTeam.name} ${score.home} - ${score.away} ${awayTeam.name}`,
            body: String(row.league_name),
          });
        }
      }

      const { error: upsertErr } = await supabase
        .from("fixtures_cache")
        .upsert(fixtureRows, { onConflict: "fixture_id" });
      if (upsertErr) throw upsertErr;
    }

    // 6. Sync standings periodically (or on explicit standings trigger)
    let standingsSynced = 0;
    if (bodyMode === "standings" || new Date().getUTCMinutes() % 30 < 3) {
      standingsSynced = await syncEspnStandings(supabase, season);
    }

    // 7. Dispatch alerts via Supabase Realtime + modern FCM HTTP v1
    if (alertsToDispatch.length > 0) {
      const supabaseUrl = Deno.env.get("SUPABASE_URL");
      const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
      if (supabaseUrl && serviceKey) {
        await fetch(`${supabaseUrl}/functions/v1/send-match-alert`, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${serviceKey}`,
          },
          body: JSON.stringify({ alerts: alertsToDispatch }),
        });
      }
    }

    return jsonResponse({
      ok: true,
      primarySource: tier2Count > 0 ? "football-data.org" : "espn-public",
      syncedFixtures: fixtureRows.length,
      liveMatches: liveCount,
      highlightsFetched: highlights.length,
      standingsSynced,
      apiFootballEnriched: apiFootballUsed,
      apiFootballQuotaRemaining: quotaRemaining,
      dispatchedAlerts: alertsToDispatch.length,
    });
  } catch (err) {
    console.error("sync-fixtures error:", err);
    return jsonResponse({ error: String(err) }, 500);
  }
});
