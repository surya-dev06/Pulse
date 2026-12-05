package com.pulse.app.core.network

import com.pulse.app.data.model.*
import retrofit2.http.*

interface ApiService {
    @POST("auth/otp/request") suspend fun requestOtp(@Body body: OtpRequest): OtpResponse
    @POST("auth/otp/verify") suspend fun verifyOtp(@Body body: VerifyOtpRequest): AuthResponse
    @GET("wallet") suspend fun wallet(): WalletResponse
    @POST("wallet/topups") suspend fun topUp(@Body body: TopUpRequest): WalletResponse
    @GET("listeners") suspend fun listeners(): ListenerResponse
    @POST("calls") suspend fun startCall(@Body body: StartCallRequest): StartCallResponse
    @POST("calls/{id}/heartbeat") suspend fun heartbeat(@Path("id") id: String): HeartbeatResponse
    @POST("calls/{id}/end") suspend fun endCall(@Path("id") id: String): EndCallResponse
    @GET("calls/active") suspend fun activeCall(): ActiveCallResponse
}
