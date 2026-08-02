package com.bitirmeprojesi.universitynet.data.network.dto

import com.google.gson.annotations.SerializedName

/**
 * Auth uçlarının istek/yanıt gövdeleri (backend identity-service'in birebir karşılığı).
 * @SerializedName: backend snake_case → Kotlin camelCase eşlemesi.
 */

// POST /auth/login gövdesi — alan adları backend ile aynı, eşlemeye gerek yok.
data class LoginRequest(
    val email: String,
    val password: String,
)

// POST /auth/refresh ve /auth/logout gövdesi — istemcinin sakladığı refresh token.
data class RefreshRequest(
    @SerializedName("refresh_token") val refreshToken: String,
)

// login + refresh YANITI — iki token + tür ("bearer").
data class TokenPair(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("token_type") val tokenType: String,
)
