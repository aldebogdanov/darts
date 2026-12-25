package dev.laniakea.darts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.laniakea.darts.R
import dev.laniakea.darts.data.SyncState
import dev.laniakea.darts.model.GameRecord
import dev.laniakea.darts.model.PlayerTotals
import dev.laniakea.darts.model.playerTotals
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    records: List<GameRecord>,
    syncState: SyncState,
    onSync: () -> Unit,
    onBack: () -> Unit,
    signedIn: Boolean,
) {
    BackHandler(onBack = onBack)

    val totals = remember(records) { records.playerTotals() }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = InkStrong,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.stats_upper),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.6.sp,
                        color = Muted,
                    )
                    Text(
                        text = if (records.isEmpty()) {
                            stringResource(R.string.stats_empty_short)
                        } else {
                            pluralStringResource(R.plurals.games_count, records.size, records.size)
                        },
                        fontSize = 11.sp,
                        color = Muted,
                    )
                }
                Spacer(Modifier.width(48.dp))
            }

            Spacer(Modifier.height(10.dp))

            SyncRow(state = syncState, onSync = onSync, signedIn = signedIn)
            Spacer(Modifier.height(12.dp))

            if (records.isEmpty()) {
                EmptyStats()
            } else {
                SummaryCard(records, totals)
                Spacer(Modifier.height(18.dp))

                val splitGroups = totals.any { it.unsynced } && totals.any { !it.unsynced }
                SectionLabel(stringResource(R.string.stats_by_wins))
                Spacer(Modifier.height(8.dp))

                totals.forEachIndexed { index, player ->
                    if (splitGroups && index > 0 && totals[index - 1].unsynced && !player.unsynced) {
                        HorizontalDivider(color = Border.copy(alpha = 0.7f))
                        Spacer(Modifier.height(8.dp))
                    }
                    PlayerStatsCard(
                        rank = index + 1,
                        totals = player,
                        badge = splitGroups && player.unsynced,
                        expanded = expanded == player.playerId,
                        onToggle = {
                            expanded = if (expanded == player.playerId) null else player.playerId
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }

                Spacer(Modifier.height(10.dp))
                SectionLabel(stringResource(R.string.stats_history))
                Spacer(Modifier.height(8.dp))
                HistoryCard(records)
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun EmptyStats() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TargetMark(40.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.stats_empty_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkStrong,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.stats_empty_body),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Muted,
            )
        }
    }
}

@Composable
private fun SummaryCard(records: List<GameRecord>, totals: List<PlayerTotals>) {
    val darts = totals.sumOf { it.darts }
    val points = totals.sumOf { it.points }
    val turns = totals.sumOf { it.turns }
    val ppd = if (darts == 0) 0f else points.toFloat() / darts
    val perTurn = if (turns == 0) 0f else points.toFloat() / turns

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TargetMark(16.dp)
                Spacer(Modifier.width(8.dp))
                SectionLabel(stringResource(R.string.total))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigMetric(stringResource(R.string.games_upper), records.size.toString(), Modifier.weight(1f))
                BigMetric(stringResource(R.string.darts_upper), darts.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigMetric(stringResource(R.string.avg_dart_upper), f1(ppd), Modifier.weight(1f))
                BigMetric(stringResource(R.string.avg_turn_upper), f1(perTurn), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BigMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            color = Muted,
        )
        Text(
            text = value,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = InkStrong,
        )
    }
}

