-- GoalPulse Seed Data: Curated Trend Keywords, Sample Fixtures, Standings, News

-- Positive Football Keywords
INSERT INTO public.football_trend_keywords (keyword, kind, weight, category) VALUES
  ('premier league', 'positive', 25, 'league'),
  ('champions league', 'positive', 25, 'league'),
  ('europa league', 'positive', 18, 'league'),
  ('la liga', 'positive', 22, 'league'),
  ('serie a', 'positive', 20, 'league'),
  ('bundesliga', 'positive', 20, 'league'),
  ('ligue 1', 'positive', 18, 'league'),
  ('saudi pro league', 'positive', 22, 'league'),
  ('mls', 'positive', 20, 'league'),
  ('fa cup', 'positive', 18, 'league'),
  ('world cup', 'positive', 28, 'league'),
  ('arsenal', 'positive', 20, 'club'),
  ('liverpool', 'positive', 20, 'club'),
  ('manchester city', 'positive', 20, 'club'),
  ('man city', 'positive', 18, 'club'),
  ('manchester united', 'positive', 20, 'club'),
  ('chelsea', 'positive', 20, 'club'),
  ('tottenham', 'positive', 18, 'club'),
  ('real madrid', 'positive', 24, 'club'),
  ('barcelona', 'positive', 24, 'club'),
  ('bayern munich', 'positive', 20, 'club'),
  ('psg', 'positive', 18, 'club'),
  ('inter milan', 'positive', 18, 'club'),
  ('ac milan', 'positive', 18, 'club'),
  ('juventus', 'positive', 18, 'club'),
  ('al-hilal', 'positive', 20, 'club'),
  ('al-nassr', 'positive', 22, 'club'),
  ('inter miami', 'positive', 22, 'club'),
  ('haaland', 'positive', 20, 'player'),
  ('mbappe', 'positive', 22, 'player'),
  ('bellingham', 'positive', 20, 'player'),
  ('salah', 'positive', 20, 'player'),
  ('vinicius', 'positive', 20, 'player'),
  ('yamal', 'positive', 20, 'player'),
  ('ronaldo', 'positive', 22, 'player'),
  ('messi', 'positive', 24, 'player'),
  ('saka', 'positive', 18, 'player'),
  ('palmer', 'positive', 16, 'player'),
  ('transfer', 'positive', 12, 'term'),
  ('red card', 'positive', 14, 'term'),
  ('penalty', 'positive', 12, 'term'),
  ('hat-trick', 'positive', 16, 'term'),
  ('goal', 'positive', 10, 'term'),
  ('injury', 'positive', 10, 'term'),
  ('lineup', 'positive', 12, 'term'),
  ('soccer', 'positive', 14, 'term'),
  ('football', 'positive', 10, 'term'),
  ('var', 'positive', 12, 'term'),
  -- Negative keywords to discard American football & non-soccer sports trends
  ('nfl', 'negative', -100, 'exclude'),
  ('touchdown', 'negative', -100, 'exclude'),
  ('quarterback', 'negative', -100, 'exclude'),
  ('super bowl', 'negative', -100, 'exclude'),
  ('ncaa football', 'negative', -100, 'exclude'),
  ('draft pick', 'negative', -80, 'exclude'),
  ('field goal', 'negative', -80, 'exclude'),
  ('wide receiver', 'negative', -100, 'exclude'),
  ('linebacker', 'negative', -100, 'exclude'),
  ('nba', 'negative', -100, 'exclude'),
  ('mlb', 'negative', -100, 'exclude'),
  ('nhl', 'negative', -100, 'exclude'),
  ('rugby', 'negative', -80, 'exclude')
ON CONFLICT (keyword) DO NOTHING;

