package com.example.maratonador.data.auth

import com.google.gson.annotations.SerializedName

data class TraktDeviceCodeRequest(
    @SerializedName("client_id")
    val clientId: String,
)

data class TraktDeviceCodeResponse(
    @SerializedName("device_code")
    val deviceCode: String,
    @SerializedName("user_code")
    val userCode: String,
    @SerializedName("verification_url")
    val verificationUrl: String,
    @SerializedName("expires_in")
    val expiresIn: Long,
    @SerializedName("interval")
    val interval: Long,
)

data class TraktDeviceTokenRequest(
    @SerializedName("code")
    val code: String,
    @SerializedName("client_id")
    val clientId: String,
    @SerializedName("client_secret")
    val clientSecret: String? = null,
)

data class TraktRefreshRequest(
    @SerializedName("refresh_token")
    val refreshToken: String,
    @SerializedName("client_id")
    val clientId: String,
    @SerializedName("client_secret")
    val clientSecret: String? = null,
    @SerializedName("redirect_uri")
    val redirectUri: String,
    @SerializedName("grant_type")
    val grantType: String = "refresh_token",
)

data class TraktTokenResponse(
    @SerializedName("access_token")
    val accessToken: String,
    @SerializedName("token_type")
    val tokenType: String,
    @SerializedName("expires_in")
    val expiresIn: Long,
    @SerializedName("refresh_token")
    val refreshToken: String,
    @SerializedName("scope")
    val scope: String?,
    @SerializedName("created_at")
    val createdAt: Long,
)
