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

  if (err && err.code === "LIMIT_FILE_SIZE") {
    return res.status(400).json({
      message: "El archivo excede el tamano maximo permitido de 5MB",
      error: "FILE_TOO_LARGE"
    });
  }

  if (err && err.code === "INVALID_FILE_TYPE") {
    return res.status(400).json({
      message: err.message || "Tipo de archivo no permitido",
      error: "INVALID_FILE_TYPE"
    });
  }

  if (err && err.code === "22P02") {
    return res.status(400).json({
      message: "Formato de identificador o parametro invalido",
      error: "INVALID_PARAMETER"
    });
  }

  if (err && err.code === "23505") {
    return res.status(409).json({
      message: "El registro ya existe",
      error: "CONFLICT"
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
