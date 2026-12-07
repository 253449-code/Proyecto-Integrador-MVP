const crypto = require("crypto");
const bcrypt = require("bcryptjs");
const jwt = require("jsonwebtoken");
const { pool } = require("../config/database");
const { env } = require("../config/env");
const { isNonEmptyString, isValidEmail, isValidRole } = require("../utils/validators");

function signToken(user) {
  return jwt.sign(
    {
      sub: user.id,
      email: user.email,
      fullName: user.full_name,
      role: user.role
    },
    env.jwtSecret,
    { expiresIn: env.jwtExpiresIn }
  );
}

function serializeUser(row) {
  return {
    id: row.id,
    fullName: row.full_name,
    email: row.email,
    role: row.role
  };
}

async function register(req, res, next) {
  try {
    const { fullName, email, password, role } = req.body || {};

    if (!isNonEmptyString(fullName)) {
      return res.status(400).json({
        message: "El nombre completo es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isValidEmail(email)) {
      return res.status(400).json({
        message: "Ingresa un correo electronico valido",
        error: "VALIDATION_ERROR"
      });
    }

    if (typeof password !== "string" || password.length < 6) {
      return res.status(400).json({
        message: "La contrasena debe tener al menos 6 caracteres",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isValidRole(role)) {
      return res.status(400).json({
        message: "El rol debe ser PRESTAMISTA o PRESTATARIO",
        error: "VALIDATION_ERROR"
      });
    }

    const normalizedEmail = email.trim().toLowerCase();
    const normalizedRole = role.trim().toUpperCase();
    const normalizedName = fullName.trim();

    const existing = await pool.query(
      "SELECT id FROM users WHERE LOWER(email) = $1",
      [normalizedEmail]
    );

    if (existing.rows.length > 0) {
      return res.status(409).json({
        message: "Ya existe una cuenta registrada con este correo",
        error: "EMAIL_ALREADY_EXISTS"
      });
    }

    const passwordHash = await bcrypt.hash(password, 10);
    const userId = crypto.randomUUID();

    const inserted = await pool.query(
      `INSERT INTO users (id, full_name, email, password_hash, role)
       VALUES ($1, $2, $3, $4, $5)
       RETURNING id, full_name, email, role, created_at`,
      [userId, normalizedName, normalizedEmail, passwordHash, normalizedRole]
    );

    const userRow = inserted.rows[0];

    await pool.query(
      "UPDATE loans SET borrower_id = $1 WHERE borrower_id IS NULL AND LOWER(borrower_email) = $2",
      [userRow.id, normalizedEmail]
    );

    const token = signToken(userRow);

    return res.status(201).json({
      token,
      user: serializeUser(userRow)
    });
  } catch (error) {
    return next(error);
  }
}

async function login(req, res, next) {
  try {
    const { email, password } = req.body || {};

    if (!isValidEmail(email) || typeof password !== "string" || password.length === 0) {
      return res.status(400).json({
        message: "Correo y contrasena validos son obligatorios",
        error: "VALIDATION_ERROR"
      });
    }

    const normalizedEmail = email.trim().toLowerCase();
    const result = await pool.query(
      "SELECT id, full_name, email, password_hash, role FROM users WHERE LOWER(email) = $1",
      [normalizedEmail]
    );

    if (result.rows.length === 0) {
      return res.status(401).json({
        message: "Credenciales incorrectas",
        error: "INVALID_CREDENTIALS"
      });
    }

    const userRow = result.rows[0];
    const passwordMatches = await bcrypt.compare(password, userRow.password_hash);

    if (!passwordMatches) {
      return res.status(401).json({
        message: "Credenciales incorrectas",
        error: "INVALID_CREDENTIALS"
      });
    }

    const token = signToken(userRow);

    return res.status(200).json({
      token,
      user: serializeUser(userRow)
    });
  } catch (error) {
    return next(error);
  }
}

async function getMe(req, res, next) {
  try {
    const result = await pool.query(
      "SELECT id, full_name, email, role, created_at FROM users WHERE id = $1",
      [req.user.id]
    );

    if (result.rows.length === 0) {
      return res.status(404).json({
        message: "Usuario no encontrado",
        error: "NOT_FOUND"
      });
    }

    const row = result.rows[0];
    return res.status(200).json({
      user: {
        id: row.id,
        fullName: row.full_name,
        email: row.email,
        role: row.role,
        createdAtMillis: new Date(row.created_at).getTime()
      }
    });
  } catch (error) {
    return next(error);
  }
}

async function logout(req, res, next) {
  try {
    const token = req.body && req.body.token;
    if (isNonEmptyString(token)) {
      await pool.query(
        "DELETE FROM devices WHERE user_id = $1 AND fcm_token = $2",
        [req.user.id, token.trim()]
      );
    }
    return res.status(200).json({
      message: "Sesion cerrada correctamente"
    });
  } catch (error) {
    return next(error);
  }
}

module.exports = {
  register,
  login,
  getMe,
  logout
};
