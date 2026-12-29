-- GoalPulse Initial Schema
-- Follows Supabase & Postgres best practices:
--   - RLS enabled on every public table
--   - Explicit GRANTs for anon/authenticated
--   - Uses TO authenticated/anon (never auth.role())
--   - Wraps auth.uid() in (select auth.uid())
--   - UPDATE policies define both USING and WITH CHECK
--   - No SECURITY DEFINER functions exposed in public

CREATE SCHEMA IF NOT EXISTS private;
REVOKE ALL ON SCHEMA private FROM PUBLIC, anon, authenticated;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. User profiles & preferences
CREATE TABLE IF NOT EXISTS public.users_profile (
  id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  display_name TEXT NOT NULL DEFAULT 'Football Fan',
  country_code TEXT NOT NULL DEFAULT 'GB',
  preferred_lang TEXT NOT NULL DEFAULT 'en' CHECK (preferred_lang IN ('en', 'en-US', 'ar')),
  is_pro BOOLEAN NOT NULL DEFAULT false,
  fcm_token TEXT,
  favorite_team_id INT,
  notification_prefs JSONB NOT NULL DEFAULT '{"lineup":true,"kickoff":true,"goal":true,"red_card":true,"fulltime":true,"breaking_news":true}'::jsonb,
  prediction_points INT NOT NULL DEFAULT 0,
  prediction_streak INT NOT NULL DEFAULT 0,
  breaking_alerts_today INT NOT NULL DEFAULT 0,
  breaking_alerts_date DATE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. Public leaderboard table (avoids exposing email/fcm_token or bypassing RLS on users_profile)
CREATE TABLE IF NOT EXISTS public.leaderboard_entries (
  user_id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  display_name TEXT NOT NULL,
  country_code TEXT NOT NULL DEFAULT 'GB',
  prediction_points INT NOT NULL DEFAULT 0,
  prediction_streak INT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 3. Followed teams, leagues, or matches
CREATE TABLE IF NOT EXISTS public.user_favorites (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  entity_type TEXT NOT NULL CHECK (entity_type IN ('team', 'league', 'match')),
  entity_id INT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (user_id, entity_type, entity_id)
);

-- 4. Per-team & per-match smart notification preferences
CREATE TABLE IF NOT EXISTS public.user_match_alerts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  entity_type TEXT NOT NULL CHECK (entity_type IN ('team', 'match')),
  entity_id INT NOT NULL,
  notify_lineup BOOLEAN NOT NULL DEFAULT true,
  notify_kickoff BOOLEAN NOT NULL DEFAULT true,
  notify_goal BOOLEAN NOT NULL DEFAULT true,
  notify_red_card BOOLEAN NOT NULL DEFAULT true,
  notify_fulltime BOOLEAN NOT NULL DEFAULT true,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (user_id, entity_type, entity_id)
);

-- 5. Cached fixtures & live scores (populated by sync-fixtures Edge Function only)
CREATE TABLE IF NOT EXISTS public.fixtures_cache (
  fixture_id INT PRIMARY KEY,
  league_id INT NOT NULL,
  league_name TEXT NOT NULL,
  league_country TEXT,
  league_logo TEXT,
  season INT NOT NULL,
  round_name TEXT,
  venue_name TEXT,
  kickoff_utc TIMESTAMPTZ NOT NULL,
  status TEXT NOT NULL,
  elapsed INT NOT NULL DEFAULT 0,
  home_team JSONB NOT NULL,
  away_team JSONB NOT NULL,
  score_json JSONB NOT NULL,
  events_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  stats_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  lineups_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  h2h_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  broadcasters_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  highlights_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  momentum_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 6. Cached league standings + top scorers/assists
CREATE TABLE IF NOT EXISTS public.standings_cache (
  league_id INT NOT NULL,
  season INT NOT NULL,
  league_name TEXT NOT NULL,
  league_country TEXT,
  league_logo TEXT,
  table_json JSONB NOT NULL,
  top_scorers_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  top_assists_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (league_id, season)
);

-- 7. Prediction polls (private individual votes) + public aggregate totals table
CREATE TABLE IF NOT EXISTS public.match_polls (
  fixture_id INT NOT NULL,
  user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  vote TEXT NOT NULL CHECK (vote IN ('home', 'draw', 'away')),
  points_awarded INT NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (fixture_id, user_id)
);

CREATE TABLE IF NOT EXISTS public.match_poll_totals (
  fixture_id INT PRIMARY KEY,
  home_votes INT NOT NULL DEFAULT 0,
  draw_votes INT NOT NULL DEFAULT 0,
  away_votes INT NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 8. Live match emoji reactions (Realtime broadcast)
CREATE TABLE IF NOT EXISTS public.match_reactions (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  fixture_id INT NOT NULL,
  user_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
  emoji TEXT NOT NULL CHECK (emoji IN ('⚽', '🔥', '😡', 'VAR?')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 9. Automated 4-hour Google Trends + authoritative news items
CREATE TABLE IF NOT EXISTS public.news_items (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  title TEXT NOT NULL,
  summary TEXT,
  image_url TEXT,
  source_name TEXT NOT NULL,
  source_url TEXT UNIQUE NOT NULL,
  url_hash TEXT UNIQUE,
  trend_keyword TEXT,
  region TEXT NOT NULL CHECK (region IN ('US', 'UK', 'EU', 'KSA', 'GLOBAL')),
  is_trending BOOLEAN NOT NULL DEFAULT false,
  trend_score INT NOT NULL DEFAULT 0,
  published_at TIMESTAMPTZ,
  fetched_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ
);

-- 10. Curated football topic filter dictionary (positive & negative keywords)
CREATE TABLE IF NOT EXISTS public.football_trend_keywords (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  keyword TEXT UNIQUE NOT NULL,
  kind TEXT NOT NULL CHECK (kind IN ('positive', 'negative')),
  weight INT NOT NULL DEFAULT 10,
  category TEXT NOT NULL DEFAULT 'general'
);

-- =============================================================================
-- Performance & RLS Indexes
-- =============================================================================
CREATE INDEX IF NOT EXISTS idx_user_favorites_user_id ON public.user_favorites (user_id);
CREATE INDEX IF NOT EXISTS idx_user_match_alerts_user_id ON public.user_match_alerts (user_id);
CREATE INDEX IF NOT EXISTS idx_user_match_alerts_entity ON public.user_match_alerts (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_fixtures_cache_kickoff ON public.fixtures_cache (kickoff_utc);
CREATE INDEX IF NOT EXISTS idx_fixtures_cache_league_kickoff ON public.fixtures_cache (league_id, kickoff_utc);
CREATE INDEX IF NOT EXISTS idx_fixtures_cache_live ON public.fixtures_cache (status)
  WHERE status IN ('1H', 'HT', '2H', 'ET', 'P', 'LIVE');
CREATE INDEX IF NOT EXISTS idx_match_polls_user_id ON public.match_polls (user_id);
CREATE INDEX IF NOT EXISTS idx_match_reactions_fixture_time ON public.match_reactions (fixture_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_news_items_trending_region ON public.news_items (is_trending, region, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_news_items_expires_at ON public.news_items (expires_at) WHERE is_trending = true;
CREATE INDEX IF NOT EXISTS idx_leaderboard_points ON public.leaderboard_entries (prediction_points DESC, prediction_streak DESC);

-- =============================================================================
-- Private Trigger Functions
-- =============================================================================

-- Auto-update updated_at column
CREATE OR REPLACE FUNCTION private.set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = ''
AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END;
$$;

-- Create users_profile and leaderboard entry on signup
CREATE OR REPLACE FUNCTION private.handle_new_user()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_display_name TEXT;
BEGIN
  v_display_name := COALESCE(
    NULLIF(TRIM(NEW.raw_user_meta_data ->> 'full_name'), ''),
    NULLIF(TRIM(NEW.raw_user_meta_data ->> 'name'), ''),
    NULLIF(split_part(COALESCE(NEW.email, ''), '@', 1), ''),
    'Football Fan'
  );

  INSERT INTO public.users_profile (id, display_name)
  VALUES (NEW.id, v_display_name)
  ON CONFLICT (id) DO NOTHING;

  INSERT INTO public.leaderboard_entries (user_id, display_name, country_code, prediction_points, prediction_streak)
  VALUES (NEW.id, v_display_name, 'GB', 0, 0)
  ON CONFLICT (user_id) DO NOTHING;

  RETURN NEW;
END;
$$;

-- Prevent clients from modifying server-owned billing / scoring columns
CREATE OR REPLACE FUNCTION private.protect_profile_fields()
RETURNS TRIGGER
LANGUAGE plpgsql
SET search_path = ''
AS $$
BEGIN
  IF current_setting('role', true) NOT IN ('service_role', 'postgres', 'supabase_admin') THEN
    NEW.is_pro := OLD.is_pro;
    NEW.prediction_points := OLD.prediction_points;
    NEW.prediction_streak := OLD.prediction_streak;
    NEW.breaking_alerts_today := OLD.breaking_alerts_today;
    NEW.breaking_alerts_date := OLD.breaking_alerts_date;
  END IF;
  RETURN NEW;
END;
$$;

-- Keep public leaderboard synchronized from users_profile
CREATE OR REPLACE FUNCTION private.sync_leaderboard_entry()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  INSERT INTO public.leaderboard_entries (user_id, display_name, country_code, prediction_points, prediction_streak, updated_at)
  VALUES (NEW.id, NEW.display_name, NEW.country_code, NEW.prediction_points, NEW.prediction_streak, now())
  ON CONFLICT (user_id) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    country_code = EXCLUDED.country_code,
    prediction_points = EXCLUDED.prediction_points,
    prediction_streak = EXCLUDED.prediction_streak,
    updated_at = now();
  RETURN NEW;
END;
$$;

-- Keep match_poll_totals synchronized whenever a poll vote is inserted/updated/deleted
CREATE OR REPLACE FUNCTION private.sync_poll_totals()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  v_fixture_id INT;
BEGIN
  v_fixture_id := COALESCE(NEW.fixture_id, OLD.fixture_id);
  INSERT INTO public.match_poll_totals (fixture_id, home_votes, draw_votes, away_votes, updated_at)
  SELECT
    v_fixture_id,
    COUNT(*) FILTER (WHERE vote = 'home')::INT,
    COUNT(*) FILTER (WHERE vote = 'draw')::INT,
    COUNT(*) FILTER (WHERE vote = 'away')::INT,
    now()
  FROM public.match_polls
  WHERE fixture_id = v_fixture_id
  ON CONFLICT (fixture_id) DO UPDATE SET
    home_votes = EXCLUDED.home_votes,
    draw_votes = EXCLUDED.draw_votes,
    away_votes = EXCLUDED.away_votes,
    updated_at = now();
  RETURN COALESCE(NEW, OLD);
END;
$$;

REVOKE EXECUTE ON ALL FUNCTIONS IN SCHEMA private FROM PUBLIC, anon, authenticated;

-- Attach Triggers
DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW EXECUTE FUNCTION private.handle_new_user();

DROP TRIGGER IF EXISTS trg_users_profile_updated_at ON public.users_profile;
CREATE TRIGGER trg_users_profile_updated_at
  BEFORE UPDATE ON public.users_profile
  FOR EACH ROW EXECUTE FUNCTION private.set_updated_at();

DROP TRIGGER IF EXISTS trg_users_profile_protect ON public.users_profile;
CREATE TRIGGER trg_users_profile_protect
  BEFORE UPDATE ON public.users_profile
  FOR EACH ROW EXECUTE FUNCTION private.protect_profile_fields();

DROP TRIGGER IF EXISTS trg_users_profile_sync_leaderboard ON public.users_profile;
CREATE TRIGGER trg_users_profile_sync_leaderboard
  AFTER INSERT OR UPDATE OF display_name, country_code, prediction_points, prediction_streak
  ON public.users_profile
  FOR EACH ROW EXECUTE FUNCTION private.sync_leaderboard_entry();

DROP TRIGGER IF EXISTS trg_user_match_alerts_updated_at ON public.user_match_alerts;
CREATE TRIGGER trg_user_match_alerts_updated_at
  BEFORE UPDATE ON public.user_match_alerts
  FOR EACH ROW EXECUTE FUNCTION private.set_updated_at();

DROP TRIGGER IF EXISTS trg_match_polls_updated_at ON public.match_polls;
CREATE TRIGGER trg_match_polls_updated_at
  BEFORE UPDATE ON public.match_polls
  FOR EACH ROW EXECUTE FUNCTION private.set_updated_at();

DROP TRIGGER IF EXISTS trg_match_polls_totals ON public.match_polls;
CREATE TRIGGER trg_match_polls_totals
  AFTER INSERT OR UPDATE OR DELETE ON public.match_polls
  FOR EACH ROW EXECUTE FUNCTION private.sync_poll_totals();

-- =============================================================================
-- Grants (Data API exposure)
-- =============================================================================
GRANT SELECT ON public.fixtures_cache TO anon, authenticated;
GRANT SELECT ON public.standings_cache TO anon, authenticated;
GRANT SELECT ON public.news_items TO anon, authenticated;
GRANT SELECT ON public.leaderboard_entries TO anon, authenticated;
GRANT SELECT ON public.match_poll_totals TO anon, authenticated;
GRANT SELECT ON public.match_reactions TO anon, authenticated;

GRANT INSERT ON public.match_reactions TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.users_profile TO authenticated;
GRANT SELECT, INSERT, DELETE ON public.user_favorites TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.user_match_alerts TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.match_polls TO authenticated;

-- football_trend_keywords is backend-only (service_role)
REVOKE ALL ON public.football_trend_keywords FROM PUBLIC, anon, authenticated;

-- =============================================================================
-- Row-Level Security (RLS)
-- =============================================================================
ALTER TABLE public.users_profile ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.leaderboard_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_match_alerts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fixtures_cache ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.standings_cache ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.match_polls ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.match_poll_totals ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.match_reactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.news_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.football_trend_keywords ENABLE ROW LEVEL SECURITY;

-- Public read-only sports & news caches
CREATE POLICY "Public read fixtures_cache" ON public.fixtures_cache
  FOR SELECT TO anon, authenticated USING (true);

CREATE POLICY "Public read standings_cache" ON public.standings_cache
  FOR SELECT TO anon, authenticated USING (true);

CREATE POLICY "Public read news_items" ON public.news_items
  FOR SELECT TO anon, authenticated USING (true);

CREATE POLICY "Public read leaderboard_entries" ON public.leaderboard_entries
  FOR SELECT TO anon, authenticated USING (true);

CREATE POLICY "Public read match_poll_totals" ON public.match_poll_totals
  FOR SELECT TO anon, authenticated USING (true);

-- Match reactions: anyone can view, signed-in users can post their own
CREATE POLICY "Public read match_reactions" ON public.match_reactions
  FOR SELECT TO anon, authenticated USING (true);

CREATE POLICY "Authenticated insert own match_reactions" ON public.match_reactions
  FOR INSERT TO authenticated
  WITH CHECK ((select auth.uid()) = user_id);

-- users_profile: owner only
CREATE POLICY "Users select own profile" ON public.users_profile
  FOR SELECT TO authenticated
  USING ((select auth.uid()) = id);

CREATE POLICY "Users insert own profile" ON public.users_profile
  FOR INSERT TO authenticated
  WITH CHECK ((select auth.uid()) = id);

CREATE POLICY "Users update own profile" ON public.users_profile
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = id)
  WITH CHECK ((select auth.uid()) = id);

CREATE POLICY "Users delete own profile" ON public.users_profile
  FOR DELETE TO authenticated
  USING ((select auth.uid()) = id);

-- user_favorites: owner only
CREATE POLICY "Users select own favorites" ON public.user_favorites
  FOR SELECT TO authenticated
  USING ((select auth.uid()) = user_id);

CREATE POLICY "Users insert own favorites" ON public.user_favorites
  FOR INSERT TO authenticated
  WITH CHECK ((select auth.uid()) = user_id);

CREATE POLICY "Users delete own favorites" ON public.user_favorites
  FOR DELETE TO authenticated
  USING ((select auth.uid()) = user_id);

-- user_match_alerts: owner only
CREATE POLICY "Users select own alerts" ON public.user_match_alerts
  FOR SELECT TO authenticated
  USING ((select auth.uid()) = user_id);

CREATE POLICY "Users insert own alerts" ON public.user_match_alerts
  FOR INSERT TO authenticated
  WITH CHECK ((select auth.uid()) = user_id);

CREATE POLICY "Users update own alerts" ON public.user_match_alerts
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = user_id)
  WITH CHECK ((select auth.uid()) = user_id);

CREATE POLICY "Users delete own alerts" ON public.user_match_alerts
  FOR DELETE TO authenticated
  USING ((select auth.uid()) = user_id);

-- match_polls: owner can manage own votes
CREATE POLICY "Users select own poll votes" ON public.match_polls
  FOR SELECT TO authenticated
  USING ((select auth.uid()) = user_id);

CREATE POLICY "Users insert own poll vote" ON public.match_polls
  FOR INSERT TO authenticated
  WITH CHECK ((select auth.uid()) = user_id);

CREATE POLICY "Users update own poll vote" ON public.match_polls
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = user_id)
  WITH CHECK ((select auth.uid()) = user_id);

CREATE POLICY "Users delete own poll vote" ON public.match_polls
  FOR DELETE TO authenticated
  USING ((select auth.uid()) = user_id);

-- =============================================================================
-- Realtime Publication
-- =============================================================================
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'fixtures_cache'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.fixtures_cache;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'match_reactions'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.match_reactions;
  END IF;
END;
$$;

