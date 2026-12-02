# Documentación técnica — Master Martini

Sistema compuesto por una **app Android** (este repositorio) y un **backend de microservicios con sitio web** ([OscarMs1/Master-Martini](https://github.com/OscarMs1/Master-Martini)). Ambos usan la misma API y la misma base de datos, así que un pedido hecho en el teléfono aparece en la web y al revés.

> Proyecto académico (Duoc UC). El pago es **simulado**: no se cobra dinero real.

---

## 1. Visión general

```text
┌──────────── App Android ────────────┐        ┌──────── Navegador ────────┐
│ Kotlin · Jetpack Compose · MVVM     │        │ React 19 · Vite           │
│ Retrofit + JWT (Bearer)             │        │ Cookie de sesión + CSRF   │
└──────────────┬──────────────────────┘        └────────────┬──────────────┘
               │  http://10.0.2.2:8095 (emulador)            │ http://localhost:8095
               └────────────────────┬───────────────────────┘
                                    ▼
                    Nginx (contenedor frontend, puerto 8095)
                                    │ /api/*
                                    ▼
                     auth-usuarios  — puerta de entrada (gateway)
                     sesiones, JWT, usuarios, direcciones
                     │
                     ├─► catalogo         productos, stock, reseñas, imágenes y videos   (mm_catalog)
                     ├─► pedidos          compras, pago simulado y seguimiento           (mm_orders)
                     ├─► clases-contacto  clases, inscripciones, contacto, asistente     (mm_classes)
                     │                    └──► API de Claude
                     └─► contenidos       fichas, recetas, cursos y asesorías            (mm_content)

                     Cada servicio guarda sus datos en su propio esquema de MySQL 8.4 (auth-usuarios en mm_auth).
```

La app también consulta una API pública externa, **TheMealDB**, para las recetas del mundo.

| Componente | Tecnología |
|---|---|
| App móvil | Kotlin 2.0, Jetpack Compose (BOM 2024.12), Material 3, minSdk 26, targetSdk 35 |
| Web | React 19, Vite 7, React Router 7, Bootstrap 5, TipTap, GSAP |
| Backend | Java 25, Spring Boot 3.5, Spring Security, Spring Data JPA |
| Base de datos | MySQL 8.4, un esquema por microservicio |
| Asistente virtual | API de Claude (Anthropic), modelo `claude-haiku-5-5` |
| Infraestructura | Docker Compose, Nginx; opcional AWS (EC2 + S3) |
| Documentación API | Swagger / OpenAPI en `http://localhost:8095/swagger-ui.html` |

---

## 2. App Android

### 2.1 Arquitectura

Arquitectura **MVVM** en capas, con inyección de dependencias manual:

```text
Pantalla (Composable)  ──eventos──►  ViewModel  ──►  Repositorio  ──►  Room / DataStore / API
        ▲                                │
        └──────── StateFlow (estado) ────┘
```

| Capa | Paquete | Responsabilidad |
|---|---|---|
| UI | `ui/screens/*`, `ui/components`, `ui/theme` | Pantallas Compose sin lógica de negocio; observan `StateFlow` con `collectAsStateWithLifecycle` |
| Navegación | `ui/navigation/AppNavigation.kt` | `NavHost`, barra inferior, botón del asistente y transiciones |
| ViewModels | `ui/screens/**/…ViewModel.kt` | Estado de cada pantalla, validación de formularios, llamadas a repositorios |
| Fábrica | `ui/AppViewModelProvider.kt` | Crea cada ViewModel con sus repositorios |
| Dominio | `domain/` | Reglas puras y testeables: validadores, recomendaciones del carrito, texto del asistente, HTML de reseñas, estados y transiciones de pedidos y asesorías (`StatusFlows.kt`) |
| Datos | `data/repository` | Fuente única de datos para los ViewModels |
| Remoto | `data/remote` | Retrofit (`MasterMartiniApi`, `ApiClient`, `MealDbClient`), tokens |
| Local | `data/local` | Room (`AppDatabase` v3), DataStore (preferencias), catálogo de regiones |
| Dispositivo | `device/` | Notificaciones, fotos (cámara/galería), compartir, llamar |
| Contenedor | `AppContainer.kt` | Crea una sola vez cada repositorio y lo comparte |

### 2.2 Pantallas y rutas

| Ruta | Pantalla |
|---|---|
| `login`, `register` | Inicio de sesión y registro |
| `home` | Inicio (video, recetas destacadas, accesos) |
| `learn?tab=&category=`, `learn/detail/{id}` | Aprende: contenidos y detalle |
| `learn/world`, `learn/world/{id}` | Recetas del mundo (TheMealDB, traducidas con ML Kit) |
| `catalog`, `catalog/product/{id}/reviews` | Catálogo, favoritos y reseñas |
| `admin` | Panel de administración: resumen y secciones (solo rol ADMIN) |
| `catalog/admin` | Panel → Productos |
| `admin/orders` | Panel → Pedidos: filtro, búsqueda, detalle y cambio de estado |
| `admin/content`, `admin/content/edit?id=` | Panel → Aprende: lista y formulario de contenidos |
| `admin/advisories` | Panel → Asesorías: solicitudes y ofertas |
| `quote` | Carrito y compra (pago simulado) |
| `services`, `booking/{id}` | Clases, cursos y asesorías; inscripción y solicitud de asesoría (`id` = `asesoria-{id}`) |
| `account`, `profile/edit`, `account/addresses` | Cuenta, perfil y direcciones |
| `assistant` | Asistente virtual «Martini» |

La barra inferior tiene cuatro pestañas: Inicio, Aprende, Catálogo y Cuenta. Servicios (clases, cursos y asesorías) se abre desde Inicio; el panel de administración, desde Cuenta.

### 2.3 Persistencia local

| Almacenamiento | Contenido |
|---|---|
| **Room** (`AppDatabase`, versión 3) | `users`, `quote_items` (carrito), `quotes` (copia de los pedidos; desde la v3 con la columna `orderStatus`), `reservations` (sin uso: se conserva para no borrar datos) |
| **DataStore** | Usuario activo, alto contraste, tamaño de texto, favoritos de Aprende y módulos completados de los cursos (por slug) |
| **Memoria** | Contenido de Aprende y asesorías (`ContentRepository`), solicitudes e inscripciones del usuario y datos del panel de administración. Se descargan al iniciar y con «Reintentar» o deslizar hacia abajo; sin conexión se muestra el error, no datos de ejemplo |
| **TokenStore** | Access token en memoria; refresh token cifrado con AES usando una llave del **Android Keystore** |
| **assets** | Regiones y comunas de Chile (16 regiones), editor TipTap empaquetado |
| **res/raw** | `templado_chocolate.mp4`: respaldo sin conexión del video de templado (`v-templado`) |

Migración **2 → 3** (`AppDatabase.MIGRATION_2_3`): `ALTER TABLE quotes ADD COLUMN orderStatus TEXT`. No borra usuarios, carrito ni pedidos. Las solicitudes de asesoría ya no se copian en Room: viven en el backend.

### 2.4 Comunicación con el backend

`ApiClient` envuelve Retrofit + OkHttp:

- Agrega `Authorization: Bearer <token>` a cada solicitud.
- Si responde **401**, renueva el token **una sola vez** con el refresh token y repite la solicitud; si falla, cierra la sesión.
- Timeouts: conexión 10 s, lectura 30 s, escritura 60 s (subida de imágenes). La subida de videos (`llamarSubida`) usa escritura de 5 min y lectura de 2 min, y el archivo se envía en streaming desde la galería (máx. 60 MB).
- Imágenes y videos con ruta relativa (`/api/v1/imagenes/…`, `/api/v1/videos/…`) se completan con `BuildConfig.API_BASE_URL`. El reproductor (Media3) sigue redirecciones de http a https, porque el backend puede responder 302 hacia S3.
- Los errores se convierten en `ApiException(status, message, fields)`; `fields` trae el error de cada campo del formulario.

| Área | Rutas (`/api/v1/…`) |
|---|---|
| Cuenta | `POST auth/token`, `POST auth/registro`, `GET auth/me`, `POST auth/refresh`, `POST auth/logout` |
| Catálogo | `GET/POST productos`, `PUT/DELETE productos/{id}`, `POST admin/imagenes` |
| Compras | `POST pedidos`, `GET pedidos/mis-pedidos` (con `estadoPedido`) |
| Clases | `GET clases`, `POST inscripciones`, `GET inscripciones/mis-inscripciones` |
| Aprende | `GET contenidos`, `GET contenidos/{idOSlug}`, `GET videos/{nombre}` |
| Asesorías | `GET asesorias`, `POST asesorias/{id}/solicitudes`, `GET asesorias/mis-solicitudes`, `POST asesorias/solicitudes/{id}/cancelar` |
| Admin · pedidos | `GET admin/pedidos`, `PATCH admin/pedidos/{id}/estado` (409 si la transición no es válida) |
| Admin · Aprende | `GET/POST admin/contenidos`, `PUT/DELETE admin/contenidos/{id}`, `POST admin/imagenes`, `POST admin/videos/archivo` |
| Admin · asesorías | `GET/POST admin/asesorias`, `PUT/DELETE admin/asesorias/{id}`, `GET admin/asesorias/solicitudes?estado=`, `PATCH admin/asesorias/solicitudes/{id}` |
| Direcciones | `GET/POST direcciones`, `DELETE direcciones/{id}` |
| Favoritos | `GET favoritos`, `POST/DELETE favoritos/{id}` |
| Reseñas | `GET/POST resenas/producto/{id}`, `DELETE resenas/{id}` |
| Contacto | `POST contactos` (ya no se usa para asesorías) |
| Asistente | `POST asistente` |

Mapeo de contenidos (`ContenidoDto.toLearnItem`): el id de la app es el **slug** (conserva favoritos, avance y fotos locales de respaldo); `TECNICA` → pestaña Técnicas, `RECETA` → Recetas, `CURSO` → Cursos (sus `pasos` son los módulos y también aparecen en Servicios); `productosIds` → productos reales del catálogo. Estados que ofrece la app: pedidos RECIBIDO → EN_PREPARACION → EN_CAMINO (domicilio) o LISTO_PARA_RETIRO (retiro) → ENTREGADO, o CANCELADO desde un estado no final (con confirmación); asesorías PENDIENTE → CONFIRMADA → REALIZADA, o CANCELADA.

### 2.5 Validaciones

Las reglas están centralizadas en `domain/validation/Validators.kt` y las usan registro, login, perfil, direcciones y compra:

- **RUN chileno** con dígito verificador.
- **Correo:** se limpian caracteres invisibles (espacios de ancho cero, NBSP, `＠` de ancho completo) antes de validar.
- **Teléfono, contraseña, cantidades, direcciones y fechas.** La fecha de asesoría (`advisoryDate`) debe ser de lunes a viernes, desde mañana y hasta 90 días.
- **Formularios de administración** con las mismas reglas del backend: largo de título, categoría y descripción, slug, 1–20 pasos o módulos, hasta 40 ingredientes, URLs `/api/v1/…` o `https://` de hasta 500 caracteres, duración de asesorías.

El formulario marca cada campo en verde o rojo al salir de él. Si el backend rechaza el pedido, la app muestra qué campos revisar (por ejemplo: «Revisa: RUN, teléfono.»).

### 2.6 Asistente virtual «Martini»

- La app envía los últimos **12 mensajes** (máx. 1200 caracteres cada uno) a `POST /api/v1/asistente`. La clave de Anthropic vive **solo en el backend**.
- `AssistantText.parse` limpia el Markdown y cambia las rutas de la web por pantallas de la app (`/ofertas` → «Catálogo (ofertas)»), y agrega botones para ir a Catálogo, Clases, Carrito o Mi cuenta.
- Errores con mensaje amigable: 503 (asistente sin configurar), 429 (límite de preguntas), sin conexión.
- Se abre con un botón flotante pequeño, oculto en la pestaña Catálogo para no tapar productos.

### 2.7 Accesibilidad y diseño

- Material 3 con paleta propia (verde oscuro, crema), modo **alto contraste** y **texto ampliado**.
- Descripciones de contenido en íconos y botones para lectores de pantalla.
- Transiciones animadas entre pantallas (320 ms).

### 2.8 Permisos

| Permiso | Uso |
|---|---|
| `INTERNET` | Backend y TheMealDB |
| `POST_NOTIFICATIONS` | Confirmación de pedidos e inscripciones (se pide en tiempo de ejecución) |

La configuración de red de `debug` y `demo` permite `http` **solo** hacia `10.0.2.2` y `localhost`. `release` exige HTTPS.

### 2.9 Variantes de compilación

| Variante | Firma | Red | Uso |
|---|---|---|---|
| `debug` | Llave de depuración | http local | Desarrollo |
| `demo` | Llave de release | http local | Presentación con el backend en Docker |
| `release` | Llave de release | Solo HTTPS | Backend publicado |

- URL del backend: `http://10.0.2.2:8095/` por defecto; se cambia con `-PmmApiUrl=https://…`.
- La firma se lee de `keystore.properties` + `master-martini-release.jks`, que **no** se suben a GitHub (ver `keystore.properties.example`).

```powershell
.\gradlew.bat :app:assembleDemo
```

### 2.10 Panel de administración

Se abre desde **Cuenta → Abrir panel de administración** (solo cuentas con rol ADMIN; el backend igual valida el rol en cada ruta). La web tiene el mismo panel en `/admin`, con las mismas funciones.

| Sección | Qué permite |
|---|---|
| Resumen | Contadores de pedidos por preparar (Recibido + En preparación) y solicitudes de asesoría pendientes |
| Productos | Crear, editar y eliminar productos; precio, descuento, stock, destacado y foto |
| Pedidos | Buscar por código, cliente o comuna; filtrar por estado; ver el detalle y cambiar el estado ofreciendo solo los pasos válidos (confirmación al cancelar) |
| Aprende | Crear, editar, eliminar y publicar o despublicar fichas, recetas y cursos; pasos o módulos e ingredientes editables; productos relacionados del catálogo; imagen y video subidos desde la galería o por URL https |
| Asesorías | Crear y editar las ofertas; bandeja de solicitudes por estado con Confirmar, Marcar realizada y Cancelar, con nota para el cliente |

---

## 3. Backend

### 3.1 Microservicios

| Servicio | Esquema | Responsabilidad |
|---|---|---|
| `auth-usuarios` | `mm_auth` | Puerta de entrada: usuarios, contraseñas (BCrypt), roles, sesiones web, JWT para la app, direcciones; reenvía cada ruta al servicio dueño |
| `catalogo` | `mm_catalog` | Productos, inventario, ofertas, novedades, imágenes y videos, favoritos, reseñas, reserva y devolución idempotente de stock |
| `pedidos` | `mm_orders` | Pedidos, líneas, pago simulado, seguimiento (`estadoPedido`), historial, recuperación de solicitudes pendientes |
| `clases-contacto` | `mm_classes` | Talleres, cupos, inscripciones, contacto y asistente virtual |
| `contenidos` | `mm_content` | Contenido de Aprende (fichas técnicas, recetas y cursos con sus módulos), ofertas de asesoría y solicitudes con su estado |
| `common` | — | Biblioteca compartida (no es un servicio) |

- Solo el contenedor `frontend` (Nginx) publica un puerto: `127.0.0.1:8095`. Los servicios usan el 8080 interno de la red Docker, y MySQL no se expone.
- Las llamadas internas entre servicios se autentican con `SERVICE_KEY`.
- **Compra:** `pedidos` registra la solicitud, pide a `catalogo` reservar stock con una clave idempotente y luego guarda el pedido. Si algo se corta, el reintento no descuenta stock dos veces.
- El gateway agrega a cada solicitud autenticada las cabeceras `X-User-Id`, `X-User-Role`, `X-User-Name` y `X-User-Email`; así `contenidos` sabe quién pide una asesoría sin que el cliente envíe su nombre ni su correo.

### 3.2 Seguimiento de pedidos y asesorías

`Pedido.estado` sigue siendo el resultado del pago (`APROBADO` / `RECHAZADO`). El seguimiento es `estadoPedido`:

```text
RECIBIDO → EN_PREPARACION → EN_CAMINO (domicilio)         → ENTREGADO
                          → LISTO_PARA_RETIRO (retiro)    ↗
CANCELADO desde cualquier estado no final (se devuelve el stock al catálogo)
```

- Un pedido con pago aprobado nace en `RECIBIDO`; uno rechazado no tiene seguimiento (`null`).
- Se puede avanzar saltando pasos, nunca retroceder. `ENTREGADO` y `CANCELADO` son finales. Una transición inválida responde **409**.
- El administrador lo cambia con `PATCH /api/v1/admin/pedidos/{id}/estado`, desde la web o la app. Al cancelar, `pedidos` pide a `catalogo` devolver el stock con una llamada interna idempotente.

Solicitudes de asesoría: `PENDIENTE → CONFIRMADA → REALIZADA`, o `CANCELADA` desde pendiente o confirmada. El cliente puede cancelar las suyas; el administrador cambia el estado y deja una nota. Un usuario no puede tener dos solicitudes pendientes de la misma asesoría. La fecha preferida es un día hábil, desde mañana y hasta 90 días.

### 3.3 Contenidos y videos

- `contenidos` carga al iniciar (seed idempotente) las 14 fichas, recetas y cursos y 3 asesorías. Los slugs (`v-templado`, `c-chocolate`…) son estables: la app los usa para guardar avance y favoritos.
- Los productos relacionados de cada contenido son ids reales del catálogo. Para el contenido inicial se buscan por palabras clave en segundo plano.
- Imágenes: `POST /api/v1/admin/imagenes` (5 MB). Videos sin S3: `POST /api/v1/admin/videos/archivo` (MP4 o WEBM, máx. 60 MB; solo esa ruta tiene ese límite en nginx y el gateway). `GET /api/v1/videos/{nombre}` admite `Range` para que el reproductor pueda adelantar. Con S3 configurado, los archivos se sirven desde el bucket.
- El video de templado viene incluido en `catalogo`, así que funciona aunque el volumen de subidas esté vacío.

### 3.4 Autenticación

| Cliente | Mecanismo |
|---|---|
| Web | Sesión con cookie HttpOnly + token CSRF (`/api/v1/auth/csrf`) y verificación de `Origin` |
| App móvil | `POST /api/v1/auth/token` → access token JWT (15 min) + refresh token (7 días) con rotación |

- Límite de intentos de login y bloqueo de cuenta por 15 minutos.
- El rol de administrador lo decide el backend (`ADMIN_EMAIL`); la app solo muestra u oculta opciones.

### 3.5 Asistente

`clases-contacto` arma la respuesta con datos reales del catálogo y de las clases, y llama a la API de Claude con `ANTHROPIC_API_KEY`. Es público, con límite de **15 preguntas por IP** por ventana y **300 por hora** en total. Sin clave responde 503. Las preguntas quedan visibles para el administrador.

### 3.6 Configuración (`.env`)

Variables principales (los valores **nunca** se suben a GitHub; plantilla en `.env.example`):

| Grupo | Variables |
|---|---|
| Base de datos | `DB_ROOT_PASSWORD`, `DB_PASSWORD`, `AUTH_DB_PASSWORD`, `CATALOG_DB_PASSWORD`, `ORDERS_DB_PASSWORD`, `CLASSES_DB_PASSWORD`, `CONTENT_DB_PASSWORD` |
| Seguridad | `SERVICE_KEY`, `JWT_SECRET`, `JWT_MINUTOS`, `REFRESH_DIAS`, `COOKIE_SECURE`, `PROXIES_CONFIABLES` |
| Administración | `ADMIN_EMAIL`, `ADMIN_PASSWORD` |
| Asistente | `ANTHROPIC_API_KEY`, `ASISTENTE_MODELO` |
| Medios / AWS | `AWS_REGION`, `MEDIA_BASE_URL` (y `S3_BUCKET`) |
| Otros | `SWAGGER_ENABLED` |

---

## 4. Ejecución local

```powershell
git clone https://github.com/OscarMs1/Master-Martini.git
```

```powershell
cd Master-Martini; docker compose up -d --build
```

1. Copiar `.env.example` a `.env` y completar las claves (solo la primera vez). Las contraseñas de esquema, incluida `CONTENT_DB_PASSWORD`, deben tener solo letras y números.
2. Web: `http://localhost:8095` · Swagger: `http://localhost:8095/swagger-ui.html`.
3. Abrir el repositorio de la app en Android Studio, iniciar un emulador e instalar la variante `demo` (o el APK de la sección Releases).
4. Iniciar sesión con una cuenta registrada o con el administrador definido en `.env`.

---

## 5. Pruebas

| Proyecto | Comando | Cobertura |
|---|---|---|
| App | `.\gradlew.bat :app:testDebugUnitTest` | 70 pruebas JUnit: validadores, recomendaciones, reseñas, texto del asistente, `ApiClient`, mapeo de contenidos, transiciones de pedidos y asesorías, y repositorios (contenidos, administración, asistente) con **MockWebServer** |
| Backend | `mvn verify` (Docker lo ejecuta solo al construir las imágenes) | 127 pruebas JUnit: JWT, rotación de refresh tokens, límites de intentos, roles, seguridad interna, rutas del gateway, contenidos, asesorías, transiciones de pedidos, devolución de stock y videos |
| Web | `npm test` (en `frontend`) | 82 pruebas Vitest, incluidas las del panel: estados de pedidos, formulario de contenidos y bandeja de solicitudes |
| API completa | `scripts/verificar-api.py` (solo en una instalación de prueba: crea datos ficticios) | Comprobaciones REST de punta a punta |

### Cómo correr las pruebas

**App Android**, en PowerShell desde la carpeta del repositorio de la app:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

- Si aparece un error de Java, indica el JDK antes: `$env:JAVA_HOME = "$env:USERPROFILE\.jdks\jbr-21.0.11"` (o el JDK que traiga Android Studio).
- Para repetirlas aunque no haya cambios: agrega `--rerun-tasks`.
- Informe con cada prueba en verde: `start app\build\reports\tests\testDebugUnitTest\index.html`.
- Desde Android Studio: clic derecho en `app/src/test` → **Run 'Tests in…'**.

**Backend**, desde la carpeta del repositorio del backend. Las pruebas JUnit corren solas al construir las imágenes; si una falla, la imagen no se construye:

```powershell
docker compose build
```

**Web**, desde la carpeta `frontend` (requiere Node.js compatible con Vite 7):

```powershell
npm ci; npm test
```

Detalle y lista de comprobación manual: [`docs/PRUEBAS.md`](PRUEBAS.md).

---

## 6. Seguridad (resumen)

- Contraseñas con BCrypt; consultas parametrizadas con JPA (sin inyección SQL).
- Tokens de la app: access token corto, refresh token cifrado en el Keystore del teléfono.
- Secretos fuera del código (`.env`, `keystore.properties`), ignorados por Git.
- Control de acceso por rol y por dueño del recurso (un usuario no ve pedidos ni solicitudes ajenas). Todas las rutas `/api/v1/admin/**` exigen rol de administrador.
- Subidas: imágenes de hasta 5 MB y videos de hasta 60 MB, con validación de la firma del archivo.
- Decisiones académicas intencionales: pago simulado y Swagger público.

Informe completo: `docs/SEGURIDAD.md` del repositorio del backend.

---

## 7. Documentos relacionados

| Documento | Repositorio |
|---|---|
| [`README.md`](../README.md) | App: instalación y funcionalidades |
| [`docs/PRUEBAS.md`](PRUEBAS.md) | App: pruebas |
| [`docs/EVIDENCIA_RUBRICA.md`](EVIDENCIA_RUBRICA.md) | App: dónde está cada funcionalidad |
| [`docs/FUENTES_RECURSOS.md`](FUENTES_RECURSOS.md) | App: imágenes, video y API externa |
| `docs/API.md`, `docs/ARQUITECTURA_MICROSERVICIOS.md`, `docs/SEGURIDAD.md`, `docs/DESPLIEGUE-AWS.md` | Backend |
