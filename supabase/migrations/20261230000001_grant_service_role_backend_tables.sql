-- Grant explicit DML privileges to service_role on all public tables & sequences
-- (required for Edge Functions: send-otp, verify-otp, delete-account,
--  sync-fixtures, sync-trending-news, and send-match-alert).
-- anon and authenticated remain strictly controlled by RLS policies.

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO service_role;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO service_role;
