# Ingenieria de Requerimientos - Mis Prestamos MVP

## 1. Descripcion del negocio

Mis Prestamos es una plataforma movil orientada a personas y comunidades academicas o laborales que prestan y solicitan objetos fisicos (libros, herramientas, dispositivos electronicos, equipo de laboratorio o articulos personales) y necesitan un registro confiable, compartido y trazable.

El sistema resuelve la perdida de control sobre que objeto se presto, a quien, en que estado se entrego, donde se realizo la entrega y cuando debe devolverse. A diferencia de una lista local aislada, el MVP integra una API REST propia con dos roles de usuario, evidencia multimedia y geografica mediante hardware del dispositivo, notificaciones push ante eventos reales de negocio y consulta sin conexion mediante almacenamiento local en Room.

## 2. Matriz Rol x Funcionalidad

| Funcionalidad | Prestamista (LENDER) | Prestatario (BORROWER) |
| --- | --- | --- |
| Registro e inicio de sesion contra API | Si | Si |
| Consulta de perfil autenticado (users/me) | Si | Si |
| Registro y desasociacion de token FCM (devices) | Si | Si |
| Crear, editar y eliminar prestamos no devueltos | Si | No |
| Capturar foto de evidencia del objeto (Camara) | Si | Si |
| Registrar ubicacion de entrega o devolucion (GPS) | Si | Si |
| Recibir confirmacion tactil de operaciones (Actuador) | Si | Si |
| Consultar listado de prestamos activos y vencidos | Si (otorgados) | Si (recibidos) |
| Consultar detalle del prestamo y dias restantes | Si | Si |
| Buscar y filtrar prestamos por objeto, persona o estado | Si | Si |
| Marcar prestamo como devuelto | Si | No |
| Solicitar prorroga de fecha de devolucion | No | Si |
| Aprobar o rechazar solicitudes de prorroga | Si | No |
| Consultar historial inmutable de prestamos devueltos | Si | Si |
| Consultar estadisticas de prestamos (activos, vencidos, recuperados) | Si | Si |
| Consulta offline de prestamos en cache local (Room) | Si | Si |
| Enviar formulario de soporte y abrir Correo, Telefono o WhatsApp | Si | Si |

## 3. Procesos de negocio

### Proceso 1: Registro y asignacion de prestamo con evidencia de hardware

Actores: Prestamista, Prestatario, Backend API, FCM.

Flujo:
1. El Prestamista inicia sesion y accede a su panel principal.
2. Selecciona registrar nuevo prestamo y captura nombre del objeto, descripcion, prestatario destinatario, fecha de prestamo, fecha prometida de devolucion y notas.
3. Opcionalmente captura una fotografia del estado fisico del objeto usando el hardware de Camara y obtiene las coordenadas actuales de entrega mediante el hardware GPS.
4. El ViewModel delega al caso de uso de registro, el cual valida campos obligatorios, coherencia de fechas y ausencia de prestamo activo duplicado para el mismo objeto.
5. La capa de datos envia la peticion autenticada al endpoint `POST /api/v1/loans`.
6. El servidor persiste el prestamo con estado inicial ACTIVO, actualiza la respuesta y envia una notificacion push mediante Firebase Admin SDK al dispositivo registrado del Prestatario.
7. La aplicacion actualiza la cache local en Room, ejecuta confirmacion haptica con el Actuador y muestra el prestamo en la lista ordenada.

### Proceso 2: Seguimiento, solicitud de prorroga y cierre por devolucion

Actores: Prestatario, Prestamista, Backend API, FCM.

Flujo:
1. El Prestatario inicia sesion en su panel diferenciado y visualiza sus prestamos recibidos con estado calculado dinamicamente (ACTIVO o VENCIDO) y dias restantes o de retraso.
2. Si necesita mas tiempo, abre el detalle del prestamo y registra una solicitud de prorroga indicando la nueva fecha propuesta y el motivo (`POST /api/v1/extensions`).
3. El backend valida que el prestamo siga abierto y envia una notificacion push FCM al Prestamista.
4. El Prestamista toca la notificacion push, navega directamente a la pantalla de gestion de prorrogas o detalle del prestamo y decide aprobar o rechazar (`PATCH /api/v1/extensions/:id`).
5. Si aprueba, el backend actualiza la fecha prometida del prestamo y notifica por FCM al Prestatario; si rechaza, notifica el motivo.
6. Al entregarse fisicamente el objeto, el Prestamista confirma la devolucion (`PATCH /api/v1/loans/:id/return`) registrando ubicacion GPS opcional y fecha real de devolucion.
7. El prestamo pasa a estado DEVUELTO, se dispara confirmacion haptica con el Actuador, se envia notificacion push de cierre al Prestatario y el registro pasa al historial inmutable.

