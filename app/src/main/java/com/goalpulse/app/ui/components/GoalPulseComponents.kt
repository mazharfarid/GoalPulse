package com.goalpulse.app.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.goalpulse.app.core.model.Fixture
import com.goalpulse.app.core.model.FixtureStatus
import com.goalpulse.app.core.model.PlayerLineup
import com.goalpulse.app.core.model.TeamInfo
import com.goalpulse.app.core.util.TimeAndRegionUtils
import com.goalpulse.app.ui.theme.ElectricEmerald
import com.goalpulse.app.ui.theme.LiveCoral
import com.goalpulse.app.ui.theme.TrophyGold

fun parseHexColor(hex: String, fallback: Color = ElectricEmerald): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(fallback)

object CustomTabLauncher {
    fun openUrl(context: Context, url: String) {
        if (url.isBlank()) return
        runCatching {
            val intent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            intent.launchUrl(context, Uri.parse(url))
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }
}

@Composable
fun TeamCrest(
    team: TeamInfo,
    size: Dp = 34.dp,
    modifier: Modifier = Modifier
) {
    val c1 = parseHexColor(team.primaryColor, ElectricEmerald)
    val c2 = parseHexColor(team.secondaryColor, Color(0xFF17222E))
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(c1, c2)))
            .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!team.logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = team.logoUrl,
                contentDescription = team.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
        } else {
            val textColor = if ((c1.red * 0.299f + c1.green * 0.587f + c1.blue * 0.114f) > 0.72f) {
                Color(0xFF0F172A)
            } else {
                Color.White
            }
            Text(
                text = team.shortName.take(3),
                color = textColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.29f).sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun LeagueBadgeDot(
    accentHex: String,
    shortName: String,
    size: Dp = 26.dp
) {
    val accent = parseHexColor(accentHex)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.2f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = shortName.take(3),
            color = accent,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 8.sp,
            maxLines = 1
        )
    }
}

@Composable
fun LivePulseDot(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "livePulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Box(
        modifier = modifier
            .size(7.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(LiveCoral)
    )
}