@Composable
private fun PlayerStatsCard(
    rank: Int,
    totals: PlayerTotals,
    badge: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Card,
        border = BorderStroke(1.dp, if (expanded) Accent.copy(alpha = 0.6f) else Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (rank == 1) Accent else Bg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = rank.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (rank == 1) Color.White else InkStrong,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = totals.name,
                            modifier = Modifier.weight(1f, fill = false),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = InkStrong,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (badge) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.stats_unsynced_chip),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = Muted,
                                modifier = Modifier
                                    .border(1.dp, Border, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(
                            R.string.player_line,
                            totals.games,
                            totals.wins,
                            pct(totals.winRate),
                        ),
                        fontSize = 11.sp,
                        color = Muted,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = f1(totals.threeDart),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Accent,
                    )
                    Text(text = stringResource(R.string.three_dart), fontSize = 10.sp, color = Muted)
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(
                        if (expanded) R.string.cd_collapse else R.string.cd_expand,
                    ),
                    tint = Muted,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(if (expanded) 180f else 0f),
                )
            }

            if (expanded) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = Border.copy(alpha = 0.7f))
                Spacer(Modifier.height(10.dp))

                MetricGrid(totals)

                if (totals.placeCounts.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    PlaceChips(totals)
                }

                if (totals.trend.size >= 3) {
                    Spacer(Modifier.height(16.dp))
                    SectionLabel(stringResource(R.string.stats_trend))
                    Spacer(Modifier.height(8.dp))
                    Sparkline(totals.trend)
                }

                Spacer(Modifier.height(16.dp))
                SectionLabel(stringResource(R.string.stats_hits))
                Spacer(Modifier.height(8.dp))
                NumberBars(totals)
                Spacer(Modifier.height(8.dp))
                HitLegend(totals)
            }
        }
    }
}

