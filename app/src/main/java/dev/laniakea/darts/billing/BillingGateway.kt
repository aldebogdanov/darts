package dev.laniakea.darts.billing

import android.app.Activity
import androidx.compose.runtime.State

enum class UnlockState { Locked, Unlocked }

interface BillingGateway {
    val unlockState: State<UnlockState>
    val price: State<String?>
    val failed: State<Boolean>
    fun connect()
    fun disconnect()
    fun purchase(activity: Activity)
    fun restore()
    fun clearFailure()
    fun grantFullAccess()
}

const val FULL_VERSION_PRODUCT = "unlock_layouts"
