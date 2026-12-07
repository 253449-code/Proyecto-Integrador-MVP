const express = require("express");
const {
  getCatalogItems,
  createCatalogItem,
  requestCatalogItem,
  approveCatalogItem,
  rejectCatalogItem,
  confirmCatalogReception,
  deleteCatalogItem
} = require("../controllers/catalogController");
const { authenticate } = require("../middlewares/authMiddleware");

const router = express.Router();

router.use(authenticate);

router.get("/", getCatalogItems);
router.post("/", createCatalogItem);
router.post("/:id/request", requestCatalogItem);
router.patch("/:id/approve", approveCatalogItem);
router.patch("/:id/reject", rejectCatalogItem);
router.patch("/:id/confirm-reception", confirmCatalogReception);
router.delete("/:id", deleteCatalogItem);

module.exports = router;
