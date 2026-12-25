package dev.laniakea.darts

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import dev.laniakea.darts.auth.GoogleSignIn
import dev.laniakea.darts.billing.UnlockState
import dev.laniakea.darts.billing.createBillingGateway
import dev.laniakea.darts.data.ApiClient
import dev.laniakea.darts.data.ApiException
import dev.laniakea.darts.data.GameStore
import dev.laniakea.darts.data.PlayerStore
import dev.laniakea.darts.data.StatsStore
import dev.laniakea.darts.data.SyncState
import dev.laniakea.darts.model.Account
import dev.laniakea.darts.model.Dart
import dev.laniakea.darts.model.Game
import dev.laniakea.darts.model.KeypadLayout
import dev.laniakea.darts.model.Player
import dev.laniakea.darts.model.TargetGame
import dev.laniakea.darts.model.toRecord
import dev.laniakea.darts.ui.Bg
import dev.laniakea.darts.ui.DartsTheme
import dev.laniakea.darts.ui.GameScreen
import dev.laniakea.darts.ui.LocaleSupport
import dev.laniakea.darts.ui.NicknameScreen
import dev.laniakea.darts.ui.SignInScreen
import dev.laniakea.darts.ui.StartScreen
import dev.laniakea.darts.ui.StatsScreen
import dev.laniakea.darts.ui.TargetScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleSupport.wrap(newBase, PlayerStore(newBase).loadLanguage()))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Bg.toArgb(), Bg.toArgb()),
            navigationBarStyle = SystemBarStyle.light(Bg.toArgb(), Bg.toArgb()),
        )
        val store = PlayerStore(applicationContext)
        val statsStore = StatsStore(applicationContext)
        val gameStore = GameStore(applicationContext)
        setContent {
            DartsTheme {
                DartsApp(this, store, statsStore, gameStore)
            }
        }
    }
}

