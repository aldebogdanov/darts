package dev.laniakea.darts.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.laniakea.darts.R
import dev.laniakea.darts.model.Dart
import dev.laniakea.darts.model.Game
import dev.laniakea.darts.model.GameEvent
import dev.laniakea.darts.model.KeypadLayout
import dev.laniakea.darts.model.PlayerState
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private data class HoldMenu(
    val number: Int,
    val anchor: Rect,
    val hover: Int? = null,
)

@Composable
fun GameScreen(
    game: Game,
    keypadLayout: KeypadLayout,
    canUndo: Boolean,
    canRedo: Boolean,
    onDart: (Dart) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExit: () -> Unit,
    onRematch: () -> Unit,
    onNewGame: () -> Unit,
    onOpenStats: () -> Unit,
) {
    var selected by remember { mutableStateOf<Int?>(null) }
    var banner by remember { mutableStateOf<GameEvent?>(null) }
    var showExit by remember { mutableStateOf(false) }
    var showResults by remember { mutableStateOf(false) }
    var hold by remember { mutableStateOf<HoldMenu?>(null) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val vibrate = rememberThrowVibration()

    val density = LocalDensity.current
    val menuWidth = with(density) { 62.dp.toPx() }
    val menuGap = with(density) { 6.dp.toPx() }
    val menuHeight = with(density) { 46.dp.toPx() }
    val menuMargin = with(density) { 8.dp.toPx() }

    fun holdRects(anchor: Rect): Pair<Rect, Rect> {
        val total = menuWidth * 2 + menuGap
        val maxX = (rootSize.width - total - menuMargin).coerceAtLeast(menuMargin)
        val x = (anchor.center.x - total / 2).coerceIn(menuMargin, maxX)
        val y = (anchor.top - menuHeight - menuMargin).coerceAtLeast(menuMargin)
        return Rect(x, y, x + menuWidth, y + menuHeight) to
            Rect(x + menuWidth + menuGap, y, x + total, y + menuHeight)
    }

    fun hoverAt(position: Offset, anchor: Rect): Int? {
        val (left, right) = holdRects(anchor)
        return when {
            left.contains(position) -> 2
            right.contains(position) -> 3
            else -> null
        }
    }

    LaunchedEffect(game.eventSeq) {
        val event = game.event
        if (event != null) {
            banner = event
            delay(2300)
            banner = null
        } else {
            banner = null
        }
    }
    LaunchedEffect(game.isOver) { showResults = game.isOver }
    LaunchedEffect(game.activeIndex, game.eventSeq) { selected = null }
    LaunchedEffect(showExit, showResults) {
        if (showExit || showResults) hold = null
    }

    BackHandler { showExit = true }

    fun play(dart: Dart) {
        if (game.isOver) return
        selected = null
        vibrate()
        onDart(dart)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .onSizeChanged { rootSize = it },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            GameHeader(
                game = game,
                canUndo = canUndo,
                canRedo = canRedo,
                onBack = { showExit = true },
                onUndo = onUndo,
                onRedo = onRedo,
            )

            Box(modifier = Modifier.weight(1f)) {
                Scoreboard(game = game, modifier = Modifier.fillMaxSize())
            }

            banner?.let { event ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EventBanner(game = game, event = event)
                }
            }

            HorizontalDivider(color = Border.copy(alpha = 0.7f))

            if (keypadLayout.slider) {
                SliderKeypad(
                    enabled = !game.isOver,
                    onDart = { play(it) },
                )
            } else {
                val keypadNumbers = remember(keypadLayout, game.id, game.activeIndex) {
                    val numbers =
                        if (keypadLayout.random) (1..20).shuffled() else (1..20)
                    numbers.chunked(keypadLayout.columns)
                }

                Keypad(
                    numbers = keypadNumbers,
                    columns = keypadLayout.columns,
                    selected = selected,
                    onSelect = { selected = it },
                    onDart = { play(it) },
                    enabled = !game.isOver,
                    onHoldStart = { number, anchor -> hold = HoldMenu(number, anchor) },
                    onHoldMove = { position ->
                        val current = hold
                        if (current != null) {
                            val hover = hoverAt(position, current.anchor)
                            if (hover != current.hover) hold = current.copy(hover = hover)
                        }
                    },
                    onHoldEnd = {
                        val current = hold
                        hold = null
                        if (current != null) play(Dart.score(current.number, current.hover ?: 1))
                    },
                    onHoldCancel = { hold = null },
                )
            }
        }

        hold?.let { menu ->
            val (left, _) = holdRects(menu.anchor)
            val gap = with(density) { 6.dp }
            Column(
                modifier = Modifier.offset {
                    IntOffset(left.left.roundToInt(), left.top.roundToInt())
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    HoldOption(
                        multiplier = 2,
                        value = menu.number * 2,
                        active = menu.hover == 2,
                    )
                    HoldOption(
                        multiplier = 3,
                        value = menu.number * 3,
                        active = menu.hover == 3,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Card,
                        border = BorderStroke(1.dp, Border),
                    ) {
                        Text(
                            text = stringResource(R.string.hold_release),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontSize = 10.sp,
                            color = Muted,
                        )
                    }
                }
            }
        }
    }

    if (showExit) {
        ExitDialog(
            onDismiss = { showExit = false },
            onConfirm = {
                showExit = false
                onExit()
            },
        )
    }

    if (showResults) {
        ResultsDialog(
            game = game,
            canUndo = canUndo,
            canRedo = canRedo,
            onRematch = onRematch,
            onNewGame = onNewGame,
            onOpenStats = onOpenStats,
            onUndo = {
                showResults = false
                onUndo()
            },
            onRedo = {
                showResults = false
                onRedo()
            },
        )
    }
}

