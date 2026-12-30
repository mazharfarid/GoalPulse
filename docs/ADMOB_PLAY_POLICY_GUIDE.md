# GoalPulse — AdMob, `app-ads.txt` & Google Play Billing Guide

## 1. Configured Live AdMob IDs

Your production AdMob IDs are stored in gitignored `local.properties` and injected into **release** builds automatically (while **debug** builds always use official Google Test Ad Unit IDs to prevent invalid-traffic bans):

| Type | ID |
|---|---|
| **Publisher ID** | `pub-9444355080150664` |
| **App ID** (`AndroidManifest.xml`) | `ca-app-pub-9444355080150664~8138723621` |
| **Banner** (`ADMOB_BANNER_ID`) | `ca-app-pub-9444355080150664/3609285820` |
| **Native Advanced** (`ADMOB_NATIVE_ID`) | `ca-app-pub-9444355080150664/1180708234` |
| **Interstitial** (`ADMOB_INTERSTITIAL_ID`) | `ca-app-pub-9444355080150664/2653572002` |
| **Rewarded** (`ADMOB_REWARDED_ID`) | `ca-app-pub-9444355080150664/8286897438` |

---

## 2. `app-ads.txt` (Ready in `web/app-ads.txt`)

- Exact filename: **`app-ads.txt`** (not `add-ad.txt`)
- Content already updated with your real Publisher ID:
  ```text
  google.com, pub-9444355080150664, DIRECT, f08c47fec0942fa0
  ```
- **Google Rule:** `app-ads.txt` **cannot work inside an APK/AAB**. Host the `web/` folder free on **Vercel / Netlify / Cloudflare Pages / GitHub Pages**, then set that URL (e.g., `https://your-site.vercel.app`) as your **Website** in **Google Play Console → Store presence → Store settings** so AdMob crawls `https://your-site.vercel.app/app-ads.txt`.

---

## 3. Google Play Console Subscription Setup (Google Pay Checkout)

> **Android Package Name (`applicationId`):** `com.mazharfarid.goalpulse.app`

Open **Google Play Console → GoalPulse → Monetize with Play → Products → Subscriptions → Create subscription**:

### Recommended Setup (1 Subscription + 3 Base Plans)
- **Product ID:** `goalpulse_pro`
- **Name:** `GoalPulse Pro (Ad-Free)`
- Add these **3 Base Plans** and click **Activate** on each:

| Plan | Base Plan ID | Billing Period | Auto-Renewing Price |
|---|---|---|---|
| **1 Month Pro** | `pro-1-month` | 1 month (`P1M`) | **$1.00** |
| **6 Months Pro** | `pro-6-months` | 6 months (`P6M`) | **$5.00** |
| **12 Months Pro** | `pro-12-months` | 12 months (`P1Y`) | **$10.00** |

*(Fallback support is also built in if you prefer creating 3 separate standalone subscriptions using IDs `goalpulse_pro_1m`, `goalpulse_pro_6m`, and `goalpulse_pro_12m`.)*

### How to Test Google Pay / Play Billing
1. Upload a signed build (`.aab`) to **Google Play Console → Testing → Internal testing**.
2. Add your Gmail under **Setup → License testing** so Google Pay uses a free test card (zero real charge).
3. Install the app from the Internal testing opt-in link — tapping **Pay with Google Play / Google Pay** opens the real Google Play / Google Pay payment sheet!

---

## 4. Mandatory Google Play Console Declarations
1. **App Content → Ads**: **Yes, my app contains ads**.
2. **App Content → Advertising ID**: **Yes** → **Advertising or marketing** + **Analytics** (`com.google.android.gms.permission.AD_ID` is declared in `AndroidManifest.xml`).
3. **App Content → Data Safety**: Declare **Device or other IDs** (Advertising ID) + optional **Email/User IDs** for account sync.
4. **AdMob Console → Privacy & Messaging**: Enable **GDPR (EEA & UK)** consent message.
