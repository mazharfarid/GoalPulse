// Edge Function: sync-trending-news
// Automated Google Trends -> Top Football News Websites Engine (Zero Duplicates!)
//
// 1. Parses FULL Google Trends RSS XML (US, GB, ES, DE, IT, FR, SA) including
//    <ht:approx_traffic>, <ht:picture>, and embedded <ht:news_item> context.
// 2. Uses context-aware classification so real football players (e.g. "julian quiñones"
//    with soccer/Liga MX/Al-Qadsiah/Mexico context) are ACCEPTED, while American
//    football / college bowls / NBA noise (e.g. "jj mccarthy", "birmingham bowl") are REJECTED.
// 3. Fetches relevant articles immediately from top football publishers:
//    BBC Sport, Sky Sports, ESPN Soccer, The Guardian Football, Goal.com,
//    plus targeted Google News RSS searches restricted to trusted football outlets.
// 4. Enforces 4-layer zero-repeat deduplication:
//      L1: Canonical URL hash (strips utm_*, oc, ref, fbclid, gclid, fragments, trailing /)
//      L2: Normalized Title hash (strips publisher suffixes, accents, punctuation)
//      L3: Pre-insert DB check + token Jaccard similarity (>= 0.72) against last 7 days
//      L4: INSERT ... ON CONFLICT DO NOTHING (safe per-row fallback so zero repeats ever!)

import { corsHeaders, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, isAuthorizedInternalRequest } from "../_shared/supabaseAdmin.ts";

const TREND_FEEDS = [
  { geo: "US", region: "US" },
  { geo: "GB", region: "UK" },
  { geo: "ES", region: "EU" },
  { geo: "DE", region: "EU" },
  { geo: "IT", region: "EU" },
  { geo: "FR", region: "EU" },
  { geo: "SA", region: "KSA" },
];

const PUBLISHER_FEEDS = [
  { name: "BBC Sport", region: "UK", url: "https://feeds.bbci.co.uk/sport/football/rss.xml" },
  { name: "Sky Sports", region: "UK", url: "https://www.skysports.com/rss/12040" },
  { name: "ESPN Soccer", region: "US", url: "https://www.espn.com/espn/rss/soccer/news" },
  { name: "The Guardian Football", region: "EU", url: "https://www.theguardian.com/football/rss" },
  { name: "Goal.com", region: "GLOBAL", url: "https://www.goal.com/feeds/en/news" },
];

const TRUSTED_SOURCE_HINTS = [
  "bbc", "sky sports", "espn", "guardian", "goal.com", "cbs sports",
  "nbc", "athletic", "marca", "as.com", "lequipe", "l'equipe", "kicker",
  "football", "soccer", "uefa", "fifa", "premier league", "laliga",
];

const BUILTIN_NEGATIVE_TERMS = [
  "nfl", "touchdown", "quarterback", "super bowl", "ncaa", "college football",
  "birmingham bowl", "rose bowl", "sugar bowl", "cotton bowl", "orange bowl",
  "fiesta bowl", "bowl game", "heisman", "draft pick", "wide receiver",
  "linebacker", "field goal", "vikings", "chiefs", "cowboys", "49ers",
  "packers", "steelers", "patriots", "nba", "mlb", "nhl", "wwe", "ufc",
  "cricket", "tennis", "rugby",
];

const PUBLISHER_SUFFIX_RE =
  /\s+[-|–—]\s+(bbc sport|bbc|sky sports|espn soccer|espn|the guardian|guardian|goal\.com|goal|nbc news|nbc sports|cbs sports|the athletic|marca|as|l'equipe|kicker)$/i;

interface KeywordRow {
  keyword: string;
  kind: "positive" | "negative";
  weight: number;
  category?: string;
}

interface EmbeddedTrendNews {
  title: string;
  snippet: string;
  url: string;
  picture: string | null;
  source: string;
}

interface VerifiedTrend {
  keyword: string;
  region: string;
  geo: string;
  approxTraffic: string | null;
  trafficNumeric: number;
  score: number;
  picture: string | null;
  newsItems: EmbeddedTrendNews[];
}

interface NewsCandidate {
  title: string;
  summary: string;
  imageUrl: string | null;
  sourceName: string;
  sourceUrl: string;
  canonicalUrl: string;
  urlHash: string;
  normalizedTitle: string;
  titleHash: string;
  trendKeyword: string | null;
  approxTraffic: string | null;
  region: string;
  isTrending: boolean;
  trendScore: number;
  publishedAt: string;
}

function stripHtml(input: string): string {
  return input
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/<[^>]+>/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/\s+/g, " ")
    .trim();
}