@Composable
private fun GameHeader(
    game: Game,
    canUndo: Boolean,
    canRedo: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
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
                text = game.startScore.toString(),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = InkStrong,
            )
            Text(
                text = stringResource(
                    if (game.doubleOut) R.string.double_finish else R.string.straight_finish,
                ),
                fontSize = 11.sp,
                color = Muted,
            )
        }
        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(
                painter = painterResource(R.drawable.ic_undo),
                contentDescription = stringResource(R.string.cd_undo),
                tint = if (canUndo) InkStrong else Border,
            )
        }
        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(
                painter = painterResource(R.drawable.ic_redo),
                contentDescription = stringResource(R.string.cd_redo),
                tint = if (canRedo) InkStrong else Border,
            )
        }
    }
}

@Composable
private fun Scoreboard(game: Game, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()

    LaunchedEffect(game.activeIndex, game.isOver) {
        if (!game.isOver) {
            val layout = listState.layoutInfo
            val activeVisible = layout.visibleItemsInfo.any { item ->
                item.index == game.activeIndex &&
                    item.offset >= layout.viewportStartOffset &&
                    item.offset + item.size <= layout.viewportEndOffset
            }
            if (!activeVisible) {
                listState.animateScrollToItem((game.activeIndex - 1).coerceAtLeast(0))
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(game.players) { index, state ->
            val active = !game.isOver && index == game.activeIndex
            PlayerCard(
                state = state,
                active = active,
                game = if (active) game else null,
            )
        }
        item { Spacer(Modifier.height(4.dp)) }
    }
}

@Composable
private fun PlayerCard(state: PlayerState, active: Boolean, game: Game?) {
    val finished = state.place != null
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) Card else Card.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (active) 2.dp else 1.dp,
            color = if (active) Accent else Border.copy(alpha = if (finished) 0.5f else 0.9f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = if (active) 12.dp else 9.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.player.name,
                        fontSize = if (active) 15.sp else 14.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = when {
                            finished -> Muted
                            active -> InkStrong
                            else -> Ink.copy(alpha = 0.85f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.place != null) {
                        Spacer(Modifier.width(8.dp))
                        PlaceBadge(state.place)
                    }
                }
                Spacer(Modifier.height(4.dp))
                when {
                    active -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Dots(game?.turnDarts?.size ?: 0)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (game?.turnDarts.isNullOrEmpty()) {
                                stringResource(R.string.turn_dart, 1)
                            } else {
                                stringResource(R.string.turn_plus, game?.turnTotal ?: 0)
                            },
                            fontSize = 12.sp,
                            color = Muted,
                        )
                    }
                    finished -> Text(stringResource(R.string.finished_label), fontSize = 12.sp, color = Muted)
                }
                if (active && game?.drawPhase != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.last_chance),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Accent,
                    )
                }
            }
            Text(
                text = state.score.toString(),
                fontSize = if (active) 42.sp else 26.sp,
                lineHeight = if (active) 44.sp else 28.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                color = when {
                    finished -> Muted
                    active -> Accent
                    else -> InkStrong
                },
            )
        }
    }
}

@Composable
private fun Dots(count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (index < count) Accent else Border),
            )
        }
    }
}

@Composable
private fun EventBanner(game: Game, event: GameEvent, modifier: Modifier = Modifier) {
    val text = when (event) {
        is GameEvent.Bust -> stringResource(R.string.event_bust)
        is GameEvent.Finished -> stringResource(
            R.string.event_finished,
            event.place,
            game.players[event.playerIndex].player.name,
        )
        is GameEvent.Draw -> stringResource(R.string.event_draw)
    }
    val tint = if (event is GameEvent.Bust) Danger else Accent
    val background = if (event is GameEvent.Bust) DangerSoft else AccentSoft

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = background,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        shadowElevation = 2.dp,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
        )
    }
}

