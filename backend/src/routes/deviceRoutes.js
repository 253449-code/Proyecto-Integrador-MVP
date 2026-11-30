const express = require("express");
const { registerDevice, unregisterDevice } = require("../controllers/deviceController");
const { authenticate } = require("../middlewares/authMiddleware");

const router = express.Router();

router.post("/", authenticate, registerDevice);
router.delete("/", authenticate, unregisterDevice);
router.delete("/:token", authenticate, unregisterDevice);

module.exports = router;