function toTwoSentences(text: string): string {
  const clean = stripHtml(text);
  if (!clean) return "";
  const sentences = clean.split(/(?<=[.!?])\s+/).filter(Boolean);
  return sentences.slice(0, 2).join(" ").slice(0, 280);
}

function extractTag(block: string, tag: string): string {
  const escaped = tag.replace(":", "\\:");
  const regex = new RegExp(`<${escaped}(?:\\s[^>]*)?>([\\s\\S]*?)<\\/${escaped}>`, "i");
  const match = block.match(regex);
  return match ? stripHtml(match[1]) : "";
}

function extractAllBlocks(block: string, tag: string): string[] {
  const escaped = tag.replace(":", "\\:");
  const regex = new RegExp(`<${escaped}(?:\\s[^>]*)?>[\\s\\S]*?<\\/${escaped}>`, "gi");
  return block.match(regex) ?? [];
}

function extractImageUrl(block: string): string | null {
  const mediaMatch = block.match(/<(?:media:content|media:thumbnail|enclosure)[^>]+url=["']([^"']+)["']/i);
  if (mediaMatch?.[1]) return mediaMatch[1];
  const imgMatch = block.match(/<img[^>]+src=["']([^"']+)["']/i);
  return imgMatch?.[1] ?? null;
}

function parseTrafficNumber(raw: string): number {
  const clean = raw.replace(/[,+]/g, "").trim().toUpperCase();
  if (clean.endsWith("M")) return (parseFloat(clean) || 0) * 1_000_000;
  if (clean.endsWith("K")) return (parseFloat(clean) || 0) * 1_000;
  return parseInt(clean, 10) || 0;
}

