const crypto = require("crypto");
const { pool } = require("../config/database");
const { mapLoanRow, computeLoanStatus } = require("../services/loanMapper");
const { sendPushToUser } = require("../services/fcmService");
const {
  isNonEmptyString,
  isValidEmail,
  isValidIsoDate,
  todayIsoDate,
  normalizeDateField,
  parseOptionalNumber
} = require("../utils/validators");

const BASE_LOAN_SELECT = `
  SELECT
    l.*,
    u.full_name AS lender_name
  FROM loans l
  INNER JOIN users u ON u.id = l.lender_id
`;

function buildUserLoanFilter(user) {
  if (user.role === "PRESTAMISTA") {
    return {
      clause: "l.lender_id = $1",
      params: [user.id]
    };
  }
  return {
    clause: "(l.borrower_id = $1 OR LOWER(l.borrower_email) = LOWER($2))",
    params: [user.id, user.email]
  };
}

function userCanAccessLoan(user, loanRow) {
  if (user.role === "PRESTAMISTA") {
    return loanRow.lender_id === user.id;
  }
  return (
    loanRow.borrower_id === user.id ||
    loanRow.borrower_email.toLowerCase() === user.email.toLowerCase()
  );
}

async function getLoans(req, res, next) {
  try {
    const includeReturned = req.query.includeReturned === "true";
    const filter = buildUserLoanFilter(req.user);
    const returnedClause = includeReturned ? "" : " AND l.actual_return_date IS NULL";

    const query = `
      ${BASE_LOAN_SELECT}
      WHERE ${filter.clause}${returnedClause}
      ORDER BY l.promised_return_date ASC, l.created_at DESC
    `;

    const result = await pool.query(query, filter.params);
    const loans = result.rows.map(mapLoanRow);

    return res.status(200).json({ loans });
  } catch (error) {
    return next(error);
  }
}

async function getHistory(req, res, next) {
  try {
    const filter = buildUserLoanFilter(req.user);
    const query = `
      ${BASE_LOAN_SELECT}
      WHERE ${filter.clause} AND l.actual_return_date IS NOT NULL
      ORDER BY l.actual_return_date DESC, l.created_at DESC
    `;

    const result = await pool.query(query, filter.params);
    const loans = result.rows.map(mapLoanRow);

    return res.status(200).json({ loans });
  } catch (error) {
    return next(error);
  }
}

async function getStats(req, res, next) {
  try {
    const filter = buildUserLoanFilter(req.user);
    const query = `
      SELECT promised_return_date, actual_return_date
      FROM loans l
      WHERE ${filter.clause}
    `;

    const result = await pool.query(query, filter.params);

    let activeCount = 0;
    let overdueCount = 0;
    let returnedCount = 0;

    for (const row of result.rows) {
      const status = computeLoanStatus(
        normalizeDateField(row.promised_return_date),
        normalizeDateField(row.actual_return_date)
      );
      if (status === "DEVUELTO") {
        returnedCount += 1;
      } else if (status === "VENCIDO") {
        overdueCount += 1;
      } else {
        activeCount += 1;
      }
    }

    return res.status(200).json({
      stats: {
        activeCount,
        overdueCount,
        returnedCount
      }
    });
  } catch (error) {
    return next(error);
  }
}

