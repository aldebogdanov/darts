package dev.laniakea.darts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.laniakea.darts.R
import dev.laniakea.darts.model.Game
import dev.laniakea.darts.model.KeypadLayout
import dev.laniakea.darts.model.Player

private enum class DistanceMode { P301, P501, Custom }

@Composable
fun StartScreen(
    players: List<Player>,
    selected: List<String>,
    startScore: Int,
    doubleOut: Boolean,
    savedGame: Game?,
    onResumeSaved: () -> Unit,
    onDiscardSaved: () -> Unit,
    onTogglePlayer: (String) -> Unit,
    onAddPlayer: (String) -> Unit,
    onDeletePlayer: (Player) -> Unit,
    onMovePlayer: (String, Int) -> Unit,
    onShufflePlayers: () -> Unit,
    onScoreChange: (Int) -> Unit,
    onDoubleOutChange: (Boolean) -> Unit,
    keypadLayout: KeypadLayout,
    onKeypadLayoutChange: (KeypadLayout) -> Unit,
    fullUnlocked: Boolean,
    fullPrice: String?,
    purchaseFailed: Boolean,
    onPurchase: () -> Unit,
    onRestorePurchase: () -> Unit,
    onClearPurchaseFailure: () -> Unit,
    promoBusy: Boolean,
    promoFailed: Boolean,
    onRedeemPromo: (String) -> Unit,
    onClearPromoFailure: () -> Unit,
    accountNickname: String?,
    accountEmail: String?,
    accountBusy: Boolean,
    onSwitchAccount: () -> Unit,
    onOpenSignIn: (() -> Unit)?,
    onStart: () -> Unit,
    onStartTarget: () -> Unit,
    onOpenStats: () -> Unit,
) {
    val focus = LocalFocusManager.current

    var targetMode by rememberSaveable { mutableStateOf(false) }

    var mode by rememberSaveable {
        mutableStateOf(
            when (startScore) {
                301 -> DistanceMode.P301
                501 -> DistanceMode.P501
                else -> DistanceMode.Custom
            }
        )
    }
    var customText by rememberSaveable {
        mutableStateOf(if (startScore != 301 && startScore != 501) startScore.toString() else "")
    }
    var newName by rememberSaveable { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<Player?>(null) }
    var confirmNewGame by remember { mutableStateOf(false) }
    var pendingLayout by remember { mutableStateOf<KeypadLayout?>(null) }
    var showAccount by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(fullUnlocked) {
        if (fullUnlocked) {
            pendingLayout?.let(onKeypadLayoutChange)
            pendingLayout = null
        }
    }

    fun pickLayout(layout: KeypadLayout) {
        if (layout.free || fullUnlocked) {
            onKeypadLayoutChange(layout)
        } else {
            onClearPurchaseFailure()
            onClearPromoFailure()
            pendingLayout = layout
        }
    }

    fun selectMode(next: DistanceMode) {
        mode = next
        when (next) {
            DistanceMode.P301 -> onScoreChange(301)
            DistanceMode.P501 -> onScoreChange(501)
            DistanceMode.Custom -> onScoreChange(customText.toIntOrNull() ?: 0)
        }
    }

    fun addPlayer() {
        val name = newName.trim()
        if (name.isNotEmpty()) {
            onAddPlayer(name)
            newName = ""
        }
    }

    val validScore = startScore in 2..99999
    val canStart = selected.size >= 2 && (targetMode || validScore)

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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TargetMark(22.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.brand),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 4.sp,
                    color = InkStrong,
                )
                Spacer(Modifier.weight(1f))
                if (accountNickname != null) {
                    Text(
                        text = stringResource(R.string.account_upper),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !accountBusy) { showAccount = true }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Accent,
                    )
                } else if (onOpenSignIn != null) {
                    Text(
                        text = stringResource(R.string.sign_in),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenSignIn)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Accent,
                    )
                }
                LanguageLink()
                Text(
                    text = stringResource(R.string.stats_upper),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenStats)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                    color = Accent,
                )
            }

            Spacer(Modifier.height(26.dp))
            Text(stringResource(R.string.start_headline), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.start_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )

            Spacer(Modifier.height(22.dp))

            savedGame?.let { saved ->
                ResumeCard(
                    game = saved,
                    onResume = onResumeSaved,
                    onDiscard = onDiscardSaved,
                )
                Spacer(Modifier.height(16.dp))
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Card,
                border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp)) {
                    SectionLabel(stringResource(R.string.section_mode))
                    Spacer(Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DistanceOption(
                            label = stringResource(R.string.mode_darts),
                            selected = !targetMode,
                            modifier = Modifier.weight(1f),
                        ) { targetMode = false }
                        DistanceOption(
                            label = stringResource(R.string.mode_target),
                            selected = targetMode,
                            modifier = Modifier.weight(1f),
                        ) { targetMode = true }
                    }

                    if (!targetMode) {
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = Border.copy(alpha = 0.7f))
                        Spacer(Modifier.height(12.dp))

                        SectionLabel(stringResource(R.string.section_distance))
                        Spacer(Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DistanceOption(
                                label = "301",
                                selected = mode == DistanceMode.P301,
                                modifier = Modifier.weight(1f),
                            ) { selectMode(DistanceMode.P301) }
                            DistanceOption(
                                label = "501",
                                selected = mode == DistanceMode.P501,
                                modifier = Modifier.weight(1f),
                            ) { selectMode(DistanceMode.P501) }
                            DistanceOption(
                                label = stringResource(R.string.custom),
                                selected = mode == DistanceMode.Custom,
                                modifier = Modifier.weight(1f),
                            ) { selectMode(DistanceMode.Custom) }
                        }

                        if (mode == DistanceMode.Custom) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customText,
                                onValueChange = { text ->
                                    val digits = text.filter { it.isDigit() }.take(5)
                                    customText = digits
                                    onScoreChange(digits.toIntOrNull() ?: 0)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text(stringResource(R.string.custom_hint), color = Muted) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Accent,
                                    unfocusedBorderColor = Border,
                                    focusedContainerColor = Card,
                                    unfocusedContainerColor = Card,
                                    cursorColor = Accent,
                                    focusedTextColor = Ink,
                                    unfocusedTextColor = Ink,
                                ),
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = Border.copy(alpha = 0.7f))
                        Spacer(Modifier.height(12.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.double_out_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Ink,
                                )
                                Text(
                                    text = stringResource(R.string.double_out_subtitle),
                                    fontSize = 12.sp,
                                    color = Muted,
                                )
                            }
                            Switch(
                                checked = doubleOut,
                                onCheckedChange = onDoubleOutChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Accent,
                                    checkedBorderColor = Accent,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = Color.Transparent,
                                    uncheckedBorderColor = Border,
                                ),
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(color = Border.copy(alpha = 0.7f))
                        Spacer(Modifier.height(12.dp))

                        SectionLabel(stringResource(R.string.section_keypad))
                        Spacer(Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DistanceOption(
                                label = stringResource(R.string.keypad_cols4),
                                selected = keypadLayout == KeypadLayout.Columns4,
                                locked = !fullUnlocked,
                                modifier = Modifier.weight(1f),
                            ) { pickLayout(KeypadLayout.Columns4) }
                            DistanceOption(
                                label = stringResource(R.string.keypad_cols3),
                                selected = keypadLayout == KeypadLayout.Columns3,
                                locked = !fullUnlocked,
                                modifier = Modifier.weight(1f),
                            ) { pickLayout(KeypadLayout.Columns3) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DistanceOption(
                                label = stringResource(R.string.keypad_cols4_random),
                                selected = keypadLayout == KeypadLayout.Columns4Random,
                                modifier = Modifier.weight(1f),
                            ) { pickLayout(KeypadLayout.Columns4Random) }
                            DistanceOption(
                                label = stringResource(R.string.keypad_cols3_random),
                                selected = keypadLayout == KeypadLayout.Columns3Random,
                                modifier = Modifier.weight(1f),
                            ) { pickLayout(KeypadLayout.Columns3Random) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.keypad_random_hint),
                            fontSize = 11.sp,
                            color = Muted,
                        )
                        Spacer(Modifier.height(8.dp))
                        DistanceOption(
                            label = stringResource(R.string.keypad_slider),
                            selected = keypadLayout == KeypadLayout.Slider,
                            locked = !fullUnlocked,
                            modifier = Modifier.fillMaxWidth(),
                        ) { pickLayout(KeypadLayout.Slider) }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.keypad_slider_hint),
                            fontSize = 11.sp,
                            color = Muted,
                        )
                        if (!fullUnlocked) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.keypad_pro_hint),
                                fontSize = 11.sp,
                                color = Accent,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Card,
                border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel(stringResource(R.string.section_players))
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.players_count, selected.size, players.size),
                            fontSize = 11.sp,
                            color = Muted,
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    if (players.isEmpty()) {
                        Text(
                            text = stringResource(R.string.players_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        players.forEachIndexed { index, player ->
                            PlayerRow(
                                player = player,
                                selected = player.id in selected,
                                canMoveUp = index > 0,
                                canMoveDown = index < players.lastIndex,
                                onToggle = { onTogglePlayer(player.id) },
                                onDelete = { deleteCandidate = player },
                                onMoveUp = { onMovePlayer(player.id, -1) },
                                onMoveDown = { onMovePlayer(player.id, 1) },
                            )
                        }
                        if (players.size > 1) {
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.players_order_hint),
                                    modifier = Modifier.weight(1f),
                                    fontSize = 10.sp,
                                    color = Muted,
                                )
                                val shuffleCd = stringResource(R.string.cd_shuffle)
                                Text(
                                    text = stringResource(R.string.shuffle),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onShufflePlayers)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .semantics { contentDescription = shuffleCd },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Accent,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it.take(20) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(R.string.player_name_hint), color = Muted) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Done,
                                keyboardType = KeyboardType.Text,
                            ),
                            keyboardActions = KeyboardActions(onDone = { addPlayer() }),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Accent,
                                unfocusedBorderColor = Border,
                                focusedContainerColor = Card,
                                unfocusedContainerColor = Card,
                                cursorColor = Accent,
                                focusedTextColor = Ink,
                                unfocusedTextColor = Ink,
                            ),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (newName.isNotBlank()) Accent else Border)
                                .clickable(enabled = newName.isNotBlank(), onClick = { addPlayer() }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.cd_add_player),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            PrimaryButton(
                text = stringResource(R.string.start_game),
                modifier = Modifier.fillMaxWidth(),
                enabled = canStart,
            ) {
                focus.clearFocus()
                when {
                    targetMode -> onStartTarget()
                    savedGame != null -> confirmNewGame = true
                    else -> onStart()
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    selected.size < 2 -> stringResource(R.string.hint_min_players)
                    targetMode -> stringResource(R.string.hint_target_rule)
                    !validScore -> stringResource(R.string.hint_enter_distance)
                    else -> stringResource(R.string.hint_game_rule)
                },
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = Muted,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    deleteCandidate?.let { player ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = Card,
            title = {
                Text(
                    text = stringResource(R.string.delete_player_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkStrong,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.delete_player_message, player.name),
                    fontSize = 14.sp,
                    color = Muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePlayer(player)
                    deleteCandidate = null
                }) {
                    Text(stringResource(R.string.delete), color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(stringResource(R.string.cancel), color = Muted)
                }
            },
        )
    }

    if (confirmNewGame) {
        AlertDialog(
            onDismissRequest = { confirmNewGame = false },
            containerColor = Card,
            title = {
                Text(
                    text = stringResource(R.string.new_game_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkStrong,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.new_game_message),
                    fontSize = 14.sp,
                    color = Muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmNewGame = false
                    onDiscardSaved()
                    onStart()
                }) {
                    Text(stringResource(R.string.start), color = Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmNewGame = false }) {
                    Text(stringResource(R.string.cancel), color = Muted)
                }
            },
        )
    }

    if (showAccount && accountNickname != null) {
        AlertDialog(
            onDismissRequest = { if (!accountBusy) showAccount = false },
            containerColor = Card,
            title = {
                Text(
                    text = stringResource(R.string.account_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkStrong,
                )
            },
            text = {
                Column {
                    Text(
                        text = accountNickname,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                    )
                    accountEmail?.takeIf { it.isNotBlank() }?.let { email ->
                        Text(text = email, fontSize = 13.sp, color = Muted)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.account_switch_body),
                        fontSize = 14.sp,
                        color = Muted,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onSwitchAccount, enabled = !accountBusy) {
                    Text(
                        text = stringResource(
                            if (accountBusy) R.string.account_switch_busy else R.string.account_switch_confirm,
                        ),
                        color = if (accountBusy) Muted else Accent,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAccount = false },
                    enabled = !accountBusy,
                ) {
                    Text(stringResource(R.string.cancel), color = Muted)
                }
            },
        )
    }

    if (pendingLayout != null) {
        AlertDialog(
            onDismissRequest = {
                pendingLayout = null
                onClearPurchaseFailure()
            },
            containerColor = Card,
            title = {
                Text(
                    text = stringResource(R.string.unlock_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = InkStrong,
                )
            },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.unlock_body),
                        fontSize = 14.sp,
                        color = Muted,
                    )
                    if (purchaseFailed) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.unlock_failed),
                            fontSize = 13.sp,
                            color = Danger,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        onClick = onRestorePurchase,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.unlock_restore),
                            fontSize = 13.sp,
                            color = Accent,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (accountNickname != null) {
                        var promoCode by remember { mutableStateOf("") }
                        OutlinedTextField(
                            value = promoCode,
                            onValueChange = { promoCode = it.take(14) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.promo_label), color = Muted) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (promoCode.isNotBlank() && !promoBusy) onRedeemPromo(promoCode)
                                },
                            ),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Accent,
                                unfocusedBorderColor = Border,
                                focusedContainerColor = Card,
                                unfocusedContainerColor = Card,
                                cursorColor = Accent,
                                focusedTextColor = Ink,
                                unfocusedTextColor = Ink,
                            ),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (promoFailed) {
                                Text(
                                    text = stringResource(R.string.promo_failed),
                                    fontSize = 12.sp,
                                    color = Danger,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = { onRedeemPromo(promoCode) },
                                enabled = promoCode.isNotBlank() && !promoBusy,
                            ) {
                                Text(stringResource(R.string.promo_redeem), color = Accent)
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.promo_need_signin),
                            fontSize = 12.sp,
                            color = Muted,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onPurchase) {
                    Text(
                        text = if (fullPrice != null) {
                            stringResource(R.string.unlock_buy, fullPrice)
                        } else {
                            stringResource(R.string.unlock_buy_generic)
                        },
                        color = Accent,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingLayout = null
                    onClearPurchaseFailure()
                }) {
                    Text(stringResource(R.string.cancel), color = Muted)
                }
            },
        )
    }
}

