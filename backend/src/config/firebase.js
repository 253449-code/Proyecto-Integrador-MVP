const admin = require("firebase-admin");
const { env } = require("./env");

let messagingInstance = null;
let initialized = false;

function getFirebaseMessaging() {
  if (initialized) {
    return messagingInstance;
  }
  initialized = true;

  try {
    let credential = null;

    if (env.firebaseServiceAccountJson) {
      const parsed = JSON.parse(env.firebaseServiceAccountJson);
      if (parsed && typeof parsed.private_key === "string") {
        parsed.private_key = parsed.private_key.replace(/\\n/g, "\n");
      }
      credential = admin.credential.cert(parsed);
    } else if (env.firebaseProjectId && env.firebaseClientEmail && env.firebasePrivateKey) {
      credential = admin.credential.cert({
        projectId: env.firebaseProjectId,
        clientEmail: env.firebaseClientEmail,
        privateKey: env.firebasePrivateKey.replace(/\\n/g, "\n")
      });
    }

    if (!credential) {
      return null;
    }

    if (admin.apps.length === 0) {
      admin.initializeApp({ credential });
    }

    messagingInstance = admin.messaging();
    return messagingInstance;
  } catch (error) {
    console.error("Error inicializando Firebase Admin SDK:", error.message);
    return null;
  }
}

module.exports = {
  getFirebaseMessaging
};
