const express = require("express");
const cors = require("cors");
const helmet = require("helmet");
const swaggerUi = require("swagger-ui-express");
const { env } = require("./config/env");
const apiRoutes = require("./routes");
const openApiDocument = require("./docs/openapi.json");
const { UPLOADS_DIR, ensureUploadsDir, serveUploadedFile } = require("./controllers/uploadController");
const { notFoundHandler, errorHandler } = require("./middlewares/errorMiddleware");

const app = express();

app.set("trust proxy", 1);
ensureUploadsDir();

app.use(helmet({ contentSecurityPolicy: false, crossOriginResourcePolicy: false }));
app.use(
  cors({
    origin: env.corsOrigin === "*" ? true : env.corsOrigin.split(",").map((item) => item.trim())
  })
);
app.use(express.json({ limit: "2mb" }));
app.use("/uploads", express.static(UPLOADS_DIR));
app.get("/uploads/:filename", serveUploadedFile);

app.get("/", (req, res) => {
  return res.status(200).json({
    service: "Mis Prestamos MVP API",
    version: "1.0.0",
    docs: "/api-docs",
    health: "/api/v1/health"
  });
});

app.get("/api-docs.json", (req, res) => {
  return res.status(200).json(openApiDocument);
});

app.use("/api-docs", swaggerUi.serve, swaggerUi.setup(openApiDocument));
app.use("/api/v1", apiRoutes);

app.use(notFoundHandler);
app.use(errorHandler);

module.exports = app;
