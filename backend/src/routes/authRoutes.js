const express = require("express");
const rateLimit = require("express-rate-limit");
const { register, login, logout } = require("../controllers/authController");
const { authenticate } = require("../middlewares/authMiddleware");
const { env } = require("../config/env");

const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: env.nodeEnv === "test" ? 1000 : 100,
  standardHeaders: true,
  legacyHeaders: false,
  message: {
    message: "Demasiadas solicitudes de autenticacion, intenta nuevamente mas tarde",
    error: "TOO_MANY_REQUESTS"
  }
});

const router = express.Router();

router.use(authLimiter);

router.post("/register", register);
router.post("/login", login);
router.post("/logout", authenticate, logout);

module.exports = router;
