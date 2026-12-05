import { db } from './db';

const seed = db.transaction(() => {
  db.prepare(`INSERT OR IGNORE INTO user_details(user_id,name,phone,email,is_verified)
    VALUES(?,?,?,?,1)`).run('USR001', 'Test Caller', '+910000000001', 'caller@pulse.test');
  db.prepare(`INSERT OR IGNORE INTO wallet_details(user_id,balance_paise) VALUES(?,0)`).run('USR001');
  db.prepare(`INSERT OR IGNORE INTO listener_details(listener_id,name,profile_photo,rate_per_minute_paise,status)
    VALUES(?,?,?,?,?)`).run('LIS001', 'Asha', 'https://i.pravatar.cc/300?img=47', 100, 'active');
});
seed();
console.log('Seed complete: caller +910000000001 (₹0), listener Asha (LIS001).');
db.close();
