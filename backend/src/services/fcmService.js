const { pool } = require("../config/database");
const { getFirebaseMessaging } = require("../config/firebase");

async function sendPushToUser(userId, title, body, dataPayload = {}) {
  if (!userId) {
    return { sent: false, reason: "missing_user_id" };
  }

  const messaging = getFirebaseMessaging();
  if (!messaging) {
    return { sent: false, reason: "firebase_not_configured" };
  }

  const result = await pool.query(
    "SELECT fcm_token FROM devices WHERE user_id = $1",
    [userId]
  );

  const tokens = result.rows.map((row) => row.fcm_token).filter(Boolean);
  if (tokens.length === 0) {
    return { sent: false, reason: "no_registered_devices" };
  }

  const stringData = {};
  for (const [key, value] of Object.entries(dataPayload)) {
    if (value !== null && value !== undefined) {
      stringData[key] = String(value);
    }
  }

  try {
    const response = await messaging.sendEachForMulticast({
      tokens,
      notification: {
        title,
        body
      },
      data: stringData,
      android: {
        priority: "high",
        notification: {
          channelId: "mis_prestamos_events"
        }
      }
    });

    const invalidTokens = [];
    response.responses.forEach((item, index) => {
      if (!item.success && item.error) {
        const code = item.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token"
        ) {
          invalidTokens.push(tokens[index]);
        }
      }
    });

    if (invalidTokens.length > 0) {
      await pool.query(
        "DELETE FROM devices WHERE fcm_token = ANY($1::text[])",
        [invalidTokens]
      );
    }

    return {
      sent: response.successCount > 0,
      successCount: response.successCount,
      failureCount: response.failureCount
    };
  } catch (error) {
    console.error("Error enviando notificacion FCM:", error.message);
    return { sent: false, reason: error.message };
  }
}

module.exports = {
  sendPushToUser
};
