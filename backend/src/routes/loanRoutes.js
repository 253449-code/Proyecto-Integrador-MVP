const express = require("express");
const {
  getLoans,
  getHistory,
  getStats,
  getLoanById,
  createLoan,
  updateLoan,
  markAsReturned,
  rateLoan,
  deleteLoan
} = require("../controllers/loanController");
const { authenticate, authorizeRoles } = require("../middlewares/authMiddleware");

const router = express.Router();

router.use(authenticate);

router.get("/", getLoans);
router.get("/history", getHistory);
router.get("/stats", getStats);
router.get("/:id", getLoanById);
router.post("/", authorizeRoles("PRESTAMISTA"), createLoan);
router.put("/:id", authorizeRoles("PRESTAMISTA"), updateLoan);
router.patch("/:id/return", authorizeRoles("PRESTAMISTA"), markAsReturned);
router.patch("/:id/rate", rateLoan);
router.delete("/:id", authorizeRoles("PRESTAMISTA"), deleteLoan);

module.exports = router;
