package com.example.tintoandroid.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ProgramStats(
    val activeCount: Int,
    val redeemableCount: Int,
    val redeemedCount: Int
)
