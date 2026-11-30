const express = require("express");
const { getMe } = require("../controllers/authController");
const { authenticate } = require("../middlewares/authMiddleware");

const router = express.Router();

router.get("/me", authenticate, getMe);

module.exports = router;
