const jwt = require("jsonwebtoken");
const { env } = require("../config/env");

function authenticate(req, res, next) {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    return res.status(401).json({
      message: "Token de autenticacion requerido",
      error: "UNAUTHORIZED"
    });
  }

  const token = authHeader.slice(7).trim();
  if (!token) {
    return res.status(401).json({
      message: "Token de autenticacion invalido",
      error: "UNAUTHORIZED"
    });
  }

  try {
    const payload = jwt.verify(token, env.jwtSecret);
    req.user = {
      id: payload.sub,
      email: payload.email,
      fullName: payload.fullName,
      role: payload.role
    };
    return next();
  } catch (error) {
    return res.status(401).json({
      message: "Token invalido o expirado",
      error: "UNAUTHORIZED"
    });
  }
}

function authorizeRoles(...allowedRoles) {
  return (req, res, next) => {
    if (!req.user) {
      return res.status(401).json({
        message: "Sesion no autenticada",
        error: "UNAUTHORIZED"
      });
    }

    if (!allowedRoles.includes(req.user.role)) {
      return res.status(403).json({
        message: "No tienes permisos para acceder a este recurso",
        error: "FORBIDDEN"
      });
    }

    return next();
  };
}

module.exports = {
  authenticate,
  authorizeRoles
};
