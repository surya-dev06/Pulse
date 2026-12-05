PRAGMA foreign_keys = ON;
CREATE TABLE IF NOT EXISTS user_details (
  user_id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  phone TEXT NOT NULL UNIQUE,
  email TEXT UNIQUE,
  profile_photo TEXT,
  is_verified INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS wallet_details (
  wallet_id INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id TEXT NOT NULL UNIQUE REFERENCES user_details(user_id),
  balance_paise INTEGER NOT NULL DEFAULT 0 CHECK(balance_paise >= 0),
  updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS listener_details (
  listener_id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  profile_photo TEXT,
  rate_per_minute_paise INTEGER NOT NULL DEFAULT 100 CHECK(rate_per_minute_paise > 0),
  status TEXT NOT NULL DEFAULT 'active'
);
CREATE TABLE IF NOT EXISTS call_details (
  call_id TEXT PRIMARY KEY,
  user_id TEXT NOT NULL REFERENCES user_details(user_id),
  listener_id TEXT NOT NULL REFERENCES listener_details(listener_id),
  started_at_ms INTEGER NOT NULL,
  ended_at_ms INTEGER,
  elapsed_seconds INTEGER NOT NULL DEFAULT 0,
  billed_minutes INTEGER NOT NULL DEFAULT 0,
  total_charge_paise INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'connected',
  end_reason TEXT
);
CREATE UNIQUE INDEX IF NOT EXISTS one_active_call_per_user
ON call_details(user_id) WHERE status = 'connected';
CREATE TABLE IF NOT EXISTS otp_codes (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  phone TEXT NOT NULL,
  code_hash TEXT NOT NULL,
  expires_at_ms INTEGER NOT NULL,
  used INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS wallet_transactions (
  transaction_id INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id TEXT NOT NULL REFERENCES user_details(user_id),
  call_id TEXT,
  type TEXT NOT NULL CHECK(type IN ('credit','debit')),
  amount_paise INTEGER NOT NULL CHECK(amount_paise > 0),
  description TEXT NOT NULL,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