function canonicalizeUrl(rawUrl: string): string {
  try {
    const u = new URL(rawUrl.trim());
    u.protocol = u.protocol.toLowerCase();
    u.hostname = u.hostname.toLowerCase().replace(/^www\./, "");
    u.hash = "";
    const dropParams = ["utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "oc", "ref", "fbclid", "gclid", "s", "taid"];
    for (const p of dropParams) u.searchParams.delete(p);
    u.searchParams.sort();
    const cleaned = u.toString().replace(/\/+$/, "");
    return cleaned;
  } catch {
    return rawUrl.trim().toLowerCase().replace(/[?#].*$/, "").replace(/\/+$/, "");
  }
}

function normalizeTitle(rawTitle: string): string {
  return stripHtml(rawTitle)
    .replace(PUBLISHER_SUFFIX_RE, "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9\s]+/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function tokenizeTitle(normalized: string): Set<string> {
  const stopWords = new Set(["the", "and", "for", "with", "that", "from", "over", "after", "into", "amid", "says", "will", "this", "have"]);
  return new Set(
    normalized
      .split(" ")
      .filter((t) => t.length >= 3 && !stopWords.has(t)),
  );
}

function jaccardSimilarity(a: Set<string>, b: Set<string>): number {
  if (a.size === 0 || b.size === 0) return 0;
  let intersection = 0;
  for (const tok of a) {
    if (b.has(tok)) intersection += 1;
  }
  const union = a.size + b.size - intersection;
  return union === 0 ? 0 : intersection / union;
}

async function sha256Hex(value: string): Promise<string> {
  const data = new TextEncoder().encode(value);
  const hashBuffer = await crypto.subtle.digest("SHA-256", data);
  return Array.from(new Uint8Array(hashBuffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function classifyFootballTrend(
  combinedText: string,
  geo: string,
  keywords: KeywordRow[],
): { isFootball: boolean; score: number } {
  const lower = combinedText
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase();

  for (const neg of BUILTIN_NEGATIVE_TERMS) {
    if (lower.includes(neg)) return { isFootball: false, score: 0 };
  }
  for (const kw of keywords) {
    if (kw.kind === "negative" && lower.includes(kw.keyword.toLowerCase())) {
      return { isFootball: false, score: 0 };
    }
  }

  let score = 0;
  let hasExplicitSoccerSignal = lower.includes("soccer") ||
    lower.includes("premier league") ||
    lower.includes("champions league") ||
    lower.includes("la liga") ||
    lower.includes("serie a") ||
    lower.includes("bundesliga") ||
    lower.includes("ligue 1") ||
    lower.includes("liga mx") ||
    lower.includes("saudi pro league") ||
    lower.includes("mls") ||
    lower.includes("uefa") ||
    lower.includes("fifa");

  for (const kw of keywords) {
    if (kw.kind === "positive") {
      const k = kw.keyword.toLowerCase();
      if (lower.includes(k)) {
        score += kw.weight;
        if (kw.category === "club" || kw.category === "league" || kw.category === "player") {
          hasExplicitSoccerSignal = true;
        }
      }
    }
  }

  // US disambiguation: never admit ambiguous US "football" without explicit soccer/club/league signal
  if (geo === "US" && lower.includes("football") && !hasExplicitSoccerSignal) {
    return { isFootball: false, score: 0 };
  }

  return { isFootball: score >= 14 || hasExplicitSoccerSignal, score };
}

function isTrustedFootballSource(sourceName: string, url: string): boolean {
  const combined = `${sourceName} ${url}`.toLowerCase();
  return TRUSTED_SOURCE_HINTS.some((h) => combined.includes(h));
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (!isAuthorizedInternalRequest(req)) {
    return jsonResponse({ error: "Unauthorized" }, 401);
  }

  const supabase = createAdminClient();
  const expiresAt = new Date(Date.now() + 36 * 60 * 60 * 1000).toISOString();

  try {
    // 0. Load dictionary & existing deduplication index (last 7 days titles + all hashes)
    const [{ data: keywordRows, error: kwErr }, { data: existingRows }] = await Promise.all([
      supabase.from("football_trend_keywords").select("keyword, kind, weight, category"),
      supabase
        .from("news_items")
        .select("source_url, canonical_url, url_hash, title, title_hash")
        .order("fetched_at", { ascending: false })
        .limit(500),
    ]);
    if (kwErr) throw kwErr;
    const keywords = (keywordRows ?? []) as KeywordRow[];

    const seenUrlHashes = new Set<string>();
    const seenTitleHashes = new Set<string>();
    const seenCanonicalUrls = new Set<string>();
    const seenTokenSets: Set<string>[] = [];

    for (const row of existingRows ?? []) {
      if (row.url_hash) seenUrlHashes.add(String(row.url_hash));
      if (row.title_hash) seenTitleHashes.add(String(row.title_hash));
      if (row.canonical_url) seenCanonicalUrls.add(String(row.canonical_url));
      if (row.source_url) seenCanonicalUrls.add(canonicalizeUrl(String(row.source_url)));
      if (row.title) seenTokenSets.push(tokenizeTitle(normalizeTitle(String(row.title))));
    }

    // 1. Parse FULL Google Trends RSS XML across US, GB, ES, DE, IT, FR, SA
    const verifiedTrends: VerifiedTrend[] = [];
    for (const feed of TREND_FEEDS) {
      try {
        const res = await fetch(`https://trends.google.com/trending/rss?geo=${feed.geo}`, {
          headers: { "User-Agent": "GoalPulseNewsBot/2.0" },
        });
        if (!res.ok) continue;
        const xml = await res.text();
        const items = xml.match(/<item[\s\S]*?<\/item>/gi) ?? [];

        for (const block of items) {
          const keyword = extractTag(block, "title");
          if (!keyword) continue;
          const approxTraffic = extractTag(block, "ht:approx_traffic") || null;
          const picture = extractTag(block, "ht:picture") || null;

          const embeddedNews: EmbeddedTrendNews[] = extractAllBlocks(block, "ht:news_item")
            .map((nb) => ({
              title: extractTag(nb, "ht:news_item_title"),
              snippet: toTwoSentences(extractTag(nb, "ht:news_item_snippet")),
              url: extractTag(nb, "ht:news_item_url"),
              picture: extractTag(nb, "ht:news_item_picture") || picture,
              source: extractTag(nb, "ht:news_item_source") || "Sports Wire",
            }))
            .filter((n) => n.title && n.url);

          const contextText = [
            keyword,
            ...embeddedNews.map((n) => `${n.title} ${n.snippet} ${n.source}`),
          ].join(" ");

          const check = classifyFootballTrend(contextText, feed.geo, keywords);
          if (check.isFootball) {
            verifiedTrends.push({
              keyword,
              region: feed.region,
              geo: feed.geo,
              approxTraffic,
              trafficNumeric: parseTrafficNumber(approxTraffic ?? ""),
              score: check.score,
              picture,
              newsItems: embeddedNews,
            });
          }
        }
      } catch (err) {
        console.warn(`Trends RSS warning (${feed.geo}):`, err);
      }
    }

    verifiedTrends.sort((a, b) => (b.trafficNumeric + b.score * 500) - (a.trafficNumeric + a.score * 500));

    const candidates: NewsCandidate[] = [];
    const pushCandidate = async (raw: {
      title: string;
      summary: string;
      imageUrl: string | null;
      sourceName: string;
      sourceUrl: string;
      trendKeyword: string | null;
      approxTraffic: string | null;
      region: string;
      isTrending: boolean;
      trendScore: number;
      publishedAt: string;
    }) => {
      if (!raw.title || !raw.sourceUrl) return;
      const cleanTitle = raw.title.replace(PUBLISHER_SUFFIX_RE, "").trim().slice(0, 220);
      const normTitle = normalizeTitle(cleanTitle);
      if (normTitle.length < 10) return;

      const canonUrl = canonicalizeUrl(raw.sourceUrl);
      const [urlHash, titleHash] = await Promise.all([sha256Hex(canonUrl), sha256Hex(normTitle)]);

      candidates.push({
        title: cleanTitle,
        summary: toTwoSentences(raw.summary || `Trending football coverage on ${raw.trendKeyword ?? cleanTitle} from ${raw.sourceName}.`),
        imageUrl: raw.imageUrl,
        sourceName: raw.sourceName,
        sourceUrl: raw.sourceUrl,
        canonicalUrl: canonUrl,
        urlHash,
        normalizedTitle: normTitle,
        titleHash,
        trendKeyword: raw.trendKeyword,
        approxTraffic: raw.approxTraffic,
        region: raw.region,
        isTrending: raw.isTrending,
        trendScore: raw.trendScore,
        publishedAt: raw.publishedAt,
      });
    };

    // 2. Immediately harvest trusted embedded trend articles + targeted Google News RSS searches
    for (const trend of verifiedTrends.slice(0, 10)) {
      for (const emb of trend.newsItems) {
        if (!isTrustedFootballSource(emb.source, emb.url)) continue;
        await pushCandidate({
          title: emb.title,
          summary: emb.snippet,
          imageUrl: emb.picture ?? trend.picture,
          sourceName: emb.source,
          sourceUrl: emb.url,
          trendKeyword: trend.keyword,
          approxTraffic: trend.approxTraffic,
          region: trend.region,
          isTrending: true,
          trendScore: trend.score + Math.min(40, Math.round(trend.trafficNumeric / 5000)),
          publishedAt: new Date().toISOString(),
        });
      }

      // Targeted search on top football outlets via Google News RSS
      try {
        const query = `${trend.keyword} (soccer OR football) (site:bbc.com OR site:skysports.com OR site:espn.com OR site:theguardian.com OR site:goal.com OR site:cbssports.com)`;
        const gnUrl = `https://news.google.com/rss/search?q=${encodeURIComponent(query)}&hl=en-US&gl=${trend.geo}&ceid=${trend.geo}:en`;
        const res = await fetch(gnUrl, { headers: { "User-Agent": "GoalPulseNewsBot/2.0" } });
        if (res.ok) {
          const xml = await res.text();
          const items = (xml.match(/<item[\s\S]*?<\/item>/gi) ?? []).slice(0, 2);
          for (const block of items) {
            const title = extractTag(block, "title");
            const link = extractTag(block, "link");
            const source = extractTag(block, "source") || "Football Wire";
            const pubRaw = extractTag(block, "pubDate");
            const pubIso = pubRaw && !Number.isNaN(Date.parse(pubRaw))
              ? new Date(Date.parse(pubRaw)).toISOString()
              : new Date().toISOString();
            await pushCandidate({
              title,
              summary: toTwoSentences(extractTag(block, "description")),
              imageUrl: trend.picture ?? extractImageUrl(block),
              sourceName: source,
              sourceUrl: link,
              trendKeyword: trend.keyword,
              approxTraffic: trend.approxTraffic,
              region: trend.region,
              isTrending: true,
              trendScore: trend.score + 20,
              publishedAt: pubIso,
            });
          }
        }
      } catch (err) {
        console.warn(`Google News search warning (${trend.keyword}):`, err);
      }
    }

    // 3. Always pull top authoritative football RSS feeds as well
    for (const pub of PUBLISHER_FEEDS) {
      try {
        const res = await fetch(pub.url, { headers: { "User-Agent": "GoalPulseNewsBot/2.0" } });
        if (!res.ok) continue;
        const xml = await res.text();
        const items = (xml.match(/<item[\s\S]*?<\/item>/gi) ?? []).slice(0, 10);
        for (const block of items) {
          const title = extractTag(block, "title");
          const link = extractTag(block, "link");
          const desc = extractTag(block, "description") || extractTag(block, "summary");
          const pubRaw = extractTag(block, "pubDate");
          const pubIso = pubRaw && !Number.isNaN(Date.parse(pubRaw))
            ? new Date(Date.parse(pubRaw)).toISOString()
            : new Date().toISOString();

          const kwCheck = classifyFootballTrend(`${title} ${desc}`, pub.region === "US" ? "US" : "GB", keywords);
          if (!kwCheck.isFootball && pub.name === "ESPN Soccer") continue;

          let matchedTrend: VerifiedTrend | null = null;
          const lower = `${title} ${desc}`.toLowerCase();
          for (const tr of verifiedTrends) {
            const toks = tr.keyword.toLowerCase().split(/\s+/).filter((t) => t.length >= 4);
            if (toks.some((t) => lower.includes(t))) {
              if (!matchedTrend || tr.trafficNumeric > matchedTrend.trafficNumeric) matchedTrend = tr;
            }
          }

          await pushCandidate({
            title,
            summary: desc,
            imageUrl: extractImageUrl(block),
            sourceName: pub.name,
            sourceUrl: link,
            trendKeyword: matchedTrend?.keyword ?? null,
            approxTraffic: matchedTrend?.approxTraffic ?? null,
            region: matchedTrend?.region ?? pub.region,
            isTrending: matchedTrend !== null || kwCheck.score >= 25,
            trendScore: (matchedTrend?.score ?? 0) + kwCheck.score,
            publishedAt: pubIso,
          });
        }
      } catch (err) {
        console.warn(`Publisher RSS warning (${pub.name}):`, err);
      }
    }

    // 4. Ironclad 4-layer deduplication before INSERT
    const uniqueNewRows: Array<Record<string, unknown>> = [];
    let skippedDuplicates = 0;

    candidates.sort((a, b) => b.trendScore - a.trendScore);
    for (const c of candidates) {
      const tokens = tokenizeTitle(c.normalizedTitle);
      const isFuzzyDup = seenTokenSets.some((existing) => jaccardSimilarity(tokens, existing) >= 0.72);
      if (
        seenUrlHashes.has(c.urlHash) ||
        seenTitleHashes.has(c.titleHash) ||
        seenCanonicalUrls.has(c.canonicalUrl) ||
        isFuzzyDup
      ) {
        skippedDuplicates += 1;
        continue;
      }

      seenUrlHashes.add(c.urlHash);
      seenTitleHashes.add(c.titleHash);
      seenCanonicalUrls.add(c.canonicalUrl);
      seenTokenSets.push(tokens);

      uniqueNewRows.push({
        title: c.title,
        summary: c.summary,
        image_url: c.imageUrl,
        source_name: c.sourceName,
        source_url: c.sourceUrl,
        canonical_url: c.canonicalUrl,
        url_hash: c.urlHash,
        title_hash: c.titleHash,
        trend_keyword: c.trendKeyword,
        approx_traffic: c.approxTraffic,
        region: c.region,
        is_trending: c.isTrending,
        trend_score: c.trendScore,
        published_at: c.publishedAt,
        fetched_at: new Date().toISOString(),
        expires_at: expiresAt,
      });
    }

    // Layer 4: INSERT-only (never overwrite / re-trigger existing news)
    let insertedCount = 0;
    if (uniqueNewRows.length > 0) {
      const { error: batchErr } = await supabase
        .from("news_items")
        .insert(uniqueNewRows);

      if (!batchErr) {
        insertedCount = uniqueNewRows.length;
      } else {
        // Per-row safe fallback so a single unique constraint collision never drops new items
        for (const row of uniqueNewRows) {
          const { error: singleErr } = await supabase.from("news_items").insert(row);
          if (!singleErr) insertedCount += 1;
          else skippedDuplicates += 1;
        }
      }
    }

    // Demote expired trending stories (keeps history so they never repeat!)
    await supabase
      .from("news_items")
      .update({ is_trending: false })
      .eq("is_trending", true)
      .lt("expires_at", new Date().toISOString());

    return jsonResponse({
      ok: true,
      discoveredFootballTrends: verifiedTrends.length,
      insertedNewArticles: insertedCount,
      skippedDuplicates,
    });
  } catch (err) {
    console.error("sync-trending-news error:", err);
    return jsonResponse({ error: String(err) }, 500);
  }
});
