const express = require("express");
const { authenticate } = require("../middlewares/authMiddleware");
const { upload, uploadPhoto } = require("../controllers/uploadController");

const router = express.Router();

router.post("/", authenticate, upload.single("file"), uploadPhoto);

module.exports = router;