@Composable
private fun Keypad(
    numbers: List<List<Int>>,
    columns: Int,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onDart: (Dart) -> Unit,
    enabled: Boolean,
    onHoldStart: (Int, Rect) -> Unit,
    onHoldMove: (Offset) -> Unit,
    onHoldEnd: () -> Unit,
    onHoldCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = if (selected == null) {
                stringResource(R.string.keypad_hint)
            } else {
                stringResource(R.string.keypad_selected, selected)
            },
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected == null) Muted else Accent,
        )

        Spacer(Modifier.height(6.dp))

        val keyHeight = if (columns >= 4) 46.dp else 38.dp
        numbers.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { number ->
                    NumberKey(
                        label = number.toString(),
                        selected = selected == number,
                        enabled = enabled,
                        onTap = { onSelect(if (selected == number) null else number) },
                        onHoldStart = { anchor -> onHoldStart(number, anchor) },
                        onHoldMove = onHoldMove,
                        onHoldEnd = onHoldEnd,
                        onHoldCancel = onHoldCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(keyHeight),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SpecialKey("25", Modifier.weight(1f)) {
                onSelect(null)
                onDart(Dart.Bull)
            }
            SpecialKey("50", Modifier.weight(1f)) {
                onSelect(null)
                onDart(Dart.DoubleBull)
            }
            SpecialKey(stringResource(R.string.miss), Modifier.weight(1f), muted = true) {
                onSelect(null)
                onDart(Dart.Miss)
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (multiplier in 1..3) {
                MultiplierKey(
                    multiplier = multiplier,
                    enabled = enabled && selected != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    val number = selected ?: return@MultiplierKey
                    onDart(Dart.score(number, multiplier))
                    onSelect(null)
                }
            }
        }
    }
}

@Composable
private fun SliderKeypad(
    enabled: Boolean,
    onDart: (Dart) -> Unit,
) {
    var sector by rememberSaveable { mutableIntStateOf(20) }
    val sliderLabel = stringResource(R.string.slider_sector)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.slider_hint),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Muted,
        )

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentSoft)
                    .border(1.dp, Accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = sector.toString(),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Accent,
                )
            }
            Spacer(Modifier.width(12.dp))
            Slider(
                value = sector.toFloat(),
                onValueChange = { sector = it.roundToInt() },
                valueRange = 1f..20f,
                steps = 18,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = sliderLabel },
                colors = SliderDefaults.colors(
                    thumbColor = Accent,
                    activeTrackColor = Accent,
                    inactiveTrackColor = Border,
                    disabledThumbColor = Muted.copy(alpha = 0.4f),
                    disabledActiveTrackColor = Muted.copy(alpha = 0.3f),
                    disabledInactiveTrackColor = Border.copy(alpha = 0.5f),
                ),
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SpecialKey("25", Modifier.weight(1f), enabled = enabled) { onDart(Dart.Bull) }
            SpecialKey("50", Modifier.weight(1f), enabled = enabled) { onDart(Dart.DoubleBull) }
            SpecialKey(
                stringResource(R.string.miss),
                Modifier.weight(1f),
                muted = true,
                enabled = enabled,
            ) { onDart(Dart.Miss) }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (multiplier in 1..3) {
                MultiplierKey(
                    multiplier = multiplier,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                ) {
                    onDart(Dart.score(sector, multiplier))
                }
            }
        }
    }
}

