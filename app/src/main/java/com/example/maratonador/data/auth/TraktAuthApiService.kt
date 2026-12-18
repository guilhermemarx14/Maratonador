package com.example.maratonador.data.auth

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface TraktAuthApiService {

    @POST("oauth/device/code")
    suspend fun requestDeviceCode(@Body request: TraktDeviceCodeRequest): TraktDeviceCodeResponse

    @POST("oauth/device/token")
    suspend fun requestDeviceToken(@Body request: TraktDeviceTokenRequest): Response<TraktTokenResponse>

    @POST("oauth/token")
    suspend fun refreshToken(@Body request: TraktRefreshRequest): TraktTokenResponse
}
