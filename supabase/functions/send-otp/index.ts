// Edge Function: send-otp
// Generates a cryptographically secure 4-digit GoalPulse verification code,
// stores ONLY its SHA-256 hash in public.email_otp_codes (10-min expiry, 30s cooldown),
// and emails a branded GoalPulse HTML verification email via Resend or Brevo.

import { corsHeaders, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient } from "../_shared/supabaseAdmin.ts";

async function sha256Hex(value: string): Promise<string> {
  const bytes = new TextEncoder().encode(value);
  const hashBuffer = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(hashBuffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function generateFourDigitCode(): string {
  const buf = new Uint32Array(1);
  crypto.getRandomValues(buf);
  return String(1000 + (buf[0] % 9000));
}

function buildOtpHtml(displayName: string, code: string): string {
  const safeName = displayName.replace(/[<>&"']/g, "");
  return `<!DOCTYPE html>
<html>
<body style="margin:0;padding:24px;background:#090E13;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#F3F7FB;">
  <div style="max-width:460px;margin:0 auto;background:#111922;border:1px solid #243445;border-radius:20px;padding:32px;text-align:center;">
    <div style="display:inline-block;padding:8px 14px;border-radius:999px;background:rgba(0,230,118,0.14);color:#00E676;font-weight:800;font-size:13px;letter-spacing:0.6px;">
      GOALPULSE
    </div>
    <h1 style="margin:18px 0 8px;font-size:22px;color:#F3F7FB;">Verify your email</h1>
    <p style="margin:0 0 22px;font-size:14px;line-height:1.5;color:#93A4B8;">
      Hi ${safeName || "Football Fan"}, enter this 4-digit verification code in GoalPulse to unlock full access to live scores, predictions, reactions, and goal alerts.
    </p>
    <div style="margin:12px auto 22px;display:inline-block;padding:16px 34px;border-radius:16px;background:#17222E;border:2px solid #00E676;font-size:36px;font-weight:900;letter-spacing:14px;color:#00E676;">
      ${code}
    </div>
    <p style="margin:0;font-size:12px;color:#64748B;">
      This code expires in 10 minutes. If you didn&rsquo;t request this, you can safely ignore this email.
    </p>
  </div>
</body>
</html>`;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  try {
    const body = (await req.json()) as {
      email?: string;
      displayName?: string;
      authProvider?: string;
    };

    const email = (body.email ?? "").trim().toLowerCase();
    const displayName = (body.displayName ?? "Football Fan").trim().slice(0, 80);
    const authProvider = (body.authProvider ?? "email").trim().slice(0, 32);

    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      return jsonResponse({ error: "Please provide a valid email address." }, 400);
    }

    const supabase = createAdminClient();

    // Optional caller identity from Bearer token
    let userId: string | null = null;
    const authHeader = req.headers.get("Authorization") ?? "";
    const bearer = authHeader.replace(/^Bearer\s+/i, "").trim();
    if (bearer && bearer.split(".").length === 3) {
      const { data } = await supabase.auth.getUser(bearer);
      userId = data?.user?.id ?? null;
    }

    // Enforce 30-second resend cooldown per email
    const { data: recentRows } = await supabase
      .from("email_otp_codes")
      .select("created_at")
      .eq("email", email)
      .order("created_at", { ascending: false })
      .limit(1);

    if (recentRows && recentRows.length > 0) {
      const elapsedMs = Date.now() - Date.parse(String(recentRows[0].created_at));
      if (elapsedMs < 30_000) {
        const waitSec = Math.ceil((30_000 - elapsedMs) / 1000);
        return jsonResponse(
          { error: `Please wait ${waitSec}s before requesting another code.` },
          429,
        );
      }
    }

    // Invalidate previous unconsumed codes for this email
    await supabase
      .from("email_otp_codes")
      .update({ consumed_at: new Date().toISOString() })
      .eq("email", email)
      .is("consumed_at", null);

    // Generate & hash 4-digit OTP
    const code = generateFourDigitCode();
    const codeHash = await sha256Hex(`${email}:${code}`);
    const expiresAt = new Date(Date.now() + 10 * 60 * 1000).toISOString();

    const { error: insertErr } = await supabase.from("email_otp_codes").insert({
      user_id: userId,
      email,
      code_hash: codeHash,
      auth_provider: authProvider,
      expires_at: expiresAt,
    });
    if (insertErr) throw insertErr;

    const html = buildOtpHtml(displayName, code);
    const subject = `${code} is your GoalPulse verification code`;
    const text = `Hi ${displayName}, your 4-digit GoalPulse verification code is ${code}. It expires in 10 minutes.`;

    // Primary provider: Resend (supports both RESEND_API_KEY and resend_api_key casing)
    const resendKey = Deno.env.get("RESEND_API_KEY") ?? Deno.env.get("resend_api_key");
    const fromEmail =
      Deno.env.get("OTP_FROM_EMAIL") ??
      Deno.env.get("otp_from_email") ??
      "GoalPulse <onboarding@resend.dev>";
    let sentViaEmail = false;
    let providerHint = "";

    if (resendKey) {
      const res = await fetch("https://api.resend.com/emails", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${resendKey}`,
        },
        body: JSON.stringify({
          from: fromEmail,
          to: [email],
          subject,
          html,
          text,
        }),
      });
      sentViaEmail = res.ok;
      if (!res.ok) {
        const errText = await res.text();
        console.warn("Resend email warning:", res.status, errText);
        providerHint = `Resend returned ${res.status}: ${errText.slice(0, 220)}`;
      }
    }

    // Secondary provider: Brevo
    const brevoKey = Deno.env.get("BREVO_API_KEY") ?? Deno.env.get("brevo_api_key");
    if (!sentViaEmail && brevoKey) {
      const senderEmail = fromEmail.match(/<([^>]+)>/)?.[1] ?? "noreply@goalpulse.app";
      const res = await fetch("https://api.brevo.com/v3/smtp/email", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "api-key": brevoKey,
        },
        body: JSON.stringify({
          sender: { name: "GoalPulse", email: senderEmail },
          to: [{ email, name: displayName }],
          subject,
          htmlContent: html,
          textContent: text,
        }),
      });
      sentViaEmail = res.ok;
      if (!res.ok) {
        const errText = await res.text();
        console.warn("Brevo email warning:", res.status, errText);
        providerHint = providerHint || `Brevo returned ${res.status}: ${errText.slice(0, 220)}`;
      }
    }

    const allowPreview = Deno.env.get("ALLOW_OTP_PREVIEW") === "true";
    return jsonResponse({
      ok: true,
      email,
      sentViaEmail,
      resendConfigured: Boolean(resendKey),
      expiresInSeconds: 600,
      ...(allowPreview && !sentViaEmail ? { previewCode: code } : {}),
      message: sentViaEmail
        ? `We sent a 4-digit verification code from GoalPulse to ${email}.`
        : providerHint ||
          "Verification code generated. Configure RESEND_API_KEY or BREVO_API_KEY to deliver emails.",
    });
  } catch (err) {
    console.error("send-otp error:", err);
    return jsonResponse({ error: String(err) }, 500);
  }
});

