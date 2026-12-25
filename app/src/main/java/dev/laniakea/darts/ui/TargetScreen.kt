package dev.laniakea.darts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.laniakea.darts.R
import dev.laniakea.darts.model.PlayerState
import dev.laniakea.darts.model.TargetGame
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay

@Composable
fun TargetScreen(
    game: TargetGame,
    canUndo: Boolean,
    onHit: (Int) -> Unit,
    onUndo: () -> Unit,
    onExit: () -> Unit,
) {
    var showExit by remember { mutableStateOf(false) }
    var flash by remember { mutableStateOf<Int?>(null) }
    val vibrate = rememberThrowVibration()

    LaunchedEffect(game.hitSeq) {
        val hit = game.lastHit ?: return@LaunchedEffect
        flash = hit
        delay(900)
        flash = null
    }

    BackHandler { showExit = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showExit = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = InkStrong,
                    )
                }
                Text(
                    text = stringResource(R.string.mode_target).uppercase(),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp,
                    color = InkStrong,
                )
                IconButton(onClick = onUndo, enabled = canUndo) {
                    Icon(
                        painter = painterResource(R.drawable.ic_undo),
                        contentDescription = stringResource(R.string.cd_undo),
                        tint = if (canUndo) InkStrong else Border,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Card,
                border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    game.players.forEachIndexed { index, state ->
                        TargetPlayerRow(
                            state = state,
                            active = index == game.activeIndex,
                            turnHits = if (index == game.activeIndex) game.turnHits else 0,
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                TargetBoard(
                    boardWidth = maxWidth,
                    boardHeight = maxHeight,
                    onHit = { ring ->
                        vibrate()
                        onHit(ring)
                    },
                )
            }

            val hit = flash
            Text(
                text = when {
                    hit == null -> stringResource(R.string.target_hint)
                    hit == 0 -> stringResource(R.string.miss)
                    else -> stringResource(R.string.target_last_hit, hit)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                fontWeight = if (hit != null) FontWeight.Medium else FontWeight.Normal,
                color = if (hit != null && hit > 0) Accent else Muted,
            )
        }
    }

    if (showExit) {
        AlertDialog(
            onDismissRequest = { showExit = false },
            containerColor = Card,
            title = {
                Text(
                    text = stringResource(R.string.exit_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkStrong,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.target_exit_message),
                    fontSize = 14.sp,
                    color = Muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showExit = false
                    onExit()
                }) {
                    Text(stringResource(R.string.exit), color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExit = false }) {
                    Text(stringResource(R.string.cancel), color = Muted)
                }
            },
        )
    }
}

@Composable
private fun TargetPlayerRow(state: PlayerState, active: Boolean, turnHits: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = if (active) 7.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = state.player.name,
            modifier = Modifier.weight(1f),
            fontSize = if (active) 15.sp else 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) InkStrong else Ink.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (active) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(TargetGame.HITS_PER_TURN) { index ->
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (index < turnHits) Accent else Border),
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
        }
        Text(
            text = state.score.toString(),
            fontSize = if (active) 26.sp else 20.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
            color = if (active) Accent else InkStrong,
        )
    }
}

// One quarter of the circle, widened by OVERSHOOT_DEG on each side so the
// displayed sector covers ~28% of the full circle and tap areas stay large.
private const val OVERSHOOT_DEG = 6f
private const val SECTOR_START = 270f - OVERSHOOT_DEG
private const val SECTOR_SWEEP = 90f + 2f * OVERSHOOT_DEG
private const val SECTOR_END = (SECTOR_START + SECTOR_SWEEP) % 360f
private const val SIN_OVERSHOOT = 0.10453f // sin(6 deg)
private const val BBOX_FACTOR = 1f + SIN_OVERSHOOT

private class BoardGeometry(val cx: Float, val cy: Float, val band: Float)

private fun boardGeometry(widthPx: Float, heightPx: Float): BoardGeometry {
    val radius = min(widthPx, heightPx) / BBOX_FACTOR
    val band = radius / 10f
    val cx = (widthPx - BBOX_FACTOR * radius) / 2f + SIN_OVERSHOOT * radius
    val cy = heightPx - SIN_OVERSHOOT * radius
    return BoardGeometry(cx, cy, band)
}

@Composable
private fun TargetBoard(
    boardWidth: Dp,
    boardHeight: Dp,
    onHit: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val minSidePx = with(density) { minOf(boardWidth.toPx(), boardHeight.toPx()) }
    val bandPx = minSidePx / (10f * BBOX_FACTOR)
    val numberSp = (bandPx * 0.55f / density.density).roundToInt().coerceIn(6, 12).sp

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(boardWidth, boardHeight) {
                    detectTapGestures { offset ->
                        onHit(
                            ringAt(
                                offset,
                                this.size.width.toFloat(),
                                this.size.height.toFloat(),
                            ),
                        )
                    }
                },
        ) {
            val geo = boardGeometry(this.size.width, this.size.height)
            // Draw outermost band first so ring 10 ends up as the center circle.
            for (ring in 1..10) {
                val radius = geo.band * (11 - ring)
                val color = when {
                    ring == 10 -> Accent
                    ring == 9 -> AccentSoft
                    ring % 2 == 0 -> Card
                    else -> Color(0xFFE2E8F0)
                }
                drawArc(
                    color = color,
                    startAngle = SECTOR_START,
                    sweepAngle = SECTOR_SWEEP,
                    useCenter = true,
                    topLeft = Offset(geo.cx - radius, geo.cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                )
            }
            val stroke = Stroke(width = with(density) { 1.dp.toPx() })
            for (ring in 1..10) {
                val radius = geo.band * ring
                drawArc(
                    color = if (ring == 10) Accent else Border,
                    startAngle = SECTOR_START,
                    sweepAngle = SECTOR_SWEEP,
                    useCenter = false,
                    topLeft = Offset(geo.cx - radius, geo.cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = stroke,
                )
            }
        }

        // Ring numbers along the sector's diagonal bisector.
        val geo = boardGeometry(
            with(density) { boardWidth.toPx() },
            with(density) { boardHeight.toPx() },
        )
        val bis = Math.toRadians((SECTOR_START + SECTOR_SWEEP / 2f).toDouble())
        val labelHalfPx = with(density) { 14.dp.toPx() }
        for (ring in 1..10) {
            val midRadius = geo.band * (10.5f - ring)
            val x = geo.cx + (cos(bis) * midRadius).toFloat()
            val y = geo.cy + (sin(bis) * midRadius).toFloat()
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(28.dp)
                    .offset { IntOffset((x - labelHalfPx).roundToInt(), (y - labelHalfPx).roundToInt()) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ring.toString(),
                    fontSize = numberSp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ring == 10) Color.White else Ink.copy(alpha = 0.75f),
                )
            }
        }
    }
}

private fun ringAt(offset: Offset, widthPx: Float, heightPx: Float): Int {
    val geo = boardGeometry(widthPx, heightPx)
    val dx = offset.x - geo.cx
    val dy = offset.y - geo.cy
    val dist = sqrt(dx * dx + dy * dy)
    if (dist > geo.band * 10f) return 0
    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (angle < 0f) angle += 360f
    if (angle > SECTOR_END && angle < SECTOR_START) return 0
    return (10 - floor(dist / geo.band).toInt()).coerceIn(1, 10)
}