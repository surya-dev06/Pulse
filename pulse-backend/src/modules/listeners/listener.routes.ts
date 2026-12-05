import { Router } from 'express';
import { db } from '../../database/db';
export const listenerRouter = Router();
listenerRouter.get('/', (_req, res) => {
  const listeners = db.prepare(`SELECT listener_id,name,profile_photo,rate_per_minute_paise,status FROM listener_details WHERE status='active' ORDER BY name`).all() as any[];
  res.json({ success: true, listeners: listeners.map(x => ({ ...x, rate_per_minute: x.rate_per_minute_paise / 100 })) });
});