@Composable
private fun NumberKey(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onTap: () -> Unit,
    onHoldStart: (Rect) -> Unit,
    onHoldMove: (Offset) -> Unit,
    onHoldEnd: () -> Unit,
    onHoldCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnHoldStart by rememberUpdatedState(onHoldStart)
    val currentOnHoldMove by rememberUpdatedState(onHoldMove)
    val currentOnHoldEnd by rememberUpdatedState(onHoldEnd)
    val currentOnHoldCancel by rememberUpdatedState(onHoldCancel)
    val currentEnabled by rememberUpdatedState(enabled)
    val interaction = remember { MutableInteractionSource() }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val shape = RoundedCornerShape(12.dp)
    val throwCd = stringResource(R.string.cd_throw, label)

    Box(
        modifier = modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .clip(shape)
            .background(if (selected) Accent else Card)
            .border(1.dp, if (selected) Accent else Border, shape)
            .indication(interaction, LocalIndication.current)
            .semantics {
                role = Role.Button
                onClick(label = throwCd) {
                    currentOnTap()
                    true
                }
            }
            .pointerInput(Unit) {
                val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    if (!currentEnabled) {
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }

                    val press = PressInteraction.Press(down.position)
                    interaction.tryEmit(press)

                    val up = withTimeoutOrNull(longPressTimeout) {
                        var event = awaitPointerEvent()
                        while (event.changes.all { it.pressed }) {
                            event = awaitPointerEvent()
                        }
                        event.changes.firstOrNull { it.changedToUpIgnoreConsumed() }
                    }

                    if (up != null) {
                        interaction.tryEmit(PressInteraction.Release(press))
                        currentOnTap()
                        return@awaitEachGesture
                    }

                    interaction.tryEmit(PressInteraction.Cancel(press))
                    currentOnHoldStart(bounds)
                    var released = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        currentOnHoldMove(bounds.topLeft + change.position)
                        if (!change.pressed) {
                            released = true
                            change.consume()
                            break
                        }
                    }
                    if (released) currentOnHoldEnd() else currentOnHoldCancel()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Ink,
        )
    }
}

@Composable
private fun HoldOption(
    multiplier: Int,
    value: Int,
    active: Boolean,
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = Modifier.size(width = 62.dp, height = 46.dp),
        shape = shape,
        color = if (active) Accent else Card,
        border = BorderStroke(1.dp, if (active) Accent else Border),
        shadowElevation = if (active) 10.dp else 4.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "×$multiplier",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (active) Color.White else Accent,
            )
            Text(
                text = value.toString(),
                fontSize = 10.sp,
                color = if (active) Color.White.copy(alpha = 0.9f) else Muted,
            )
        }
    }
}

@Composable
private fun SpecialKey(
    label: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(if (muted) Color.Transparent else AccentSoft)
            .border(1.dp, if (muted) Border else Accent.copy(alpha = 0.4f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (muted) Muted else Accent,
        )
    }
}

@Composable
private fun MultiplierKey(
    multiplier: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (enabled) AccentSoft else Card.copy(alpha = 0.55f))
            .border(
                1.dp,
                if (enabled) Accent.copy(alpha = 0.5f) else Border.copy(alpha = 0.8f),
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "×$multiplier",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) Accent else Muted.copy(alpha = 0.45f),
        )
    }
}

@Composable
private fun ExitDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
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
                text = stringResource(R.string.exit_message),
                fontSize = 14.sp,
                color = Muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.exit), color = Danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = Muted)
            }
        },
    )
}

@Composable
private fun ResultsDialog(
    game: Game,
    canUndo: Boolean,
    canRedo: Boolean,
    onRematch: () -> Unit,
    onNewGame: () -> Unit,
    onOpenStats: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
) {
    val standings = game.players.sortedBy { it.place ?: Int.MAX_VALUE }
    val placeCounts = game.players.groupingBy { it.place }.eachCount()

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                shape = RoundedCornerShape(24.dp),
                color = Card,
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TargetMark(40.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.results_title),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.6.sp,
                        color = Muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.resume_meta,
                            game.startScore,
                            stringResource(
                                if (game.doubleOut) R.string.double_finish
                                else R.string.straight_finish
                            ),
                        ),
                        fontSize = 13.sp,
                        color = Muted,
                    )
                    Spacer(Modifier.height(18.dp))

                    standings.forEach { state ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlaceBadge(
                                place = state.place ?: 0,
                                filled = state.place == 1,
                                size = 26.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = state.player.name,
                                modifier = Modifier.weight(1f),
                                fontSize = 16.sp,
                                fontWeight = if (state.place == 1) FontWeight.SemiBold else FontWeight.Medium,
                                color = InkStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    state.place != null && (placeCounts[state.place] ?: 0) > 1 ->
                                        stringResource(R.string.draw_label)
                                    state.place == 1 -> stringResource(R.string.win)
                                    else -> stringResource(R.string.place_n, state.place ?: 0)
                                },
                                fontSize = 12.sp,
                                color = Muted,
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(
                        text = stringResource(R.string.rematch),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onRematch,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (canUndo) {
                        TextButton(
                            onClick = onUndo,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.undo_dart), color = Muted)
                        }
                    }
                    if (canRedo) {
                        TextButton(
                            onClick = onRedo,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.redo_dart), color = Muted)
                        }
                    }
                    TextButton(
                        onClick = onOpenStats,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.stats), color = Accent)
                    }
                    TextButton(
                        onClick = onNewGame,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.to_settings), color = Muted)
                    }
                }
            }
        }
    }
}
