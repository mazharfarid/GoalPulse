// Edge Function: send-match-alert
// Modern Push & Realtime Notification Engine (ZERO legacy FCM_SERVER_KEY!)
//
// Channel 1 (Always-On, zero config): Inserts rows into public.in_app_notifications
//                                     broadcast live via Supabase Realtime.
// Channel 2 (FCM HTTP v1):            Uses native Deno WebCrypto RS256 JWT signing
//                                     with FIREBASE_SERVICE_ACCOUNT JSON secret to call
//                                     https://fcm.googleapis.com/v1/projects/{id}/messages:send

import { corsHeaders, jsonResponse } from "../_shared/cors.ts";
import { createAdminClient, isAuthorizedInternalRequest } from "../_shared/supabaseAdmin.ts";

interface MatchAlertPayload {
  fixtureId: number;
  homeTeamId: number;
  awayTeamId: number;
  eventType: "lineup" | "kickoff" | "goal" | "red_card" | "fulltime";
  title: string;
  body: string;
}

interface BreakingNewsPayload {
  title: string;
  body: string;
  articleUrl: string;
}

interface ServiceAccount {
  project_id: string;
  client_email: string;
  private_key: string;
  token_uri?: string;
}

function base64UrlEncode(input: Uint8Array | string): string {
  const raw = typeof input === "string"
    ? btoa(input)
    : btoa(String.fromCharCode(...input));
  return raw.replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

function pemToArrayBuffer(pem: string): ArrayBuffer {
  const clean = pem
    .replace(/-----BEGIN PRIVATE KEY-----/, "")
    .replace(/-----END PRIVATE KEY-----/, "")
    .replace(/\s+/g, "");
  const bin = atob(clean);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) {
    bytes[i] = bin.charCodeAt(i);
  }
  return bytes.buffer;
}