### Proceso 3: Historial inmutable, consulta offline y soporte (Contactame)

Actores: Prestamista, Prestatario, Room, Backend API.

Flujo:
1. Cualquier usuario autenticado consulta la pantalla de historial y estadisticas (`GET /api/v1/loans/history` y `GET /api/v1/loans/stats`).
2. Cada respuesta remota se almacena en la base local Room; si el dispositivo pierde conectividad, la pantalla presenta los prestamos almacenados localmente con indicador de modo sin conexion y se sincroniza automaticamente al restablecer la red.
3. Si existe un problema con un prestamo o con la plataforma, el usuario accede a la pantalla Contactame.
4. Completa asunto y mensaje y envia la solicitud a `POST /api/v1/contact`, recibiendo confirmacion del servidor.
5. Desde la misma pantalla puede iniciar comunicacion directa por Correo electronico, Llamada telefonica o WhatsApp mediante Intents nativos de Android.

## 4. Historias de usuario y criterios de aceptacion

### HU-01: Registro de cuenta con seleccion de rol (Must)
Como usuario nuevo, quiero registrarme indicando nombre, correo, contrasena y rol (Prestamista o Prestatario), para acceder a las funciones correspondientes a mi perfil.
Criterios de aceptacion:
- Valida nombre no vacio, formato de correo y contrasena de minimo 6 caracteres en el ViewModel antes de llamar a la API.
- Muestra errores del servidor (por ejemplo correo duplicado 409) en la interfaz.
- Al completarse, guarda token y rol detras de la abstraccion de sesion y navega al flujo del rol elegido.

### HU-02: Inicio de sesion y persistencia de sesion (Must)
Como usuario registrado, quiero iniciar sesion con correo y contrasena, para mantener mi sesion activa incluso al cerrar y reabrir la aplicacion.
Criterios de aceptacion:
- Envia credenciales a `POST /api/v1/auth/login`.
- El token viaja automaticamente en el encabezado `Authorization: Bearer <token>` mediante OkHttp Interceptor.
- Al reabrir la app, redirige directamente al destino del rol guardado sin pedir credenciales nuevamente.

### HU-03: Cierre de sesion seguro y manejo de 401 (Must)
Como usuario autenticado, quiero cerrar mi sesion o ser redirigido si mi token expira, para proteger mi informacion.
Criterios de aceptacion:
- Al cerrar sesion, desasocia el token FCM en la API, limpia el almacenamiento local de sesion y limpia la pila de navegacion impidiendo volver con el boton Atras.
- Ante una respuesta HTTP 401 en cualquier endpoint protegido, la app limpia la sesion y navega al Login.

### HU-04: Navegacion diferenciada por rol (Must)
Como usuario del sistema, quiero visualizar destinos de navegacion acordes a mi rol, para operar unicamente los procesos autorizados.
Criterios de aceptacion:
- El rol PRESTAMISTA accede a Mis Prestamos, Solicitudes de Prorroga, Historial y Contactame, con capacidad de crear, editar, eliminar y devolver.
- El rol PRESTATARIO accede a Prestamos Recibidos, Mis Prorrogas, Historial y Contactame, sin acceso a rutas de administracion del prestamista.
- El backend refuerza la autorizacion devolviendo HTTP 403 ante accesos no permitidos.

### HU-05: Registrar un nuevo prestamo (Must)
Como Prestamista, quiero registrar un prestamo con objeto, descripcion, prestatario, fechas y notas, para formalizar la entrega.
Criterios de aceptacion:
- Rechaza objeto o persona vacios o compuestos solo por espacios (RN3).
- Rechaza fecha de devolucion prometida anterior a la fecha de prestamo (RN2).
- Impide registrar dos prestamos activos con el mismo nombre de objeto para el mismo prestamista (RN5).
- Nace en estado ACTIVO y actualiza inmediatamente la lista y la cache local.

### HU-06: Capturar foto de evidencia con la Camara (Must)
Como Prestamista, quiero fotografiar el objeto al registrar un prestamo, para conservar evidencia de su estado fisico.
Criterios de aceptacion:
- Solicita el permiso `CAMERA` en tiempo de ejecucion antes de abrir la camara.
- Maneja rechazo temporal y rechazo permanente mostrando acceso directo a Ajustes del sistema.
- Libera el recurso de camara al salir de la pantalla y asocia la URI capturada al prestamo.

### HU-07: Adjuntar ubicacion de entrega con GPS (Must)
Como Prestamista, quiero registrar las coordenadas GPS de la entrega del objeto, para documentar el lugar del prestamo.
Criterios de aceptacion:
- Solicita permisos `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION` en tiempo de ejecucion con manejo de rechazo permanente hacia Ajustes.
- Obtiene lecturas desde `GpsDataSource` y `GpsRepositoryImpl` mediante caso de uso.
- Cancela las actualizaciones de ubicacion automaticamente al salir de la pantalla.