@Composable
private fun DartsApp(
    activity: ComponentActivity,
    store: PlayerStore,
    statsStore: StatsStore,
    gameStore: GameStore,
) {
    var players by remember { mutableStateOf(store.loadPlayers()) }
    var selected by remember {
        mutableStateOf(store.loadSelected().filter { id -> players.any { it.id == id } })
    }
    var startScore by remember { mutableIntStateOf(store.loadStartScore()) }
    var doubleOut by remember { mutableStateOf(store.loadDoubleOut()) }
    var keypadLayout by remember { mutableStateOf(store.loadKeypadLayout()) }
    var game by remember { mutableStateOf<Game?>(null) }
    var targetGame by remember { mutableStateOf<TargetGame?>(null) }
    var targetHistory by remember { mutableStateOf<List<TargetGame>>(emptyList()) }
    var savedGame by remember { mutableStateOf(gameStore.load()) }
    var history by remember { mutableStateOf<List<Game>>(emptyList()) }
    var future by remember { mutableStateOf<List<Game>>(emptyList()) }
    var records by remember { mutableStateOf(statsStore.load()) }
    var showStats by remember { mutableStateOf(false) }
    var syncState by remember { mutableStateOf<SyncState>(SyncState.Idle) }
    var syncJob by remember { mutableStateOf<Job?>(null) }
    var token by remember { mutableStateOf(store.loadSessionToken()) }
    var account by remember { mutableStateOf(store.loadAccount()) }
    var guest by remember { mutableStateOf(store.loadGuest()) }
    var syncFailures by remember { mutableIntStateOf(0) }
    var accountBusy by remember { mutableStateOf(false) }
    var authBusy by remember { mutableStateOf(false) }
    var authFailed by remember { mutableStateOf(false) }
    var nicknameBusy by remember { mutableStateOf(false) }
    var nicknameTaken by remember { mutableStateOf(false) }
    var nicknameInvalid by remember { mutableStateOf(false) }
    var nicknameFailed by remember { mutableStateOf(false) }
    var promoBusy by remember { mutableStateOf(false) }
    var promoFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val api = remember { ApiClient() }

    val context = LocalContext.current
    val googleSignIn = remember { GoogleSignIn(context.applicationContext) }
    val billing = remember { createBillingGateway(context.applicationContext, store) }
    val unlockState by billing.unlockState
    val fullPrice by billing.price
    val purchaseFailed by billing.failed
    DisposableEffect(billing) {
        billing.connect()
        onDispose { billing.disconnect() }
    }
    LaunchedEffect(unlockState) {
        if (unlockState == UnlockState.Locked && !keypadLayout.free) {
            keypadLayout = KeypadLayout.Columns4Random
        }
    }

    fun applyEntitlement(acc: Account) {
        if (acc.fullUnlock) billing.grantFullAccess()
    }

    fun ensureOwnerPlayer(nickname: String) {
        if (nickname.isBlank()) return
        val owner = players.firstOrNull { it.name.equals(nickname, ignoreCase = true) }
            ?: Player.create(nickname).also { created ->
                players = listOf(created) + players
            }
        if (players.firstOrNull()?.id != owner.id) {
            players = listOf(owner) + players.filterNot { it.id == owner.id }
        }
        if (owner.id !in selected) selected = selected + owner.id
    }

    fun signOut() {
        token = null
        account = null
        store.clearSession()
        syncState = SyncState.Idle
        syncFailures = 0
    }

    fun syncNow(): Job? {
        val session = token ?: return null
        if (syncState == SyncState.Syncing) return syncJob
        syncState = SyncState.Syncing
        return scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val remote = api.sync(session, statsStore.load())
                    val changed = statsStore.merge(remote)
                    changed to remote.size
                }
            }
            result
                .onSuccess { (changed, count) ->
                    if (changed) records = statsStore.load()
                    syncFailures = 0
                    syncState = SyncState.Done(System.currentTimeMillis(), count)
                }
                .onFailure { error ->
                    if (error is ApiException && error.status == 401) {
                        signOut()
                    } else {
                        android.util.Log.w("DartsSync", "sync failed", error)
                        syncFailures += 1
                        syncState = SyncState.Error(error.message.orEmpty())
                    }
                }
        }.also { syncJob = it }
    }

    fun switchAccount() {
        if (accountBusy) return
        accountBusy = true
        scope.launch {
            syncJob?.join()
            syncNow()?.join()
            signOut()
            accountBusy = false
        }
    }

    fun signIn() {
        authBusy = true
        authFailed = false
        scope.launch {
            val result = runCatching {
                val idToken = googleSignIn.idToken(activity)
                withContext(Dispatchers.IO) { api.authGoogle(idToken) }
            }
            authBusy = false
            result
                .onSuccess { session ->
                    token = session.token
                    account = session.account
                    guest = false
                    store.saveGuest(false)
                    store.saveSession(session.token, session.account)
                    applyEntitlement(session.account)
                }
                .onFailure {
                    authFailed = true
                }
        }
    }

    fun claimNickname(name: String) {
        val session = token ?: return
        nicknameBusy = true
        nicknameTaken = false
        nicknameInvalid = false
        nicknameFailed = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { api.setNickname(session, name) }
            }
            nicknameBusy = false
            result
                .onSuccess { updated ->
                    account = updated
                    store.saveAccount(updated)
                    applyEntitlement(updated)
                    ensureOwnerPlayer(updated.nickname)
                }
                .onFailure { error ->
                    when {
                        error is ApiException && error.status == 409 -> nicknameTaken = true
                        error is ApiException && error.status == 400 -> nicknameInvalid = true
                        else -> nicknameFailed = true
                    }
                }
        }
    }

    fun redeemPromo(code: String) {
        val session = token ?: return
        promoBusy = true
        promoFailed = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { api.redeemPromo(session, code) }
            }
            promoBusy = false
            result
                .onSuccess { unlocked ->
                    if (unlocked) {
                        billing.grantFullAccess()
                        account?.let { current ->
                            val updated = current.copy(fullUnlock = true)
                            account = updated
                            store.saveAccount(updated)
                        }
                    } else {
                        promoFailed = true
                    }
                }
                .onFailure { promoFailed = true }
        }
    }

    LaunchedEffect(token) {
        if (token != null) syncNow()
    }

    // While offline the games stay in StatsStore. Retry with backoff, and
    // also retry as soon as a network becomes available again.
    LaunchedEffect(token, syncState) {
        if (token == null || syncState !is SyncState.Error) return@LaunchedEffect
        val backoff = (15_000L shl syncFailures.coerceAtMost(5)).coerceAtMost(300_000L)
        delay(backoff)
        syncNow()
    }

    val syncRef by rememberUpdatedState(::syncNow)
    DisposableEffect(Unit) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                syncRef()
            }
        }
        runCatching { manager?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { manager?.unregisterNetworkCallback(callback) } }
    }

    LaunchedEffect(account?.nickname) {
        account?.nickname?.let(::ensureOwnerPlayer)
    }

    LaunchedEffect(players) { store.savePlayers(players) }
    LaunchedEffect(selected) { store.saveSelected(selected) }
    LaunchedEffect(startScore, doubleOut) {
        if (startScore >= 2) store.saveSettings(startScore, doubleOut)
    }
    LaunchedEffect(keypadLayout) { store.saveKeypadLayout(keypadLayout) }
    LaunchedEffect(game) {
        val current = game ?: return@LaunchedEffect
        if (current.isOver) {
            gameStore.clear()
            savedGame = null
        } else {
            gameStore.save(current)
            savedGame = current
        }
    }

    fun addPlayer(name: String) {
        val player = Player.create(name)
        if (player.name.isEmpty()) return
        players = players + player
        selected = selected + player.id
    }

    fun deletePlayer(player: Player) {
        players = players.filterNot { it.id == player.id }
        selected = selected.filterNot { it == player.id }
    }

    fun togglePlayer(id: String) {
        selected = if (id in selected) selected.filterNot { it == id } else selected + id
    }

    fun movePlayer(id: String, delta: Int) {
        val from = players.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in players.indices) return
        players = players.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun shufflePlayers() {
        val chosenIds = selected.toSet()
        if (chosenIds.size < 2) return
        val shuffled = players.filter { it.id in chosenIds }.shuffled().iterator()
        players = players.map { if (it.id in chosenIds) shuffled.next() else it }
    }

    fun startGame() {
        val chosen = players.filter { it.id in selected }
        if (chosen.size < 2) return
        gameStore.clear()
        savedGame = null
        game = Game.new(chosen, startScore, doubleOut)
        history = emptyList()
        future = emptyList()
    }

    fun startTargetGame() {
        val chosen = players.filter { it.id in selected }
        if (chosen.size < 2) return
        targetGame = TargetGame.new(chosen)
        targetHistory = emptyList()
    }

    fun targetHit(ring: Int) {
        val current = targetGame ?: return
        targetHistory = (targetHistory + current).takeLast(300)
        targetGame = current.hit(ring)
    }

    fun undoTargetHit() {
        val previous = targetHistory.lastOrNull() ?: return
        targetHistory = targetHistory.dropLast(1)
        targetGame = previous
    }

    fun exitTargetGame() {
        targetGame = null
        targetHistory = emptyList()
    }

    fun resumeGame() {
        val saved = savedGame ?: return
        game = saved.copy(event = null)
        history = emptyList()
        future = emptyList()
    }

    fun discardSavedGame() {
        gameStore.clear()
        savedGame = null
    }

    fun syncStats(updated: Game) {
        if (updated.isOver) {
            statsStore.upsert(updated.toRecord())
            records = statsStore.load()
            syncNow()
        } else if (statsStore.has(updated.id)) {
            statsStore.remove(updated.id)
            records = statsStore.load()
        }
    }

    fun play(dart: Dart) {
        val current = game ?: return
        if (current.isOver) return
        history = (history + current).takeLast(300)
        future = emptyList()
        val updated = current.throwDart(dart)
        game = updated
        syncStats(updated)
    }

    fun undo() {
        val current = game ?: return
        val previous = history.lastOrNull() ?: return
        history = history.dropLast(1)
        future = (future + current).takeLast(300)
        val restored = previous.copy(event = null)
        game = restored
        syncStats(restored)
    }

    fun redo() {
        val current = game ?: return
        val next = future.lastOrNull() ?: return
        future = future.dropLast(1)
        history = (history + current).takeLast(300)
        val restored = next.copy(event = null)
        game = restored
        syncStats(restored)
    }

    fun exitGame() {
        val current = game
        if (current != null && !current.isOver) {
            gameStore.save(current)
            savedGame = current
        }
        game = null
        history = emptyList()
        future = emptyList()
    }

    fun rematch() {
        val current = game ?: return
        game = Game.new(current.players.map { it.player }, current.startScore, current.doubleOut)
        history = emptyList()
        future = emptyList()
    }

    val currentGame = game
    val currentTarget = targetGame
    val currentAccount = account
    when {
        token == null && !guest -> SignInScreen(
            configured = googleSignIn.configured,
            busy = authBusy,
            failed = authFailed,
            onSignIn = ::signIn,
            onContinueOffline = {
                store.saveGuest(true)
                guest = true
            },
        )
        currentAccount != null && currentAccount.nickname.isBlank() -> NicknameScreen(
            busy = nicknameBusy || accountBusy,
            taken = nicknameTaken,
            invalid = nicknameInvalid,
            failed = nicknameFailed,
            onSubmit = ::claimNickname,
            onSwitchAccount = ::switchAccount,
        )
        showStats -> StatsScreen(
            records = records,
            syncState = syncState,
            onSync = ::syncNow,
            onBack = { showStats = false },
            signedIn = currentAccount != null,
        )
        currentTarget != null -> TargetScreen(
            game = currentTarget,
            canUndo = targetHistory.isNotEmpty(),
            onHit = ::targetHit,
            onUndo = ::undoTargetHit,
            onExit = ::exitTargetGame,
        )
        currentGame == null -> StartScreen(
            players = players,
            selected = selected,
            startScore = startScore,
            doubleOut = doubleOut,
            savedGame = savedGame,
            onResumeSaved = ::resumeGame,
            onDiscardSaved = ::discardSavedGame,
            onTogglePlayer = ::togglePlayer,
            onAddPlayer = ::addPlayer,
            onDeletePlayer = ::deletePlayer,
            onMovePlayer = ::movePlayer,
            onShufflePlayers = ::shufflePlayers,
            onScoreChange = { startScore = it },
            onDoubleOutChange = { doubleOut = it },
            keypadLayout = keypadLayout,
            onKeypadLayoutChange = { keypadLayout = it },
            fullUnlocked = unlockState == UnlockState.Unlocked || currentAccount?.fullUnlock == true,
            fullPrice = fullPrice,
            purchaseFailed = purchaseFailed,
            onPurchase = { billing.purchase(activity) },
            onRestorePurchase = billing::restore,
            onClearPurchaseFailure = billing::clearFailure,
            promoBusy = promoBusy,
            promoFailed = promoFailed,
            onRedeemPromo = ::redeemPromo,
            onClearPromoFailure = { promoFailed = false },
            accountNickname = currentAccount?.nickname,
            accountEmail = currentAccount?.email,
            accountBusy = accountBusy || promoBusy,
            onSwitchAccount = ::switchAccount,
            onOpenSignIn = if (currentAccount == null) {
                {
                    store.saveGuest(false)
                    guest = false
                }
            } else null,
            onStart = ::startGame,
            onStartTarget = ::startTargetGame,
            onOpenStats = { showStats = true },
        )
        else -> GameScreen(
            game = currentGame,
            keypadLayout = keypadLayout,
            canUndo = history.isNotEmpty(),
            canRedo = future.isNotEmpty(),
            onDart = ::play,
            onUndo = ::undo,
            onRedo = ::redo,
            onExit = ::exitGame,
            onRematch = ::rematch,
            onNewGame = ::exitGame,
            onOpenStats = { showStats = true },
        )
    }
}
