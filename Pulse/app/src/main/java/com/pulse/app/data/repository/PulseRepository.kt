package com.pulse.app.data.repository

import com.pulse.app.core.network.ApiClient
import com.pulse.app.data.model.*

/** Thin repository boundary: screens request data here instead of knowing Retrofit details. */
object PulseRepository {
    suspend fun requestOtp(request: OtpRequest) = ApiClient.api.requestOtp(request)
    suspend fun verifyOtp(request: VerifyOtpRequest) = ApiClient.api.verifyOtp(request)
    suspend fun getWallet() = ApiClient.api.wallet()
    suspend fun topUp(request: TopUpRequest) = ApiClient.api.topUp(request)
    suspend fun getListeners() = ApiClient.api.listeners()
    suspend fun startCall(request: StartCallRequest) = ApiClient.api.startCall(request)
    suspend fun heartbeat(callId: String) = ApiClient.api.heartbeat(callId)
    suspend fun endCall(callId: String) = ApiClient.api.endCall(callId)
    suspend fun activeCall() = ApiClient.api.activeCall()
}