-- Sample Cached Fixtures
INSERT INTO public.fixtures_cache (
  fixture_id, league_id, league_name, league_country, season, round_name, venue_name,
  kickoff_utc, status, elapsed, home_team, away_team, score_json, events_json,
  stats_json, lineups_json, h2h_json, broadcasters_json, highlights_json, momentum_json
) VALUES
(
  1001, 39, 'Premier League', 'England', 2026, 'Matchweek 19', 'Emirates Stadium',
  now() - interval '67 minutes', '2H', 67,
  '{"id":42,"name":"Arsenal","shortName":"ARS","primaryColor":"#EF0107","secondaryColor":"#FFFFFF"}'::jsonb,
  '{"id":40,"name":"Liverpool","shortName":"LIV","primaryColor":"#C8102E","secondaryColor":"#F6EB61"}'::jsonb,
  '{"home":2,"away":1,"halftimeHome":1,"halftimeAway":1}'::jsonb,
  '[
    {"minute":14,"type":"GOAL","teamSide":"home","player":"B. Saka","detail":"Left-foot curled finish"},
    {"minute":31,"type":"GOAL","teamSide":"away","player":"M. Salah","detail":"Counter-attack"},
    {"minute":58,"type":"GOAL","teamSide":"home","player":"M. Odegaard","detail":"Low drive from edge"}
  ]'::jsonb,
  '{"possessionHome":54,"shotsHome":14,"shotsAway":10,"onTargetHome":6,"onTargetAway":4,"xgHome":2.12,"xgAway":1.41,"cornersHome":7,"cornersAway":4,"foulsHome":8,"foulsAway":11,"offsidesHome":2,"offsidesAway":3,"passAccuracyHome":89,"passAccuracyAway":85}'::jsonb,
  '{"homeFormation":"4-3-3","awayFormation":"4-2-3-1","homeStarting":[],"awayStarting":[],"homeBench":[],"awayBench":[],"injuries":[]}'::jsonb,
  '[]'::jsonb,
  '[
    {"countryCode":"GB","network":"Sky Sports Premier League","channelNote":"Official UK broadcast"},
    {"countryCode":"US","network":"Peacock","channelNote":"Official USA stream"},
    {"countryCode":"SA","network":"beIN Sports MENA","channelNote":"Official KSA broadcast"}
  ]'::jsonb,
  '[]'::jsonb,
  '[10,22,40,18,-15,-30,12,28,35,-12,48,30,16]'::jsonb
),
(
  1002, 2, 'UEFA Champions League', 'Europe', 2026, 'League Phase • MD6', 'Santiago Bernabeu',
  now() - interval '38 minutes', '1H', 38,
  '{"id":541,"name":"Real Madrid","shortName":"RMA","primaryColor":"#FFFFFF","secondaryColor":"#FEBE10"}'::jsonb,
  '{"id":50,"name":"Man City","shortName":"MCI","primaryColor":"#6CABDD","secondaryColor":"#1C2C5B"}'::jsonb,
  '{"home":1,"away":1,"halftimeHome":null,"halftimeAway":null}'::jsonb,
  '[
    {"minute":19,"type":"GOAL","teamSide":"away","player":"E. Haaland","detail":"Near-post header"},
    {"minute":29,"type":"GOAL","teamSide":"home","player":"K. Mbappe","detail":"Solo run finish"}
  ]'::jsonb,
  '{"possessionHome":46,"shotsHome":9,"shotsAway":8,"onTargetHome":4,"onTargetAway":3,"xgHome":1.18,"xgAway":1.04,"cornersHome":3,"cornersAway":5,"foulsHome":6,"foulsAway":5,"offsidesHome":1,"offsidesAway":2,"passAccuracyHome":90,"passAccuracyAway":92}'::jsonb,
  '{"homeFormation":"4-3-3","awayFormation":"4-2-3-1","homeStarting":[],"awayStarting":[],"homeBench":[],"awayBench":[],"injuries":[]}'::jsonb,
  '[]'::jsonb,
  '[
    {"countryCode":"GB","network":"TNT Sports 1","channelNote":"Official UK broadcast"},
    {"countryCode":"US","network":"Paramount+","channelNote":"Official USA stream"},
    {"countryCode":"SA","network":"beIN Sports 1","channelNote":"Official KSA broadcast"}
  ]'::jsonb,
  '[]'::jsonb,
  '[-12,-28,-40,20,38,44,10,-15,18]'::jsonb
)
ON CONFLICT (fixture_id) DO NOTHING;

-- Sample Poll Totals
INSERT INTO public.match_poll_totals (fixture_id, home_votes, draw_votes, away_votes) VALUES
  (1001, 4120, 1340, 2980),
  (1002, 5680, 1920, 4410)
ON CONFLICT (fixture_id) DO NOTHING;

-- Sample Trending News (attributed summary snippets only)
INSERT INTO public.news_items (
  title, summary, image_url, source_name, source_url, url_hash, trend_keyword, region, is_trending, trend_score, published_at, expires_at
) VALUES
(
  'Premier League title race heats up after dramatic late winners across England',
  'Arsenal and Liverpool delivered a breathtaking tactical contest as momentum swung repeatedly under the lights. Both managers praised the intensity ahead of a congested winter schedule.',
  'https://images.unsplash.com/photo-1522778119026-d647f0596c20?w=1000',
  'BBC Sport',
  'https://www.bbc.com/sport/football',
  encode(digest('https://www.bbc.com/sport/football', 'sha256'), 'hex'),
  'Premier League',
  'UK',
  true,
  96,
  now() - interval '35 minutes',
  now() + interval '35 hours'
),
(
  'Champions League nights: Mbappe and Haaland reignite football''s defining rivalry',
  'Two generational forwards traded clinical first-half strikes in Madrid as Europe''s elite fought for automatic round-of-16 qualification spots.',
  'https://images.unsplash.com/photo-1574629810360-7efbbe195018?w=1000',
  'The Guardian Football',
  'https://www.theguardian.com/football/championsleague',
  encode(digest('https://www.theguardian.com/football/championsleague', 'sha256'), 'hex'),
  'Champions League',
  'EU',
  true,
  94,
  now() - interval '1 hour',
  now() + interval '35 hours'
),
(
  'MLS transfer window buzz grows as clubs target European stars ahead of new season',
  'Several Eastern and Western Conference contenders are preparing ambitious designated-player moves while Inter Miami expands its squad depth.',
  'https://images.unsplash.com/photo-1518091043644-c1d4457512c6?w=1000',
  'ESPN Soccer',
  'https://www.espn.com/soccer/',
  encode(digest('https://www.espn.com/soccer/', 'sha256'), 'hex'),
  'MLS',
  'US',
  true,
  88,
  now() - interval '2 hours',
  now() + interval '34 hours'
),
(
  'Saudi Pro League title contenders surge forward after commanding weekend displays',
  'Al-Hilal and Al-Nassr kept pace at the top of the table with fluid attacking football in front of packed Riyadh crowds.',
  'https://images.unsplash.com/photo-1508098682722-e99c643e7f76?w=1000',
  'Goal.com',
  'https://www.goal.com/en/saudi-pro-league',
  encode(digest('https://www.goal.com/en/saudi-pro-league', 'sha256'), 'hex'),
  'Saudi Pro League',
  'KSA',
  true,
  85,
  now() - interval '3 hours',
  now() + interval '33 hours'
)
ON CONFLICT (source_url) DO NOTHING;

