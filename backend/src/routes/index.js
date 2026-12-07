const express = require("express");
const authRoutes = require("./authRoutes");
const userRoutes = require("./userRoutes");
const deviceRoutes = require("./deviceRoutes");
const loanRoutes = require("./loanRoutes");
const extensionRoutes = require("./extensionRoutes");
const contactRoutes = require("./contactRoutes");
const uploadRoutes = require("./uploadRoutes");
const catalogRoutes = require("./catalogRoutes");

const router = express.Router();

router.get("/health", (req, res) => {
  return res.status(200).json({
    status: "ok",
    timestamp: new Date().toISOString()
  });
});

router.use("/auth", authRoutes);
router.use("/users", userRoutes);
router.use("/devices", deviceRoutes);
router.use("/loans", loanRoutes);
router.use("/extensions", extensionRoutes);
router.use("/contact", contactRoutes);
router.use("/uploads", uploadRoutes);
router.use("/catalog", catalogRoutes);
router.use("/catalogo", catalogRoutes);

module.exports = router;