async function getGoogleOAuthAccessToken(sa: ServiceAccount): Promise<string> {
  const nowSec = Math.floor(Date.now() / 1000);
  const tokenUri = sa.token_uri ?? "https://oauth2.googleapis.com/token";

  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const payload = base64UrlEncode(
    JSON.stringify({
      iss: sa.client_email,
      scope: "https://www.googleapis.com/auth/firebase.messaging",
      aud: tokenUri,
      iat: nowSec,
      exp: nowSec + 3600,
    }),
  );
  const signingInput = `${header}.${payload}`;

  const cryptoKey = await crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );

  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    new TextEncoder().encode(signingInput),
  );

  const assertion = `${signingInput}.${base64UrlEncode(new Uint8Array(signature))}`;

  const res = await fetch(tokenUri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });

  const tokenJson = (await res.json()) as { access_token?: string; error?: string };
  if (!res.ok || !tokenJson.access_token) {
    throw new Error(`FCM OAuth2 token exchange failed: ${JSON.stringify(tokenJson)}`);
  }
  return tokenJson.access_token;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (!isAuthorizedInternalRequest(req)) {
    return jsonResponse({ error: "Unauthorized" }, 401);
  }

  const supabase = createAdminClient();
  const serviceAccountRaw = Deno.env.get("FIREBASE_SERVICE_ACCOUNT");
  let serviceAccount: ServiceAccount | null = null;
  if (serviceAccountRaw) {
    try {
      serviceAccount = JSON.parse(serviceAccountRaw) as ServiceAccount;
    } catch (e) {
      console.warn("Invalid FIREBASE_SERVICE_ACCOUNT JSON:", e);
    }
  }

  try {
    const body = (await req.json()) as {
      alerts?: MatchAlertPayload[];
      breakingNews?: BreakingNewsPayload;
    };

    const realtimeRows: Array<Record<string, unknown>> = [];
    const fcmMessages: Array<{
      token: string;
      title: string;
      body: string;
      channelId: string;
      data: Record<string, string>;
    }> = [];

    for (const alert of body.alerts ?? []) {
      const toggleColumn =
        alert.eventType === "lineup"
          ? "notify_lineup"
          : alert.eventType === "kickoff"
            ? "notify_kickoff"
            : alert.eventType === "goal"
              ? "notify_goal"
              : alert.eventType === "red_card"
                ? "notify_red_card"
                : "notify_fulltime";

      const { data: subs } = await supabase
        .from("user_match_alerts")
        .select("user_id")
        .eq(toggleColumn, true)
        .or(
          `and(entity_type.eq.match,entity_id.eq.${alert.fixtureId}),and(entity_type.eq.team,entity_id.in.(${alert.homeTeamId},${alert.awayTeamId}))`,
        );

      const userIds = Array.from(new Set((subs ?? []).map((s) => String(s.user_id))));
      if (userIds.length === 0) continue;

      const deepLink = `goalpulse://match/${alert.fixtureId}`;
      for (const uid of userIds) {
        realtimeRows.push({
          user_id: uid,
          fixture_id: alert.fixtureId,
          event_type: alert.eventType,
          title: alert.title,
          body: alert.body,
          deep_link: deepLink,
        });
      }

      const { data: profiles } = await supabase
        .from("users_profile")
        .select("id, fcm_token")
        .in("id", userIds)
        .not("fcm_token", "is", null);

      for (const profile of profiles ?? []) {
        if (!profile.fcm_token) continue;
        fcmMessages.push({
          token: String(profile.fcm_token),
          title: alert.title,
          body: alert.body,
          channelId: alert.eventType === "goal" ? "goals_alerts" : "match_events",
          data: {
            type: alert.eventType,
            fixture_id: String(alert.fixtureId),
            deep_link: deepLink,
          },
        });
      }
    }

    if (body.breakingNews) {
      const today = new Date().toISOString().slice(0, 10);
      const { data: profiles } = await supabase
        .from("users_profile")
        .select("id, fcm_token, notification_prefs, breaking_alerts_today, breaking_alerts_date");

      for (const profile of profiles ?? []) {
        const prefs = (profile.notification_prefs ?? {}) as { breaking_news?: boolean };
        if (prefs.breaking_news === false) continue;
        const sentToday = profile.breaking_alerts_date === today
          ? Number(profile.breaking_alerts_today ?? 0)
          : 0;
        if (sentToday >= 2) continue;

        realtimeRows.push({
          user_id: profile.id,
          fixture_id: null,
          event_type: "breaking_news",
          title: body.breakingNews.title,
          body: body.breakingNews.body,
          deep_link: body.breakingNews.articleUrl,
        });

        if (profile.fcm_token) {
          fcmMessages.push({
            token: String(profile.fcm_token),
            title: body.breakingNews.title,
            body: body.breakingNews.body,
            channelId: "breaking_news",
            data: {
              type: "breaking_news",
              url: body.breakingNews.articleUrl,
            },
          });
        }

        await supabase
          .from("users_profile")
          .update({ breaking_alerts_today: sentToday + 1, breaking_alerts_date: today })
          .eq("id", profile.id);
      }
    }

    // Channel 1: Always store & broadcast via Supabase Realtime
    let realtimeQueued = 0;
    if (realtimeRows.length > 0) {
      const { error: rtErr } = await supabase.from("in_app_notifications").insert(realtimeRows);
      if (!rtErr) realtimeQueued = realtimeRows.length;
    }

    // Channel 2: Modern FCM HTTP v1 API (OAuth2 Service Account JWT via WebCrypto)
    let fcmDelivered = 0;
    if (serviceAccount && fcmMessages.length > 0) {
      const accessToken = await getGoogleOAuthAccessToken(serviceAccount);
      const endpoint =
        `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`;

      for (const msg of fcmMessages) {
        const res = await fetch(endpoint, {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: {
              token: msg.token,
              notification: { title: msg.title, body: msg.body },
              android: {
                priority: msg.channelId === "goals_alerts" ? "HIGH" : "NORMAL",
                notification: { channel_id: msg.channelId },
              },
              data: msg.data,
            },
          }),
        });
        if (res.ok) fcmDelivered += 1;
      }
    }

    return jsonResponse({
      ok: true,
      realtimeNotificationsSaved: realtimeQueued,
      fcmV1Queued: fcmMessages.length,
      fcmV1Delivered: fcmDelivered,
      fcmV1Configured: Boolean(serviceAccount),
    });
  } catch (err) {
    console.error("send-match-alert error:", err);
    return jsonResponse({ error: String(err) }, 500);
  }
});
