package com.goalpulse.app.data.monetization

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button as AndroidButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.goalpulse.app.BuildConfig
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Google Play Console & AdMob 2025/2026 Policy-Compliant Ad Manager:
 *   - Strict Google UMP (GDPR/UK) consent gate BEFORE requesting ads
 *   - Re-openable Privacy Options form for EEA/UK users
 *   - Anchored Adaptive Banner with safe accidental-click padding
 *   - Genuine NativeAdView with unmistakable "Ad" attribution badge
 *   - Frequency-capped Interstitial (natural in-app transitions only, max 1 / 3.5 min)
 *   - Strictly opt-in Rewarded Video (reward granted only onEarnedReward)
 */
object AdManager {
    private const val INTERSTITIAL_COOLDOWN_MS = 210_000L // 3.5 minutes

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAdsState: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    private var lastInterstitialShownMs: Long = 0L
    private var interstitialAd: InterstitialAd? = null
    private var mobileAdsInitialized = false

    fun initializeWithConsent(activity: Activity) {
        runCatching {
            val params = ConsentRequestParameters.Builder()
                .setTagForUnderAgeOfConsent(false)
                .build()
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            updatePrivacyOptionsState(consentInfo)

            consentInfo.requestConsentInfoUpdate(
                activity,
                params,
                {
                    updatePrivacyOptionsState(consentInfo)
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                        updatePrivacyOptionsState(consentInfo)
                        if (consentInfo.canRequestAds()) {
                            _canRequestAds.value = true
                            startMobileAds(activity.applicationContext)
                        }
                    }
                },
                {
                    // Offline/dev fallback only when debug build cannot reach UMP server
                    if (BuildConfig.DEBUG || consentInfo.canRequestAds()) {
                        _canRequestAds.value = true
                        startMobileAds(activity.applicationContext)
                    }
                }
            )

            if (consentInfo.canRequestAds()) {
                _canRequestAds.value = true
                startMobileAds(activity.applicationContext)
            }
        }
    }

    private fun updatePrivacyOptionsState(consentInfo: ConsentInformation) {
        _isPrivacyOptionsRequired.value =
            consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    fun showPrivacyOptionsForm(activity: Activity?, onDismissed: () -> Unit = {}) {
        if (activity == null) {
            onDismissed()
            return
        }
        runCatching {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
                updatePrivacyOptionsState(consentInfo)
                _canRequestAds.value = consentInfo.canRequestAds()
                if (_canRequestAds.value) {
                    startMobileAds(activity.applicationContext)
                }
                onDismissed()
            }
        }.onFailure { onDismissed() }
    }

    private fun startMobileAds(context: Context) {
        if (mobileAdsInitialized) return
        mobileAdsInitialized = true
        runCatching {
            MobileAds.initialize(context) {}
            preloadInterstitial(context)
        }
    }

    private fun preloadInterstitial(context: Context) {
        if (!_canRequestAds.value) return
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            context,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                }
            }
        )
    }

    /**
     * Call ONLY on natural in-app screen transitions (e.g., returning from Match Detail to Matches).
     * Never call on app launch, app exit, or external Chrome Custom Tab opens.
     */
    fun maybeShowExitInterstitial(activity: Activity?, isPro: Boolean) {
        if (isPro || activity == null || !_canRequestAds.value) return
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownMs < INTERSTITIAL_COOLDOWN_MS) return
        val ad = interstitialAd ?: run {
            preloadInterstitial(activity)
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                preloadInterstitial(activity)
            }
        }
        lastInterstitialShownMs = now
        ad.show(activity)
    }

    /**
     * Strictly opt-in rewarded ad flow. Reward is granted ONLY inside onUserEarnedReward.
     */
    fun showRewardedUnlock(
        activity: Activity?,
        isPro: Boolean,
        onUnlocked: () -> Unit,
        onUnavailable: (String) -> Unit = {}
    ) {
        if (isPro) {
            onUnlocked()
            return
        }
        if (activity == null || !_canRequestAds.value) {
            if (BuildConfig.DEBUG) onUnlocked()
            else onUnavailable("Ad consent or network required. Please try again.")
            return
        }
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            activity,
            BuildConfig.ADMOB_REWARDED_ID,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    ad.show(activity) { onUnlocked() }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (BuildConfig.DEBUG) {
                        onUnlocked()
                    } else {
                        onUnavailable("Video ad not ready yet. Please try again shortly.")
                    }
                }
            }
        )
    }
}

@Composable
fun GoalPulseBannerAd(
    isPro: Boolean,
    modifier: Modifier = Modifier
) {
    val canRequestAds by AdManager.canRequestAdsState.collectAsState()
    if (isPro || !canRequestAds) return

    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.coerceAtLeast(320)
    val adView = remember(screenWidthDp) {
        AdView(context).apply {
            setAdSize(
                AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, screenWidthDp)
            )
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            runCatching { loadAd(AdRequest.Builder().build()) }
        }
    }

    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }

    // Safe divider + vertical buffer reduces accidental clicks above bottom navigation bar
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().wrapContentHeight(),
                factory = { adView }
            )
        }
    }
}

/**
 * Renders a real Google AdMob Native Advanced Ad using NativeAdView with an
 * unmistakable "Ad" attribution badge. Falls back to the in-house Pro promo card
 * while loading or when offline.
 */
