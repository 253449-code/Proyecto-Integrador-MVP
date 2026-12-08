const fs = require("fs");
const path = require("path");
const request = require("supertest");
const { createMockDbState, createMockPool } = require("./helpers/mockBackend");

const mockState = createMockDbState();
const mockPool = createMockPool(mockState);
const mockMessaging = {
  sendEachForMulticast: jest.fn(async ({ tokens }) => ({
    successCount: tokens.length,
    failureCount: 0,
    responses: tokens.map(() => ({ success: true }))
  }))
};

jest.mock("../src/config/database", () => ({
  pool: mockPool,
  initDatabase: jest.fn(async () => {})
}));

jest.mock("../src/config/firebase", () => ({
  getFirebaseMessaging: jest.fn(() => mockMessaging)
}));

const app = require("../src/app");
const { UPLOADS_DIR } = require("../src/controllers/uploadController");

async function registerUser(fullName, email, role) {
  const res = await request(app)
    .post("/api/v1/auth/register")
    .send({ fullName, email, password: "password123", role });
  return res.body;
}

describe("Health, Docs, Contact, Catalog & Uploads API", () => {
  let owner;
  let borrower;
  const createdFiles = [];

  beforeEach(async () => {
    mockState.users = [];
    mockState.devices = [];
    mockState.loans = [];
    mockState.contact_messages = [];
    mockState.catalog_items = [];
    mockState.uploaded_files = [];
    jest.clearAllMocks();

    owner = await registerUser("Ana", "ana@test.com", "PRESTAMISTA");
    borrower = await registerUser("Carlos", "carlos@test.com", "PRESTATARIO");
  });

  afterAll(() => {
    for (const filePath of createdFiles) {
      if (fs.existsSync(filePath)) {
        fs.unlinkSync(filePath);
      }
    }
  });

  test("GET /api/v1/health y GET /api-docs.json", async () => {
    const health = await request(app).get("/api/v1/health");
    expect(health.status).toBe(200);
    expect(health.body.status).toBe("ok");

    const docs = await request(app).get("/api-docs.json");
    expect(docs.status).toBe(200);
    expect(docs.body.openapi).toBe("3.0.3");
    expect(docs.body.paths["/uploads"]).toBeDefined();
    expect(docs.body.paths["/catalog"]).toBeDefined();
    expect(docs.body.paths["/auth/logout"]).toBeDefined();
  });

  test("POST y GET /api/v1/contact retornan status y response", async () => {
    const createRes = await request(app)
      .post("/api/v1/contact")
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({
        subject: "Duda sobre devolucion",
        message: "Necesito ayuda con un prestamo registrado"
      });
    expect(createRes.status).toBe(201);
    expect(createRes.body.message).toBe("Mensaje enviado correctamente a soporte");
    expect(createRes.body.ticket.status).toBe("ENVIADO");
    expect(createRes.body.ticket.response).toBeNull();
    expect(createRes.body.emailCopy).toEqual(
      expect.objectContaining({
        sent: false,
        recipient: "253449@it2id.upchiapas.edu.mx",
        reason: "smtp_not_configured",
        missingVars: ["SMTP_HOST", "SMTP_USER", "SMTP_PASS"]
      })
    );

    const listRes = await request(app)
      .get("/api/v1/contact")
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(listRes.status).toBe(200);
    expect(listRes.body.tickets).toHaveLength(1);
    expect(listRes.body.tickets[0].status).toBe("ENVIADO");

    // Otro usuario no puede eliminar el mensaje
    const forbiddenDel = await request(app)
      .delete(`/api/v1/contact/${createRes.body.ticket.id}`)
      .set("Authorization", `Bearer ${owner.token}`);
    expect(forbiddenDel.status).toBe(403);

    // Propietario elimina su mensaje
    const delRes = await request(app)
      .delete(`/api/v1/contact/${createRes.body.ticket.id}`)
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(delRes.status).toBe(200);

    const listAfterDel = await request(app)
      .get("/api/v1/contact")
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(listAfterDel.status).toBe(200);
    expect(listAfterDel.body.tickets).toHaveLength(0);
  });

  test("flujo completo de Catalogo: publicar, solicitar, aprobar, confirmar recepcion y eliminar", async () => {
    const pubRes = await request(app)
      .post("/api/v1/catalog")
      .set("Authorization", `Bearer ${owner.token}`)
      .send({
        title: "Camara Sony A6400",
        category: "Fotografia",
        condition: "Excelente",
        specifications: "Con lente 16-50mm y 2 baterias",
        locationLabel: "Edificio D"
      });
    expect(pubRes.status).toBe(201);
    const itemId = pubRes.body.item.id;
    expect(pubRes.body.item.availability).toBe("AVAILABLE");

    // Propietario no puede solicitar su propio articulo
    const selfReq = await request(app)
      .post(`/api/v1/catalog/${itemId}/request`)
      .set("Authorization", `Bearer ${owner.token}`);
    expect(selfReq.status).toBe(403);

    // Prestatario solicita articulo
    const reqRes = await request(app)
      .post(`/api/v1/catalog/${itemId}/request`)
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(reqRes.status).toBe(200);
    expect(reqRes.body.item.availability).toBe("REQUESTED");

    // GET /api/v1/catalog?onlyAvailable=false devuelve el articulo solicitado; onlyAvailable=true lo excluye
    const allRes = await request(app)
      .get("/api/v1/catalog?onlyAvailable=false")
      .set("Authorization", `Bearer ${owner.token}`);
    expect(allRes.status).toBe(200);
    expect(allRes.body.items).toHaveLength(1);

    const availRes = await request(app)
      .get("/api/v1/catalog?onlyAvailable=true")
      .set("Authorization", `Bearer ${owner.token}`);
    expect(availRes.status).toBe(200);
    expect(availRes.body.items).toHaveLength(0);

    // Propietario rechaza solicitud y vuelve a estar disponible
    await request(app)
      .post("/api/v1/devices")
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({ token: "borrower-fcm-token", platform: "android" });

    const rejectRes = await request(app)
      .patch(`/api/v1/catalog/${itemId}/reject`)
      .set("Authorization", `Bearer ${owner.token}`);
    expect(rejectRes.status).toBe(200);
    expect(rejectRes.body.item.availability).toBe("AVAILABLE");
    expect(rejectRes.body.item.requestedByEmail).toBeNull();
    expect(mockMessaging.sendEachForMulticast).toHaveBeenCalledWith(
      expect.objectContaining({
        tokens: ["borrower-fcm-token"],
        data: expect.objectContaining({
          type: "CATALOG_REJECTED",
          catalogItemId: itemId,
          targetScreen: "catalog"
        })
      })
    );

    // Prestatario vuelve a solicitar articulo para probar aprobacion
    const reqAgainRes = await request(app)
      .post(`/api/v1/catalog/${itemId}/request`)
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(reqAgainRes.status).toBe(200);
    expect(reqAgainRes.body.item.availability).toBe("REQUESTED");

    // Segundo intento da 409
    const dupReq = await request(app)
      .post(`/api/v1/catalog/${itemId}/request`)
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(dupReq.status).toBe(409);

    // Prestatario no puede aprobar
    const forbiddenApprove = await request(app)
      .patch(`/api/v1/catalog/${itemId}/approve`)
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({});
    expect(forbiddenApprove.status).toBe(403);

    // Propietario aprueba con promisedReturnDate (crea tambien el prestamo en loans)
    const approveRes = await request(app)
      .patch(`/api/v1/catalog/${itemId}/approve`)
      .set("Authorization", `Bearer ${owner.token}`)
      .send({ promisedReturnDate: "2026-12-22" });
    expect(approveRes.status).toBe(200);
    expect(approveRes.body.item.availability).toBe("ON_LOAN");
    expect(mockState.loans).toHaveLength(1);

    // Prestatario confirma recepcion
    const confirmRes = await request(app)
      .patch(`/api/v1/catalog/${itemId}/confirm-reception`)
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(confirmRes.status).toBe(200);
    expect(confirmRes.body.item.receptionStatus).toBe("CONFIRMED");

    // Solo propietario elimina
    const forbiddenDel = await request(app)
      .delete(`/api/v1/catalog/${itemId}`)
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(forbiddenDel.status).toBe(403);

    const delRes = await request(app)
      .delete(`/api/v1/catalog/${itemId}`)
      .set("Authorization", `Bearer ${owner.token}`);
    expect(delRes.status).toBe(200);
  });

  test("POST /api/v1/uploads valida MIME, tamano y sirve archivo estatico", async () => {
    const fakePng = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
    const uploadRes = await request(app)
      .post("/api/v1/uploads")
      .set("Authorization", `Bearer ${owner.token}`)
      .attach("file", fakePng, { filename: "foto.png", contentType: "image/png" });

    expect(uploadRes.status).toBe(201);
    expect(uploadRes.body.path).toMatch(/^\/uploads\/.+\.png$/);
    expect(mockState.uploaded_files).toHaveLength(1);

    const staticRes = await request(app).get(uploadRes.body.path);
    expect(staticRes.status).toBe(200);
    expect(staticRes.headers["content-type"]).toContain("image/png");

    const apiUploadRes = await request(app).get(`/api/v1${uploadRes.body.path}`);
    expect(apiUploadRes.status).toBe(200);
    expect(apiUploadRes.headers["content-type"]).toContain("image/png");

    // MIME invalido
    const badMime = await request(app)
      .post("/api/v1/uploads")
      .set("Authorization", `Bearer ${owner.token}`)
      .attach("file", Buffer.from("hello"), { filename: "notes.txt", contentType: "text/plain" });
    expect(badMime.status).toBe(400);

    // Tamano > 5MB
    const bigBuffer = Buffer.alloc(5 * 1024 * 1024 + 100);
    const tooBig = await request(app)
      .post("/api/v1/uploads")
      .set("Authorization", `Bearer ${owner.token}`)
      .attach("file", bigBuffer, { filename: "big.jpg", contentType: "image/jpeg" });
    expect(tooBig.status).toBe(400);
  });
});
