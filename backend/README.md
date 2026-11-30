# Backend API - Mis Prestamos MVP

API REST construida con Node.js, Express, PostgreSQL, JWT, OpenAPI (Swagger) y Firebase Admin SDK.

## Ejecucion local

1. Copiar `.env.example` a `.env` y colocar `DATABASE_URL` y `JWT_SECRET`.
2. Ejecutar `npm install`.
3. Ejecutar `npm start`.
4. Abrir `http://localhost:3000/api-docs` para probar todos los endpoints.

## Despliegue en Render (HTTPS)

1. Crear base de datos PostgreSQL en Neon o Render y copiar `DATABASE_URL`.
2. Crear Web Service en Render apuntando a la carpeta `backend`.
3. Configurar Build Command `npm install` y Start Command `npm start`.
4. Definir las variables de entorno `DATABASE_URL`, `DATABASE_SSL=true`, `JWT_SECRET`, `NODE_ENV=production` y, cuando se active FCM, `FIREBASE_SERVICE_ACCOUNT_JSON`.
