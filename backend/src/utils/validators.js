const { env } = require("../config/env");

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;
const ALLOWED_ROLES = ["PRESTAMISTA", "PRESTATARIO"];

function isNonEmptyString(value) {
  return typeof value === "string" && value.trim().length > 0;
}

function isValidEmail(value) {
  return typeof value === "string" && EMAIL_REGEX.test(value.trim());
}

function isValidIsoDate(value) {
  if (typeof value !== "string" || !ISO_DATE_REGEX.test(value.trim())) {
    return false;
  }
  const [year, month, day] = value.trim().split("-").map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  return (
    date.getUTCFullYear() === year &&
    date.getUTCMonth() === month - 1 &&
    date.getUTCDate() === day
  );
}

function isValidRole(value) {
  return typeof value === "string" && ALLOWED_ROLES.includes(value.trim().toUpperCase());
}

function todayIsoDate() {
  const now = new Date();
  try {
    return new Intl.DateTimeFormat("en-CA", {
      timeZone: env.appTimezone || "America/Mexico_City",
      year: "numeric",
      month: "2-digit",
      day: "2-digit"
    }).format(now);
  } catch (error) {
    const year = now.getUTCFullYear();
    const month = String(now.getUTCMonth() + 1).padStart(2, "0");
    const day = String(now.getUTCDate()).padStart(2, "0");
    return `${year}-${month}-${day}`;
  }
}

function normalizeDateField(value) {
  if (!value) {
    return null;
  }
  if (typeof value === "string") {
    return value.slice(0, 10);
  }
  if (value instanceof Date) {
    const year = value.getUTCFullYear();
    const month = String(value.getUTCMonth() + 1).padStart(2, "0");
    const day = String(value.getUTCDate()).padStart(2, "0");
    return `${year}-${month}-${day}`;
  }
  return null;
}

function parseOptionalNumber(value) {
  if (value === null || value === undefined || value === "") {
    return null;
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

module.exports = {
  ALLOWED_ROLES,
  isNonEmptyString,
  isValidEmail,
  isValidIsoDate,
  isValidRole,
  todayIsoDate,
  normalizeDateField,
  parseOptionalNumber
};
