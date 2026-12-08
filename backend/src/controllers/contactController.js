const crypto = require("crypto");
const { pool } = require("../config/database");
const { isNonEmptyString } = require("../utils/validators");
const { sendSupportTicketCopyWithTimeout } = require("../services/mailService");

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

    const emailCopy = await sendSupportTicketCopyWithTimeout({ ticket, user: req.user }, 4500);

    let responseMessage = "Mensaje enviado correctamente a soporte";
    if (emailCopy.sent) {
      responseMessage = `Mensaje enviado y copia enviada a ${emailCopy.recipient}`;
    } else if (emailCopy.reason === "smtp_not_configured") {
      responseMessage =
        "Ticket guardado en soporte. Falta configurar SMTP en el servidor para enviar copia por correo";
    } else if (emailCopy.reason === "smtp_timeout") {
      responseMessage =
        "Ticket guardado en soporte. El servidor SMTP tardo en responder; la copia se procesa en segundo plano";
    } else {
      responseMessage =
        "Ticket guardado en soporte, pero no se pudo enviar la copia por correo";
    }

    return res.status(201).json({
      message: responseMessage,
      ticket,
      emailCopy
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

async function deleteContactMessage(req, res, next) {
  try {
    const { id } = req.params;
    const existingResult = await pool.query(
      "SELECT id, user_id FROM contact_messages WHERE id = $1",
      [id]
    );

    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Mensaje de soporte no encontrado",
        error: "NOT_FOUND"
      });
    }

    if (existingResult.rows[0].user_id !== req.user.id) {
      return res.status(403).json({
        message: "No tienes permisos para eliminar este mensaje",
        error: "FORBIDDEN"
      });
    }

    await pool.query("DELETE FROM contact_messages WHERE id = $1 AND user_id = $2", [
      id,
      req.user.id
    ]);

    return res.status(200).json({
      message: "Mensaje eliminado correctamente"
    });
  } catch (error) {
    return next(error);
  }
}

module.exports = {
  createContactMessage,
  getMyContactMessages,
  deleteContactMessage
};
