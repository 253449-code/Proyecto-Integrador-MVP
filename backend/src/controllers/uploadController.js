const crypto = require("crypto");
const fs = require("fs");
const path = require("path");
const multer = require("multer");
const { pool } = require("../config/database");

const UPLOADS_DIR = path.join(__dirname, "../../uploads");
const MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
const ALLOWED_MIME_TYPES = new Map([
  ["image/jpeg", ".jpg"],
  ["image/png", ".png"],
  ["image/webp", ".webp"]
]);

function ensureUploadsDir() {
  if (!fs.existsSync(UPLOADS_DIR)) {
    fs.mkdirSync(UPLOADS_DIR, { recursive: true });
  }
}

const storage = multer.memoryStorage();

const upload = multer({
  storage,
  limits: {
    fileSize: MAX_FILE_SIZE_BYTES
  },
  fileFilter: (_req, file, cb) => {
    if (!ALLOWED_MIME_TYPES.has(file.mimetype)) {
      const err = new Error("Formato no soportado. Usa JPEG, PNG o WEBP");
      err.code = "INVALID_FILE_TYPE";
      err.statusCode = 400;
      return cb(err);
    }
    return cb(null, true);
  }
});

async function uploadPhoto(req, res, next) {
  try {
    if (!req.file || !req.file.buffer) {
      return res.status(400).json({
        message: "Debes adjuntar una imagen en el campo file",
        error: "VALIDATION_ERROR"
      });
    }

    const ext = ALLOWED_MIME_TYPES.get(req.file.mimetype) || ".jpg";
    const filename = `${crypto.randomUUID()}${ext}`;

    await pool.query(
      `INSERT INTO uploaded_files (filename, mimetype, size_bytes, data)
       VALUES ($1, $2, $3, $4)
       ON CONFLICT (filename) DO UPDATE
       SET mimetype = EXCLUDED.mimetype,
           size_bytes = EXCLUDED.size_bytes,
           data = EXCLUDED.data`,
      [filename, req.file.mimetype, req.file.size, req.file.buffer]
    );

    const relativePath = `/uploads/${filename}`;
    const forwardedProto = req.headers["x-forwarded-proto"];
    const protocol = typeof forwardedProto === "string" && forwardedProto.length > 0
      ? forwardedProto.split(",")[0].trim()
      : req.protocol;
    const host = req.get("host");
    const fullUrl = host ? `${protocol}://${host}${relativePath}` : relativePath;

    return res.status(201).json({
      url: fullUrl,
      path: relativePath,
      filename,
      mimetype: req.file.mimetype,
      size: req.file.size
    });
  } catch (error) {
    return next(error);
  }
}

async function serveUploadedFile(req, res, next) {
  try {
    const rawName = req.params && req.params.filename ? String(req.params.filename) : "";
    const filename = path.basename(rawName).trim();
    if (!filename || filename !== rawName) {
      return next();
    }

    const result = await pool.query(
      "SELECT mimetype, data FROM uploaded_files WHERE filename = $1 LIMIT 1",
      [filename]
    );

    if (result.rows.length === 0) {
      return next();
    }

    const fileRow = result.rows[0];
    res.setHeader("Content-Type", fileRow.mimetype || "application/octet-stream");
    res.setHeader("Cache-Control", "public, max-age=31536000, immutable");
    return res.status(200).send(fileRow.data);
  } catch (error) {
    return next(error);
  }
}

module.exports = {
  UPLOADS_DIR,
  MAX_FILE_SIZE_BYTES,
  ensureUploadsDir,
  upload,
  uploadPhoto,
  serveUploadedFile
};
