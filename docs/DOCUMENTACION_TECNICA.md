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
                 ┌──────────────┼──────────────────┐
                 ▼              ▼                  ▼
             catalogo        pedidos        clases-contacto ──► API de Claude
             productos,      compras y      clases, inscripciones,   (asistente)
             stock, reseñas  pago simulado  contacto, asistente
                 │              │                  │
                 └──────────────┴──── MySQL 8.4 ───┘
                    mm_auth · mm_catalog · mm_orders · mm_classes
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
| Dominio | `domain/` | Reglas puras y testeables: validadores, recomendaciones del carrito, texto del asistente, HTML de reseñas |
| Datos | `data/repository` | Fuente única de datos para los ViewModels |
| Remoto | `data/remote` | Retrofit (`MasterMartiniApi`, `ApiClient`, `MealDbClient`), tokens |
| Local | `data/local` | Room (`AppDatabase` v2), DataStore (preferencias), catálogo de regiones |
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
| `catalog/admin` | Administración de productos (solo rol ADMIN) |
| `quote` | Carrito y compra (pago simulado) |
| `services`, `booking/{id}` | Clases y asesorías, inscripción |
| `account`, `profile/edit`, `account/addresses` | Cuenta, perfil y direcciones |
| `assistant` | Asistente virtual «Martini» |

La barra inferior tiene cinco pestañas: Inicio, Aprende, Catálogo, Servicios y Cuenta.

### 2.3 Persistencia local

| Almacenamiento | Contenido |
|---|---|
| **Room** (`AppDatabase`, versión 2) | `users`, `quote_items` (carrito), `quotes` (historial local), `reservations` |
| **DataStore** | Usuario activo, alto contraste, tamaño de texto y otras preferencias |
| **TokenStore** | Access token en memoria; refresh token cifrado con AES usando una llave del **Android Keystore** |
| **assets** | Regiones y comunas de Chile (16 regiones), editor TipTap empaquetado |

### 2.4 Comunicación con el backend

`ApiClient` envuelve Retrofit + OkHttp:

- Agrega `Authorization: Bearer <token>` a cada solicitud.
- Si responde **401**, renueva el token **una sola vez** con el refresh token y repite la solicitud; si falla, cierra la sesión.
- Timeouts: conexión 10 s, lectura 30 s, escritura 60 s (subida de imágenes).
- Los errores se convierten en `ApiException(status, message, fields)`; `fields` trae el error de cada campo del formulario.

| Área | Rutas (`/api/v1/…`) |
|---|---|
| Cuenta | `POST auth/token`, `POST auth/registro`, `GET auth/me`, `POST auth/refresh`, `POST auth/logout` |
| Catálogo | `GET/POST productos`, `PUT/DELETE productos/{id}`, `POST admin/imagenes` |
| Compras | `POST pedidos`, `GET pedidos/mis-pedidos` |
| Clases | `GET clases`, `POST inscripciones`, `GET inscripciones/mis-inscripciones` |
| Direcciones | `GET/POST direcciones`, `DELETE direcciones/{id}` |
| Favoritos | `GET favoritos`, `POST/DELETE favoritos/{id}` |
| Reseñas | `GET/POST resenas/producto/{id}`, `DELETE resenas/{id}` |
| Contacto | `POST contactos` |
| Asistente | `POST asistente` |

### 2.5 Validaciones

Las reglas están centralizadas en `domain/validation/Validators.kt` y las usan registro, login, perfil, direcciones y compra:

- **RUN chileno** con dígito verificador.
- **Correo:** se limpian caracteres invisibles (espacios de ancho cero, NBSP, `＠` de ancho completo) antes de validar.
- **Teléfono, contraseña, cantidades, direcciones y fechas.**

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

---

## 3. Backend

### 3.1 Microservicios

