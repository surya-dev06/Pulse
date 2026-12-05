import test, { before, after } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';

const tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'pulse-test-'));
process.env.DATABASE_PATH = path.join(tempDir, 'pulse-test.db');
process.env.JWT_SECRET = 'test-secret';

let db: any;
let startCall: typeof import('../src/modules/calls/call.service').startCall;
let processBilling: typeof import('../src/modules/calls/call.service').processBilling;

before(async () => {
  const database = await import('../src/database/db');
  db = database.db as any;
  const service = await import('../src/modules/calls/call.service');
  startCall = service.startCall;
  processBilling = service.processBilling;
  db.prepare(`INSERT INTO user_details(user_id,name,phone,email,is_verified) VALUES('USRTEST','Test','+910000000099','test@pulse.test',1)`).run();
  db.prepare(`INSERT INTO wallet_details(user_id,balance_paise) VALUES('USRTEST',500)`).run();
  db.prepare(`INSERT INTO listener_details(listener_id,name,rate_per_minute_paise,status) VALUES('LISTEST','Asha',100,'active')`).run();
});

after(() => {
  try { (db as any).close(); } catch {}
  fs.rmSync(tempDir, { recursive: true, force: true });
});

test('two heartbeats in the same started minute charge only once', () => {
  const call = startCall('USRTEST', 'LISTEST');
  const now = Date.now();
  db.prepare('UPDATE call_details SET started_at_ms=? WHERE call_id=?').run(now - 20_000, call.call_id);
  const first = processBilling(call.call_id, 'USRTEST', now);
  const second = processBilling(call.call_id, 'USRTEST', now + 1_000);
  const wallet = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get('USRTEST') as any;
  assert.equal(first.call.billed_minutes, 1);
  assert.equal(second.call.billed_minutes, 1);
  assert.equal(wallet.balance_paise, 400);
  assert.equal(second.call.total_charge, 1);
  // End this test's call before starting the next one.
  db.prepare(`UPDATE call_details SET status='ended',ended_at_ms=? WHERE call_id=?`).run(now + 2_000, call.call_id);
});

test('call auto-ends at zero balance without an additional debit', () => {
  db.prepare('UPDATE wallet_details SET balance_paise=100 WHERE user_id=?').run('USRTEST');
  const call = startCall('USRTEST', 'LISTEST');
  const now = Date.now();
  db.prepare('UPDATE call_details SET started_at_ms=? WHERE call_id=?').run(now - 15_000, call.call_id);
  const first = processBilling(call.call_id, 'USRTEST', now);
  const second = processBilling(call.call_id, 'USRTEST', now + 1_000);
  const wallet = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get('USRTEST') as any;
  assert.equal(first.call.status, 'ended');
  assert.equal(first.call.reason, 'insufficient_balance');
  assert.equal(second.call.status, 'ended');
  assert.equal(wallet.balance_paise, 0);
  assert.equal(second.call.total_charge, 1);
});