async function getLoanById(req, res, next) {
  try {
    const { id } = req.params;
    const result = await pool.query(`${BASE_LOAN_SELECT} WHERE l.id = $1`, [id]);

    if (result.rows.length === 0) {
      return res.status(404).json({
        message: "Prestamo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const row = result.rows[0];
    if (!userCanAccessLoan(req.user, row)) {
      return res.status(403).json({
        message: "No tienes permisos para consultar este prestamo",
        error: "FORBIDDEN"
      });
    }

    return res.status(200).json({ loan: mapLoanRow(row) });
  } catch (error) {
    return next(error);
  }
}

async function createLoan(req, res, next) {
  try {
    const {
      itemName,
      description,
      borrowerName,
      borrowerEmail,
      loanDate,
      promisedReturnDate,
      photoUri,
      latitude,
      longitude,
      notes
    } = req.body || {};

    if (!isNonEmptyString(itemName)) {
      return res.status(400).json({
        message: "El nombre del objeto es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isNonEmptyString(borrowerName)) {
      return res.status(400).json({
        message: "El nombre de la persona es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isValidEmail(borrowerEmail)) {
      return res.status(400).json({
        message: "El correo del prestatario es obligatorio y debe ser valido",
        error: "VALIDATION_ERROR"
      });
    }

    const resolvedLoanDate = isNonEmptyString(loanDate) ? loanDate.trim() : todayIsoDate();
    if (!isValidIsoDate(resolvedLoanDate)) {
      return res.status(400).json({
        message: "La fecha de prestamo debe tener formato YYYY-MM-DD",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isValidIsoDate(promisedReturnDate)) {
      return res.status(400).json({
        message: "La fecha prometida de devolucion es obligatoria en formato YYYY-MM-DD",
        error: "VALIDATION_ERROR"
      });
    }

    if (promisedReturnDate.trim() < resolvedLoanDate) {
      return res.status(400).json({
        message: "La fecha prometida de devolucion no puede ser anterior a la fecha de prestamo",
        error: "INVALID_DATE_RANGE"
      });
    }

    const cleanItemName = itemName.trim();
    const duplicateCheck = await pool.query(
      `SELECT id FROM loans
       WHERE lender_id = $1
         AND LOWER(TRIM(item_name)) = LOWER($2)
         AND actual_return_date IS NULL`,
      [req.user.id, cleanItemName]
    );

    if (duplicateCheck.rows.length > 0) {
      return res.status(409).json({
        message: "Ya existe un prestamo activo para este objeto",
        error: "DUPLICATE_ACTIVE_LOAN"
      });
    }

    const normalizedBorrowerEmail = borrowerEmail.trim().toLowerCase();
    const borrowerLookup = await pool.query(
      "SELECT id FROM users WHERE LOWER(email) = $1",
      [normalizedBorrowerEmail]
    );
    const borrowerId = borrowerLookup.rows.length > 0 ? borrowerLookup.rows[0].id : null;

    const loanId = crypto.randomUUID();
    await pool.query(
      `INSERT INTO loans (
        id, item_name, description, lender_id, borrower_id,
        borrower_name, borrower_email, loan_date, promised_return_date,
        photo_uri, latitude, longitude, notes
      ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13)`,
      [
        loanId,
        cleanItemName,
        typeof description === "string" ? description.trim() : "",
        req.user.id,
        borrowerId,
        borrowerName.trim(),
        normalizedBorrowerEmail,
        resolvedLoanDate,
        promisedReturnDate.trim(),
        isNonEmptyString(photoUri) ? photoUri.trim() : null,
        parseOptionalNumber(latitude),
        parseOptionalNumber(longitude),
        typeof notes === "string" ? notes.trim() : ""
      ]
    );

    const createdResult = await pool.query(`${BASE_LOAN_SELECT} WHERE l.id = $1`, [loanId]);
    const loan = mapLoanRow(createdResult.rows[0]);

    if (borrowerId) {
      await sendPushToUser(
        borrowerId,
        "Nuevo prestamo registrado",
        `${req.user.fullName} te presto "${loan.itemName}" con devolucion el ${loan.promisedReturnDate}`,
        {
          type: "LOAN_CREATED",
          loanId: loan.id,
          targetScreen: `loan_detail/${loan.id}`
        }
      );
    }

    return res.status(201).json({ loan });
  } catch (error) {
    return next(error);
  }
}

async function updateLoan(req, res, next) {
  try {
    const { id } = req.params;
    const existingResult = await pool.query("SELECT * FROM loans WHERE id = $1", [id]);

    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Prestamo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const existing = existingResult.rows[0];
    if (existing.lender_id !== req.user.id) {
      return res.status(403).json({
        message: "Solo el prestamista propietario puede editar este prestamo",
        error: "FORBIDDEN"
      });
    }

    if (existing.actual_return_date !== null) {
      return res.status(400).json({
        message: "Un prestamo devuelto no puede ser editado",
        error: "LOAN_ALREADY_RETURNED"
      });
    }

    const {
      itemName,
      description,
      borrowerName,
      borrowerEmail,
      promisedReturnDate,
      notes
    } = req.body || {};

    if (!isNonEmptyString(itemName)) {
      return res.status(400).json({
        message: "El nombre del objeto es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isNonEmptyString(borrowerName)) {
      return res.status(400).json({
        message: "El nombre de la persona es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isValidEmail(borrowerEmail)) {
      return res.status(400).json({
        message: "El correo del prestatario es obligatorio y debe ser valido",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isValidIsoDate(promisedReturnDate)) {
      return res.status(400).json({
        message: "La fecha prometida debe tener formato YYYY-MM-DD",
        error: "VALIDATION_ERROR"
      });
    }

    const existingLoanDate = normalizeDateField(existing.loan_date);
    if (promisedReturnDate.trim() < existingLoanDate) {
      return res.status(400).json({
        message: "La fecha prometida no puede ser anterior a la fecha de prestamo",
        error: "INVALID_DATE_RANGE"
      });
    }

    const cleanItemName = itemName.trim();
    const duplicateCheck = await pool.query(
      `SELECT id FROM loans
       WHERE lender_id = $1
         AND id <> $2
         AND LOWER(TRIM(item_name)) = LOWER($3)
         AND actual_return_date IS NULL`,
      [req.user.id, id, cleanItemName]
    );

    if (duplicateCheck.rows.length > 0) {
      return res.status(409).json({
        message: "Ya existe otro prestamo activo con ese nombre de objeto",
        error: "DUPLICATE_ACTIVE_LOAN"
      });
    }

    const normalizedBorrowerEmail = borrowerEmail.trim().toLowerCase();
    const borrowerLookup = await pool.query(
      "SELECT id FROM users WHERE LOWER(email) = $1",
      [normalizedBorrowerEmail]
    );
    const borrowerId = borrowerLookup.rows.length > 0 ? borrowerLookup.rows[0].id : null;

    await pool.query(
      `UPDATE loans
       SET item_name = $1,
           description = $2,
           borrower_id = $3,
           borrower_name = $4,
           borrower_email = $5,
           promised_return_date = $6,
           notes = $7
       WHERE id = $8`,
      [
        cleanItemName,
        typeof description === "string" ? description.trim() : existing.description,
        borrowerId,
        borrowerName.trim(),
        normalizedBorrowerEmail,
        promisedReturnDate.trim(),
        typeof notes === "string" ? notes.trim() : existing.notes,
        id
      ]
    );

    const updatedResult = await pool.query(`${BASE_LOAN_SELECT} WHERE l.id = $1`, [id]);
    return res.status(200).json({ loan: mapLoanRow(updatedResult.rows[0]) });
  } catch (error) {
    return next(error);
  }
}

async function markAsReturned(req, res, next) {
  try {
    const { id } = req.params;
    const { actualReturnDate, latitude, longitude } = req.body || {};

    const existingResult = await pool.query("SELECT * FROM loans WHERE id = $1", [id]);
    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Prestamo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const existing = existingResult.rows[0];
    if (existing.lender_id !== req.user.id) {
      return res.status(403).json({
        message: "Solo el prestamista propietario puede marcar la devolucion",
        error: "FORBIDDEN"
      });
    }

    if (existing.actual_return_date !== null) {
      return res.status(400).json({
        message: "Este prestamo ya fue marcado como devuelto",
        error: "LOAN_ALREADY_RETURNED"
      });
    }

    const resolvedReturnDate = isNonEmptyString(actualReturnDate)
      ? actualReturnDate.trim()
      : todayIsoDate();

    if (!isValidIsoDate(resolvedReturnDate)) {
      return res.status(400).json({
        message: "La fecha real de devolucion debe tener formato YYYY-MM-DD",
        error: "VALIDATION_ERROR"
      });
    }

    const existingLoanDate = normalizeDateField(existing.loan_date);
    if (resolvedReturnDate < existingLoanDate) {
      return res.status(400).json({
        message: "La fecha real de devolucion no puede ser anterior a la fecha de prestamo",
        error: "INVALID_DATE_RANGE"
      });
    }

    await pool.query(
      `UPDATE loans
       SET actual_return_date = $1,
           return_latitude = $2,
           return_longitude = $3
       WHERE id = $4`,
      [
        resolvedReturnDate,
        parseOptionalNumber(latitude),
        parseOptionalNumber(longitude),
        id
      ]
    );

    if (existing.catalog_item_id) {
      await pool.query(
        `UPDATE catalog_items
         SET availability = 'AVAILABLE',
             requested_by_id = NULL,
             requested_by_email = NULL,
             reception_status = 'PENDING'
         WHERE id = $1 AND availability = 'ON_LOAN'`,
        [existing.catalog_item_id]
      );
    } else {
      await pool.query(
        `UPDATE catalog_items
         SET availability = 'AVAILABLE',
             requested_by_id = NULL,
             requested_by_email = NULL,
             reception_status = 'PENDING'
         WHERE owner_id = $1
           AND LOWER(TRIM(title)) = LOWER(TRIM($2))
           AND availability = 'ON_LOAN'
           AND (
             ($3::text IS NOT NULL AND requested_by_id = $3)
             OR LOWER(COALESCE(requested_by_email, '')) = LOWER($4)
           )`,
        [
          existing.lender_id,
          existing.item_name,
          existing.borrower_id || null,
          existing.borrower_email || ""
        ]
      );
    }

    const updatedResult = await pool.query(`${BASE_LOAN_SELECT} WHERE l.id = $1`, [id]);
    const loan = mapLoanRow(updatedResult.rows[0]);

    let targetBorrowerId = loan.borrowerId;
    if (!targetBorrowerId && loan.borrowerEmail) {
      const borrowerRes = await pool.query(
        "SELECT id FROM users WHERE LOWER(email) = LOWER($1) LIMIT 1",
        [loan.borrowerEmail]
      );
      targetBorrowerId = borrowerRes.rows[0] ? borrowerRes.rows[0].id : null;
    }

    if (targetBorrowerId) {
      await sendPushToUser(
        targetBorrowerId,
        "Devolucion confirmada",
        `${req.user.fullName} confirmo la devolucion de "${loan.itemName}"`,
        {
          type: "LOAN_RETURNED",
          loanId: loan.id,
          targetScreen: `loan_detail/${loan.id}`
        }
      );
    }

    return res.status(200).json({ loan });
  } catch (error) {
    return next(error);
  }
}

async function deleteLoan(req, res, next) {
  try {
    const { id } = req.params;
    const existingResult = await pool.query("SELECT id, lender_id FROM loans WHERE id = $1", [id]);

    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Prestamo no encontrado",
        error: "NOT_FOUND"
      });
    }

    if (existingResult.rows[0].lender_id !== req.user.id) {
      return res.status(403).json({
        message: "Solo el prestamista propietario puede eliminar este prestamo",
        error: "FORBIDDEN"
      });
    }

    await pool.query("DELETE FROM loans WHERE id = $1", [id]);
    return res.status(200).json({
      message: "Prestamo eliminado correctamente"
    });
  } catch (error) {
    return next(error);
  }
}

async function rateLoan(req, res, next) {
  try {
    const { id } = req.params;
    const { rating } = req.body || {};

    const numericRating = Number(rating);
    if (!Number.isInteger(numericRating) || numericRating < 1 || numericRating > 5) {
      return res.status(400).json({
        message: "La calificacion debe ser un numero entero entre 1 y 5",
        error: "VALIDATION_ERROR"
      });
    }

    const existingResult = await pool.query("SELECT * FROM loans WHERE id = $1", [id]);
    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Prestamo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const existing = existingResult.rows[0];
    if (existing.actual_return_date === null) {
      return res.status(400).json({
        message: "Solo puedes calificar un prestamo que ya fue devuelto",
        error: "LOAN_NOT_RETURNED"
      });
    }

    const isLender = existing.lender_id === req.user.id;
    const isBorrower =
      existing.borrower_id === req.user.id ||
      (existing.borrower_email && existing.borrower_email.toLowerCase() === req.user.email.toLowerCase());

    if (!isLender && !isBorrower) {
      return res.status(403).json({
        message: "No tienes permisos para calificar este prestamo",
        error: "FORBIDDEN"
      });
    }

    if (isLender) {
      await pool.query("UPDATE loans SET borrower_rating = $1 WHERE id = $2", [numericRating, id]);
    } else {
      await pool.query("UPDATE loans SET lender_rating = $1 WHERE id = $2", [numericRating, id]);
    }

    const updatedResult = await pool.query(`${BASE_LOAN_SELECT} WHERE l.id = $1`, [id]);
    return res.status(200).json({ loan: mapLoanRow(updatedResult.rows[0]) });
  } catch (error) {
    return next(error);
  }
}

module.exports = {
  getLoans,
  getHistory,
  getStats,
  getLoanById,
  createLoan,
  updateLoan,
  markAsReturned,
  rateLoan,
  deleteLoan
};
