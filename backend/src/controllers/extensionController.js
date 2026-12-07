const crypto = require("crypto");
const { pool } = require("../config/database");
const { mapExtensionRow, mapLoanRow } = require("../services/loanMapper");
const { sendPushToUser } = require("../services/fcmService");
const {
  isNonEmptyString,
  isValidIsoDate,
  normalizeDateField
} = require("../utils/validators");

const BASE_EXTENSION_SELECT = `
  SELECT
    e.*,
    l.item_name,
    u.full_name AS requester_name
  FROM loan_extensions e
  INNER JOIN loans l ON l.id = e.loan_id
  INNER JOIN users u ON u.id = e.requester_id
`;

async function getExtensions(req, res, next) {
  try {
    let query;
    let params;

    if (req.user.role === "PRESTAMISTA") {
      query = `
        ${BASE_EXTENSION_SELECT}
        WHERE l.lender_id = $1
        ORDER BY e.created_at DESC
      `;
      params = [req.user.id];
    } else {
      query = `
        ${BASE_EXTENSION_SELECT}
        WHERE e.requester_id = $1
        ORDER BY e.created_at DESC
      `;
      params = [req.user.id];
    }

    const result = await pool.query(query, params);
    const extensions = result.rows.map(mapExtensionRow);

    return res.status(200).json({ extensions });
  } catch (error) {
    return next(error);
  }
}

