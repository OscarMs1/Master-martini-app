<div align="center">

# Master Martini Mobile

**Aprende, descubre y compra ingredientes para tus creaciones gastronómicas.**
<p align="center">

<img src="https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
<img src="https://img.shields.io/badge/Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android" />
<img src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
<img src="https://img.shields.io/badge/Material%203-6750A4?style=flat-square&logo=materialdesign&logoColor=white" alt="Material 3" />
<img src="https://img.shields.io/badge/Room-1976D2?style=flat-square" alt="Room" />
<img src="https://img.shields.io/badge/Gradle-02303A?style=flat-square&logo=gradle&logoColor=white" alt="Gradle" />
<img src="https://img.shields.io/badge/JUnit-25A162?style=flat-square&logo=junit5&logoColor=white" alt="JUnit" />

</p>

</div>

**Aprende, descubre y organiza tus ideas gastronómicas.**

Aplicación Android conectada a los microservicios de Master Martini (Spring Boot): catálogo real, carrito con sugerencias, compras, clases, reseñas, favoritos y direcciones guardadas.

---

## Acerca del proyecto

**Master Martini Mobile** es una aplicación Android desarrollada a partir del caso semestral de **Master Martini Chile**, empresa que comercializa ingredientes para panadería, pastelería, chocolatería y heladería.

La app comparte el backend con la página web del proyecto: una misma cuenta sirve en ambos lados, y los pedidos, inscripciones, reseñas, favoritos y direcciones se ven igual en la web y en el teléfono.

### Repositorios del proyecto

El sistema completo está en dos repositorios que se usan juntos:

