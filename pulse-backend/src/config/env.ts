import dotenv from 'dotenv';
import path from 'node:path';
dotenv.config();

export const config = {
  port: Number(process.env.PORT ?? 3000),
  nodeEnv: process.env.NODE_ENV ?? 'development',
  jwtSecret: process.env.JWT_SECRET ?? 'local-development-secret-change-me',
  databasePath: path.resolve(process.cwd(), process.env.DATABASE_PATH ?? './data/pulse.db'),
  otpExpirySeconds: Number(process.env.OTP_EXPIRY_SECONDS ?? 300)
};
