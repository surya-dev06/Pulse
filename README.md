# PULSE – Mock Paid Audio Call App

A compact assignment implementation with a native Android app and one TypeScript backend.

## Chosen track
**Accepted native Android:** Kotlin + Jetpack Compose. Backend: Node.js + TypeScript + Express. Database: SQLite (`pulse.db`).

## Folder layout
- `pulse-backend/` – REST API, database schema, seed script, automated billing tests and Postman collection.
- `pulse/` – Android Studio project.

## 1. Start backend in VS Code (Windows)
1. Install Node.js 20 LTS or newer and VS Code.
2. Open the `Pulse` folder in VS Code.
3. Open Terminal → New Terminal.
4. Run:

```powershell
cd pulse-backend
npm install
Copy-Item .env.example .env
npm run db:seed
npm run dev
```

The server should print `Pulse API listening on http://localhost:3000`. Open `http://localhost:3000/health` to check it. The database is created automatically at `pulse-backend/data/pulse.db`; schema is applied when the server starts. The seed script creates the caller and Asha. Initial wallet is ₹0.

### Database configuration
Edit `pulse-backend/.env`:

```env
PORT=3000
NODE_ENV=development
JWT_SECRET=replace-with-a-long-random-secret
DATABASE_PATH=./data/pulse.db
OTP_EXPIRY_SECONDS=300
```
`jWT_SECRET` Getting command run in terminal :
1. $secret = [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 }))^C
2. (Get-Content .env) -replace '^JWT_SECRET=.*$', "JWT_SECRET=$secret" | Set-Content .env^C

`DATABASE_PATH` is relative to the backend working directory. Do not commit `.env` or the `.db` file. SQLite tables: `user_details`, `wallet_details`, `listener_details`, `call_details`, `otp_codes`, and `wallet_transactions`.

## 2. Run backend tests
Open a second VS Code terminal:

```powershell
cd pulse-backend
npm test
npm run build
```

Two mandatory tests are included: duplicate heartbeat in the same started minute charges once; a call auto-ends at zero without an extra debit. Tests use a temporary database, not your development `pulse.db`.

## 3. Test API with Postman
Import `pulse-backend/postman/Pulse.postman_collection.json` into Postman. Set collection variable `baseUrl` to `http://localhost:3000`. Run requests in this order:
1. Health
2. Request OTP – use `+910000000001`. Development response includes `dev_otp`; collection saves it to `{{otp}}`.
3. Verify OTP – collection saves the returned JWT to `{{token}}`.
4. Get wallet – should return ₹0.
5. Top up – request body defaults to ₹5.
6. Get wallet again – should return ₹5.
7. Get listeners – returns Asha.
8. Start call – collection saves `call_id`.
9. Heartbeat – repeat to observe idempotent billing. To test minute boundaries quickly, use a call lasting at least 61 seconds or wait for the next started minute.
10. End call.

All protected requests use `Authorization: Bearer {{token}}`. You can also copy the token from Verify OTP and manually set `Authorization` to `Bearer <token>`.

### API endpoints
- `POST /api/auth/otp/request` – `{ "phone": "+910000000001" }`; for new registration include `name`, `email`, optional `profile_photo` URL.
- `POST /api/auth/otp/verify` – `{ "phone": "+910000000001", "code": "123456" }`.
- `GET /api/profile`
- `GET /api/wallet`
- `POST /api/wallet/topups` – `{ "amount": 5 }`.
- `GET /api/listeners`
- `POST /api/calls` – `{ "listener_id": "LIS001" }`.
- `POST /api/calls/:id/heartbeat`
- `POST /api/calls/:id/end`
- `GET /api/calls/active`
- `GET /api/calls/history`

## 4. Open Android project in Android Studio
1. Install Android Studio and its recommended Android SDK.
2. Open the `pulse` folder (not the root repository) in Android Studio.
3. Allow Gradle sync to finish.
4. Start an Android emulator, or connect a physical Android phone with USB debugging enabled.
5. Ensure backend is running.
6. In `app/src/main/java/com/pulse/app/core/network/ApiClient.kt`, set `BASE_URL`:
   - Android emulator: `http://10.0.2.2:3000/api/`
   - Physical phone: `http://YOUR_PC_WIFI_IPV4:3000/api/` (phone and PC must be on same Wi-Fi).
7. Run the `app` configuration.

The manifest permits cleartext HTTP for local development only. Use HTTPS and disable cleartext for a deployed app. The app uses DataStore for session data and an in-memory token cache for the OkHttp interceptor. The calling screen polls the backend every ~15 seconds. The displayed timer interpolates from the last server elapsed-time response; only the server bills.

## 5. Demo flow
1. Login with `+910000000001`.
2. Enter the OTP returned by the backend (the Android dev build also displays it).
3. On Home, wallet should initially show ₹0.
4. Open menu → Add amount to wallet → enter 5 → Add More.
5. Select Asha → Call.
6. Keep the call running. The server charges ₹1 per started minute; heartbeat updates arrive about every 15 seconds.
7. Press End Call, or test automatic ending with a ₹1 balance.

## Billing decision
The call start endpoint does not debit. The first heartbeat/finalization charges the first started minute. The server computes `ceil(elapsed_seconds / 60)` (minimum one minute once the first heartbeat/finalization occurs) and subtracts already persisted `billed_minutes`. A 61-second call is ₹2. Money is integer paise. Billing and wallet changes are committed together in a SQLite transaction. If the wallet cannot pay the next minute, the call is ended and the balance never goes negative.

## Important limitations
- OTP is mock-only; no SMS is sent. `dev_otp` is returned only with `NODE_ENV=development`.
- Top-up is a mock credit, not a real payment.
- Audio is simulated; no WebRTC, media SDK or audio vendor is used.
- Registration accepts an optional profile photo URL; a production app should implement secure multipart upload.
- Use HTTPS, secure OTP delivery, rate limiting and stronger operational controls before any real deployment.

## GitHub
From the root `Pulse` folder:

```powershell
git init
git add .
git commit -m "Initial Pulse app"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/Pulse.git
git push -u origin main
```

Do not commit `.env`, database files, `node_modules`, Gradle caches, build outputs or signing keys.
