package dev.laniakea.darts.billing

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import dev.laniakea.darts.data.PlayerStore

private class UnlockedGateway : BillingGateway {
    override val unlockState: State<UnlockState> = mutableStateOf(UnlockState.Unlocked)
    override val price: State<String?> = mutableStateOf<String?>(null)
    override val failed: State<Boolean> = mutableStateOf(false)

    override fun connect() = Unit
    override fun disconnect() = Unit
    override fun purchase(activity: Activity) = Unit
    override fun restore() = Unit
    override fun clearFailure() = Unit
    override fun grantFullAccess() = Unit
}

fun createBillingGateway(context: Context, store: PlayerStore): BillingGateway = UnlockedGateway()
