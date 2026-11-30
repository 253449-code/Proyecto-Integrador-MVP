const express = require("express");
const {
  createContactMessage,
  getMyContactMessages
} = require("../controllers/contactController");
const { authenticate } = require("../middlewares/authMiddleware");

const router = express.Router();

router.use(authenticate);

router.post("/", createContactMessage);
router.get("/", getMyContactMessages);

module.exports = router;
