import jwt from 'jsonwebtoken';
import { config } from '../../config/env';
export function createToken(userId: string): string {
  return jwt.sign({ user_id: userId }, config.jwtSecret, { expiresIn: '7d' });
}
