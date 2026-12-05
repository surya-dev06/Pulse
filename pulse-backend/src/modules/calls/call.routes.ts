import { Router } from 'express';
import { z } from 'zod';
import { db } from '../../database/db';
import { endCall, processBilling, startCall } from './call.service';
export const callRouter = Router();
function fail(res: any, error: any) { return res.status(error.status ?? 500).json({ success: false, message: error.message ?? 'Call operation failed' }); }
callRouter.post('/', (req, res) => {
  const parsed = z.object({ listener_id: z.string().min(1) }).safeParse(req.body);
  if (!parsed.success) return res.status(400).json({ success: false, message: 'listener_id is required' });
  try { res.status(201).json({ success: true, call: startCall(req.userId!, parsed.data.listener_id) }); }
  catch (e) { fail(res, e); }
});
callRouter.post('/:id/heartbeat', (req, res) => {
  try { const result = processBilling(req.params.id, req.userId!); res.json({ success: true, call: result.call }); }
  catch (e) { fail(res, e); }
});
callRouter.post('/:id/end', (req, res) => {
  try { res.json({ success: true, call: endCall(req.params.id, req.userId!) }); }
  catch (e) { fail(res, e); }
});
callRouter.get('/active', (req, res) => {
  const row = db.prepare(`SELECT call_id FROM call_details WHERE user_id=? AND status='connected' ORDER BY started_at_ms DESC LIMIT 1`).get(req.userId!) as any;
  if (!row) return res.json({ success: true, call: null });
  try { const result = processBilling(row.call_id, req.userId!); res.json({ success: true, call: result.call }); }
  catch (e) { fail(res, e); }
});
callRouter.get('/history', (req, res) => {
  const rows = db.prepare(`SELECT c.*,l.name AS listener_name FROM call_details c JOIN listener_details l ON l.listener_id=c.listener_id WHERE c.user_id=? ORDER BY c.started_at_ms DESC LIMIT 50`).all(req.userId!);
  res.json({ success: true, calls: rows });
});
