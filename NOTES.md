# Pulse – Project Notes

Pulse is a small paid audio-call app. A user signs in with a phone number and OTP, adds money to a wallet, picks an available listener, and starts a call. Billing and call state are controlled by the server. The audio in this version is simulated.

Repository: https://github.com/surya-dev06/Pulse.git

---

## 1. GitHub repository explained

```
Pulse/
├── pulse/        Android app (frontend)
├── pulse-backend/        Backend API
├── .gitignore            Files Git must not upload
├── README.md             Setup guide for other people
└── NOTES.md              This file (explanation of the project)
```

### pulse-android (Kotlin + Jetpack Compose)

```
pulse/
├── settings.gradle.kts           Project name and modules (:app)
├── build.gradle.kts              Root build file, declares plugins
├── gradle.properties             Gradle settings (useAndroidX=true, memory)
├── gradle/
│   ├── libs.versions.toml        One place for all library versions
│   └── wrapper/                  Gradle 8.9 wrapper files
└── app/
    ├── build.gradle.kts          App settings and dependencies
    └── src/main/
        ├── AndroidManifest.xml   Permissions (INTERNET), launcher activity
        ├── res/                  Icons, themes, strings
        └── java/com/pulse/app/
            ├── MainActivity.kt           All screens and the app state
            ├── core/network/
            │   ├── ApiClient.kt          Retrofit + OkHttp, BASE_URL, auth header
            │   └── ApiService.kt         List of API endpoints
            ├── core/storage/
            │   └── SessionStore.kt       Saves token and user with DataStore
            ├── data/model/Models.kt      Request and response data classes
            ├── data/repository/
            │   └── PulseRepository.kt    Screens call this, not Retrofit directly
            └── ui/
                ├── theme/                Colors and Material 3 dark theme
                └── navigation/Screen.kt  Screen names (route list)
```

How the layers connect:

`MainActivity (UI)  →  PulseRepository  →  ApiService (Retrofit)  →  Backend`

- **ApiClient** adds `Authorization: Bearer <token>` to every request when a token exists.
- **SessionStore** keeps the token on the device, so the user stays logged in after closing the app.
- **Models.kt** matches the JSON the backend sends and receives.

### pulse-backend

The server the app talks to (default port 3000, base path `/api/`). It handles:

| Endpoint | Purpose |
|---|---|
| `POST /auth/otp/request` | Send an OTP (in development the OTP is returned as `dev_otp`) |
| `POST /auth/otp/verify` | Check the OTP, return token and user |
| `GET /wallet` | Current balance |
| `POST /wallet/topups` | Add money (mock top-up) |
| `GET /listeners` | Available listeners and rate per minute |
| `POST /calls` | Start a call |
| `POST /calls/{id}/heartbeat` | Keep the call alive, get elapsed time and balance |
| `POST /calls/{id}/end` | End the call |
| `GET /calls/active` | Check whether a call is already running |

Environment values (database URL, secrets) live in `pulse-backend/.env`, which is **not** uploaded. A safe template is in `.env.example`.

### .gitignore

Stops these from being uploaded: `.gradle/`, `.idea/`, `build/`, `local.properties`, keystores, `node_modules/`, and all `.env` files. This keeps the repo small and keeps secrets private.

---

## 2. UI flow

```
Splash → Login ⇄ Register → OTP → Home ⇄ Wallet
                                   │
                                   └→ Calling → Finished → Home
```

| # | Screen | What the user sees and does | What happens behind it |
|---|---|---|---|
| 1 | **Splash** | PULSE logo and a loader for about 0.65 seconds | App reads the saved token. No token → Login. Token found → loads wallet and listeners, and checks `GET /calls/active` |
| 2 | **Login** | Phone number field, Continue button, "New to Pulse? Register" link | Calls `POST /auth/otp/request` |
| 3 | **Register** | Name, email, optional photo URL, phone | Same OTP request, with the extra profile fields |
| 4 | **OTP** | Six boxes for the code. Development OTP is shown on screen | Calls `POST /auth/otp/verify`, saves token and user, goes to Home |
| 5 | **Home** | Menu drawer, wallet balance in the top bar, "Hello, name", list of available listeners with rate per minute and a **Call** button, Refresh | Loads wallet and listeners |
| 6 | **Drawer** | Profile photo, name, email, Home, Add amount to wallet, Call history, Settings, Logout | Logout clears the saved session and returns to Login |
| 7 | **Wallet** | Available balance, amount field, **Add More** button | Calls `POST /wallet/topups`, then returns to Home |
| 8 | **Calling** | Listener name and photo, running timer, remaining wallet balance, **End Call** | Heartbeat to the server every 15 seconds. The timer runs locally between heartbeats. The server decides the real elapsed time and balance |
| 9 | **Finished** | "Call finished", reason, duration, remaining balance, Back to Home | Shows "wallet balance is exhausted" if the server ended the call for low balance |

Important behaviours:
- **Resume after reopening the app:** if a call is still active on the server, the app goes straight back to the Calling screen.
- **Server is the source of truth:** the app never calculates billing itself.
- **Double-tap protection:** buttons are disabled while a request is running (`loading` flag).
- **Last screen saved:** only safe screens (home, wallet) are restored. Calls are always re-checked with the server.

---

## 3. The README file explained

`README.md` is the first file people see on the GitHub page. Its job is to let a new person run the project without asking you questions. For this assignment it is also what the reviewer reads first.

A good README for Pulse has these sections:

| Section | What to write |
|---|---|
| **Title and short description** | One or two lines: Pulse is a paid audio-call app (Android + backend) |
| **Features** | OTP login, wallet top-up, listener list, timed calls with server billing |
| **Tech stack** | Android: Kotlin, Jetpack Compose, Retrofit, DataStore, Coil. Backend: your stack |
| **Project structure** | The folder tree from section 1 |
| **Prerequisites** | Android Studio, JDK 17, Android SDK 35, backend runtime (for example Node), a phone with USB debugging |
| **Backend setup** | Copy `.env.example` to `.env`, fill the values, install, start (runs on port 3000) |
| **Android setup** | Open `pulse-android`, set Gradle JDK 17, sync, set `BASE_URL` in `ApiClient.kt` (`10.0.2.2` for emulator, PC Wi-Fi IP for a phone), run |
| **Test account** | Seed phone `+910000000001`, OTP shown on screen in development |
| **API summary** | The endpoint table from section 1 |
| **Assumptions and limitations** | Audio is simulated, top-up is mock, OTP is shown in dev mode, billing is server-side |
| **Troubleshooting** | Gradle JDK must be 17, `android.useAndroidX=true`, phone and PC on the same Wi-Fi, firewall port 3000 |

Tips:
- Write commands in code blocks so they can be copied.
- Never put real keys, tokens or passwords in the README.
- Keep it short; a reviewer should be able to run the app within five minutes.