# Mis Prestamos MVP

Producto Minimo Viable para la gestion de prestamos de objetos personales con roles diferenciados, API REST propia, aplicacion Android nativa en Kotlin con Jetpack Compose, persistencia local en Room, notificaciones push con Firebase Cloud Messaging e integracion de tres tipos de hardware.

## Estructura del repositorio

- `android/`: Aplicacion Android nativa (Compose-First, MVVM, Clean Architecture por feature, Hilt, Retrofit 3, kotlinx.serialization, OkHttp, Room, DataStore, FCM y Hardware).
- `backend/`: API REST propia con autenticacion JWT, autorizacion por roles, persistencia en servidor, documentacion OpenAPI/Swagger y envio de notificaciones con Firebase Admin SDK.
- `docs/`: Documento de Ingenieria de Requerimientos, procesos de negocio, historias de usuario, priorizacion MoSCoW y wireframes.

## URL de la API

- Produccion (HTTPS): `https://mis-prestamos-api.onrender.com/api/v1/`
- Documentacion OpenAPI: `https://mis-prestamos-api.onrender.com/api-docs`

## Requisitos de ejecucion

### Aplicacion Android

1. Abrir la carpeta `android/` en Android Studio.
2. Verificar SDK 35 instalado y JDK 21 configurado.
3. Sincronizar Gradle y ejecutar en un dispositivo o emulador con API 26 o superior.

### Backend

1. Ingresar a la carpeta `backend/`.
2. Configurar las variables de entorno definidas en `.env.example`.
3. Instalar dependencias y ejecutar el servidor segun las instrucciones agregadas en el modulo backend.

## Plan de construccion por commits

1. Inicializacion de arquitectura base feature-first, configuracion Gradle con Version Catalog, capa de red, sesion y documentacion de requerimientos.
2. Implementacion de la API REST propia con JWT, autorizacion por roles, Swagger y Firebase Admin SDK.
3. Implementacion de autenticacion, roles diferenciados y modulo Contactame.
4. Implementacion del proceso principal de prestamos y persistencia offline con Room.
5. Integracion de hardware (Camara, GPS y Actuador haptico) bajo Clean Architecture.
6. Implementacion de prorrogas entre roles, historial estadistico y notificaciones push FCM.
7. Pruebas unitarias de casos de uso y ViewModel con fakes y verificacion final.
