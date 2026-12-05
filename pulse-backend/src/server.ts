import { app } from './app';
import { config } from './config/env';
import './database/db';
const server = app.listen(config.port, '0.0.0.0', () => console.log(`Pulse API listening on http://localhost:${config.port}`));
process.on('SIGINT', () => server.close(() => process.exit(0)));
process.on('SIGTERM', () => server.close(() => process.exit(0)));