### HU-08: Consultar lista de prestamos ordenada y con estados de UI (Must)
Como usuario autenticado, quiero ver mis prestamos no devueltos ordenados con vencidos primero y luego por fecha proxima, para priorizar recuperaciones.
Criterios de aceptacion:
- Muestra estado de carga, estado vacio informativo y estado de error con boton de reintento.
- Calcula el estado derivado (ACTIVO, VENCIDO, DEVUELTO) y los dias restantes o de retraso con la fecha actual (RN7, RN15).

### HU-09: Consultar prestamos sin conexion con Room (Must)
Como usuario autenticado, quiero consultar mis prestamos aun cuando no tenga conexion a internet, para revisar fechas y responsables en cualquier momento.
Criterios de aceptacion:
- Guarda en Room los prestamos descargados de la API.
- Al no haber red, despliega la informacion desde Room e informa al usuario.
- Al recuperar conectividad y recargar, sincroniza con el servidor y actualiza Room.

### HU-10: Ver detalle, editar y eliminar prestamo no devuelto (Must)
Como Prestamista, quiero consultar el detalle de un prestamo, editarlo si sigue abierto o eliminarlo previa confirmacion, para mantener datos exactos.
Criterios de aceptacion:
- Impide editar un prestamo en estado DEVUELTO (RN9).
- Solicita dialogo de confirmacion antes de eliminar un prestamo (RN10).

### HU-11: Marcar prestamo como devuelto con confirmacion haptica (Must)
Como Prestamista, quiero marcar un prestamo activo o vencido como devuelto, para cerrar el ciclo y moverlo al historial.
Criterios de aceptacion:
- Solo permite devolver prestamos en estado ACTIVO o VENCIDO (RN6).
- Registra fecha real de devolucion y dispara patron de vibracion mediante el hardware Actuador.
- El backend envia notificacion push de confirmacion al Prestatario.

### HU-12: Solicitar prorroga de devolucion (Must)
Como Prestatario, quiero solicitar una nueva fecha de devolucion indicando un motivo, para acordar una extension formal con el Prestamista.
Criterios de aceptacion:
- Valida que la nueva fecha sea posterior a la fecha prometida actual y que el motivo no este vacio.
- Registra la solicitud en estado PENDIENTE y dispara notificacion push FCM al Prestamista.

### HU-13: Aprobar o rechazar prorroga (Must)
Como Prestamista, quiero aprobar o rechazar las solicitudes de prorroga pendientes, para mantener control sobre los plazos.
Criterios de aceptacion:
- Si se aprueba, actualiza la fecha prometida del prestamo en el servidor y notifica por FCM al Prestatario.
- Si se rechaza, conserva la fecha original y notifica al Prestatario.

### HU-14: Notificaciones push FCM ante eventos de negocio (Must)
Como usuario autenticado, quiero recibir notificaciones push cuando se me asigna un prestamo, se solicita o resuelve una prorroga o se confirma una devolucion, para actuar oportunamente.
Criterios de aceptacion:
- Registra el token FCM en `POST /api/v1/devices` al iniciar sesion y lo elimina al cerrarla.
- Solicita `POST_NOTIFICATIONS` en contexto en Android 13+.
- Usa un canal de notificacion propio y al tocar la notificacion abre directamente la pantalla correspondiente del prestamo.

### HU-15: Buscar y filtrar prestamos (Must)
Como usuario autenticado, quiero buscar por nombre del objeto o de la persona y filtrar por estado, para localizar registros rapidamente.
Criterios de aceptacion:
- Filtra por coincidencia parcial en objeto o persona sin distinguir mayusculas (RN13).
- Permite alternar filtros de Todos, Activos y Vencidos.

### HU-16: Historial inmutable y estadisticas (Must)
Como usuario autenticado, quiero consultar mis prestamos devueltos ordenados del mas reciente al mas antiguo junto con un resumen numerico, para evaluar mi cumplimiento.
Criterios de aceptacion:
- Muestra solo prestamos DEVUELTOS ordenados por fecha real descendente (RN12).
- Presenta conteos de activos, vencidos y recuperados.

### HU-17: Contactame con formulario a API e Intents nativos (Must)
Como usuario autenticado, quiero enviar consultas o reportes de soporte desde la app y abrir correo, telefono o WhatsApp, para recibir atencion rapida.
Criterios de aceptacion:
- Envia asunto y mensaje a `POST /api/v1/contact` con validacion previa y confirmacion visual.
- Incluye accesos directos funcionales con Intents para Correo, Llamada y WhatsApp.

