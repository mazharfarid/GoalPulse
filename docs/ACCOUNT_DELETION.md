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

## Public Web Deletion URL
Host a simple form at `https://goalpulse.app/delete-account` that collects the registered email and triggers a verified deletion request handled within 48 hours.

