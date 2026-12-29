package com.goalpulse.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.goalpulse.app.MainActivity
import com.goalpulse.app.core.model.WidgetMatchSnapshot
import com.goalpulse.app.data.local.UserPreferencesStore

class FavoriteTeamWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = UserPreferencesStore(context).readWidgetSnapshot() ?: WidgetMatchSnapshot(
            fixtureId = 1001,
            leagueName = "Premier League",
            homeShort = "ARS",
            awayShort = "LIV",
            homeScore = 2,
            awayScore = 1,
            statusText = "67' LIVE",
            isLive = true
        )

        val openIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("goalpulse://match/${snapshot.fixtureId}"),
            context,
            MainActivity::class.java
        )

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF0E151D)))
                    .cornerRadius(18.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clickable(actionStartActivity(openIntent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = snapshot.leagueName,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF93A4B8)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = snapshot.statusText,
                        style = TextStyle(
                            color = ColorProvider(if (snapshot.isLive) Color(0xFFFF3B5C) else Color(0xFF00E676)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = snapshot.homeShort,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(GlanceModifier.width(14.dp))
                    Text(
                        text = "${snapshot.homeScore}  -  ${snapshot.awayScore}",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF00E676)),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(GlanceModifier.width(14.dp))
                    Text(
                        text = snapshot.awayShort,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

class FavoriteTeamWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FavoriteTeamWidget()
}

