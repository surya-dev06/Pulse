import { Router } from 'express';
import { z } from 'zod';
import { db } from '../../database/db';
export const walletRouter = Router();
walletRouter.get('/', (req, res) => {
  const row = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get(req.userId!) as { balance_paise: number } | undefined;
  if (!row) return res.status(404).json({ success: false, message: 'Wallet not found' });
  res.json({ success: true, balance: row.balance_paise / 100, balance_paise: row.balance_paise, currency: 'INR' });
});
walletRouter.post('/topups', (req, res) => {
  const parsed = z.object({ amount: z.number().finite().min(1).max(10000) }).safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ success: false, message: 'Amount must be between ₹1 and ₹10,000' });
  const paise = Math.round(parsed.data.amount * 100);
  const result = db.transaction(() => {
    const wallet = db.prepare('SELECT balance_paise FROM wallet_details WHERE user_id=?').get(req.userId!) as any;
    if (!wallet) throw new Error('Wallet not found');
    db.prepare(`UPDATE wallet_details SET balance_paise=balance_paise+?,updated_at=CURRENT_TIMESTAMP WHERE user_id=?`).run(paise, req.userId!);
    db.prepare(`INSERT INTO wallet_transactions(user_id,type,amount_paise,description) VALUES(?,'credit',?,'Mock wallet top-up')`).run(req.userId!, paise);
    return wallet.balance_paise + paise;
  })();
  res.json({ success: true, message: 'Mock wallet credited', balance: result / 100, balance_paise: result, currency: 'INR' });
});
