package com.goalpulse.app.data.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.goalpulse.app.MainActivity
import com.goalpulse.app.R
import com.goalpulse.app.data.local.UserPreferencesStore
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GoalPulseMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_GOALS = "goals_alerts"
        const val CHANNEL_EVENTS = "match_events"
        const val CHANNEL_BREAKING = "breaking_news"

        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channels = listOf(
                    NotificationChannel(CHANNEL_GOALS, "Goal Alerts", NotificationManager.IMPORTANCE_HIGH),
                    NotificationChannel(CHANNEL_EVENTS, "Kick-off, Lineups & Cards", NotificationManager.IMPORTANCE_DEFAULT),
                    NotificationChannel(CHANNEL_BREAKING, "Breaking Trending News", NotificationManager.IMPORTANCE_LOW)
                )
                channels.forEach { manager.createNotificationChannel(it) }
            }
        }

        fun isFirebaseReady(context: Context): Boolean =
            runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

        fun showLocalMatchNotification(
            context: Context,
            title: String,
            body: String,
            fixtureId: Int? = null,
            channelId: String = CHANNEL_GOALS
        ) {
            createChannels(context)
            val deepLink = fixtureId?.let { "goalpulse://match/$it" }
            val intent = if (!deepLink.isNullOrBlank()) {
                Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), context, MainActivity::class.java)
            } else {
                Intent(context, MainActivity::class.java)
            }.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                title.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(System.currentTimeMillis().toInt(), notification)
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        CoroutineScope(Dispatchers.IO).launch {
            UserPreferencesStore(applicationContext).saveFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "GoalPulse Alert"
        val body = message.notification?.body ?: message.data["body"] ?: "Tap to open live match center"
        val fixtureId = message.data["fixture_id"]?.toIntOrNull()
        val channelId = if (message.data["type"] == "goal") CHANNEL_GOALS else CHANNEL_EVENTS
        showLocalMatchNotification(applicationContext, title, body, fixtureId, channelId)
    }
}
