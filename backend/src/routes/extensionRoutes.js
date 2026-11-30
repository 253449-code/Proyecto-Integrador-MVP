const express = require("express");
const {
  getExtensions,
  requestExtension,
  respondExtension
} = require("../controllers/extensionController");
const { authenticate, authorizeRoles } = require("../middlewares/authMiddleware");

const router = express.Router();

router.use(authenticate);

router.get("/", getExtensions);
router.post("/", authorizeRoles("PRESTATARIO"), requestExtension);
router.patch("/:id", authorizeRoles("PRESTAMISTA"), respondExtension);

module.exports = router;