| Repositorio | Contenido |
|---|---|
| **[Master-martini-app](https://github.com/OscarMs1/Master-martini-app)** (este) | Aplicación Android (Kotlin, Jetpack Compose). |
| **[Master-Martini](https://github.com/OscarMs1/Master-Martini)** | Backend (microservicios Spring Boot + MySQL), página web (React) y `docker compose` que levanta todo. |

Las versiones que funcionan juntas llevan el mismo tag en ambos repositorios (por ejemplo `v1.0`). El **APK firmado** listo para instalar se descarga desde la sección [Releases](https://github.com/OscarMs1/Master-martini-app/releases) de este repositorio.

**Para probar todo en 3 pasos:**

1. Clona el backend y levántalo (detalle en su README):
   ```powershell
   git clone https://github.com/OscarMs1/Master-Martini.git
   cd Master-Martini
   docker compose up -d --build
   ```
   La web queda en `http://localhost:8095` y Swagger en `http://localhost:8095/swagger-ui.html`.
2. Instala el APK del Release en un emulador (o ejecuta este proyecto desde Android Studio).
3. Ingresa con una cuenta nueva («Créala aquí») o con la de administración (ver [Acceso de administración](#acceso-de-administración)).

### ¿Qué se puede hacer en la aplicación?

| Función | ¿Para qué sirve? |
|---|---|
| **Inicio** | Video técnico, recetas de temporada, accesos por especialidad y próximas clases. |
| **Aprende** | Recetas, técnicas y cursos del backend (con foto y video cuando los tienen), filtros, favoritos y progreso. Incluye **Recetas con nuestros productos**: ideas de todo el mundo (TheMealDB) que usan los insumos del catálogo, en español. |
| **Catálogo** | Productos del backend con precio, stock y descuentos; favoritos (♥), opiniones con estrellas y carrito. |
| **Carrito y compra** | Sugerencias según lo que llevas («Se usa junto a…»), clases relacionadas, despacho a cualquiera de las 16 regiones y pago simulado. |
| **Clases** | Clases del taller con cupos; inscripción desde Servicios o directamente desde el carrito. |
| **Asesorías** | Solicitud de asesoría con un chef (fecha hábil, mañana o tarde, modalidad): queda en el backend y su estado se ve en Mi cuenta. |
| **Reseñas** | Opiniones con **editor de texto enriquecido TipTap** (negrita, cursiva y listas), una por producto, editables. |
| **Mi cuenta** | Perfil, pedidos con su estado de seguimiento (con «Repetir pedido»), inscripciones y solicitudes de asesoría (cancelables), favoritos, hasta 5 direcciones guardadas y preferencias. |
| **Administración** | Panel con resumen y secciones Productos, Pedidos (cambio de estado), Aprende (contenidos con imagen y video) y Asesorías (ofertas y solicitudes). Solo para cuentas con rol `ADMINISTRADOR` en el backend. |

---

## Características técnicas
## Diseño y experiencia

La interfaz utiliza una combinación de **verde oscuro, tonos crema y superficies claras** para mantener una apariencia cálida y una lectura cómoda. Las distintas secciones se conectan mediante una navegación inferior sencilla, con contenido adaptado a la pantalla del teléfono.

El proyecto integra exploración de contenidos gastronómicos, consulta de productos, cotizaciones, gestión de perfil y almacenamiento local de información.

## Funcionalidades principales

### 1. Inicio: un espacio para inspirarse

La pantalla principal presenta un saludo personalizado y una selección de contenido destacado:

- **Video de templado de chocolate:** el del contenido `v-templado` del backend (Media3); sin conexión se reproduce la copia incluida en la app.
- **Recetas de temporada:** dos tarjetas que muestran una preparación, su fotografía y tiempo estimado.
- **Explora por especialidad:** accesos a categorías como panadería, pastelería, chocolatería y heladería.
- **Accesos a otras actividades:** enlaces internos para seguir explorando el contenido disponible.

| Área | Implementación |
|---|---|
| **Interfaz** | Jetpack Compose con **Material 3**: tema propio (`ui/theme`), modo alto contraste y texto ampliado. |
| **Formularios** | Validación por campo con reglas compartidas en `domain/validation/Validators.kt` (RUN chileno, correo, teléfono, contraseña, cantidades, direcciones y fechas). |
| **Navegación** | Navigation Compose con barra inferior, rutas con parámetros y transiciones animadas (`ui/navigation`). |
| **Estado** | Arquitectura **MVVM**: cada pantalla tiene su ViewModel con `StateFlow`. |
| **Datos locales** | **Room** (usuario, carrito y copia de los pedidos con su estado), **DataStore** (sesión, preferencias, favoritos y avance de cursos) y almacenamiento seguro de tokens. El contenido de Aprende y las asesorías se guardan solo en memoria. |
| **Backend** | Microservicios **Spring Boot** mediante Retrofit + OkHttp, con JWT y renovación automática de la sesión. |
| **API externa** | **TheMealDB**: recetas del mundo relacionadas con los productos del catálogo, traducidas al español en el dispositivo (ML Kit). |
| **Pruebas** | Pruebas unitarias con JUnit y MockWebServer (`app/src/test`). |
| **Distribución** | APK firmado con llave fuera del repositorio (`release` y `demo`). |

---

## Arquitectura

```text
┌───────────────────────────── App Android (este repositorio) ─────────────────────────────┐
│  Compose + Material 3  →  ViewModels (StateFlow)  →  Repositorios                         │
│                                                     ├─ Room / DataStore (local)            │
│                                                     ├─ ApiClient (Retrofit + JWT) ───────┐ │
│                                                     └─ MealDbClient (Retrofit) ──────┐   │ │
└──────────────────────────────────────────────────────────────────────────────────────┼───┼─┘
                                                                                       │   │
                                  https://www.themealdb.com/api/json/v1/1/  ◄──────────┘   │
                                                                                           ▼
                         ┌──────────── Backend Master Martini (Spring Boot, Docker) ────────────┐
                         │  auth-usuarios  (puerta de entrada :8095, login, JWT, direcciones)    │
                         │     ├─► catalogo         productos, imágenes, favoritos, reseñas      │
                         │     ├─► pedidos          compras, pago simulado y estado del pedido   │
                         │     ├─► clases-contacto  clases, inscripciones y contacto             │
                         │     └─► contenidos       Aprende (fichas, recetas, cursos) y asesorías │
                         │  MySQL                                                                 │
                         └────────────────────────────────────────────────────────────────────────┘
```

- La app habla solo con la puerta de entrada (`auth-usuarios`), igual que la web; esta reenvía cada ruta al microservicio que corresponde.
- **Seguridad:** el access token dura 15 minutos; si vence, `ApiClient` lo renueva una sola vez con el refresh token y repite la solicitud. Si la renovación falla, se cierra la sesión. El rol de administrador lo decide el backend.
- **TipTap:** el editor de reseñas es el mismo de la web, empaquetado en `app/src/main/assets/tiptap` (funciona sin internet) y mostrado en un WebView. Su código fuente está en `tiptap-editor/`.

### Rutas del backend que usa la app

| Área | Rutas (`/api/v1/…`) |
|---|---|
| Cuenta | `POST auth/token`, `POST auth/registro`, `GET auth/me`, `POST auth/refresh`, `POST auth/logout` |
| Catálogo | `GET/POST productos`, `PUT/DELETE productos/{id}`, `POST admin/imagenes` |
| Compras | `POST pedidos`, `GET pedidos/mis-pedidos` (incluye `estadoPedido`) |
| Clases | `GET clases`, `POST inscripciones`, `GET inscripciones/mis-inscripciones` |
| Aprende | `GET contenidos`, `GET contenidos/{slug}`; videos con `GET videos/{nombre}` (puede redirigir a S3) |
| Asesorías | `GET asesorias`, `POST asesorias/{id}/solicitudes`, `GET asesorias/mis-solicitudes`, `POST asesorias/solicitudes/{id}/cancelar` |
| Administración | `GET admin/pedidos`, `PATCH admin/pedidos/{id}/estado`; `GET/POST admin/contenidos`, `PUT/DELETE admin/contenidos/{id}`, `POST admin/videos/archivo` (multipart `archivo`, máx. 60 MB); `GET/POST admin/asesorias`, `PUT/DELETE admin/asesorias/{id}`, `GET admin/asesorias/solicitudes?estado=`, `PATCH admin/asesorias/solicitudes/{id}` |
| Direcciones | `GET/POST direcciones`, `DELETE direcciones/{id}` |
| Favoritos | `GET favoritos`, `POST/DELETE favoritos/{id}` |
| Reseñas | `GET/POST resenas/producto/{id}`, `DELETE resenas/{id}` |
| Contacto | `POST contactos` |

La documentación completa de la API está en Swagger del backend: `http://localhost:8095/swagger-ui.html`.

### Organización de los archivos

```text
Master-martini-app-felipe/
├── app/
│   ├── src/main/java/cl/duoc/mastermartini/
│   │   ├── data/
│   │   │   ├── local/        Room (entidades, DAO), DataStore, regiones y comunas
│   │   │   ├── model/        Modelos que usan las pantallas
│   │   │   ├── remote/       Retrofit: backend (ApiClient) y API externa (MealDbClient)
│   │   │   └── repository/   Fuente única de datos para los ViewModels
│   │   ├── device/           Cámara, fotos, notificaciones, compartir y llamadas
│   │   ├── domain/           Validaciones, recomendaciones del carrito, HTML de reseñas
│   │   ├── ui/               Pantallas Compose, ViewModels, navegación y tema
│   │   └── AppContainer.kt   Crea y comparte los repositorios (inyección manual)
│   ├── src/main/assets/      Regiones/comunas (16 regiones) y editor TipTap
│   ├── src/debug/            Permite http solo hacia el backend local (10.0.2.2)
│   └── src/test/             Pruebas unitarias
├── tiptap-editor/            Fuente del editor de reseñas y script para empaquetarlo
├── docs/                     Pruebas, evidencias y fuentes de recursos
└── keystore.properties.example
```

---

## Cómo instalar y ejecutar

### Antes de comenzar

- **Android Studio** con **Android SDK 35** y **JDK 17 o 21**.
- Un emulador o un teléfono Android 8.0 (API 26) o superior.
- El **backend** de Master Martini corriendo. Desde el [repositorio del backend](https://github.com/OscarMs1/Master-Martini): `docker compose up -d --build` (queda en `http://localhost:8095`).

### Ejecutar en el emulador

1. Abre la carpeta del proyecto en Android Studio (**File → Open**) y espera la sincronización de Gradle.
2. Inicia el backend con Docker.
3. Elige un emulador, la configuración **`app`** y presiona **Run**.

El emulador ve al computador como `10.0.2.2`, por eso la app usa `http://10.0.2.2:8095/` por defecto.

### Usar otro servidor

La dirección del backend se cambia al compilar, sin tocar el código:

```powershell
.\gradlew.bat :app:assembleRelease -PmmApiUrl=https://tu-servidor.cloudfront.net/
```

También se puede dejar fija con `mmApiUrl=...` en `gradle.properties`. La versión **release** solo permite **HTTPS**.

### Generar el APK firmado

La llave de firma **no se sube a GitHub** (`keystore.properties` y `*.jks` están en `.gitignore`).

1. Crea la llave una sola vez (pide una contraseña; guárdala, sin ella no se pueden publicar actualizaciones):

   ```powershell
   keytool -genkeypair -v -keystore master-martini-release.jks -alias mastermartini -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Copia `keystore.properties.example` como `keystore.properties` y completa la contraseña.
3. Genera el APK:

   | Comando | Resultado | Uso |
   |---|---|---|
   | `.\gradlew.bat :app:assembleRelease -PmmApiUrl=https://…/` | `app/build/outputs/apk/release/app-release.apk` | Versión final, backend con HTTPS (por ejemplo, en AWS). |
   | `.\gradlew.bat :app:assembleDemo` | `app/build/outputs/apk/demo/app-demo.apk` | Igual que release y firmada, pero acepta el backend local del emulador. Para la presentación. |

4. Comprueba la firma:

   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\demo\app-demo.apk
   ```

En Android Studio también se puede usar **Build → Generate Signed App Bundle / APK…** con la misma llave.

---

## Guía rápida para probar la aplicación

| Paso | Qué revisar | Resultado esperado |
|---|---|---|
| **1** | Crear una cuenta e iniciar sesión | Validaciones por campo; la misma cuenta funciona en la web. |
| **2** | Catálogo: marcar ♥ y filtrar «Favoritos» | El favorito aparece también en Mi cuenta y en la web. |
| **3** | Agregar productos y abrir el carrito | Aparecen «Completa tu pedido» y clases relacionadas. |
| **4** | Comprar con despacho y «Guardar en Mis direcciones» | Pedido creado; la dirección queda disponible para la próxima compra. |
| **5** | «Ver opiniones» de un producto y publicar una reseña con negrita y lista | Se ve con formato en la app y en la ficha del producto en la web. |
| **6** | Aprende → **Recetas con nuestros productos** | Recetas en español agrupadas por producto; el detalle sugiere los productos del catálogo que se pueden usar. |
| **7** | Mi cuenta → «Repetir pedido» | Los productos con stock vuelven al carrito. |
| **8** | Cerrar y abrir la app | La sesión, preferencias y carrito se conservan. |
| **9** | Servicios → Asesorías → «Solicitar asesoría» | La solicitud aparece en Mi cuenta → Mis reservas como «Pendiente» y se puede cancelar. |
| **10** | Con la cuenta de administración: Panel → Pedidos, cambiar el estado | El cliente ve el nuevo estado en Mi cuenta → Mis pedidos. |
| **11** | Panel → Aprende → «Nuevo contenido» con foto y video | Al publicarlo aparece en Aprende (app y web). |
| **12** | Modo avión y abrir Aprende | Se muestra el error con «Reintentar» (no hay datos inventados); el video de Inicio usa la copia local. |

---

## Acceso de administración

El administrador es una cuenta del **backend** con rol `ADMINISTRADOR`. En una instalación nueva el correo es el de `ADMIN_EMAIL` (por defecto `admin@gmail.com`) y la contraseña la define `ADMIN_PASSWORD` en el archivo privado `.env` del backend; **no forma parte de este repositorio**.

Con esa cuenta, **Mi cuenta → Panel de administración** muestra un resumen (pedidos por preparar y solicitudes pendientes) y cuatro secciones:

- **Productos:** crear, editar y eliminar productos, con foto desde la galería o la cámara.
- **Pedidos:** búsqueda, filtro por estado, detalle y cambio de estado. Solo se ofrecen las transiciones válidas (Recibido → En preparación → En camino o Listo para retiro → Entregado, o Cancelado, con confirmación).
- **Aprende:** crear, editar, publicar/despublicar y eliminar fichas técnicas, recetas y cursos; pasos o módulos e ingredientes editables, productos relacionados del catálogo, imagen (galería o cámara) y video (galería, hasta 60 MB, o URL https).
- **Asesorías:** ofertas (crear, editar, desactivar) y bandeja de solicitudes para confirmar, marcar realizada o cancelar, con una nota para el cliente.

Las cuentas de cliente no ven el panel y el backend rechaza sus cambios.

---

## Pruebas

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

El detalle de cada prueba y la lista de comprobación en emulador están en [`docs/PRUEBAS.md`](docs/PRUEBAS.md).

Documentación complementaria:

- [`docs/PRUEBAS.md`](docs/PRUEBAS.md): pruebas unitarias y comprobaciones manuales.
- [`docs/EVIDENCIA_RUBRICA.md`](docs/EVIDENCIA_RUBRICA.md): dónde está implementada cada funcionalidad.
- [`docs/FUENTES_RECURSOS.md`](docs/FUENTES_RECURSOS.md): imágenes, video y API externa utilizados.

---

## Equipo

| | |
|---|---|
| **Integrantes** | Felipe Zapata, Oscar Muñoz y Angel Vergara |
| **Institución** | Duoc UC · Ingeniería Informática |
| **Caso** | Master Martini Chile |

### Alcance de esta versión

Master Martini Mobile es un **proyecto académico**. El pago es **simulado**: no se cobra dinero ni se envían órdenes reales a Master Martini Chile. El contenido de Aprende y las asesorías vienen del backend; sin conexión la app muestra el error en lugar de datos de ejemplo (solo el video de templado tiene una copia local). Las imágenes de productos son referenciales y sus fuentes están en el documento de recursos. Las recetas externas pertenecen a TheMealDB, se muestran con su crédito y se traducen automáticamente.

---

<div align="center">

**Master Martini Mobile**  
*Una forma más cercana de descubrir, aprender y crear en gastronomía.*

</div>
