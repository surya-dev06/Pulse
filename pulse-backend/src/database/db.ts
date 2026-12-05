import Database from 'better-sqlite3';
import fs from 'node:fs';
import path from 'node:path';
import { config } from '../config/env';

fs.mkdirSync(path.dirname(config.databasePath), { recursive: true });
export const db = new Database(config.databasePath);
db.pragma('foreign_keys = ON');
db.pragma('journal_mode = WAL');
const localSchema = path.join(__dirname, 'schema.sql');
const schemaPath = fs.existsSync(localSchema) ? localSchema : path.resolve(process.cwd(), 'src/database/schema.sql');
const schema = fs.readFileSync(schemaPath, 'utf8');
db.exec(schema);
