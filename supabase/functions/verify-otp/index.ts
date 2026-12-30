// Edge Function: verify-otp
// Verifies a 4-digit GoalPulse email OTP code against its SHA-256 hash,
// enforces max 5 attempts & 10-minute expiry, marks users_profile.is_email_verified = true,
// and confirms the user's email in Supabase Auth so full access unlocks immediately.

import { corsHeaders, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient } from "../_shared/supabaseAdmin.ts";

async function sha256Hex(value: string): Promise<string> {
  const bytes = new TextEncoder().encode(value);
  const hashBuffer = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(hashBuffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  try {
    const body = (await req.json()) as { email?: string; code?: string };
    const email = (body.email ?? "").trim().toLowerCase();
    const code = (body.code ?? "").trim();

    if (!email || !/^\d{4}$/.test(code)) {
      return jsonResponse({ error: "Enter a valid email and 4-digit numeric code." }, 400);
    }

    const supabase = createAdminClient();
    const { data: otpRow, error: fetchErr } = await supabase
      .from("email_otp_codes")
      .select("id, user_id, code_hash, attempts, expires_at")
      .eq("email", email)
      .is("consumed_at", null)
      .order("created_at", { ascending: false })
      .limit(1)
      .maybeSingle();

    if (fetchErr) throw fetchErr;
    if (!otpRow) {
      return jsonResponse({ error: "No active verification code found. Please resend a new code." }, 404);
    }

    if (Date.parse(String(otpRow.expires_at)) < Date.now()) {
      await supabase
        .from("email_otp_codes")
        .update({ consumed_at: new Date().toISOString() })
        .eq("id", otpRow.id);
      return jsonResponse({ error: "This code has expired. Tap Resend to get a new 4-digit code." }, 410);
    }

    const attempts = Number(otpRow.attempts ?? 0);
    if (attempts >= 5) {
      return jsonResponse({ error: "Too many incorrect attempts. Please request a new code." }, 429);
    }

    const expectedHash = await sha256Hex(`${email}:${code}`);
    if (expectedHash !== String(otpRow.code_hash)) {
      const nextAttempts = attempts + 1;
      await supabase
        .from("email_otp_codes")
        .update({ attempts: nextAttempts })
        .eq("id", otpRow.id);
      const remaining = Math.max(0, 5 - nextAttempts);
      return jsonResponse(
        { error: `Incorrect code. ${remaining} attempt${remaining === 1 ? "" : "s"} remaining.` },
        401,
      );
    }

    const nowIso = new Date().toISOString();
    await supabase
      .from("email_otp_codes")
      .update({ consumed_at: nowIso })
      .eq("id", otpRow.id);

    // Resolve user ID if missing on OTP row
    let targetUserId: string | null = otpRow.user_id ? String(otpRow.user_id) : null;
    if (!targetUserId) {
      const { data: listed } = await supabase.auth.admin.listUsers({ perPage: 200 });
      const matched = listed?.users?.find((u) => (u.email ?? "").toLowerCase() === email);
      targetUserId = matched?.id ?? null;
    }

    if (targetUserId) {
      await supabase
        .from("users_profile")
        .update({ is_email_verified: true, email_verified_at: nowIso })
        .eq("id", targetUserId);

      await supabase.auth.admin.updateUserById(targetUserId, {
        email_confirm: true,
      });
    }

    return jsonResponse({
      ok: true,
      verified: true,
      email,
    });
  } catch (err) {
    console.error("verify-otp error:", err);
    return jsonResponse({ error: String(err) }, 500);
  }
});

