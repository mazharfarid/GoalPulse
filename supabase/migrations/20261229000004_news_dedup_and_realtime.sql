-- GoalPulse Migration: Zero-Duplicate News Constraints & Realtime Streaming
-- Ensures once a football news story is inserted, it can NEVER be repeated
-- even if republished under a different tracking URL or slightly tweaked title.

ALTER TABLE public.news_items
  ADD COLUMN IF NOT EXISTS title_hash TEXT,
  ADD COLUMN IF NOT EXISTS canonical_url TEXT,
  ADD COLUMN IF NOT EXISTS approx_traffic TEXT;

-- Backfill canonical_url and title_hash for existing rows
UPDATE public.news_items
SET
  canonical_url = COALESCE(
    canonical_url,
    lower(regexp_replace(regexp_replace(source_url, '[?#].*$', ''), '/+$', ''))
  ),
  title_hash = COALESCE(
    title_hash,
    encode(
      digest(
        trim(regexp_replace(lower(title), '[^a-z0-9\s]+', ' ', 'g')),
        'sha256'
      ),
      'hex'
    )
  )
WHERE canonical_url IS NULL OR title_hash IS NULL;

-- Ironclad unique constraints (partial indexes allow NULL safety)
CREATE UNIQUE INDEX IF NOT EXISTS idx_news_items_title_hash_unique
  ON public.news_items (title_hash)
  WHERE title_hash IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_news_items_canonical_url_unique
  ON public.news_items (canonical_url)
  WHERE canonical_url IS NOT NULL;

-- Expanded football & strict non-football exclusion dictionary
INSERT INTO public.football_trend_keywords (keyword, kind, weight, category) VALUES
  -- Extra global clubs, leagues & football terms
  ('liga mx', 'positive', 20, 'league'),
  ('soccer star', 'positive', 24, 'term'),
  ('al-qadsiah', 'positive', 18, 'club'),
  ('al-ittihad', 'positive', 18, 'club'),
  ('al-ahli', 'positive', 18, 'club'),
  ('spurs', 'positive', 20, 'club'),
  ('brighton', 'positive', 18, 'club'),
  ('everton', 'positive', 18, 'club'),
  ('sunderland', 'positive', 16, 'club'),
  ('newcastle', 'positive', 18, 'club'),
  ('aston villa', 'positive', 18, 'club'),
  ('west ham', 'positive', 16, 'club'),
  ('nottingham forest', 'positive', 16, 'club'),
  ('atletico madrid', 'positive', 20, 'club'),
  ('napoli', 'positive', 18, 'club'),
  ('roma', 'positive', 16, 'club'),
  ('leverkusen', 'positive', 18, 'club'),
  ('benfica', 'positive', 16, 'club'),
  ('porto', 'positive', 16, 'club'),
  ('ajax', 'positive', 16, 'club'),
  ('celtic', 'positive', 16, 'club'),
  ('rangers', 'positive', 16, 'club'),
  ('copa america', 'positive', 22, 'league'),
  ('afcon', 'positive', 20, 'league'),
  ('fifa', 'positive', 18, 'term'),
  ('uefa', 'positive', 18, 'term'),
  ('team news', 'positive', 12, 'term'),
  -- Strict American football, college bowl & non-soccer exclusions
  ('college football', 'negative', -100, 'exclude'),
  ('birmingham bowl', 'negative', -100, 'exclude'),
  ('rose bowl', 'negative', -100, 'exclude'),
  ('sugar bowl', 'negative', -100, 'exclude'),
  ('cotton bowl', 'negative', -100, 'exclude'),
  ('orange bowl', 'negative', -100, 'exclude'),
  ('fiesta bowl', 'negative', -100, 'exclude'),
  ('bowl game', 'negative', -100, 'exclude'),
  ('heisman', 'negative', -100, 'exclude'),
  ('vikings', 'negative', -100, 'exclude'),
  ('chiefs', 'negative', -100, 'exclude'),
  ('cowboys', 'negative', -100, 'exclude'),
  ('eagles', 'negative', -90, 'exclude'),
  ('49ers', 'negative', -100, 'exclude'),
  ('packers', 'negative', -100, 'exclude'),
  ('bears', 'negative', -90, 'exclude'),
  ('lions', 'negative', -90, 'exclude'),
  ('steelers', 'negative', -100, 'exclude'),
  ('patriots', 'negative', -100, 'exclude'),
  ('wwe', 'negative', -100, 'exclude'),
  ('ufc', 'negative', -100, 'exclude'),
  ('cricket', 'negative', -100, 'exclude'),
  ('tennis', 'negative', -100, 'exclude'),
  ('nba all-star', 'negative', -100, 'exclude')
ON CONFLICT (keyword) DO NOTHING;

-- Stream newly inserted news items immediately via Supabase Realtime
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'news_items'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.news_items;
  END IF;
END;
$$;

