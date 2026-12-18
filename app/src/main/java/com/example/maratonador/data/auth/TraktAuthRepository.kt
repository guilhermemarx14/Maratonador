package com.example.maratonador.data.auth

import android.content.Context
import com.example.maratonador.BuildConfig
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException

class TraktAuthRepository(context: Context) {

    private val store = TraktSessionStore(context)
    private val api = TraktAuthClient.api
    private val clientSecret = BuildConfig.TRAKT_CLIENT_SECRET.takeIf { it.isNotBlank() }

    val isConfigured: Boolean
        get() = BuildConfig.TRAKT_CLIENT_ID.isNotBlank()

    fun hasSession(): Boolean = store.hasSession()

    suspend fun requestDeviceCode(): Result<TraktDeviceCodeResponse> = runCatching {
        api.requestDeviceCode(TraktDeviceCodeRequest(BuildConfig.TRAKT_CLIENT_ID))
    }

    suspend fun awaitDeviceAuthorization(codes: TraktDeviceCodeResponse): Result<Unit> {
        var intervalMs = codes.interval.coerceAtLeast(MIN_INTERVAL_SECONDS) * 1000
        val deadline = System.currentTimeMillis() + codes.expiresIn * 1000
        var consecutiveFailures = 0

        while (System.currentTimeMillis() < deadline) {
            delay(intervalMs)
            val response = try {
                api.requestDeviceToken(
                    TraktDeviceTokenRequest(
                        code = codes.deviceCode,
                        clientId = BuildConfig.TRAKT_CLIENT_ID,
                        clientSecret = clientSecret,
                    ),
                )
            } catch (error: IOException) {
                consecutiveFailures++
                if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) return Result.failure(error)
                continue
            }
            consecutiveFailures = 0

            when (response.code()) {
                200 -> {
                    val body = response.body()
                        ?: return Result.failure(IllegalStateException("Empty response from Trakt"))
                    store.saveTokens(body)
                    return Result.success(Unit)
                }
                400 -> Unit
                429 -> intervalMs += SLOW_DOWN_STEP_MS
                404 -> return Result.failure(IllegalStateException("Invalid code"))
                409 -> return Result.failure(IllegalStateException("Code already used"))
                410 -> return Result.failure(IllegalStateException("Code expired"))
                418 -> return Result.failure(IllegalStateException("Authorization denied"))
                else -> return Result.failure(HttpException(response))
            }
        }
        return Result.failure(IllegalStateException("Code expired"))
    }

    suspend fun ensureValidSession(): Boolean {
        if (!store.hasSession()) return false

        val nowSeconds = System.currentTimeMillis() / 1000
        val expiresAt = store.expiresAtSeconds
        if (expiresAt - nowSeconds > REFRESH_MARGIN_SECONDS) return true

        return try {
            val response = api.refreshToken(
                TraktRefreshRequest(
                    refreshToken = store.refreshToken.orEmpty(),
                    clientId = BuildConfig.TRAKT_CLIENT_ID,
                    clientSecret = clientSecret,
                    redirectUri = REDIRECT_URI,
                ),
            )
            store.saveTokens(response)
            true
        } catch (error: HttpException) {
            if (error.code() in 400..499) {
                store.clearSession()
                false
            } else {
                expiresAt > nowSeconds
            }
        } catch (error: IOException) {
            expiresAt > nowSeconds
        }
    }

    suspend fun validAccessToken(): String? =
        if (ensureValidSession()) store.accessToken else null

    fun logout() {
        store.clearSession()
    }

    private companion object {
        const val REDIRECT_URI = "urn:ietf:wg:oauth:2.0:oob"
        const val MIN_INTERVAL_SECONDS = 1L
        const val SLOW_DOWN_STEP_MS = 1000L
        const val MAX_CONSECUTIVE_FAILURES = 5
        const val REFRESH_MARGIN_SECONDS = 24 * 60 * 60L
    }
}
