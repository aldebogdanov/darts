package dev.laniakea.darts.model

data class Account(
    val id: String,
    val nickname: String,
    val email: String,
    val fullUnlock: Boolean,
)
