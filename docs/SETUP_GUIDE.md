# GoalPulse — Setup & Production Deployment Guide

## 1. Free / Unlimited Data & Highlights Architecture

Because **API-Football** caps its free plan at **100 requests/day** and **Highlightly** keys can be unavailable, GoalPulse uses a **3-tier zero-cost / high-limit sync pipeline** inside the `sync-fixtures` Edge Function:

| Layer | Provider | Free Limit | API Key Needed? | Role |
|---|---|---|---|---|
| **Tier 1 (Primary)** | **ESPN Public Soccer JSON API** | Effectively unlimited (cached in Postgres every 2 min) | **No** | Live scores, fixtures, standings, events, broadcasts across Premier League, UCL, UEL, La Liga, Serie A, Bundesliga, Ligue 1, Saudi Pro League, MLS |
| **Tier 2 (Backup)** | **football-data.org v4** | **10 req/min (14,400/day)** | Optional (`FOOTBALL_DATA_API_KEY`) | Automatic fallback if ESPN returns empty |
| **Tier 3 (Enrichment)** | **API-Football (API-Sports)** | **Hard-capped at 80/100 req/day** via `api_quota_usage` table | Optional (`API_FOOTBALL_KEY`) | Keeps 20 calls/day buffer; only fires during live matches |
| **Verified Highlights** | **Official League YouTube RSS** (PL, UEFA, LaLiga, Serie A, Bundesliga, MLS) + optional **ScoreBat Free Feed** | **Unlimited** | **No** (optional `SCOREBAT_API_TOKEN`) | Legal official highlight links opened safely in Chrome Custom Tabs |

> **Security Rule:** NEVER put `API_FOOTBALL_KEY`, `FOOTBALL_DATA_API_KEY`, or `FIREBASE_SERVICE_ACCOUNT` inside the Android app or `local.properties`. Always store them as **Supabase Edge Function Secrets** only.

---

## 2. Modern Notifications (Zero Legacy `FCM_SERVER_KEY`!)

Google deprecated the legacy FCM `fcm/send` endpoint and `FCM_SERVER_KEY` in June 2024. GoalPulse uses **two modern channels** in `send-match-alert`:

1. **Always-On Supabase Realtime Notifications (`public.in_app_notifications`)**: Works immediately with **zero Firebase setup** — inserts matched user alerts and pushes them live to the Android app over Supabase Realtime.
2. **Modern FCM HTTP v1 API (Native Deno WebCrypto)**: Set the `FIREBASE_SERVICE_ACCOUNT` secret (your Firebase Admin SDK JSON file). The Edge Function signs an RS256 OAuth2 JWT with native `crypto.subtle` and sends via `https://fcm.googleapis.com/v1/projects/{project_id}/messages:send`.

---

## 3. Deploy to Your Supabase Project (`qjbnrybjbniqfixrvdgw`)

```powershell
supabase login
supabase link --project-ref qjbnrybjbniqfixrvdgw
supabase db push
```

Store Vault secrets for `pg_cron` (in Supabase SQL Editor):
```sql
SELECT vault.create_secret('https://qjbnrybjbniqfixrvdgw.supabase.co', 'project_url');
SELECT vault.create_secret('YOUR_SERVICE_ROLE_OR_SECRET_KEY', 'service_role_key');
```

Set Edge Function secrets (server-side only):
```powershell
supabase secrets set API_FOOTBALL_KEY="YOUR_API_FOOTBALL_KEY"
# Optional free backup & highlights:
# supabase secrets set FOOTBALL_DATA_API_KEY="YOUR_FOOTBALL_DATA_KEY"
# supabase secrets set SCOREBAT_API_TOKEN="YOUR_SCOREBAT_TOKEN"
# Modern FCM HTTP v1 (minified single-line Firebase Service Account JSON):
# supabase secrets set FIREBASE_SERVICE_ACCOUNT='{"type":"service_account",...}'
```

Deploy all 4 Edge Functions:
```powershell
supabase functions deploy sync-fixtures
supabase functions deploy sync-trending-news
supabase functions deploy send-match-alert
supabase functions deploy delete-account
```

---

## 4. Android App Configuration (`local.properties` — gitignored)

Already configured with your live project URL and publishable key:
```properties
SUPABASE_URL=https://qjbnrybjbniqfixrvdgw.supabase.co
SUPABASE_ANON_KEY=sb_publishable_f2k2MOrgx_Sml-VSOuoAsQ_1_KcMrZv
```

---

## 5. Build & Run Unit Tests
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.12.1"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```
APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## 6. AdMob & Google Play Billing (Google Pay)
See [ADMOB_PLAY_POLICY_GUIDE.md](ADMOB_PLAY_POLICY_GUIDE.md) for your live AdMob IDs, `web/app-ads.txt`, and Google Play Console subscription IDs (`com.mazharfarid.goalpulse.app` → `goalpulse_pro` with base plans `pro-1-month` \$1, `pro-6-months` \$5, `pro-12-months` \$10).

## 7. Branded 4-Digit GoalPulse Email OTP Verification
Deploy migration `20261229000005_email_otp_verification.sql` and the two OTP Edge Functions:
```powershell
supabase db push
supabase secrets set RESEND_API_KEY="re_YOUR_KEY" OTP_FROM_EMAIL="GoalPulse <noreply@yourdomain.com>"
supabase functions deploy send-otp
supabase functions deploy verify-otp
```
*(Alternatively, set `BREVO_API_KEY` instead of `RESEND_API_KEY`. In debug builds without an email key deployed yet, the app shows a `DEV TEST CODE` chip on the 4-digit verification screen so you can test the full flow end-to-end.)*