@Composable
fun LiveStatusPill(fixture: Fixture) {
    val label = TimeAndRegionUtils.formatStatusBadge(fixture)
    when (fixture.status) {
        FixtureStatus.LIVE -> Row(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(LiveCoral.copy(alpha = 0.16f))
                .border(1.dp, LiveCoral.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            LivePulseDot()
            Text(label, color = LiveCoral, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        FixtureStatus.HALFTIME -> Box(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(TrophyGold.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text("HT", color = TrophyGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        FixtureStatus.FINISHED -> Box(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text("FT", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        FixtureStatus.UPCOMING -> Text(
            text = label,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
fun MatchCard(
    fixture: Fixture,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val starScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.45f),
        label = "starScale"
    )
    val borderColor = if (fixture.isLive) {
        LiveCoral.copy(alpha = 0.38f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LiveStatusPill(fixture)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (fixture.highlights.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text("Clip", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (fixture.broadcasters.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Tv,
                        contentDescription = "Broadcast info",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite match",
                        tint = if (isFavorite) TrophyGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp).scale(starScale)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Home row
        TeamScoreRow(
            team = fixture.homeTeam,
            score = if (fixture.status == FixtureStatus.UPCOMING) null else fixture.score.home,
            isLeading = fixture.score.home > fixture.score.away,
            isLive = fixture.isLive
        )
        Spacer(Modifier.height(8.dp))
        // Away row
        TeamScoreRow(
            team = fixture.awayTeam,
            score = if (fixture.status == FixtureStatus.UPCOMING) null else fixture.score.away,
            isLeading = fixture.score.away > fixture.score.home,
            isLive = fixture.isLive
        )

        if (fixture.roundName.isNotBlank() || fixture.venueName.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = listOf(fixture.roundName, fixture.venueName).filter { it.isNotBlank() }.joinToString(" • "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TeamScoreRow(
    team: TeamInfo,
    score: Int?,
    isLeading: Boolean,
    isLive: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            TeamCrest(team = team, size = 30.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = team.name,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isLeading) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (score != null) {
            Text(
                text = score.toString(),
                color = when {
                    isLive && isLeading -> MaterialTheme.colorScheme.primary
                    isLive -> MaterialTheme.colorScheme.onSurface
                    isLeading -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )
        } else {
            Text(
                text = "-",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
fun FormPills(form: List<String>, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        form.take(5).forEach { result ->
            val bg = when (result.uppercase()) {
                "W" -> ElectricEmerald.copy(alpha = 0.22f)
                "D" -> TrophyGold.copy(alpha = 0.22f)
                else -> LiveCoral.copy(alpha = 0.22f)
            }
            val fg = when (result.uppercase()) {
                "W" -> ElectricEmerald
                "D" -> TrophyGold
                else -> LiveCoral
            }
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Text(result.uppercase(), color = fg, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun MomentumChart(momentum: List<Int>, modifier: Modifier = Modifier) {
    if (momentum.isEmpty()) return
    val homeColor = MaterialTheme.colorScheme.primary
    val awayColor = MaterialTheme.colorScheme.secondary
    val lineColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        val midY = size.height / 2f
        drawLine(lineColor, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 2f)
        val slotWidth = size.width / momentum.size.coerceAtLeast(1)
        val barWidth = (slotWidth * 0.62f).coerceAtLeast(4f)
        momentum.forEachIndexed { idx, value ->
            val clamped = value.coerceIn(-50, 50) / 50f
            val h = kotlin.math.abs(clamped) * (size.height * 0.45f)
            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
            val top = if (clamped >= 0) midY - h else midY
            drawRoundRect(
                color = if (clamped >= 0) homeColor else awayColor,
                topLeft = Offset(x, top),
                size = Size(barWidth, h.coerceAtLeast(3f)),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
fun PitchFormationView(
    players: List<PlayerLineup>,
    teamColorHex: String,
    formationLabel: String,
    modifier: Modifier = Modifier
) {
    val badgeColor = parseHexColor(teamColorHex, ElectricEmerald)
    val badgeTextColor = if ((badgeColor.red * 0.299f + badgeColor.green * 0.587f + badgeColor.blue * 0.114f) > 0.72f) {
        Color(0xFF0F172A)
    } else {
        Color.White
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(330.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E4D2F), Color(0xFF14663E), Color(0xFF0C4027))
                )
            )
            .border(1.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(22.dp))
    ) {
        val w = maxWidth
        val h = maxHeight

        // Draw realistic stylized pitch markings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val line = Color.White.copy(alpha = 0.24f)
            val pad = 16.dp.toPx()
            val pitchW = size.width - pad * 2
            val pitchH = size.height - pad * 2
            // Outer pitch boundary
            drawRect(line, Offset(pad, pad), Size(pitchW, pitchH), style = Stroke(2.dp.toPx()))
            // Penalty box
            val boxW = pitchW * 0.52f
            val boxH = pitchH * 0.19f
            drawRect(line, Offset((size.width - boxW) / 2f, pad), Size(boxW, boxH), style = Stroke(1.6.dp.toPx()))
            // 6-yard box
            val sixW = pitchW * 0.26f
            val sixH = pitchH * 0.08f
            drawRect(line, Offset((size.width - sixW) / 2f, pad), Size(sixW, sixH), style = Stroke(1.4.dp.toPx()))
            // Center arc at bottom
            drawCircle(
                color = line,
                radius = pitchW * 0.16f,
                center = Offset(size.width / 2f, size.height - pad),
                style = Stroke(1.6.dp.toPx())
            )
        }

        // Formation badge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(formationLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        // Position players on pitch
        players.forEach { player ->
            val x = (w * player.xPercent) - 34.dp
            val y = (h * player.yPercent) - 24.dp
            Column(
                modifier = Modifier
                    .offset(x = x, y = y)
                    .width(68.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = player.number.toString(),
                            color = badgeTextColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = 8.dp, y = (-4).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (player.rating >= 8.0) ElectricEmerald else Color(0xFF0F172A).copy(alpha = 0.88f))
                            .padding(horizontal = 3.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = String.format("%.1f", player.rating),
                            color = if (player.rating >= 8.0) Color(0xFF042110) else Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = player.name.substringAfterLast(" "),
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.48f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

