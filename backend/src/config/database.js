const { Pool } = require("pg");
const { env } = require("./env");

const shouldUseSsl =
  env.databaseSsl ||
  env.databaseUrl.includes("sslmode=require") ||
  env.nodeEnv === "production";

const pool = new Pool({
  connectionString: env.databaseUrl,
  ssl: shouldUseSsl ? { rejectUnauthorized: false } : false
});

async function initDatabase() {
  await pool.query(`
    CREATE TABLE IF NOT EXISTS users (
      id TEXT PRIMARY KEY,
      full_name TEXT NOT NULL,
      email TEXT NOT NULL UNIQUE,
      password_hash TEXT NOT NULL,
      role TEXT NOT NULL CHECK (role IN ('PRESTAMISTA', 'PRESTATARIO')),
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    CREATE TABLE IF NOT EXISTS devices (
      id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      fcm_token TEXT NOT NULL UNIQUE,
      platform TEXT NOT NULL DEFAULT 'android',
      updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    CREATE TABLE IF NOT EXISTS loans (
      id TEXT PRIMARY KEY,
      item_name TEXT NOT NULL,
      description TEXT NOT NULL DEFAULT '',
      lender_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      borrower_id TEXT REFERENCES users(id) ON DELETE SET NULL,
      borrower_name TEXT NOT NULL,
      borrower_email TEXT NOT NULL,
      loan_date DATE NOT NULL,
      promised_return_date DATE NOT NULL,
      actual_return_date DATE,
      photo_uri TEXT,
      latitude DOUBLE PRECISION,
      longitude DOUBLE PRECISION,
      return_latitude DOUBLE PRECISION,
      return_longitude DOUBLE PRECISION,
      notes TEXT NOT NULL DEFAULT '',
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    CREATE TABLE IF NOT EXISTS loan_extensions (
      id TEXT PRIMARY KEY,
      loan_id TEXT NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
      requester_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      requested_date DATE NOT NULL,
      reason TEXT NOT NULL,
      status TEXT NOT NULL DEFAULT 'PENDIENTE' CHECK (status IN ('PENDIENTE', 'APROBADA', 'RECHAZADA')),
      response_note TEXT,
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    CREATE TABLE IF NOT EXISTS contact_messages (
      id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      subject TEXT NOT NULL,
      message TEXT NOT NULL,
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    CREATE INDEX IF NOT EXISTS idx_loans_lender_id ON loans(lender_id);
  `);

  await pool.query(`
    CREATE INDEX IF NOT EXISTS idx_loans_borrower_email ON loans(LOWER(borrower_email));
  `);

  await pool.query(`
    CREATE INDEX IF NOT EXISTS idx_devices_user_id ON devices(user_id);
  `);
}

module.exports = {
  pool,
  initDatabase
};