async function requestExtension(req, res, next) {
  try {
    const { loanId, requestedDate, reason } = req.body || {};

    if (!isNonEmptyString(loanId)) {
      return res.status(400).json({
        message: "El identificador del prestamo es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isValidIsoDate(requestedDate)) {
      return res.status(400).json({
        message: "La nueva fecha solicitada debe tener formato YYYY-MM-DD",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isNonEmptyString(reason)) {
      return res.status(400).json({
        message: "El motivo de la prorroga es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    const loanResult = await pool.query("SELECT * FROM loans WHERE id = $1", [loanId.trim()]);
    if (loanResult.rows.length === 0) {
      return res.status(404).json({
        message: "Prestamo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const loan = loanResult.rows[0];
    const isAssignedBorrower =
      loan.borrower_id === req.user.id ||
      loan.borrower_email.toLowerCase() === req.user.email.toLowerCase();

    if (!isAssignedBorrower) {
      return res.status(403).json({
        message: "Solo el prestatario asignado puede solicitar una prorroga",
        error: "FORBIDDEN"
      });
    }

    if (loan.actual_return_date !== null) {
      return res.status(400).json({
        message: "No se puede solicitar prorroga para un prestamo ya devuelto",
        error: "LOAN_ALREADY_RETURNED"
      });
    }

    const currentPromisedDate = normalizeDateField(loan.promised_return_date);
    if (requestedDate.trim() <= currentPromisedDate) {
      return res.status(400).json({
        message: "La nueva fecha solicitada debe ser posterior a la fecha prometida actual",
        error: "INVALID_DATE_RANGE"
      });
    }

    const pendingCheck = await pool.query(
      "SELECT id FROM loan_extensions WHERE loan_id = $1 AND status = 'PENDIENTE'",
      [loan.id]
    );

    if (pendingCheck.rows.length > 0) {
      return res.status(409).json({
        message: "Ya existe una solicitud de prorroga pendiente para este prestamo",
        error: "PENDING_EXTENSION_EXISTS"
      });
    }

    if (!loan.borrower_id) {
      await pool.query("UPDATE loans SET borrower_id = $1 WHERE id = $2", [req.user.id, loan.id]);
    }

    const extensionId = crypto.randomUUID();
    await pool.query(
      `INSERT INTO loan_extensions (id, loan_id, requester_id, requested_date, reason, status)
       VALUES ($1, $2, $3, $4, $5, 'PENDIENTE')`,
      [extensionId, loan.id, req.user.id, requestedDate.trim(), reason.trim()]
    );

    const createdResult = await pool.query(`${BASE_EXTENSION_SELECT} WHERE e.id = $1`, [extensionId]);
    const extension = mapExtensionRow(createdResult.rows[0]);

    await sendPushToUser(
      loan.lender_id,
      "Nueva solicitud de prorroga",
      `${req.user.fullName} solicito extender "${loan.item_name}" hasta ${extension.requestedDate}`,
      {
        type: "EXTENSION_REQUESTED",
        loanId: loan.id,
        extensionId: extension.id,
        targetScreen: "extensions"
      }
    );

    return res.status(201).json({ extension });
  } catch (error) {
    return next(error);
  }
}

async function respondExtension(req, res, next) {
  let client;
  try {
    const { id } = req.params;
    const { approve, responseNote } = req.body || {};

    if (typeof approve !== "boolean") {
      return res.status(400).json({
        message: "El campo approve debe ser booleano (true o false)",
        error: "VALIDATION_ERROR"
      });
    }

    client = await pool.connect();
    await client.query("BEGIN");

    const extResult = await client.query(
      `SELECT e.*, l.lender_id, l.item_name, l.actual_return_date
       FROM loan_extensions e
       INNER JOIN loans l ON l.id = e.loan_id
       WHERE e.id = $1
       FOR UPDATE`,
      [id]
    );

    if (extResult.rows.length === 0) {
      await client.query("ROLLBACK");
      return res.status(404).json({
        message: "Solicitud de prorroga no encontrada",
        error: "NOT_FOUND"
      });
    }

    const existing = extResult.rows[0];
    if (existing.lender_id !== req.user.id) {
      await client.query("ROLLBACK");
      return res.status(403).json({
        message: "Solo el prestamista propietario puede responder esta solicitud",
        error: "FORBIDDEN"
      });
    }

    if (existing.status !== "PENDIENTE") {
      await client.query("ROLLBACK");
      return res.status(400).json({
        message: "Esta solicitud de prorroga ya fue resuelta",
        error: "EXTENSION_ALREADY_RESOLVED"
      });
    }

    if (existing.actual_return_date !== null) {
      await client.query("ROLLBACK");
      return res.status(400).json({
        message: "El prestamo asociado ya fue devuelto",
        error: "LOAN_ALREADY_RETURNED"
      });
    }

    const nextStatus = approve ? "APROBADA" : "RECHAZADA";
    const cleanNote = isNonEmptyString(responseNote) ? responseNote.trim() : null;

    await client.query(
      "UPDATE loan_extensions SET status = $1, response_note = $2 WHERE id = $3",
      [nextStatus, cleanNote, id]
    );

    if (approve) {
      await client.query(
        "UPDATE loans SET promised_return_date = $1 WHERE id = $2",
        [normalizeDateField(existing.requested_date), existing.loan_id]
      );
    }

    const updatedExtResult = await client.query(`${BASE_EXTENSION_SELECT} WHERE e.id = $1`, [id]);
    const extension = mapExtensionRow(updatedExtResult.rows[0]);

    const updatedLoanResult = await client.query(
      `SELECT l.*, u.full_name AS lender_name
       FROM loans l
       INNER JOIN users u ON u.id = l.lender_id
       WHERE l.id = $1`,
      [existing.loan_id]
    );
    const loan = mapLoanRow(updatedLoanResult.rows[0]);

    await client.query("COMMIT");

    const title = approve ? "Prorroga aprobada" : "Prorroga rechazada";
    const body = approve
      ? `Tu prorroga para "${existing.item_name}" fue aprobada hasta ${extension.requestedDate}`
      : `Tu prorroga para "${existing.item_name}" fue rechazada`;

    await sendPushToUser(existing.requester_id, title, body, {
      type: approve ? "EXTENSION_APPROVED" : "EXTENSION_REJECTED",
      loanId: existing.loan_id,
      extensionId: extension.id,
      targetScreen: `loan_detail/${existing.loan_id}`
    });

    return res.status(200).json({ extension, loan });
  } catch (error) {
    if (client) {
      try {
        await client.query("ROLLBACK");
      } catch (_rollbackError) {
        // Ignore rollback failure
      }
    }
    return next(error);
  } finally {
    if (client) {
      client.release();
    }
  }
}

module.exports = {
  getExtensions,
  requestExtension,
  respondExtension
};
