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

describe("Extensions API", () => {
  let lender;
  let borrower;
  let otherBorrower;
  let loanId;

  beforeEach(async () => {
    mockState.users = [];
    mockState.devices = [];
    mockState.loans = [];
    mockState.loan_extensions = [];
    mockState.transactionLog = [];
    mockState.failNextLoanUpdateInTx = false;
    jest.clearAllMocks();

    lender = await registerUser("Ana", "ana@test.com", "PRESTAMISTA");
    borrower = await registerUser("Carlos", "carlos@test.com", "PRESTATARIO");
    otherBorrower = await registerUser("Otro", "otro@test.com", "PRESTATARIO");

    const loanRes = await request(app)
      .post("/api/v1/loans")
      .set("Authorization", `Bearer ${lender.token}`)
      .send({
        itemName: "Proyector Epson",
        borrowerName: "Carlos",
        borrowerEmail: "carlos@test.com",
        loanDate: "2026-12-01",
        promisedReturnDate: "2026-12-10"
      });
    loanId = loanRes.body.loan.id;
  });

  test("valida fecha, permisos, conflicto 409 pendiente y aprobacion atomica con transaccion", async () => {
    const wrongUser = await request(app)
      .post("/api/v1/extensions")
      .set("Authorization", `Bearer ${otherBorrower.token}`)
      .send({ loanId, requestedDate: "2026-12-15", reason: "Necesito mas tiempo" });
    expect(wrongUser.status).toBe(403);

    const invalidDate = await request(app)
      .post("/api/v1/extensions")
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({ loanId, requestedDate: "2026-12-10", reason: "Misma fecha" });
    expect(invalidDate.status).toBe(400);

    const created = await request(app)
      .post("/api/v1/extensions")
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({ loanId, requestedDate: "2026-12-18", reason: "Entrega pendiente" });
    expect(created.status).toBe(201);
    const extId = created.body.extension.id;

    // 409 si ya existe pendiente
    const conflict = await request(app)
      .post("/api/v1/extensions")
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({ loanId, requestedDate: "2026-12-20", reason: "Otra" });
    expect(conflict.status).toBe(409);

    // Aprobar actualiza loan.promisedReturnDate dentro de BEGIN/COMMIT
    const approveRes = await request(app)
      .patch(`/api/v1/extensions/${extId}`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({ approve: true, responseNote: "Aceptado sin problema" });
    expect(approveRes.status).toBe(200);
    expect(approveRes.body.extension.status).toBe("APROBADA");
    expect(approveRes.body.extension.responseNote).toBe("Aceptado sin problema");
    expect(approveRes.body.loan.promisedReturnDate).toBe("2026-12-18");
    expect(mockState.transactionLog).toEqual(["BEGIN", "COMMIT"]);
  });

  test("rechaza prorroga con nota y hace ROLLBACK si falla transaccion", async () => {
    const ext1 = await request(app)
      .post("/api/v1/extensions")
      .set("Authorization", `Bearer ${borrower.token}`)
      .send({ loanId, requestedDate: "2026-12-20", reason: "Trabajo" });

    // Simular fallo en segundo UPDATE para verificar rollback
    mockState.failNextLoanUpdateInTx = true;
    const failRes = await request(app)
      .patch(`/api/v1/extensions/${ext1.body.extension.id}`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({ approve: true });
    expect(failRes.status).toBe(500);
    expect(mockState.transactionLog).toEqual(["BEGIN", "ROLLBACK"]);
    expect(mockState.loan_extensions[0].status).toBe("PENDIENTE");

    // Ahora rechazar con nota
    const rejectRes = await request(app)
      .patch(`/api/v1/extensions/${ext1.body.extension.id}`)
      .set("Authorization", `Bearer ${lender.token}`)
      .send({ approve: false, responseNote: "Lo necesito antes" });
    expect(rejectRes.status).toBe(200);
    expect(rejectRes.body.extension.status).toBe("RECHAZADA");
    expect(rejectRes.body.extension.responseNote).toBe("Lo necesito antes");
    expect(rejectRes.body.loan.promisedReturnDate).toBe("2026-12-10");
  });
});
