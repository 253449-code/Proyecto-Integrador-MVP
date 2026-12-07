const crypto = require("crypto");
const { pool } = require("../config/database");
const { mapCatalogItemRow } = require("../services/loanMapper");
const { sendPushToUser } = require("../services/fcmService");
const {
  isNonEmptyString,
  isValidIsoDate,
  todayIsoDate,
  parseOptionalNumber
} = require("../utils/validators");

async function getCatalogItems(req, res, next) {
  try {
    const onlyAvailable = String(req.query.onlyAvailable || "").trim().toLowerCase() === "true";
    const query = onlyAvailable
      ? "SELECT * FROM catalog_items WHERE availability = 'AVAILABLE' ORDER BY created_at DESC"
      : "SELECT * FROM catalog_items ORDER BY created_at DESC";

    const result = await pool.query(query);
    const items = result.rows.map(mapCatalogItemRow);

    return res.status(200).json({ items });
  } catch (error) {
    return next(error);
  }
}

async function createCatalogItem(req, res, next) {
  try {
    const {
      title,
      category,
      condition,
      specifications,
      photoUri,
      locationLabel,
      latitude,
      longitude
    } = req.body || {};

    if (!isNonEmptyString(title)) {
      return res.status(400).json({
        message: "El titulo del articulo es obligatorio",
        error: "VALIDATION_ERROR"
      });
    }

    if (!isNonEmptyString(specifications)) {
      return res.status(400).json({
        message: "Las especificaciones del articulo son obligatorias",
        error: "VALIDATION_ERROR"
      });
    }

    const itemId = crypto.randomUUID();
    const cleanCategory = isNonEmptyString(category) ? category.trim() : "General";
    const cleanCondition = isNonEmptyString(condition) ? condition.trim() : "Buen estado";

    const result = await pool.query(
      `INSERT INTO catalog_items (
        id, title, category, condition, specifications,
        owner_id, owner_name, owner_email, photo_uri,
        location_label, latitude, longitude, availability, reception_status
      ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, 'AVAILABLE', 'PENDING')
      RETURNING *`,
      [
        itemId,
        title.trim(),
        cleanCategory,
        cleanCondition,
        specifications.trim(),
        req.user.id,
        req.user.fullName,
        req.user.email.toLowerCase(),
        isNonEmptyString(photoUri) ? photoUri.trim() : null,
        isNonEmptyString(locationLabel) ? locationLabel.trim() : null,
        parseOptionalNumber(latitude),
        parseOptionalNumber(longitude)
      ]
    );

    const item = mapCatalogItemRow(result.rows[0]);
    return res.status(201).json({ item });
  } catch (error) {
    return next(error);
  }
}

async function requestCatalogItem(req, res, next) {
  try {
    const { id } = req.params;
    const existingResult = await pool.query("SELECT * FROM catalog_items WHERE id = $1", [id]);

    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Articulo del catalogo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const existing = existingResult.rows[0];
    if (
      existing.owner_id === req.user.id ||
      existing.owner_email.toLowerCase() === req.user.email.toLowerCase()
    ) {
      return res.status(403).json({
        message: "No puedes solicitar tu propio articulo",
        error: "FORBIDDEN"
      });
    }

    if (existing.availability !== "AVAILABLE") {
      return res.status(409).json({
        message: "El articulo no esta disponible para solicitar",
        error: "ITEM_NOT_AVAILABLE"
      });
    }

    const updated = await pool.query(
      `UPDATE catalog_items
       SET availability = 'REQUESTED',
           requested_by_id = $1,
           requested_by_email = $2,
           reception_status = 'PENDING'
       WHERE id = $3
       RETURNING *`,
      [req.user.id, req.user.email.toLowerCase(), id]
    );

    const item = mapCatalogItemRow(updated.rows[0]);

    await sendPushToUser(
      existing.owner_id,
      "Nueva solicitud de catalogo",
      `${req.user.fullName} solicito "${item.title}"`,
      {
        type: "CATALOG_REQUESTED",
        catalogItemId: item.id,
        targetScreen: "catalog"
      }
    );

    return res.status(200).json({ item });
  } catch (error) {
    return next(error);
  }
}

