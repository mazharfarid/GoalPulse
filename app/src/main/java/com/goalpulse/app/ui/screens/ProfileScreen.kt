package com.goalpulse.app.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goalpulse.app.BuildConfig
import com.goalpulse.app.R
import com.goalpulse.app.core.model.AppLanguage
import com.goalpulse.app.core.model.AppThemeMode
import com.goalpulse.app.core.model.NotificationPreferences
import com.goalpulse.app.data.monetization.AdManager
import com.goalpulse.app.data.monetization.BillingManager
import com.goalpulse.app.data.monetization.ProPlan
import com.goalpulse.app.ui.components.CustomTabLauncher
import com.goalpulse.app.ui.theme.LiveCoral
import com.goalpulse.app.ui.theme.TrophyGold
import com.goalpulse.app.ui.viewmodel.GoalPulseUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: GoalPulseUiState,
    billingManager: BillingManager,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (AppThemeMode) -> Unit,
    onNotificationPrefsChange: (NotificationPreferences) -> Unit,
    onTogglePro: (Boolean) -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenSignUp: () -> Unit,
    onOpenVerifyOtp: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onEditFavorites: () -> Unit,
    onClearFeedback: () -> Unit
) {
    val activity = LocalContext.current as? Activity
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showProSheet by remember { mutableStateOf(false) }
    var selectedPlan by remember { mutableStateOf(ProPlan.TWELVE_MONTHS) }
    var billingStatusMessage by remember { mutableStateOf<String?>(null) }
    val localizedPrices by billingManager.localizedPrices.collectAsState()
    val prefs = state.prefs

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Profile & Settings", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        // Feedback banner
        if (state.authFeedback != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(state.authFeedback, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearFeedback) { Text("OK", fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Account Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(50.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (prefs.localSignedIn) prefs.localUserName else "Guest Fan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (prefs.localSignedIn && prefs.isEmailVerified) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = "Verified", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = when {
                                prefs.pendingVerificationEmail != null -> "Verify ${prefs.pendingVerificationEmail}"
                                prefs.localSignedIn -> prefs.localUserEmail ?: "Verified GoalPulse Account"
                                else -> "Sign in or create an account to sync favorites & polls"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${prefs.localPredictionPoints} pts • 🔥 ${prefs.localPredictionStreak} streak",
                            color = TrophyGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    if (prefs.localSignedIn) {
                        OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(12.dp)) {
                            Text("Sign Out", fontSize = 11.sp)
                        }
                    }
                }

                if (prefs.pendingVerificationEmail != null) {
                    Button(
                        onClick = onOpenVerifyOtp,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TrophyGold, contentColor = Color(0xFF281A00)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enter 4-Digit Code to Unlock Full Access", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                } else if (!prefs.localSignedIn) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenSignIn,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sign In", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenSignUp,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Create Account", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // GoalPulse Pro Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(TrophyGold.copy(alpha = 0.25f), MaterialTheme.colorScheme.surface)
                        )
                    )
                    .border(1.5.dp, TrophyGold.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .clickable { showProSheet = true }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.WorkspacePremium, null, tint = TrophyGold, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (prefs.isPro) "GoalPulse Pro Active" else "Upgrade to GoalPulse Pro",
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (prefs.isPro) "Ad-free scores, unlimited H2H stats & priority alerts" else "Go ad-free: $1/mo • $5/6 mo • $10/yr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (BuildConfig.DEBUG) {
                    Switch(checked = prefs.isPro, onCheckedChange = onTogglePro)
                } else {
                    Text(
                        if (prefs.isPro) "Active" else "Plans",
                        color = TrophyGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Favorites & Leaderboard
        item {
            SettingsGroup(title = "Personalization & Leaderboard", icon = Icons.Rounded.EmojiEvents) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${prefs.favoriteLeagueIds.size} leagues • ${prefs.favoriteTeamIds.size} clubs followed", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onEditFavorites) { Text("Edit Favorites", fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(6.dp))
                state.leaderboard.take(4).forEach { entry ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("#${entry.rank}", Modifier.width(28.dp), fontWeight = FontWeight.Bold, color = if (entry.rank == 1) TrophyGold else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text("${entry.displayName} (${entry.countryCode})", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text("${entry.predictionPoints} pts", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    }
                }
            }
        }

        // Smart Notifications
        item {
            val n = prefs.notificationPrefs
            SettingsGroup(title = "Smart Push Notifications (FCM)", icon = Icons.Rounded.Notifications) {
                ToggleRow("Goals", n.goal) { onNotificationPrefsChange(n.copy(goal = it)) }
                ToggleRow("Lineup Announced", n.lineup) { onNotificationPrefsChange(n.copy(lineup = it)) }
                ToggleRow("Kick-off & Full-Time", n.kickoff) { onNotificationPrefsChange(n.copy(kickoff = it, fulltime = it)) }
                ToggleRow("Red Cards", n.redCard) { onNotificationPrefsChange(n.copy(redCard = it)) }
                ToggleRow("Breaking Trending News (max 2/day)", n.breakingNews) { onNotificationPrefsChange(n.copy(breakingNews = it)) }
            }
        }

        // Language (Football / Soccer / Arabic RTL)
        item {
            SettingsGroup(title = "Language & Terminology", icon = Icons.Rounded.Language) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        val active = prefs.language == lang
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onLanguageChange(lang) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (lang) {
                                    AppLanguage.EN_GB -> "UK\nFootball"
                                    AppLanguage.EN_US -> "US\nSoccer"
                                    AppLanguage.AR -> "العربية\nRTL"
                                },
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // Theme Mode
        item {
            SettingsGroup(title = "Appearance", icon = Icons.Rounded.Palette) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        val active = prefs.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onThemeChange(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                mode.label,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Compliance & Account Deletion (Play Console mandatory)
        item {
            SettingsGroup(title = "Compliance & Legal", icon = Icons.Rounded.PrivacyTip) {
                Text(
                    stringResource(R.string.trademark_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { AdManager.showPrivacyOptionsForm(activity) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Manage Ad Consent (GDPR / UK)", fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { showPrivacyDialog = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Privacy Policy", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = LiveCoral.copy(alpha = 0.16f), contentColor = LiveCoral),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete Account", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Account Permanently?") },
            text = { Text("This deletes your profile, favorites, prediction polls, alert preferences, and Supabase Auth account immediately.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteAccount(); showDeleteDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveCoral, contentColor = Color.White)
                ) { Text("Delete Forever") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPrivacyDialog) {
        val ctx = LocalContext.current
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy, GDPR & Attribution") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "GoalPulse uses Google UMP Consent before serving ads in the EEA/UK. Trending news shows short attributed summaries and links directly to original publishers. Users may delete their account anytime in-app or via the public deletion portal."
                    )
                    OutlinedButton(
                        onClick = { CustomTabLauncher.openUrl(ctx, "https://mazharfarid.github.io/GoalPulse/privacy.html") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open Online Privacy Policy", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { CustomTabLauncher.openUrl(ctx, "https://mazharfarid.github.io/GoalPulse/delete-account.html") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Open Web Account Deletion Page", fontSize = 12.sp) }
                }
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") } }
        )
    }

    if (showProSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showProSheet = false
                billingStatusMessage = null
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = TrophyGold, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            "GoalPulse Pro • Ad-Free",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Remove all ads & unlock unlimited Deep H2H stats",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                ProPlan.entries.forEach { plan ->
                    val isSelected = selectedPlan == plan
                    val priceText = localizedPrices[plan] ?: plan.fallbackPrice
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { selectedPlan = plan }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    plan.title,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (plan.badge != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(TrophyGold.copy(alpha = 0.22f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            plan.badge,
                                            color = TrophyGold,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                            Text(
                                "Billed ${plan.billingPeriodLabel} via Google Play",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            priceText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (billingStatusMessage != null) {
                    Text(
                        billingStatusMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Button(
                    onClick = {
                        billingStatusMessage = null
                        billingManager.launchSubscription(activity, selectedPlan) { msg ->
                            billingStatusMessage = msg
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Text(
                        "Pay ${localizedPrices[selectedPlan] ?: selectedPlan.fallbackPrice} with Google Play / Google Pay",
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                OutlinedButton(
                    onClick = {
                        billingManager.restorePurchases { _, msg ->
                            billingStatusMessage = msg
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Restore Purchases", fontSize = 12.sp)
                }

                Text(
                    "Payment is charged via Google Play (Google Pay, card, or Play balance). Subscription auto-renews unless canceled at least 24 hours before renewal in Google Play Subscriptions.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
        content()
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