@Composable
private fun ResumeCard(
    game: Game,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    val darts = game.stats.values.sumOf { it.darts }
    val shooter = game.players.getOrNull(game.activeIndex)?.player?.name
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = androidx.compose.foundation.BorderStroke(1.dp, Accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Accent),
                )
                Spacer(Modifier.width(8.dp))
                SectionLabel(stringResource(R.string.resume_in_progress))
                Spacer(Modifier.weight(1f))
                Text(
                    text = stringResource(
                        R.string.resume_meta,
                        game.startScore,
                        stringResource(
                            if (game.doubleOut) R.string.double_finish_short
                            else R.string.straight_finish_short
                        ),
                    ),
                    fontSize = 11.sp,
                    color = Muted,
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = game.players.joinToString(" · ") { it.player.name },
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(4.dp))

            val turnPrefix = shooter?.let { stringResource(R.string.resume_turn_prefix, it) }.orEmpty()
            Text(
                text = turnPrefix +
                    pluralStringResource(R.plurals.darts_count, darts, darts),
                fontSize = 11.sp,
                color = Muted,
            )

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(shape)
                        .background(Accent)
                        .clickable(onClick = onResume),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.resume_continue),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(shape)
                        .border(1.dp, Border, shape)
                        .clickable(onClick = onDiscard)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun DistanceOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    locked: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(if (selected) Accent else Card)
            .border(1.dp, if (selected) Accent else Border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.White else Ink,
            )
            if (locked) ProBadge()
        }
    }
}

@Composable
private fun ProBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(AccentSoft)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = stringResource(R.string.pro_badge),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Accent,
        )
    }
}

@Composable
private fun PlayerRow(
    player: Player,
    selected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) Accent else Color.Transparent)
                .border(1.5.dp, if (selected) Accent else Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = player.name,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) InkStrong else Ink.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MoveButton(
                up = true,
                enabled = canMoveUp,
                description = stringResource(R.string.cd_move_up, player.name),
                onClick = onMoveUp,
            )
            MoveButton(
                up = false,
                enabled = canMoveDown,
                description = stringResource(R.string.cd_move_down, player.name),
                onClick = onMoveDown,
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.cd_delete_player, player.name),
                tint = Muted.copy(alpha = 0.55f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun MoveButton(
    up: Boolean,
    enabled: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (up) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = if (enabled) InkStrong.copy(alpha = 0.7f) else Border.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp),
        )
    }
}
