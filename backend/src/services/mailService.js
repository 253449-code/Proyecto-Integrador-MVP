const nodemailer = require("nodemailer");
const { env } = require("../config/env");

let transporterInstance = null;

function getMissingSmtpVars() {
  const missing = [];
  if (!env.smtpHost) missing.push("SMTP_HOST");
  if (!env.smtpUser) missing.push("SMTP_USER");
  if (!env.smtpPass) missing.push("SMTP_PASS");
  return missing;
}

function getTransporter() {
  if (getMissingSmtpVars().length > 0) {
    return null;
  }
  if (!transporterInstance) {
    transporterInstance = nodemailer.createTransport({
      host: env.smtpHost,
      port: env.smtpPort,
      secure: env.smtpSecure || env.smtpPort === 465,
      auth: {
        user: env.smtpUser,
        pass: env.smtpPass
      },
      connectionTimeout: 8000,
      greetingTimeout: 8000,
      socketTimeout: 10000
    });
  }
  return transporterInstance;
}

async function sendSupportTicketCopy({ ticket, user }) {
  const toEmail = env.supportNotifyEmail || "253449@it2id.upchiapas.edu.mx";
  const missingVars = getMissingSmtpVars();

  try {
    const transporter = getTransporter();
    if (!transporter) {
      console.warn(
        `Copia de soporte no enviada por correo: faltan variables (${missingVars.join(", ")})`
      );
      return {
        sent: false,
        recipient: toEmail,
        reason: "smtp_not_configured",
        missingVars
      };
    }

    const fromAddress = env.smtpFrom || env.smtpUser;
    const senderName = (user && user.fullName) || "Usuario";
    const senderEmail = (user && user.email) || "sin-correo";

    await transporter.sendMail({
      from: fromAddress,
      to: toEmail,
      replyTo: senderEmail !== "sin-correo" ? senderEmail : undefined,
      subject: `[Soporte Mis Prestamos] ${ticket.subject}`,
      text: [
        `Nuevo mensaje de soporte registrado`,
        `Ticket ID: ${ticket.id}`,
        `Usuario: ${senderName} (${senderEmail})`,
        `Asunto: ${ticket.subject}`,
        ``,
        `Mensaje:`,
        ticket.message
      ].join("\n")
    });

    return {
      sent: true,
      recipient: toEmail,
      reason: null,
      missingVars: []
    };
  } catch (error) {
    console.error("Error enviando copia de soporte por correo:", error.message);
    return {
      sent: false,
      recipient: toEmail,
      reason: error.message || "smtp_send_failed",
      missingVars: []
    };
  }
}

async function sendSupportTicketCopyWithTimeout({ ticket, user }, maxWaitMs = 4500) {
  let timer = null;
  const toEmail = env.supportNotifyEmail || "253449@it2id.upchiapas.edu.mx";

  const sendPromise = sendSupportTicketCopy({ ticket, user });
  const timeoutPromise = new Promise((resolve) => {
    timer = setTimeout(() => {
      resolve({
        sent: false,
        recipient: toEmail,
        reason: "smtp_timeout",
        pending: true,
        missingVars: []
      });
    }, maxWaitMs);
  });

  const result = await Promise.race([sendPromise, timeoutPromise]);
  if (timer) clearTimeout(timer);
  return result;
}

module.exports = {
  getMissingSmtpVars,
  sendSupportTicketCopy,
  sendSupportTicketCopyWithTimeout
};
