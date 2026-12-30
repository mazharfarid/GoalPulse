-- GoalPulse Migration: Branded 4-Digit Email OTP Verification
-- Follows Supabase & Postgres best practices:
--   - email_otp_codes stores ONLY SHA-256 hashes (never plaintext codes)
--   - RLS enabled; backend service_role Edge Functions only
--   - protect_profile_fields() blocks clients from self-setting is_email_verified

ALTER TABLE public.users_profile
  ADD COLUMN IF NOT EXISTS is_email_verified BOOLEAN NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS email_verified_at TIMESTAMPTZ;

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
    NEW.is_email_verified := OLD.is_email_verified;
    NEW.email_verified_at := OLD.email_verified_at;
  END IF;
  RETURN NEW;
END;
$$;

REVOKE EXECUTE ON FUNCTION private.protect_profile_fields() FROM PUBLIC, anon, authenticated;

CREATE TABLE IF NOT EXISTS public.email_otp_codes (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id UUID REFERENCES auth.users(id) ON DELETE CASCADE,
  email TEXT NOT NULL,
  code_hash TEXT NOT NULL,
  auth_provider TEXT NOT NULL DEFAULT 'email',
  attempts INT NOT NULL DEFAULT 0,
  expires_at TIMESTAMPTZ NOT NULL,
  consumed_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_email_otp_codes_email_time
  ON public.email_otp_codes (email, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_email_otp_codes_user_time
  ON public.email_otp_codes (user_id, created_at DESC);

ALTER TABLE public.email_otp_codes ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.email_otp_codes FROM PUBLIC, anon, authenticated;

