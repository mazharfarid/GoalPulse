-- GoalPulse Automated Scheduling (pg_cron + pg_net)
-- Before running in production, store these secrets in Supabase Vault:
--   SELECT vault.create_secret('https://<PROJECT_REF>.supabase.co', 'project_url');
--   SELECT vault.create_secret('<SERVICE_ROLE_KEY>', 'service_role_key');

CREATE EXTENSION IF NOT EXISTS pg_cron;
CREATE EXTENSION IF NOT EXISTS pg_net;

-- Remove existing jobs cleanly if re-running
DO $$
BEGIN
  PERFORM cron.unschedule('sync-live-fixtures') WHERE EXISTS (SELECT 1 FROM cron.job WHERE jobname = 'sync-live-fixtures');
  PERFORM cron.unschedule('sync-trending-news') WHERE EXISTS (SELECT 1 FROM cron.job WHERE jobname = 'sync-trending-news');
  PERFORM cron.unschedule('demote-expired-news') WHERE EXISTS (SELECT 1 FROM cron.job WHERE jobname = 'demote-expired-news');
EXCEPTION
  WHEN undefined_table THEN NULL;
END;
$$;

-- 1. Sync live fixtures & highlights every 2 minutes
SELECT cron.schedule(
  'sync-live-fixtures',
  '*/2 * * * *',
  $$
  SELECT net.http_post(
    url := (SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name = 'project_url') || '/functions/v1/sync-fixtures',
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'Authorization', 'Bearer ' || (SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name = 'service_role_key')
    ),
    body := jsonb_build_object('trigger', 'pg_cron', 'mode', 'live')
  );
  $$
);

-- 2. Automated 4-hour Google Trends + Top-Source News Engine (0 */4 * * *)
SELECT cron.schedule(
  'sync-trending-news',
  '0 */4 * * *',
  $$
  SELECT net.http_post(
    url := (SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name = 'project_url') || '/functions/v1/sync-trending-news',
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'Authorization', 'Bearer ' || (SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name = 'service_role_key')
    ),
    body := jsonb_build_object('trigger', 'pg_cron', 'regions', jsonb_build_array('GB','US','ES','DE','IT','FR'))
  );
  $$
);

-- 3. Auto-demote expired trending articles every hour
SELECT cron.schedule(
  'demote-expired-news',
  '15 * * * *',
  $$
  UPDATE public.news_items
  SET is_trending = false
  WHERE is_trending = true
    AND expires_at IS NOT NULL
    AND expires_at < now();
  $$
);

