-- GoalPulse Migration: API Quota Guard & Supabase Realtime In-App Notifications
-- Follows Supabase & Postgres best practices:
--   - RLS enabled on every public table
--   - api_quota_usage restricted to backend service_role only
--   - in_app_notifications strictly scoped to (select auth.uid()) = user_id

-- 1. API Quota Tracking Table (guards free 100/day API-Football budget)
CREATE TABLE IF NOT EXISTS public.api_quota_usage (
  provider TEXT NOT NULL,
  usage_date DATE NOT NULL DEFAULT CURRENT_DATE,
  request_count INT NOT NULL DEFAULT 0,
  daily_limit INT NOT NULL DEFAULT 80,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (provider, usage_date)
);

ALTER TABLE public.api_quota_usage ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.api_quota_usage FROM PUBLIC, anon, authenticated;

-- 2. In-App Notifications (always-on Supabase Realtime channel alongside FCM HTTP v1)
CREATE TABLE IF NOT EXISTS public.in_app_notifications (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  fixture_id INT,
  event_type TEXT NOT NULL,
  title TEXT NOT NULL,
  body TEXT NOT NULL,
  deep_link TEXT,
  is_read BOOLEAN NOT NULL DEFAULT false,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_in_app_notifications_user_time
  ON public.in_app_notifications (user_id, created_at DESC);

GRANT SELECT, UPDATE, DELETE ON public.in_app_notifications TO authenticated;
ALTER TABLE public.in_app_notifications ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Users select own notifications" ON public.in_app_notifications
  FOR SELECT TO authenticated
  USING ((select auth.uid()) = user_id);

CREATE POLICY "Users update own notifications" ON public.in_app_notifications
  FOR UPDATE TO authenticated
  USING ((select auth.uid()) = user_id)
  WITH CHECK ((select auth.uid()) = user_id);

CREATE POLICY "Users delete own notifications" ON public.in_app_notifications
  FOR DELETE TO authenticated
  USING ((select auth.uid()) = user_id);

-- Expose in_app_notifications via Supabase Realtime publication
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'in_app_notifications'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.in_app_notifications;
  END IF;
END;
$$;

