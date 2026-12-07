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

async function registerUser(fullName, email, role) {
  const res = await request(app)
    .post("/api/v1/auth/register")
    .send({ fullName, email, password: "password123", role });
  return res.body;
}

describe("Loans API", () => {
  let lender;
  let otherLender;
  let borrower;

  beforeEach(async () => {
    mockState.users = [];
    mockState.devices = [];
    mockState.loans = [];
    jest.clearAllMocks();

    lender = await registerUser("Ana", "ana@test.com", "PRESTAMISTA");
    otherLender = await registerUser("Pedro", "pedro@test.com", "PRESTAMISTA");
    borrower = await registerUser("Carlos", "carlos@test.com", "PRESTATARIO");
  });

  test("permite crear solo a PRESTAMISTA, valida fechas y rechaza duplicado activo (409)", async () => {
    const forbidden = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({
        itemName: "Laptop",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        promisedReturnDate: "2026-12-20"
      });
    expect(forbidden.status).toBe(403);

    const invalidDate = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        itemName: "Laptop",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        loanDate: "2026-12-10",
        promisedReturnDate: "2026-12-05"
      });
    expect(invalidDate.status).toBe(400);

    const created = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        itemName: "Laptop Dell",
        description: "Con cargador",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        loanDate: "2026-12-01",
        promisedReturnDate: "2026-12-20"
      });
    expect(created.status).toBe(201);

    const dup = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        itemName: "  laptop dell ",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        loanDate: "2026-12-01",
        promisedReturnDate: "2026-12-21"
      });
    expect(dup.status).toBe(409);
  });

  test("includeReturned, /history, /stats con clave stats, returnLatitude/returnLongitude, PUT bloqueado y DELETE", async () => {
    // Prestamo activo futuro
    const l1 = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        itemName: "Taladro",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        loanDate: "2026-12-01",
        promisedReturnDate: "2099-12-20"
      });

    // Prestamo vencido
    const l2 = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        itemName: "Escalera",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        loanDate: "2020-01-01",
        promisedReturnDate: "2020-01-10"
      });

    // Otro prestamista no puede editar o devolver
    const forbiddenEdit = await request(app)
      .put(`/api/v1/loans/${l1.body.loan.id}`)
      .set("Authorization", `Bearer ${otherLender.token}`)
      .send({
        itemName: "Taladro",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        promisedReturnDate: "2099-12-25"
      });
    expect(forbiddenEdit.status).toBe(403);

    // Devolucion con returnLatitude y returnLongitude
    const retRes = await request(app)
      .patch(`/api/v1/loans/${l1.body.loan.id}/return`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        actualReturnDate: "2026-12-06",
        latitude: 16.7516,
        longitude: -93.1161
      });
    expect(retRes.status).toBe(200);
    expect(retRes.body.loan.status).toBe("DEVUELTO");
    expect(retRes.body.loan.returnLatitude).toBeCloseTo(16.7516, 4);
    expect(retRes.body.loan.returnLongitude).toBeCloseTo(-93.1161, 4);

    // PUT bloqueado si ya esta devuelto
    const editReturned = await request(app)
      .put(`/api/v1/loans/${l1.body.loan.id}`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        itemName: "Taladro",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        promisedReturnDate: "2099-12-25"
      });
    expect(editReturned.status).toBe(400);
    expect(editReturned.body.error).toBe("LOAN_ALREADY_RETURNED");

    // GET /loans sin includeReturned excluye devuelto; con includeReturned=true lo incluye
    const onlyActive = await request(app)
      .get("/api/v1/loans")
      .set("Authorization", `Bearer ${lender.token}`);
    expect(onlyActive.body.loans).toHaveLength(1);
    expect(onlyActive.body.loans[0].id).toBe(l2.body.loan.id);

    const withReturned = await request(app)
      .get("/api/v1/loans?includeReturned=true")
      .set("Authorization", `Bearer ${lender.token}`);
    expect(withReturned.body.loans).toHaveLength(2);

    // /history
    const historyRes = await request(app)
      .get("/api/v1/loans/history")
      .set("Authorization", `Bearer ${borrower.token}`);
    expect(historyRes.status).toBe(200);
    expect(historyRes.body.loans).toHaveLength(1);
    expect(historyRes.body.loans[0].returnLatitude).toBeCloseTo(16.7516, 4);

    // /stats verifica objeto "stats"
    const statsRes = await request(app)
      .get("/api/v1/loans/stats")
      .set("Authorization", `Bearer ${lender.token}`);
    expect(statsRes.status).toBe(200);
    expect(statsRes.body.stats).toEqual({
      activeCount: 0,
      overdueCount: 1,
      returnedCount: 1
    });

    // Delete
    const forbiddenDel = await request(app)
      .delete(`/api/v1/loans/${l2.body.loan.id}`)
      .set("Authorization", `Bearer ${otherLender.token}`);
    expect(forbiddenDel.status).toBe(403);

    const delRes = await request(app)
      .delete(`/api/v1/loans/${l2.body.loan.id}`)
      .set("Authorization", `Bearer ${lender.token}`);
    expect(delRes.status).toBe(200);
  });

  test("libera articulo de catalogo al devolver prestamo y permite calificar 1-5 estrellas", async () => {
    const pubRes = await request(app)
      .post("/api/v1/catalog")
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        title: "Proyector Epson",
        category: "Audiovisual",
        condition: "Bueno",
        specifications: "HDMI 3000 lumenes"
      });
    const itemId = pubRes.body.item.id;

    await request(app)
      .post(`/api/v1/catalog/${itemId}/request`)
      .set("Authorization", `Bearer ${borrower.token}`);

    await request(app)
      .patch(`/api/v1/catalog/${itemId}/approve`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({ promisedReturnDate: "2099-12-20" });

    const createdLoanId = mockState.loans[0].id;

    // Devolver el prestamo debe liberar el articulo en catalogo
    const retRes = await request(app)
      .patch(`/api/v1/loans/${createdLoanId}/return`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({});
    expect(retRes.status).toBe(200);
    expect(retRes.body.loan.status).toBe("DEVUELTO");
    expect(mockState.catalog_items[0].availability).toBe("AVAILABLE");
    expect(mockState.catalog_items[0].requested_by_email).toBeNull();

    // Calificar 1-5 estrellas (prestamista califica prestatario y prestatario califica prestamista)
    const rateBorrower = await request(app)
      .patch(`/api/v1/loans/${createdLoanId}/rate`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({ rating: 5 });
    expect(rateBorrower.status).toBe(200);
    expect(rateBorrower.body.loan.borrowerRating).toBe(5);

    const rateLender = await request(app)
      .patch(`/api/v1/loans/${createdLoanId}/rate`)
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({ rating: 4 });
    expect(rateLender.status).toBe(200);
    expect(rateLender.body.loan.lenderRating).toBe(4);
  });
});
