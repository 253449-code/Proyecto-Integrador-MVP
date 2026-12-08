const { Pool } = require("pg");
const { env } = require("./env");

const shouldUseSsl =
  env.databaseSsl ||
  env.databaseUrl.includes("sslmode=require") ||
  env.nodeEnv === "production";

const pool = new Pool({
  connectionString: env.databaseUrl,
  ssl: shouldUseSsl ? { rejectUnauthorized: false } : false,
  connectionTimeoutMillis: 15000,
  idleTimeoutMillis: 30000
});

pool.on("error", (err) => {
  console.error("Error inesperado en el pool de PostgreSQL:", err.message);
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
      lender_rating INTEGER CHECK (lender_rating BETWEEN 1 AND 5),
      borrower_rating INTEGER CHECK (borrower_rating BETWEEN 1 AND 5),
      catalog_item_id TEXT,
      notes TEXT NOT NULL DEFAULT '',
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    ALTER TABLE loans
    ADD COLUMN IF NOT EXISTS lender_rating INTEGER CHECK (lender_rating BETWEEN 1 AND 5);
  `);

  await pool.query(`
    ALTER TABLE loans
    ADD COLUMN IF NOT EXISTS borrower_rating INTEGER CHECK (borrower_rating BETWEEN 1 AND 5);
  `);

  await pool.query(`
    ALTER TABLE loans
    ADD COLUMN IF NOT EXISTS catalog_item_id TEXT;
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
      status TEXT NOT NULL DEFAULT 'ENVIADO',
      response TEXT,
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    ALTER TABLE contact_messages
    ADD COLUMN IF NOT EXISTS status TEXT NOT NULL DEFAULT 'ENVIADO';
  `);

  await pool.query(`
    ALTER TABLE contact_messages
    ADD COLUMN IF NOT EXISTS response TEXT;
  `);

  await pool.query(`
    CREATE TABLE IF NOT EXISTS catalog_items (
      id TEXT PRIMARY KEY,
      title TEXT NOT NULL,
      category TEXT NOT NULL DEFAULT 'General',
      condition TEXT NOT NULL DEFAULT 'Buen estado',
      specifications TEXT NOT NULL,
      owner_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      owner_name TEXT NOT NULL,
      owner_email TEXT NOT NULL,
      photo_uri TEXT,
      location_label TEXT,
      latitude DOUBLE PRECISION,
      longitude DOUBLE PRECISION,
      availability TEXT NOT NULL DEFAULT 'AVAILABLE' CHECK (availability IN ('AVAILABLE', 'REQUESTED', 'ON_LOAN')),
      requested_by_id TEXT REFERENCES users(id) ON DELETE SET NULL,
      requested_by_email TEXT,
      reception_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (reception_status IN ('PENDING', 'CONFIRMED')),
      created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
    );
  `);

  await pool.query(`
    CREATE TABLE IF NOT EXISTS uploaded_files (
      filename TEXT PRIMARY KEY,
      mimetype TEXT NOT NULL,
      size_bytes INTEGER NOT NULL,
      data BYTEA NOT NULL,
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

  await pool.query(`
    CREATE INDEX IF NOT EXISTS idx_catalog_owner_id ON catalog_items(owner_id);
  `);

  await pool.query(`
    CREATE INDEX IF NOT EXISTS idx_catalog_availability ON catalog_items(availability);
  `);
}

module.exports = {
  pool,
  initDatabase
};
