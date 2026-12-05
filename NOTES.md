# Pulse – Design Notes

## Key decisions
- Chosen client track: native Android with Kotlin and Jetpack Compose.
- Backend: Node.js, TypeScript, Express and SQLite.
- SQLite stores money as integer paise, never floating-point rupees.
- OTP is mocked and only exposes the code in development mode.
- JWT bearer authentication is required for profile, wallet, listeners and calls.
- The server owns call start time, elapsed time, wallet balance and billing.
- A single transactional billing service is shared by heartbeat and end-call.
- A partial unique index prevents two active calls for one caller.
- Android stores the login session in DataStore and checks the server before restoring a call.
- Audio is mocked; no media vendor or WebRTC is included.

## Billing choice
No amount is held at call start. The first heartbeat or end-call finalization bills the first started minute. Each subsequent started minute costs ₹1. Heartbeat runs about every 15 seconds. The server compares required started minutes against the persisted billed-minute count, so duplicate heartbeats in the same minute do not charge twice.

## AI-assisted work and manual review
AI tools may assist with scaffolding and explanations. Before submitting, personally review and test the code and replace this paragraph with one real example of an AI-generated error you found and corrected by hand. A likely area to inspect is idempotent billing under repeated heartbeat requests; do not claim a fix unless you verified it yourself.

## Known limitations
- Mock OTP, no SMS provider.
- Mock wallet credits, no payment gateway.
- Optional profile photo is accepted as a URL, not uploaded as a file.
- Android UI is intentionally compact and prioritizes the required flow over visual polish.