| Servicio | Esquema | Responsabilidad |
|---|---|---|
| `auth-usuarios` | `mm_auth` | Puerta de entrada: usuarios, contraseñas (BCrypt), roles, sesiones web, JWT para la app, direcciones; reenvía cada ruta al servicio dueño |
| `catalogo` | `mm_catalog` | Productos, inventario, ofertas, novedades, imágenes, favoritos, reseñas, reserva idempotente de stock |
| `pedidos` | `mm_orders` | Pedidos, líneas, pago simulado, historial, recuperación de solicitudes pendientes |
| `clases-contacto` | `mm_classes` | Talleres, cupos, inscripciones, contacto y asistente virtual |
| `common` | — | Biblioteca compartida (no es un servicio) |

- Solo el contenedor `frontend` (Nginx) publica un puerto: `127.0.0.1:8095`. Los servicios usan el 8080 interno de la red Docker, y MySQL no se expone.
- Las llamadas internas entre servicios se autentican con `SERVICE_KEY`.
- **Compra:** `pedidos` registra la solicitud, pide a `catalogo` reservar stock con una clave idempotente y luego guarda el pedido. Si algo se corta, el reintento no descuenta stock dos veces.

### 3.2 Autenticación

| Cliente | Mecanismo |
|---|---|
| Web | Sesión con cookie HttpOnly + token CSRF (`/api/v1/auth/csrf`) y verificación de `Origin` |
| App móvil | `POST /api/v1/auth/token` → access token JWT (15 min) + refresh token (7 días) con rotación |

- Límite de intentos de login y bloqueo de cuenta por 15 minutos.
- El rol de administrador lo decide el backend (`ADMIN_EMAIL`); la app solo muestra u oculta opciones.

### 3.3 Asistente

`clases-contacto` arma la respuesta con datos reales del catálogo y de las clases, y llama a la API de Claude con `ANTHROPIC_API_KEY`. Es público, con límite de **15 preguntas por IP** por ventana y **300 por hora** en total. Sin clave responde 503. Las preguntas quedan visibles para el administrador.

### 3.4 Configuración (`.env`)

Variables principales (los valores **nunca** se suben a GitHub; plantilla en `.env.example`):

| Grupo | Variables |
|---|---|
| Base de datos | `DB_ROOT_PASSWORD`, `DB_PASSWORD`, `AUTH_DB_PASSWORD`, `CATALOG_DB_PASSWORD`, `ORDERS_DB_PASSWORD`, `CLASSES_DB_PASSWORD` |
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

1. Copiar `.env.example` a `.env` y completar las claves (solo la primera vez).
2. Web: `http://localhost:8095` · Swagger: `http://localhost:8095/swagger-ui.html`.
3. Abrir este proyecto en Android Studio, iniciar un emulador e instalar la variante `demo` (o el APK de la sección Releases).
4. Iniciar sesión con una cuenta registrada o con el administrador definido en `.env`.

---

## 5. Pruebas

| Proyecto | Comando | Cobertura |
|---|---|---|
| App | `.\gradlew.bat :app:testDebugUnitTest` | 43 pruebas JUnit: validadores, recomendaciones, reseñas, texto del asistente, `ApiClient` y repositorios con **MockWebServer** |
| Backend | `mvn verify` (Docker lo ejecuta solo al construir las imágenes) | JUnit: JWT, rotación de refresh tokens, límites de intentos, roles, seguridad interna |
| Web | `npm test` (en `frontend`) | Vitest |
| API completa | `scripts/verificar-api.py` (solo en una instalación de prueba: crea datos ficticios) | Comprobaciones REST de punta a punta |

Detalle y lista de comprobación manual: [`docs/PRUEBAS.md`](PRUEBAS.md).

---

## 6. Seguridad (resumen)

- Contraseñas con BCrypt; consultas parametrizadas con JPA (sin inyección SQL).
- Tokens de la app: access token corto, refresh token cifrado en el Keystore del teléfono.
- Secretos fuera del código (`.env`, `keystore.properties`), ignorados por Git.
- Control de acceso por rol y por dueño del recurso (un usuario no ve pedidos ajenos).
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
