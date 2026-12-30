# GoalPulse Account Deletion Instructions (Google Play Compliance)

## In-App Deletion (Instant)
1. Open **GoalPulse** and go to the **Profile** tab.
2. Scroll to **Compliance & Legal**.
3. Tap **Delete Account** → confirm **Delete Forever**.
4. The app calls the authenticated Supabase Edge Function `delete-account`, which deletes:
   - `public.user_favorites`
   - `public.user_match_alerts`
   - `public.match_polls`
   - `public.leaderboard_entries`
   - `public.users_profile`
   - `auth.users` identity record
5. Local DataStore preferences, poll votes, and FCM tokens are wiped immediately.

## Public Web Deletion URL (Google Play Console)
Use this public URL in **Google Play Console → App content → Account deletion**:
- **`https://mazharfarid.github.io/GoalPulse/delete-account.html`**

Hosted automatically from [`web/delete-account.html`](../web/delete-account.html) via GitHub Pages (enable **Settings → Pages → Source: GitHub Actions** once in your repo). Includes both a direct account deletion form and an email deletion request fallback (`mazhar_farid44@hotmail.com`, handled within 48 hours).