@Composable
private fun MetricGrid(totals: PlayerTotals) {
    val metrics = listOf(
        stringResource(R.string.metric_games) to totals.games.toString(),
        stringResource(R.string.metric_wins) to "${totals.wins} · ${pct(totals.winRate)}",
        stringResource(R.string.metric_podiums) to totals.podiums.toString(),
        stringResource(R.string.metric_avg_place) to f1(totals.avgPlace),
        stringResource(R.string.metric_darts) to totals.darts.toString(),
        stringResource(R.string.metric_points) to totals.points.toString(),
        stringResource(R.string.metric_avg_dart) to f1(totals.ppd),
        stringResource(R.string.metric_avg_three) to f1(totals.threeDart),
        stringResource(R.string.metric_turns) to totals.turns.toString(),
        stringResource(R.string.metric_avg_turn) to f1(totals.avgTurn),
        stringResource(R.string.metric_best_turn) to totals.bestTurn.toString(),
        stringResource(R.string.metric_darts_per_game) to f1(totals.dartsPerGame),
        stringResource(R.string.metric_busts) to "${totals.busts} · ${pct(totals.bustRate)}",
        stringResource(R.string.metric_finishes) to totals.finishes.toString(),
        stringResource(R.string.metric_best_checkout) to totals.bestCheckout.toString(),
        stringResource(R.string.metric_doubles) to "${totals.doublesHit}/${totals.doublesThrown} · ${pct(totals.doubleRate)}",
        stringResource(R.string.metric_bulls) to totals.bulls.toString(),
        stringResource(R.string.metric_misses) to "${totals.misses} · ${pct(totals.hitRate)}",
    )

    Column {
        metrics.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { (label, value) ->
                    Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
                        Text(text = label, fontSize = 10.sp, color = Muted)
                        Text(
                            text = value,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkStrong,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceChips(totals: PlayerTotals) {
    val entries = totals.placeCounts.entries
        .filter { it.key > 0 }
        .sortedBy { it.key }
    if (entries.isEmpty()) return

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        entries.forEach { (place, count) ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (place == 1) AccentSoft else Bg,
            ) {
                Text(
                    text = stringResource(R.string.place_chip, place, count),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (place == 1) Accent else Ink.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Float>) {
    val min = values.minOrNull() ?: 0f
    val max = values.maxOrNull() ?: 0f

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            if (values.size < 2) return@Canvas
            val top = 4f
            val bottom = size.height - 4f
            val span = (max - min).takeIf { it > 0.1f } ?: 1f
            val stepX = size.width / (values.size - 1)
            val points = values.mapIndexed { index, value ->
                Offset(
                    x = index * stepX,
                    y = bottom - (value - min) / span * (bottom - top),
                )
            }

            val line = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val area = Path().apply {
                moveTo(points.first().x, bottom)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, bottom)
                close()
            }

            drawPath(area, color = Accent.copy(alpha = 0.12f))
            drawPath(
                path = line,
                color = Accent,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round),
            )
            drawCircle(color = Accent, radius = 3.5f, center = points.last())
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.sparkline_stats, f1(min), f1(max), f1(values.last())),
            fontSize = 10.sp,
            color = Muted,
        )
    }
}

@Composable
private fun NumberBars(totals: PlayerTotals) {
    val bases = (20 downTo 1)
    val maxTotal = bases.maxOf { base ->
        totals.hitsOf(base, 1) + totals.hitsOf(base, 2) + totals.hitsOf(base, 3)
    }.coerceAtLeast(1)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        bases.forEach { base ->
            val single = totals.hitsOf(base, 1)
            val double = totals.hitsOf(base, 2)
            val triple = totals.hitsOf(base, 3)
            val total = single + double + triple

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(72.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(Modifier.fillMaxSize()) {
                        if (maxTotal - total > 0) {
                            Spacer(Modifier.weight((maxTotal - total).toFloat()))
                        }
                        if (triple > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(triple.toFloat())
                                    .background(Accent),
                            )
                        }
                        if (double > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(double.toFloat())
                                    .background(Accent.copy(alpha = 0.45f)),
                            )
                        }
                        if (single > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .weight(single.toFloat())
                                    .background(Border),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = base.toString(),
                    fontSize = 8.sp,
                    color = if (total > 0) Ink else Muted.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun HitLegend(totals: PlayerTotals) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegendDot(Border)
        Spacer(Modifier.width(4.dp))
        Text("×1", fontSize = 10.sp, color = Muted)
        Spacer(Modifier.width(10.dp))
        LegendDot(Accent.copy(alpha = 0.45f))
        Spacer(Modifier.width(4.dp))
        Text("×2", fontSize = 10.sp, color = Muted)
        Spacer(Modifier.width(10.dp))
        LegendDot(Accent)
        Spacer(Modifier.width(4.dp))
        Text("×3", fontSize = 10.sp, color = Muted)
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(
                R.string.bulls_line,
                totals.hitsOf(25, 1),
                totals.hitsOf(25, 2),
                totals.misses,
            ),
            fontSize = 10.sp,
            color = Muted,
        )
    }
}

@Composable
private fun LegendDot(color: Color) {
    Box(
        Modifier
            .size(8.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(color),
    )
}

@Composable
private fun HistoryCard(records: List<GameRecord>) {
    val dateFormat = remember { SimpleDateFormat("d MMM HH:mm", Locale.getDefault()) }
    val recent = records.sortedByDescending { it.finishedAt }.take(12)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Card,
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            recent.forEachIndexed { index, record ->
                if (index > 0) HorizontalDivider(color = Border.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = dateFormat.format(Date(record.finishedAt)) +
                                " · ${record.startScore} · " +
                                stringResource(
                                    if (record.doubleOut) R.string.double_finish_short
                                    else R.string.straight_finish_short
                                ),
                            fontSize = 11.sp,
                            color = Muted,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = record.players
                                .sortedBy { it.place }
                                .joinToString(" · ") { "${it.place}. ${it.name}" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkStrong,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncRow(state: SyncState, onSync: () -> Unit, signedIn: Boolean) {
    val status = if (!signedIn) stringResource(R.string.sync_local) else when (state) {
        SyncState.Idle -> stringResource(R.string.sync_never)
        SyncState.Syncing -> stringResource(R.string.sync_syncing)
        is SyncState.Done -> stringResource(
            R.string.sync_done,
            timeOfDay(state.at),
            pluralStringResource(R.plurals.games_count, state.count, state.count),
        )
        is SyncState.Error -> stringResource(R.string.sync_error)
    }
    val statusColor = if (state is SyncState.Error) Danger else Muted
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Card)
            .border(1.dp, Border, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.sync_label),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.2.sp,
            color = Muted,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = status,
            modifier = Modifier.weight(1f),
            fontSize = 11.sp,
            color = statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
        if (signedIn) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.refresh),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = state != SyncState.Syncing, onClick = onSync)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (state == SyncState.Syncing) Border else Accent,
            )
        }
    }
}

private fun timeOfDay(at: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(at))

private fun f1(value: Float): String =
    String.format(Locale.getDefault(), "%.1f", value)

private fun pct(value: Float): String = "${(value * 100).roundToInt()}%"

