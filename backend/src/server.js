const app = require("./app");
const { env, validateRequiredEnv } = require("./config/env");
const { initDatabase } = require("./config/database");

async function startServer() {
  validateRequiredEnv();
  await initDatabase();

  app.listen(env.port, () => {
    console.log(`Mis Prestamos API activa en puerto ${env.port}`);
  });
}

startServer().catch((error) => {
  console.error("Error fatal al iniciar el servidor:", error.message);
  process.exit(1);
});
