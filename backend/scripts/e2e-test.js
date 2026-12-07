/* eslint-disable no-console */
const assert = require("assert");
const crypto = require("crypto");
const fs = require("fs");
const path = require("path");

const app = require("../src/app");
const { validateRequiredEnv } = require("../src/config/env");
const { initDatabase, pool } = require("../src/config/database");
const { UPLOADS_DIR } = require("../src/controllers/uploadController");

async function requestJson(baseUrl, endpoint, { method = "GET", token, body } = {}) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  const response = await fetch(`${baseUrl}${endpoint}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined
  });

  const text = await response.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    json = { raw: text };
  }
  return { status: response.status, body: json };
}

async function run() {
  validateRequiredEnv();
  await initDatabase();

  const server = await new Promise((resolve) => {
    const s = app.listen(0, "127.0.0.1", () => resolve(s));
  });

  const { port } = server.address();
  const baseUrl = `http://127.0.0.1:${port}/api/v1`;
  const rootUrl = `http://127.0.0.1:${port}`;
  const runId = crypto.randomUUID().slice(0, 8);
  const lenderEmail = `e2e.lender.${runId}@upchiapas.edu.mx`;
  const borrowerEmail = `e2e.borrower.${runId}@upchiapas.edu.mx`;
  const uploadedFiles = [];

  console.log(`E2E iniciado contra PostgreSQL real en ${baseUrl}`);

  try {
    // 1. Health & Docs
    const health = await requestJson(baseUrl, "/health");
    assert.strictEqual(health.status, 200);
    assert.strictEqual(health.body.status, "ok");

    // 2. Registro y login de PRESTAMISTA y PRESTATARIO + dispositivo + logout
    const lenderReg = await requestJson(baseUrl, "/auth/register", {
      method: "POST",
      body: {
        fullName: "E2E Prestamista",
        email: lenderEmail,
        password: "Password123!",
        role: "PRESTAMISTA"
      }
    });
    assert.strictEqual(lenderReg.status, 201);

    const lenderLogin = await requestJson(baseUrl, "/auth/login", {
      method: "POST",
      body: { email: lenderEmail, password: "Password123!" }
    });
    assert.strictEqual(lenderLogin.status, 200);
    const lenderToken = lenderLogin.body.token;

    const borrowerReg = await requestJson(baseUrl, "/auth/register", {
      method: "POST",
      body: {
        fullName: "E2E Prestatario",
        email: borrowerEmail,
        password: "Password123!",
        role: "PRESTATARIO"
      }
    });
    assert.strictEqual(borrowerReg.status, 201);
    const borrowerToken = borrowerReg.body.token;

    const meRes = await requestJson(baseUrl, "/users/me", { token: lenderToken });
    assert.strictEqual(meRes.status, 200);
    assert.strictEqual(meRes.body.user.email, lenderEmail);

    const devToken = `e2e-fcm-${runId}`;
    const devRes = await requestJson(baseUrl, "/devices", {
      method: "POST",
      token: lenderToken,
      body: { token: devToken, platform: "android" }
    });
    assert.strictEqual(devRes.status, 201);

    // Logout de sesion secundaria removiendo el token FCM
    const lenderLogin2 = await requestJson(baseUrl, "/auth/login", {
      method: "POST",
      body: { email: lenderEmail, password: "Password123!" }
    });
    const logoutRes = await requestJson(baseUrl, "/auth/logout", {
      method: "POST",
      token: lenderLogin2.body.token,
      body: { token: devToken }
    });
    assert.strictEqual(logoutRes.status, 200);
    console.log("[OK] Auth, registro/login, dispositivo FCM y logout");

    // 3. Flujo completo de Catalogo
    const catCreate = await requestJson(baseUrl, "/catalog", {
      method: "POST",
      token: lenderToken,
      body: {
        title: `Osciloscopio E2E ${runId}`,
        category: "Laboratorio",
        condition: "Excelente",
        specifications: "2 canales 100MHz",
        locationLabel: "Edificio C",
        latitude: 16.7516,
        longitude: -93.1161
      }
    });
    assert.strictEqual(catCreate.status, 201);
    const catalogId = catCreate.body.item.id;

    const catList = await requestJson(baseUrl, "/catalog", { token: borrowerToken });
    assert.strictEqual(catList.status, 200);
    assert(catList.body.items.some((i) => i.id === catalogId));

    const catReq = await requestJson(baseUrl, `/catalog/${catalogId}/request`, {
      method: "POST",
      token: borrowerToken
    });
    assert.strictEqual(catReq.status, 200);
    assert.strictEqual(catReq.body.item.availability, "REQUESTED");

    const catApprove = await requestJson(baseUrl, `/catalog/${catalogId}/approve`, {
      method: "PATCH",
      token: lenderToken,
      body: {}
    });
    assert.strictEqual(catApprove.status, 200);
    assert.strictEqual(catApprove.body.item.availability, "ON_LOAN");

    const catConfirm = await requestJson(baseUrl, `/catalog/${catalogId}/confirm-reception`, {
      method: "PATCH",
      token: borrowerToken
    });
    assert.strictEqual(catConfirm.status, 200);
    assert.strictEqual(catConfirm.body.item.receptionStatus, "CONFIRMED");

    const catDel = await requestJson(baseUrl, `/catalog/${catalogId}`, {
      method: "DELETE",
      token: lenderToken
    });
    assert.strictEqual(catDel.status, 200);
    console.log("[OK] Flujo completo de Catalogo");

    // 4. Subida real de imagen + creacion de prestamo con foto y GPS
    const pngBytes = Buffer.from([
      0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
      0x00, 0x00, 0x00, 0x0d, 0x49, 0x48, 0x44, 0x52
    ]);
    const form = new FormData();
    form.append("file", new Blob([pngBytes], { type: "image/png" }), "e2e-photo.png");

    const uploadResp = await fetch(`${baseUrl}/uploads`, {
      method: "POST",
      headers: { Authorization: `Bearer ${lenderToken}` },
      body: form
    });
    assert.strictEqual(uploadResp.status, 201);
    const uploadJson = await uploadResp.json();
    assert(uploadJson.url.includes("/uploads/"));
    uploadedFiles.push(path.join(UPLOADS_DIR, uploadJson.filename));

    const staticResp = await fetch(`${rootUrl}${uploadJson.path}`);
    assert.strictEqual(staticResp.status, 200);

    // Permiso por rol: PRESTATARIO no puede crear prestamo
    const borrowerCreateAttempt = await requestJson(baseUrl, "/loans", {
      method: "POST",
      token: borrowerToken,
      body: {
        itemName: "Intento no autorizado",
        borrowerName: "E2E Prestatario",
        borrowerEmail,
        promisedReturnDate: "2026-12-20"
      }
    });
    assert.strictEqual(borrowerCreateAttempt.status, 403);

    const loanCreate = await requestJson(baseUrl, "/loans", {
      method: "POST",
      token: lenderToken,
      body: {
        itemName: `Camara E2E ${runId}`,
        description: "Prueba E2E real",
        borrowerName: "E2E Prestatario",
        borrowerEmail,
        loanDate: "2026-12-01",
        promisedReturnDate: "2026-12-15",
        photoUri: uploadJson.url,
        latitude: 16.7516,
        longitude: -93.1161,
        notes: "Con estuche"
      }
    });
    assert.strictEqual(loanCreate.status, 201);
    const loanId = loanCreate.body.loan.id;
    assert.strictEqual(loanCreate.body.loan.photoUri, uploadJson.url);
    console.log("[OK] Upload real de imagen + creacion de prestamo con foto y GPS");

    // 5. Solicitud y aprobacion de prorroga verificando BD real
    const extReq = await requestJson(baseUrl, "/extensions", {
      method: "POST",
      token: borrowerToken,
      body: {
        loanId,
        requestedDate: "2026-12-22",
        reason: "Entrega de proyecto final"
      }
    });
    assert.strictEqual(extReq.status, 201);
    const extId = extReq.body.extension.id;

    const extApprove = await requestJson(baseUrl, `/extensions/${extId}`, {
      method: "PATCH",
      token: lenderToken,
      body: { approve: true, responseNote: "Aprobado en E2E" }
    });
    assert.strictEqual(extApprove.status, 200);
    assert.strictEqual(extApprove.body.extension.status, "APROBADA");
    assert.strictEqual(extApprove.body.loan.promisedReturnDate, "2026-12-22");

    const loanCheck = await requestJson(baseUrl, `/loans/${loanId}`, { token: borrowerToken });
    assert.strictEqual(loanCheck.status, 200);
    assert.strictEqual(loanCheck.body.loan.promisedReturnDate, "2026-12-22");
    console.log("[OK] Prorroga solicitada, aprobada y reflejada en PostgreSQL");

    // 6. Contact messages verificando status y response
    const contactCreate = await requestJson(baseUrl, "/contact", {
      method: "POST",
      token: borrowerToken,
      body: {
        subject: `Soporte E2E ${runId}`,
        message: "Mensaje de prueba E2E con longitud valida"
      }
    });
    assert.strictEqual(contactCreate.status, 201);
    assert.strictEqual(contactCreate.body.ticket.status, "ENVIADO");
    assert.strictEqual(contactCreate.body.ticket.response, null);

    const contactList = await requestJson(baseUrl, "/contact", { token: borrowerToken });
    assert.strictEqual(contactList.status, 200);
    assert(contactList.body.tickets.some((t) => t.id === contactCreate.body.ticket.id));
    console.log("[OK] Mensajes de contacto con status y response");

    // 7. Devolucion con returnLatitude / returnLongitude + historial + estadisticas
    const borrowerReturnAttempt = await requestJson(baseUrl, `/loans/${loanId}/return`, {
      method: "PATCH",
      token: borrowerToken,
      body: { actualReturnDate: "2026-12-06" }
    });
    assert.strictEqual(borrowerReturnAttempt.status, 403);

    const returnRes = await requestJson(baseUrl, `/loans/${loanId}/return`, {
      method: "PATCH",
      token: lenderToken,
      body: {
        actualReturnDate: "2026-12-06",
        latitude: 16.7599,
        longitude: -93.1234
      }
    });
    assert.strictEqual(returnRes.status, 200);
    assert.strictEqual(returnRes.body.loan.status, "DEVUELTO");
    assert.strictEqual(returnRes.body.loan.returnLatitude, 16.7599);
    assert.strictEqual(returnRes.body.loan.returnLongitude, -93.1234);

    const historyRes = await requestJson(baseUrl, "/loans/history", { token: borrowerToken });
    assert.strictEqual(historyRes.status, 200);
    assert(historyRes.body.loans.some((l) => l.id === loanId && l.returnLatitude === 16.7599));

    const statsRes = await requestJson(baseUrl, "/loans/stats", { token: lenderToken });
    assert.strictEqual(statsRes.status, 200);
    assert.strictEqual(statsRes.body.stats.returnedCount >= 1, true);
    console.log("[OK] Devolucion con GPS, historial y estadisticas");

    console.log("\nE2E COMPLETO EXITOSO (100% real contra PostgreSQL)");
  } finally {
    // Limpieza de datos de prueba en PostgreSQL y archivos subidos
    await pool.query("DELETE FROM users WHERE email IN ($1, $2)", [lenderEmail, borrowerEmail]).catch(() => {});
    for (const filePath of uploadedFiles) {
      if (fs.existsSync(filePath)) {
        fs.unlinkSync(filePath);
      }
    }
    await new Promise((resolve) => server.close(resolve));
    await pool.end();
  }
}

run().catch((error) => {
  console.error("Fallo en E2E:", error);
  process.exit(1);
});
