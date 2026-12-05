package com.pulse.app.data.model


data class OtpRequest(val phone: String, val name: String? = null, val email: String? = null, val profile_photo: String? = null)
data class OtpResponse(val success: Boolean, val message: String, val dev_otp: String? = null)
data class VerifyOtpRequest(val phone: String, val code: String)
data class UserDto(val user_id: String, val name: String, val phone: String, val email: String?, val profile_photo: String?)
data class AuthResponse(val success: Boolean, val message: String, val token: String, val user: UserDto)
data class WalletResponse(val success: Boolean, val balance: Double, val balance_paise: Int, val currency: String = "INR", val message: String? = null)
data class TopUpRequest(val amount: Double)
data class ListenerDto(val listener_id: String, val name: String, val profile_photo: String?, val rate_per_minute: Double, val status: String)
data class ListenerResponse(val success: Boolean, val listeners: List<ListenerDto>)
data class StartCallRequest(val listener_id: String)
data class StartCallDto(val call_id: String, val listener_id: String, val listener_name: String, val status: String, val elapsed_seconds: Int, val balance: Double)
data class StartCallResponse(val success: Boolean, val call: StartCallDto, val message: String? = null)
data class CallStateDto(val call_id: String, val listener_id: String, val status: String, val reason: String?, val elapsed_seconds: Int, val billed_minutes: Int, val total_charge: Double, val remaining_balance: Double)
data class HeartbeatResponse(val success: Boolean, val call: CallStateDto)
data class EndCallResponse(val success: Boolean, val call: CallStateDto)
data class ActiveCallResponse(val success: Boolean, val call: CallStateDto?)
