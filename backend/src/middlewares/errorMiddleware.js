function notFoundHandler(req, res) {
  return res.status(404).json({
    message: `Ruta no encontrada: ${req.method} ${req.originalUrl}`,
    error: "NOT_FOUND"
  });
}

function errorHandler(err, req, res, next) {
  if (res.headersSent) {
    return next(err);
  }

  if (err && err.type === "entity.parse.failed") {
    return res.status(400).json({
      message: "El cuerpo JSON enviado no es valido",
      error: "BAD_REQUEST"
    });
  }

  console.error(err);
  return res.status(err.statusCode || 500).json({
    message: err.message || "Error interno del servidor",
    error: err.code || "INTERNAL_SERVER_ERROR"
  });
}

module.exports = {
  notFoundHandler,
  errorHandler
};
