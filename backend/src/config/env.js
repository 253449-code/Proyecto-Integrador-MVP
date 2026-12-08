const dotenv = require("dotenv");

dotenv.config();

const env = {
  port: Number(process.env.PORT) || 3000,
  nodeEnv: process.env.NODE_ENV || "development",
  databaseUrl: process.env.DATABASE_URL || "",
  databaseSsl: process.env.DATABASE_SSL === "true",
  jwtSecret: process.env.JWT_SECRET || "mis_prestamos_dev_secret_change_in_production",
  jwtExpiresIn: process.env.JWT_EXPIRES_IN || "7d",
  corsOrigin: process.env.CORS_ORIGIN || "*",
  appTimezone: process.env.APP_TIMEZONE || "America/Mexico_City",
  firebaseServiceAccountJson: process.env.FIREBASE_SERVICE_ACCOUNT_JSON || "",
  firebaseProjectId: process.env.FIREBASE_PROJECT_ID || "",
  firebaseClientEmail: process.env.FIREBASE_CLIENT_EMAIL || "",
  firebasePrivateKey: process.env.FIREBASE_PRIVATE_KEY || "",
  smtpHost: (process.env.SMTP_HOST || "").trim(),
  smtpPort: Number(process.env.SMTP_PORT) || 587,
  smtpSecure: process.env.SMTP_SECURE === "true",
  smtpUser: (process.env.SMTP_USER || "").trim(),
  smtpPass: process.env.SMTP_PASS || "",
  smtpFrom: (process.env.SMTP_FROM || "").trim(),
  supportNotifyEmail: (process.env.SUPPORT_NOTIFY_EMAIL || "253449@it2id.upchiapas.edu.mx").trim()
};

function validateRequiredEnv() {
  if (!env.databaseUrl) {
    throw new Error("DATABASE_URL no esta configurada en las variables de entorno");
  }
  if (env.nodeEnv === "production" && env.jwtSecret === "mis_prestamos_dev_secret_change_in_production") {
    throw new Error("JWT_SECRET debe configurarse con un valor seguro en produccion");
  }
}

module.exports = {
  env,
  validateRequiredEnv
};
