const nodemailer = require("nodemailer");
const { env } = require("../config/env");

let transporterInstance = null;

function getTransporter() {
  if (!env.smtpHost || !env.smtpUser || !env.smtpPass) {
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
      }
    });
  }
  return transporterInstance;
}

async function sendSupportTicketCopy({ ticket, user }) {
  try {
    const transporter = getTransporter();
    if (!transporter) {
      return { sent: false, reason: "smtp_not_configured" };
    }

    const toEmail = env.supportNotifyEmail || "253449@it2id.upchiapas.edu.mx";
    const senderName = (user && user.fullName) || "Usuario";
    const senderEmail = (user && user.email) || "sin-correo";

    await transporter.sendMail({
      from: env.smtpUser,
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

    return { sent: true };
  } catch (error) {
    console.error("Error enviando copia de soporte por correo:", error.message);
    return { sent: false, reason: error.message };
  }
}

module.exports = {
  sendSupportTicketCopy
};
