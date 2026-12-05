import express from 'express';
import cors from 'cors';
import path from 'node:path';
import { authRouter } from './modules/auth/auth.routes';
import { walletRouter } from './modules/wallet/wallet.routes';
import { listenerRouter } from './modules/listeners/listener.routes';
import { callRouter } from './modules/calls/call.routes';
import { requireAuth } from './middleware/auth.middleware';
import { db } from './database/db';
import { errorHandler } from './middleware/error.middleware';

export const app = express();
app.use(cors());
app.use(express.json({ limit: '1mb' }));
app.use('/uploads', express.static(path.resolve(process.cwd(), 'uploads')));
app.get('/health', (_req, res) => res.json({ success: true, service: 'Pulse API', timestamp: new Date().toISOString() }));
app.use('/api/auth', authRouter);
app.use('/api/profile', requireAuth, (req, res) => {
  const user = db.prepare('SELECT user_id,name,phone,email,profile_photo FROM user_details WHERE user_id=?').get(req.userId);
  if (!user) return res.status(404).json({ success: false, message: 'User not found' });
  res.json({ success: true, user });
});
app.use('/api/wallet', requireAuth, walletRouter);
app.use('/api/listeners', requireAuth, listenerRouter);
app.use('/api/calls', requireAuth, callRouter);
app.use((_req, res) => res.status(404).json({ success: false, message: 'Endpoint not found' }));
app.use(errorHandler);
