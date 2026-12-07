const crypto = require("crypto");
const { pool } = require("../config/database");
const { isNonEmptyString } = require("../utils/validators");
const { sendSupportTicketCopy } = require("../services/mailService");

async function createContactMessage(req, res, next) {
  try {
    const { subject, message } = req.body || {};

    if (!isNonEmptyString(subject)) {
      return res.status(400).json({
        message: "El asunto es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isNonEmptyString(message) || message.trim().length < 10) {
      return res.status(400).json({
        message: "El mensaje debe tener al menos 10 caracteres",
        error: "VALIDATION_ERROR"
      });
    }

    const ticketId = crypto.randomUUID();
    const result = await pool.query(
      `INSERT INTO contact_messages (id, user_id, subject, message, status)
       VALUES ($1, $2, $3, $4, 'ENVIADO')
       RETURNING id, user_id, subject, message, status, response, created_at`,
      [ticketId, req.user.id, subject.trim(), message.trim()]
    );

    const row = result.rows[0];
    const ticket = {
      id: row.id,
      userId: row.user_id,
      subject: row.subject,
      message: row.message,
      status: row.status || "ENVIADO",
      response: row.response || null,
      createdAtMillis: new Date(row.created_at).getTime()
    };

    await sendSupportTicketCopy({ ticket, user: req.user });

    return res.status(201).json({
      message: "Mensaje enviado correctamente a soporte",
      ticket
    });
  } catch (error) {
    return next(error);
  }
}

async function getMyContactMessages(req, res, next) {
  try {
    const result = await pool.query(
      `SELECT id, user_id, subject, message, status, response, created_at
       FROM contact_messages
       WHERE user_id = $1
       ORDER BY created_at DESC`,
      [req.user.id]
    );

    const tickets = result.rows.map((row) => ({
      id: row.id,
      userId: row.user_id,
      subject: row.subject,
      message: row.message,
      status: row.status || "ENVIADO",
      response: row.response || null,
      createdAtMillis: new Date(row.created_at).getTime()
    }));

    return res.status(200).json({ tickets });
  } catch (error) {
    return next(error);
  }
}

module.exports = {
  createContactMessage,
  getMyContactMessages
};
