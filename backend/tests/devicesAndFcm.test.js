const request = require("supertest");
const { createMockDbState, createMockPool } = require("./helpers/mockBackend");

const mockState = createMockDbState();
const mockPool = createMockPool(mockState);
const mockMessaging = {
  sendEachForMulticast: jest.fn(async ({ tokens }) => ({
    successCount: tokens.length > 0 ? 1 : 0,
    failureCount: tokens.length > 1 ? tokens.length - 1 : 0,
    responses: tokens.map((_, idx) =>
      idx === 0
        ? { success: true }
        : {
            success: false,
            error: { code: "messaging/registration-token-not-registered" }
          }
    )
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
const { sendPushToUser } = require("../src/services/fcmService");

describe("Devices & FCM Service", () => {
  beforeEach(() => {
    mockState.users = [];
    mockState.devices = [];
    jest.clearAllMocks();
  });

  test("registra, actualiza y desvincula tokens FCM y envia payload con channelId mis_prestamos_events", async () => {
    const reg = await request(app)
      .post("/api/v1/auth/register")
      .send({
        fullName: "Ana",
        email: "ana@test.com",
        password: "password123",
        role: "PRESTAMISTA"
      });
    const token = reg.body.token;
    const userId = reg.body.user.id;

    const dev1 = await request(app)
      .post("/api/v1/devices")
      .set("Authorization", `Bearer ${token}`)
      .send({ token: "valid-fcm-token", platform: "android" });
    expect(dev1.status).toBe(201);

    const dev2 = await request(app)
      .post("/api/v1/devices")
      .set("Authorization", `Bearer ${token}`)
      .send({ token: "stale-fcm-token", platform: "android" });
    expect(dev2.status).toBe(201);
    expect(mockState.devices).toHaveLength(2);

    const pushResult = await sendPushToUser(userId, "Titulo", "Cuerpo", {
      type: "LOAN_CREATED",
      loanId: "loan-1",
      targetScreen: "loan_detail/loan-1"
    });

    expect(pushResult.sent).toBe(true);
    expect(mockMessaging.sendEachForMulticast).toHaveBeenCalledWith(
      expect.objectContaining({
        android: expect.objectContaining({
          priority: "high",
          notification: expect.objectContaining({
            channelId: "mis_prestamos_events"
          })
        })
      })
    );

    // El token invalido debio limpiarse automaticamente
    expect(mockState.devices.map((d) => d.fcm_token)).toEqual(["valid-fcm-token"]);

    const delRes = await request(app)
      .delete("/api/v1/devices/valid-fcm-token")
      .set("Authorization", `Bearer ${token}`);
    expect(delRes.status).toBe(200);
    expect(mockState.devices).toHaveLength(0);
  });
});
