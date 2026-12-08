const express = require("express");
const { authenticate } = require("../middlewares/authMiddleware");
const { upload, uploadPhoto, serveUploadedFile } = require("../controllers/uploadController");

const router = express.Router();

router.post("/", authenticate, upload.single("file"), uploadPhoto);
router.get("/:filename", serveUploadedFile);

module.exports = router;