### HU-18: Exportacion de historial en CSV (Could)
Como Prestamista, quiero exportar mi historial de prestamos a un archivo externo, para conservar respaldos periodicos.
Criterios de aceptacion:
- Generacion de reporte estructurado fuera del alcance del primer release MVP.

## 5. Priorizacion MoSCoW (Delimitacion del MVP)

| Prioridad | Historias incluidas | Alcance en Release 1 (MVP) |
| --- | --- | --- |
| Must Have | HU-01 a HU-17 | Incluidas al 100% en el MVP entregado |
| Should Have | Recordatorio local complementario offline | Planificado para iteracion 1.1 |
| Could Have | HU-18 Exportacion CSV, tema oscuro manual | Backlog post-MVP |
| Won't Have (ahora) | Pagos en linea, multas monetarias automaticas | Fuera de alcance de este release |

## 6. Wireframes de pantallas Must

### W1. Login y Registro
```text
+-----------------------------------+
|         MIS PRESTAMOS             |
|                                   |
|  [ Correo electronico          ]  |
|  [ Contrasena                  ]  |
|  (En Registro: Nombre + Rol)      |
|  ( ) Prestamista  ( ) Prestatario |
|                                   |
|  [       INICIAR SESION        ]  |
|    No tienes cuenta? Registrate   |
+-----------------------------------+
```

### W2. Lista Principal de Prestamos (Prestamista / Prestatario)
```text
+-----------------------------------+
| Mis Prestamos           [Salir]   |
| [ Buscar objeto o persona...   ]  |
| [Todos] [Activos] [Vencidos]      |
| (Banner modo sin conexion si API) |
| +-------------------------------+ |
| | Taladro Bosch       [VENCIDO] | |
| | Juan Perez - Vencido hace 2 d | |
| +-------------------------------+ |
| +-------------------------------+ |
| | Libro Clean Code     [ACTIVO] | |
| | Ana Lopez - Vence en 3 dias   | |
| +-------------------------------+ |
|                             (+)   |
| [Prestamos][Prorrogas][Hist][Con] |
+-----------------------------------+
```

### W3. Formulario de Registro / Edicion (Hardware Camara + GPS)
```text
+-----------------------------------+
| <- Nuevo Prestamo                 |
| [ Nombre del objeto            ]  |
| [ Descripcion                  ]  |
| [ Correo o nombre prestatario  ]  |
| [ Fecha prestamo | Fecha dev.  ]  |
| [ Notas                        ]  |
| [ Tomar Foto (Camara)          ]  |
| [ Capturar Ubicacion (GPS)     ]  |
| Lat: 16.7516  Lng: -93.1029       |
| [       GUARDAR PRESTAMO       ]  |
+-----------------------------------+
```

### W4. Detalle del Prestamo
```text
+-----------------------------------+
| <- Detalle del Prestamo           |
| [      Foto del objeto         ]  |
| Taladro Bosch           [ACTIVO]  |
| Prestatario: Juan Perez           |
| Entrega: 2026-11-25               |
| Prometida: 2026-12-05 (5 dias)    |
| Ubicacion: 16.7516, -93.1029      |
|                                   |
| (Prestamista)                     |
| [ Marcar Devuelto ] [ Editar ]    |
| [ Eliminar ]                      |
| (Prestatario)                     |
| [ Solicitar Prorroga ]            |
+-----------------------------------+
```

### W5. Gestion de Prorrogas
```text
+-----------------------------------+
| Solicitudes de Prorroga           |
| +-------------------------------+ |
| | Taladro Bosch     [PENDIENTE] | |
| | Nueva fecha: 2026-12-10       | |
| | Motivo: Sigo en reparacion    | |
| | [ Aprobar ]     [ Rechazar ]  | |
| +-------------------------------+ |
| [Prestamos][Prorrogas][Hist][Con] |
+-----------------------------------+
```

### W6. Historial y Estadisticas
```text
+-----------------------------------+
| Historial y Estadisticas          |
| [Activos: 4] [Venc: 1] [Rec: 12]  |
| +-------------------------------+ |
| | Multimetro         [DEVUELTO] | |
| | Carlos Ruiz - Dev: 2026-11-28 | |
| +-------------------------------+ |
| [Prestamos][Prorrogas][Hist][Con] |
+-----------------------------------+
```

### W7. Contactame
```text
+-----------------------------------+
| Contactame y Soporte              |
| [ Asunto                       ]  |
| [ Mensaje                      ]  |
| [      ENVIAR A SOPORTE        ]  |
|                                   |
| Contacto directo:                 |
| [ Correo ] [ Telefono ] [WA]      |
| [Prestamos][Prorrogas][Hist][Con] |
+-----------------------------------+
```
