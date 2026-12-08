const express = require("express");
const {
  createContactMessage,
  getMyContactMessages,
  deleteContactMessage
} = require("../controllers/contactController");
const { authenticate } = require("../middlewares/authMiddleware");

const router = express.Router();

router.use(authenticate);

router.post("/", createContactMessage);
router.get("/", getMyContactMessages);
router.delete("/:id", deleteContactMessage);

module.exports = router;
