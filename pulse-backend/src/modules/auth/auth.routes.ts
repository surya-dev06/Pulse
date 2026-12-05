import { Router } from 'express';
import { createHash, randomInt } from 'node:crypto';
import { z } from 'zod';
import { db } from '../../database/db';
import { config } from '../../config/env';
import { createToken } from '../utils/token';
import { newId } from '../utils/ids';

export const authRouter = Router();
const requestSchema = z.object({
  phone: z.string().regex(/^\+[1-9]\d{7,14}$/),
  name: z.string().trim().min(1).max(80).optional(),
  email: z.string().email().optional(),
  profile_photo: z.string().url().optional().nullable()
});
const verifySchema = z.object({ phone: z.string(), code: z.string().regex(/^\d{6}$/) });
const hash = (value: string) => createHash('sha256').update(value).digest('hex');

authRouter.post('/otp/request', (req, res) => {
  const parsed = requestSchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ success: false, message: 'Valid international phone number required', errors: parsed.error.flatten() });
  const { phone, name, email, profile_photo } = parsed.data;
  const existing = db.prepare('SELECT user_id FROM user_details WHERE phone = ?').get(phone) as { user_id: string } | undefined;
  if (!existing && (!name || !email)) return res.status(400).json({ success: false, message: 'Name and email are required for registration' });
  if (email) {
    const emailOwner = db.prepare('SELECT phone FROM user_details WHERE email = ?').get(email) as { phone: string } | undefined;
    if (emailOwner && emailOwner.phone !== phone) return res.status(409).json({ success: false, message: 'Email already registered' });
  }
  const code = String(randomInt(0, 1_000_000)).padStart(6, '0');
  db.prepare('UPDATE otp_codes SET used = 1 WHERE phone = ? AND used = 0').run(phone);
  db.prepare('INSERT INTO otp_codes(phone,code_hash,expires_at_ms) VALUES(?,?,?)').run(phone, hash(code), Date.now() + config.otpExpirySeconds * 1000);
  // Registration details are intentionally only committed after successful OTP verification.
  (globalThis as any).__pulsePendingRegistration ??= new Map();
  (globalThis as any).__pulsePendingRegistration.set(phone, { name, email, profile_photo });
  console.log(`[DEV OTP] ${phone}: ${code}`);
  res.json({ success: true, message: 'Mock OTP generated', expires_in: config.otpExpirySeconds, ...(config.nodeEnv === 'development' ? { dev_otp: code } : {}) });
});

authRouter.post('/otp/verify', (req, res) => {
  const parsed = verifySchema.safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ success: false, message: 'Phone and six-digit code are required' });
  const { phone, code } = parsed.data;
  const otp = db.prepare(`SELECT * FROM otp_codes WHERE phone=? AND used=0 ORDER BY id DESC LIMIT 1`).get(phone) as any;
  if (!otp || otp.expires_at_ms < Date.now() || otp.code_hash !== hash(code)) return res.status(400).json({ success: false, message: 'Invalid, expired or already used OTP' });
  const pending = (globalThis as any).__pulsePendingRegistration?.get(phone) ?? {};
  const user = db.transaction(() => {
    db.prepare('UPDATE otp_codes SET used=1 WHERE id=?').run(otp.id);
    let row = db.prepare('SELECT * FROM user_details WHERE phone=?').get(phone) as any;
    if (!row) {
      if (!pending.name || !pending.email) throw new Error('Registration details missing; request a new OTP with name and email');
      const userId = newId('USR');
      db.prepare(`INSERT INTO user_details(user_id,name,phone,email,profile_photo,is_verified) VALUES(?,?,?,?,?,1)`)
        .run(userId, pending.name, phone, pending.email, pending.profile_photo ?? null);
      db.prepare('INSERT INTO wallet_details(user_id,balance_paise) VALUES(?,0)').run(userId);
      row = db.prepare('SELECT * FROM user_details WHERE user_id=?').get(userId) as any;
    } else {
      db.prepare('UPDATE user_details SET is_verified=1 WHERE user_id=?').run(row.user_id);
      row = db.prepare('SELECT * FROM user_details WHERE user_id=?').get(row.user_id) as any;
    }
    return row;
  })();
  (globalThis as any).__pulsePendingRegistration?.delete(phone);
  res.json({ success: true, message: 'Login successful', token: createToken(user.user_id), user: { user_id: user.user_id, name: user.name, phone: user.phone, email: user.email, profile_photo: user.profile_photo } });
});
