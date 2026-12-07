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

describe("Auth & Users API", () => {
  beforeEach(() => {
    mockState.users = [];
    mockState.devices = [];
    mockState.loans = [];
    jest.clearAllMocks();
  });

  test("registra PRESTAMISTA y PRESTATARIO y auto-vincula prestamos por email", async () => {
    const lenderRes = await request(app)
      .post("/api/v1/auth/register")
      .send({
        fullName: "Ana Prestamista",
        email: "ana@upchiapas.edu.mx",
        password: "password123",
        role: "PRESTAMISTA"
      });

    expect(lenderRes.status).toBe(201);
    expect(lenderRes.body.token).toBeTruthy();
    expect(lenderRes.body.user.role).toBe("PRESTAMISTA");

    // Prestamista crea un prestamo para Carlos antes de que Carlos se registre
    const loanRes = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${lenderRes.body.token}`)
      .send({
        itemName: "Multimetro Fluke",
        description: "Digital",
        borrowerName: "Carlos Prestatario",
        borrowerEmail: "carlos@upchiapas.edu.mx",
        loanDate: "2026-12-01",
        promisedReturnDate: "2026-12-15"
      });

    expect(loanRes.status).toBe(201);
    expect(loanRes.body.loan.borrowerId).toBeNull();

    // Ahora se registra Carlos (PRESTATARIO) y debe quedar vinculado automaticamente
    const borrowerRes = await request(app)
      .post("/api/v1/auth/register")
      .send({
        fullName: "Carlos Prestatario",
        email: "CARLOS@upchiapas.edu.mx",
        password: "password123",
        role: "PRESTATARIO"
      });

    expect(borrowerRes.status).toBe(201);
    expect(borrowerRes.body.user.role).toBe("PRESTATARIO");
    expect(mockState.loans[0].borrower_id).toBe(borrowerRes.body.user.id);
  });

  test("rechaza registro con datos invalidos (400) y correo duplicado (409)", async () => {
    const badRes = await request(app)
      .post("/api/v1/auth/register")
      .send({
        fullName: "X",
        email: "correo-invalido",
        password: "123",
        role: "OTRO"
      });
    expect(badRes.status).toBe(400);

    await request(app)
      .post("/api/v1/auth/register")
      .send({
        fullName: "Ana",
        email: "ana@test.com",
        password: "password123",
        role: "PRESTAMISTA"
      });

    const dupRes = await request(app)
      .post("/api/v1/auth/register")
      .send({
        fullName: "Ana 2",
        email: "ANA@test.com",
        password: "password123",
        role: "PRESTAMISTA"
      });
    expect(dupRes.status).toBe(409);
    expect(dupRes.body.error).toBe("EMAIL_ALREADY_EXISTS");
  });

  test("login valido, credenciales invalidas (401), GET /users/me y POST /auth/logout", async () => {
    const reg = await request(app)
      .post("/api/v1/auth/register")
      .send({
        fullName: "Luis",
        email: "luis@test.com",
        password: "secret123",
        role: "PRESTAMISTA"
      });

    const badLogin = await request(app)
      .post("/api/v1/auth/login")
      .send({ email: "luis@test.com", password: "wrong" });
    expect(badLogin.status).toBe(401);

    const okLogin = await request(app)
      .post("/api/v1/auth/login")
      .send({ email: "luis@test.com", password: "secret123" });
    expect(okLogin.status).toBe(200);
    const token = okLogin.body.token;

    const unauthMe = await request(app).get("/api/v1/users/me");
    expect(unauthMe.status).toBe(401);

    const me = await request(app)
      .get("/api/v1/users/me")
      .set("Authorization", `Bearer ${token}`);
    expect(me.status).toBe(200);
    expect(me.body.user.email).toBe("luis@test.com");

    // Registrar token FCM y cerrar sesion removiendolo
    await request(app)
      .post("/api/v1/devices")
      .set("Authorization", `Bearer ${token}`)
      .send({ token: "fcm-tok-1", platform: "android" });
    expect(mockState.devices).toHaveLength(1);

    const logoutRes = await request(app)
      .post("/api/v1/auth/logout")
      .set("Authorization", `Bearer ${token}`)
      .send({ token: "fcm-tok-1" });
    expect(logoutRes.status).toBe(200);
    expect(mockState.devices).toHaveLength(0);
    expect(reg.status).toBe(201);
  });
});
