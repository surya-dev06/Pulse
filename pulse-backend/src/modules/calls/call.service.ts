import { db } from '../../database/db';
import { newId } from '../utils/ids';

type CallRow = { call_id: string; user_id: string; listener_id: string; started_at_ms: number; ended_at_ms: number | null; billed_minutes: number; total_charge_paise: number; status: string; end_reason: string | null };

function publicCall(row: CallRow, balance: number) {
  const end = row.ended_at_ms ?? Date.now();
  return {
    call_id: row.call_id, listener_id: row.listener_id, status: row.status,
    reason: row.end_reason,
    elapsed_seconds: Math.max(0, Math.floor((end - row.started_at_ms) / 1000)),
    billed_minutes: row.billed_minutes,
    total_charge: row.total_charge_paise / 100,
    remaining_balance: balance / 100
  };
}

/** All charge decisions happen here, inside one SQLite transaction. */
export function processBilling(callId: string, userId: string, now = Date.now()) {
  return db.transaction(() => {
    const call = db.prepare('SELECT * FROM call_details WHERE call_id=? AND user_id=?').get(callId, userId) as CallRow | undefined;
    if (!call) throw Object.assign(new Error('Call not found'), { status: 404 });
    let wallet = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get(userId) as { balance_paise: number };
    if (call.status !== 'connected') return { call: publicCall(call, wallet.balance_paise), balance_paise: wallet.balance_paise };

    const elapsed = Math.max(0, Math.floor((now - call.started_at_ms) / 1000));
    const requiredMinutes = Math.max(1, Math.ceil(elapsed / 60));
    const additionalMinutes = Math.max(0, requiredMinutes - call.billed_minutes);
    const listener = db.prepare('SELECT rate_per_minute_paise FROM listener_details WHERE listener_id=?').get(call.listener_id) as { rate_per_minute_paise: number };
    const affordableMinutes = Math.floor(wallet.balance_paise / listener.rate_per_minute_paise);
    const minutesToCharge = Math.min(additionalMinutes, affordableMinutes);

    if (minutesToCharge > 0) {
      const charge = minutesToCharge * listener.rate_per_minute_paise;
      // Conditional update prevents negative balance even if another request races.
      const update = db.prepare(`UPDATE wallet_details SET balance_paise=balance_paise-?,updated_at=CURRENT_TIMESTAMP WHERE user_id=? AND balance_paise>=?`).run(charge, userId, charge);
      if (update.changes !== 1) throw new Error('Wallet changed during billing; retry heartbeat');
      db.prepare(`UPDATE call_details SET billed_minutes=billed_minutes+?,total_charge_paise=total_charge_paise+?,elapsed_seconds=? WHERE call_id=?`)
        .run(minutesToCharge, charge, elapsed, callId);
      db.prepare(`INSERT INTO wallet_transactions(user_id,call_id,type,amount_paise,description) VALUES(?,?,'debit',?,?)`)
        .run(userId, callId, charge, `Call billing: ${minutesToCharge} started minute(s)`);
      wallet = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get(userId) as { balance_paise: number };
    } else {
      db.prepare('UPDATE call_details SET elapsed_seconds=? WHERE call_id=?').run(elapsed, callId);
    }

    const cannotPayAll = minutesToCharge < additionalMinutes;
    const zeroBalance = wallet.balance_paise <= 0;
    if (cannotPayAll || zeroBalance) {
      db.prepare(`UPDATE call_details SET status='ended',ended_at_ms=?,elapsed_seconds=?,end_reason='insufficient_balance' WHERE call_id=? AND status='connected'`).run(now, elapsed, callId);
    }
    const fresh = db.prepare('SELECT * FROM call_details WHERE call_id=?').get(callId) as CallRow;
    return { call: publicCall(fresh, wallet.balance_paise), balance_paise: wallet.balance_paise };
  })();
}

export function startCall(userId: string, listenerId: string) {
  return db.transaction(() => {
    const listener = db.prepare(`SELECT * FROM listener_details WHERE listener_id=? AND status='active'`).get(listenerId) as any;
    if (!listener) throw Object.assign(new Error('Listener not found or unavailable'), { status: 404 });
    const active = db.prepare(`SELECT call_id FROM call_details WHERE user_id=? AND status='connected'`).get(userId);
    if (active) throw Object.assign(new Error('You already have an active call'), { status: 409 });
    const wallet = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get(userId) as any;
    if (!wallet || wallet.balance_paise < listener.rate_per_minute_paise) throw Object.assign(new Error('Please top up at least ₹1 before calling'), { status: 400 });
    const id = newId('CALL');
    const now = Date.now();
    db.prepare(`INSERT INTO call_details(call_id,user_id,listener_id,started_at_ms,status) VALUES(?,?,?,?,'connected')`).run(id, userId, listenerId, now);
    return { call_id: id, listener_id: listener.listener_id, listener_name: listener.name, status: 'connected', elapsed_seconds: 0, balance: wallet.balance_paise / 100 };
  })();
}

export function endCall(callId: string, userId: string) {
  const result = processBilling(callId, userId);
  if (result.call.status === 'connected') {
    db.prepare(`UPDATE call_details SET status='ended',ended_at_ms=?,end_reason='user_ended' WHERE call_id=? AND user_id=? AND status='connected'`).run(Date.now(), callId, userId);
  }
  const row = db.prepare('SELECT * FROM call_details WHERE call_id=? AND user_id=?').get(callId, userId) as CallRow;
  const wallet = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get(userId) as any;
  return { ...publicCall(row, wallet.balance_paise), reason: row.end_reason ?? 'user_ended' };
}