@Composable
fun GoalPulseNativeAdCard(
    isPro: Boolean,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isPro) return
    val canRequestAds by AdManager.canRequestAdsState.collectAsState()
    val context = LocalContext.current
    var nativeAd by remember { mutableStateOf<NativeAd?>(null) }

    LaunchedEffect(canRequestAds) {
        if (!canRequestAds) return@LaunchedEffect
        runCatching {
            val loader = AdLoader.Builder(context, BuildConfig.ADMOB_NATIVE_ID)
                .forNativeAd { ad ->
                    nativeAd?.destroy()
                    nativeAd = ad
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        nativeAd = null
                    }
                })
                .withNativeAdOptions(NativeAdOptions.Builder().build())
                .build()
            loader.loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            nativeAd?.destroy()
            nativeAd = null
        }
    }

    val loaded = nativeAd
    if (loaded == null) {
        NativeAdPromoCard(onUpgradeClick = onUpgradeClick, modifier = modifier)
        return
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
        factory = { ctx ->
            buildNativeAdView(
                ctx = ctx,
                bgColor = surfaceColor.toArgbInt(),
                textColor = onSurfaceColor.toArgbInt(),
                subTextColor = mutedColor.toArgbInt(),
                accentColor = primaryColor.toArgbInt(),
                onAccentColor = onPrimaryColor.toArgbInt()
            )
        },
        update = { view ->
            bindNativeAd(view, loaded)
        }
    )
}

private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int =
    AndroidColor.argb(
        (alpha * 255).toInt(),
        (red * 255).toInt(),
        (green * 255).toInt(),
        (blue * 255).toInt()
    )

private fun dpToPx(ctx: Context, dp: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), ctx.resources.displayMetrics).toInt()

private fun buildNativeAdView(
    ctx: Context,
    bgColor: Int,
    textColor: Int,
    subTextColor: Int,
    accentColor: Int,
    onAccentColor: Int
): NativeAdView {
    val nativeView = NativeAdView(ctx)
    val root = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(bgColor)
        setPadding(dpToPx(ctx, 14), dpToPx(ctx, 12), dpToPx(ctx, 14), dpToPx(ctx, 12))
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    val iconView = ImageView(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(dpToPx(ctx, 44), dpToPx(ctx, 44)).apply {
            marginEnd = dpToPx(ctx, 12)
        }
        scaleType = ImageView.ScaleType.CENTER_CROP
    }

    val textCol = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dpToPx(ctx, 10)
        }
    }

    // Mandatory clear "Ad" attribution badge (Google Play & AdMob policy)
    val adBadge = TextView(ctx).apply {
        text = "Ad"
        textSize = 10f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(AndroidColor.parseColor("#281A00"))
        setPadding(dpToPx(ctx, 6), dpToPx(ctx, 1), dpToPx(ctx, 6), dpToPx(ctx, 1))
        background = GradientDrawable().apply {
            setColor(AndroidColor.parseColor("#FFB800"))
            cornerRadius = dpToPx(ctx, 4).toFloat()
        }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dpToPx(ctx, 3)
        }
    }

    val headlineView = TextView(ctx).apply {
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(textColor)
        maxLines = 2
    }

    val bodyView = TextView(ctx).apply {
        textSize = 12f
        setTextColor(subTextColor)
        maxLines = 2
    }

    val ctaButton = AndroidButton(ctx).apply {
        textSize = 11f
        isAllCaps = false
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(onAccentColor)
        background = GradientDrawable().apply {
            setColor(accentColor)
            cornerRadius = dpToPx(ctx, 10).toFloat()
        }
        setPadding(dpToPx(ctx, 12), dpToPx(ctx, 6), dpToPx(ctx, 12), dpToPx(ctx, 6))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            dpToPx(ctx, 36)
        )
    }

    textCol.addView(adBadge)
    textCol.addView(headlineView)
    textCol.addView(bodyView)

    root.addView(iconView)
    root.addView(textCol)
    root.addView(ctaButton)

    nativeView.addView(root)
    nativeView.iconView = iconView
    nativeView.headlineView = headlineView
    nativeView.bodyView = bodyView
    nativeView.callToActionView = ctaButton
    return nativeView
}

private fun bindNativeAd(view: NativeAdView, ad: NativeAd) {
    (view.headlineView as? TextView)?.text = ad.headline
    (view.bodyView as? TextView)?.apply {
        text = ad.body.orEmpty()
        visibility = if (ad.body.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE
    }
    (view.callToActionView as? AndroidButton)?.apply {
        text = ad.callToAction ?: "Open"
        visibility = if (ad.callToAction.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE
    }
    (view.iconView as? ImageView)?.apply {
        val drawable = ad.icon?.drawable
        if (drawable != null) {
            setImageDrawable(drawable)
            visibility = android.view.View.VISIBLE
        } else {
            visibility = android.view.View.GONE
        }
    }
    view.setNativeAd(ad)
}

@Composable
fun NativeAdPromoCard(
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = "SPONSORED • AD-FREE OPTION",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Text(
                text = "Enjoy uninterrupted live scores with GoalPulse Pro",
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = "From $1/mo • $5/6 mo • $10/yr • Cancel anytime",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Button(
            onClick = onUpgradeClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text("Go Pro", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}
