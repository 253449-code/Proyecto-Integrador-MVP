const crypto = require("crypto");
const { pool } = require("../config/database");
const { isNonEmptyString } = require("../utils/validators");

async function registerDevice(req, res, next) {
  try {
    const { token, platform } = req.body || {};

    if (!isNonEmptyString(token)) {
      return res.status(400).json({
        message: "El token FCM del dispositivo es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    const cleanToken = token.trim();
    const cleanPlatform = isNonEmptyString(platform) ? platform.trim().toLowerCase() : "android";
    const id = crypto.randomUUID();

    const result = await pool.query(
      `INSERT INTO devices (id, user_id, fcm_token, platform, updated_at)
       VALUES ($1, $2, $3, $4, NOW())
       ON CONFLICT (fcm_token)
       DO UPDATE SET user_id = EXCLUDED.user_id, platform = EXCLUDED.platform, updated_at = NOW()
       RETURNING id, user_id, fcm_token, platform, updated_at`,
      [id, req.user.id, cleanToken, cleanPlatform]
    );

    const row = result.rows[0];
    return res.status(201).json({
      message: "Dispositivo registrado correctamente",
      device: {
        id: row.id,
        userId: row.user_id,
        token: row.fcm_token,
        platform: row.platform,
        updatedAtMillis: new Date(row.updated_at).getTime()
      }
    });
  } catch (error) {
    return next(error);
  }
}

async function unregisterDevice(req, res, next) {
  try {
    const tokenParam = req.params.token;
    const tokenBody = req.body && req.body.token;
    const targetToken = tokenParam || tokenBody;

    if (isNonEmptyString(targetToken)) {
      await pool.query(
        "DELETE FROM devices WHERE user_id = $1 AND fcm_token = $2",
        [req.user.id, targetToken.trim()]
      );
    } else {
      await pool.query(
        "DELETE FROM devices WHERE user_id = $1",
        [req.user.id]
      );
    }

    return res.status(200).json({
      message: "Dispositivo desasociado correctamente"
    });
  } catch (error) {
    return next(error);
  }
}

module.exports = {
  registerDevice,
  unregisterDevice
};
