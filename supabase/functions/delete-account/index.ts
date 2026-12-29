// Edge Function: delete-account
// Mandatory Google Play Console self-service account deletion endpoint.
// Requires valid caller JWT; deletes user profile, favorites, polls, alerts, and auth account.

import { corsHeaders, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient } from "../_shared/supabaseAdmin.ts";

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST" && req.method !== "DELETE") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  const authHeader = req.headers.get("Authorization") ?? "";
  const token = authHeader.replace(/^Bearer\s+/i, "").trim();
  if (!token) {
    return jsonResponse({ error: "Missing authorization token" }, 401);
  }

  const supabase = createAdminClient();
  try {
    const {
      data: { user },
      error: userError,
    } = await supabase.auth.getUser(token);

    if (userError || !user) {
      return jsonResponse({ error: "Invalid or expired session" }, 401);
    }

    // Explicitly purge user-owned rows before deleting auth.users record
    await Promise.all([
      supabase.from("user_favorites").delete().eq("user_id", user.id),
      supabase.from("user_match_alerts").delete().eq("user_id", user.id),
      supabase.from("match_polls").delete().eq("user_id", user.id),
      supabase.from("leaderboard_entries").delete().eq("user_id", user.id),
      supabase.from("users_profile").delete().eq("id", user.id),
    ]);

    const { error: deleteErr } = await supabase.auth.admin.deleteUser(user.id);
    if (deleteErr) throw deleteErr;

    return jsonResponse({ ok: true, deletedUserId: user.id });
  } catch (err) {
    console.error("delete-account error:", err);
    return jsonResponse({ error: String(err) }, 500);
  }
});