async function approveCatalogItem(req, res, next) {
  let client;
  try {
    const { id } = req.params;
    const { promisedReturnDate } = req.body || {};

    if (promisedReturnDate !== undefined && promisedReturnDate !== null && !isValidIsoDate(promisedReturnDate)) {
      return res.status(400).json({
        message: "La fecha prometida debe tener formato YYYY-MM-DD",
        error: "VALIDATION_ERROR"
      });
    }

    client = await pool.connect();
    await client.query("BEGIN");

    const existingResult = await client.query(
      "SELECT * FROM catalog_items WHERE id = $1 FOR UPDATE",
      [id]
    );

    if (existingResult.rows.length === 0) {
      await client.query("ROLLBACK");
      return res.status(404).json({
        message: "Articulo del catalogo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const existing = existingResult.rows[0];
    if (existing.owner_id !== req.user.id) {
      await client.query("ROLLBACK");
      return res.status(403).json({
        message: "Solo el propietario puede aprobar la solicitud",
        error: "FORBIDDEN"
      });
    }

    if (existing.availability !== "REQUESTED") {
      await client.query("ROLLBACK");
      return res.status(400).json({
        message: "El articulo no tiene una solicitud pendiente",
        error: "INVALID_CATALOG_STATE"
      });
    }

    const updated = await client.query(
      `UPDATE catalog_items
       SET availability = 'ON_LOAN',
           reception_status = 'PENDING'
       WHERE id = $1
       RETURNING *`,
      [id]
    );

    const item = mapCatalogItemRow(updated.rows[0]);

    if (isNonEmptyString(promisedReturnDate) && existing.requested_by_email) {
      const loanDate = todayIsoDate();
      const requesterResult = await client.query(
        "SELECT id, full_name FROM users WHERE id = $1 OR LOWER(email) = LOWER($2) LIMIT 1",
        [existing.requested_by_id, existing.requested_by_email]
      );
      const requesterRow = requesterResult.rows[0];
      const borrowerName = requesterRow ? requesterRow.full_name : existing.requested_by_email;
      const borrowerId = requesterRow ? requesterRow.id : existing.requested_by_id;

      await client.query(
        `INSERT INTO loans (
          id, item_name, description, lender_id, borrower_id,
          borrower_name, borrower_email, loan_date, promised_return_date,
          photo_uri, latitude, longitude, catalog_item_id, notes
        ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14)`,
        [
          crypto.randomUUID(),
          existing.title,
          existing.specifications,
          existing.owner_id,
          borrowerId,
          borrowerName,
          existing.requested_by_email.toLowerCase(),
          loanDate,
          promisedReturnDate.trim(),
          existing.photo_uri,
          existing.latitude,
          existing.longitude,
          existing.id,
          `Creado desde catalogo (${existing.category})`
        ]
      );
    }

    await client.query("COMMIT");

    let targetRequesterId = existing.requested_by_id;
    if (!targetRequesterId && existing.requested_by_email) {
      const userRes = await pool.query(
        "SELECT id FROM users WHERE LOWER(email) = LOWER($1) LIMIT 1",
        [existing.requested_by_email]
      );
      targetRequesterId = userRes.rows[0] ? userRes.rows[0].id : null;
    }

    if (targetRequesterId) {
      await sendPushToUser(
        targetRequesterId,
        "Solicitud de catalogo aprobada",
        `${req.user.fullName} aprobo tu solicitud de "${item.title}". Confirma su recepcion.`,
        {
          type: "CATALOG_APPROVED",
          catalogItemId: item.id,
          targetScreen: "catalog"
        }
      );
    }

    return res.status(200).json({ item });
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

async function rejectCatalogItem(req, res, next) {
  try {
    const { id } = req.params;
    const existingResult = await pool.query("SELECT * FROM catalog_items WHERE id = $1", [id]);

    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Articulo del catalogo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const existing = existingResult.rows[0];
    if (existing.owner_id !== req.user.id) {
      return res.status(403).json({
        message: "Solo el propietario puede rechazar la solicitud",
        error: "FORBIDDEN"
      });
    }

    if (existing.availability !== "REQUESTED") {
      return res.status(400).json({
        message: "El articulo no tiene una solicitud pendiente",
        error: "INVALID_CATALOG_STATE"
      });
    }

    const targetRequesterIdInitial = existing.requested_by_id;
    const targetRequesterEmailInitial = existing.requested_by_email;

    const updated = await pool.query(
      `UPDATE catalog_items
       SET availability = 'AVAILABLE',
           requested_by_id = NULL,
           requested_by_email = NULL,
           reception_status = 'PENDING'
       WHERE id = $1
       RETURNING *`,
      [id]
    );

    const item = mapCatalogItemRow(updated.rows[0]);

    let targetRequesterId = targetRequesterIdInitial;
    if (!targetRequesterId && targetRequesterEmailInitial) {
      const userRes = await pool.query(
        "SELECT id FROM users WHERE LOWER(email) = LOWER($1) LIMIT 1",
        [targetRequesterEmailInitial]
      );
      targetRequesterId = userRes.rows[0] ? userRes.rows[0].id : null;
    }

    if (targetRequesterId) {
      await sendPushToUser(
        targetRequesterId,
        "Solicitud de catalogo rechazada",
        `${req.user.fullName} rechazo tu solicitud de "${item.title}"`,
        {
          type: "CATALOG_REJECTED",
          catalogItemId: item.id,
          targetScreen: "catalog"
        }
      );
    }

    return res.status(200).json({ item });
  } catch (error) {
    return next(error);
  }
}

async function confirmCatalogReception(req, res, next) {
  try {
    const { id } = req.params;
    const existingResult = await pool.query("SELECT * FROM catalog_items WHERE id = $1", [id]);

    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Articulo del catalogo no encontrado",
        error: "NOT_FOUND"
      });
    }

    const existing = existingResult.rows[0];
    const isRequester =
      existing.requested_by_id === req.user.id ||
      (existing.requested_by_email &&
        existing.requested_by_email.toLowerCase() === req.user.email.toLowerCase());

    if (!isRequester) {
      return res.status(403).json({
        message: "Solo el solicitante asignado puede confirmar la recepcion",
        error: "FORBIDDEN"
      });
    }

    if (existing.availability !== "ON_LOAN" || existing.reception_status !== "PENDING") {
      return res.status(400).json({
        message: "No se puede confirmar la recepcion en este estado",
        error: "INVALID_CATALOG_STATE"
      });
    }

    const updated = await pool.query(
      `UPDATE catalog_items
       SET reception_status = 'CONFIRMED'
       WHERE id = $1
       RETURNING *`,
      [id]
    );

    const item = mapCatalogItemRow(updated.rows[0]);

    await sendPushToUser(
      existing.owner_id,
      "Recepcion confirmada",
      `${req.user.fullName} confirmo la recepcion de "${item.title}"`,
      {
        type: "CATALOG_RECEPTION_CONFIRMED",
        catalogItemId: item.id,
        targetScreen: "catalog"
      }
    );

    return res.status(200).json({ item });
  } catch (error) {
    return next(error);
  }
}

async function deleteCatalogItem(req, res, next) {
  try {
    const { id } = req.params;
    const existingResult = await pool.query(
      "SELECT id, owner_id FROM catalog_items WHERE id = $1",
      [id]
    );

    if (existingResult.rows.length === 0) {
      return res.status(404).json({
        message: "Articulo del catalogo no encontrado",
        error: "NOT_FOUND"
      });
    }

    if (existingResult.rows[0].owner_id !== req.user.id) {
      return res.status(403).json({
        message: "Solo el propietario puede eliminar este articulo",
        error: "FORBIDDEN"
      });
    }

    await pool.query("DELETE FROM catalog_items WHERE id = $1", [id]);
    return res.status(200).json({
      message: "Articulo eliminado del catalogo"
    });
  } catch (error) {
    return next(error);
  }
}

module.exports = {
  getCatalogItems,
  createCatalogItem,
  requestCatalogItem,
  approveCatalogItem,
  rejectCatalogItem,
  confirmCatalogReception,
  deleteCatalogItem
};
