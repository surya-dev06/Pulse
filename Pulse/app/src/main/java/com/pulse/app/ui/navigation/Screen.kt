package com.pulse.app.ui.navigation

/** Persist only safe navigation destinations. Active calls must be revalidated with GET /calls/active. */
enum class Screen(val route: String) {
    SPLASH("splash"), LOGIN("login"), REGISTER("register"), OTP("otp"), HOME("home"), WALLET("wallet"), CALLING("calling"), FINISHED("finished")
}
