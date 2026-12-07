const crypto = require("crypto");
const fs = require("fs");
const path = require("path");
const multer = require("multer");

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

const storage = multer.diskStorage({
  destination: (_req, _file, cb) => {
    ensureUploadsDir();
    cb(null, UPLOADS_DIR);
  },
  filename: (_req, file, cb) => {
    const ext = ALLOWED_MIME_TYPES.get(file.mimetype) || ".jpg";
    cb(null, `${crypto.randomUUID()}${ext}`);
  }
});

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

function uploadPhoto(req, res) {
  if (!req.file) {
    return res.status(400).json({
      message: "Debes adjuntar una imagen en el campo file",
      error: "VALIDATION_ERROR"
    });
  }

  const relativePath = `/uploads/${req.file.filename}`;
  const forwardedProto = req.headers["x-forwarded-proto"];
  const protocol = typeof forwardedProto === "string" && forwardedProto.length > 0
    ? forwardedProto.split(",")[0].trim()
    : req.protocol;
  const host = req.get("host");
  const fullUrl = host ? `${protocol}://${host}${relativePath}` : relativePath;

  return res.status(201).json({
    url: fullUrl,
    path: relativePath,
    filename: req.file.filename,
    mimetype: req.file.mimetype,
    size: req.file.size
  });
}

module.exports = {
  UPLOADS_DIR,
  MAX_FILE_SIZE_BYTES,
  ensureUploadsDir,
  upload,
  uploadPhoto
};
