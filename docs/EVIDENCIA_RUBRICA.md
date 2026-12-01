# Mapa de funcionalidades · Master Martini Mobile

Dónde está implementada cada funcionalidad y cómo comprobarla. Las rutas son relativas a `app/src/main/java/cl/duoc/mastermartini/`.

| Funcionalidad | Implementación | Cómo demostrarlo |
|---|---|---|
| **Diseño visual con Material 3** | `ui/theme/Theme.kt` (esquema de marca y alto contraste), componentes Material 3 (`TopAppBar`, `NavigationBar`, `Card`, `FilterChip`, `SegmentedButton`, `AlertDialog`, `Snackbar`). | Recorrer las pestañas; activar alto contraste en Mi cuenta. |
| **Formularios validados** | `domain/validation/Validators.kt`; ViewModels de registro, perfil, compra, direcciones, reservas y reseñas. | Enviar formularios vacíos o con RUN/correo inválido: error en cada campo. |
| **Navegación fluida** | `ui/navigation/AppNavigation.kt`: barra inferior, rutas con parámetros (`booking/{id}`, `catalog/product/{id}/reviews`, `learn/world/{id}`) y transiciones. | Ir y volver entre pantallas con el botón atrás. |
| **Gestión de estado** | ViewModels con `StateFlow`/`combine` (p. ej. `QuoteFormViewModel` combina carrito, catálogo, clases e inscripciones); `AppViewModelProvider`. | Rotar la pantalla o cambiar de pestaña sin perder datos. |
| **Almacenamiento local** | Room (`data/local/AppDatabase.kt`), DataStore (`SettingsDataStore.kt`), `TokenStore`. | Cerrar y abrir la app: sesión, carrito y preferencias se mantienen. |
| **Consumo de APIs externas** | TheMealDB: `data/remote/MealDbClient.kt`, `data/repository/WorldRecipeRepository.kt`, `domain/ProductRecipeLinks.kt` (recetas según los productos del catálogo) y traducción con ML Kit (`data/remote/RecipeTranslator.kt`). | Aprende → Recetas con nuestros productos → abrir una receta. |
| **Conexión con microservicios Spring Boot** | `data/remote/ApiClient.kt` (JWT y renovación), `MasterMartiniApi.kt` (catálogo, pedidos, clases, direcciones, favoritos, reseñas). | Comprar, inscribirse o reseñar en la app y verlo en la web / Swagger. |
| **Pruebas unitarias** | `app/src/test` (37 pruebas). Detalle en `docs/PRUEBAS.md`. | `.\gradlew.bat :app:testDebugUnitTest`. |
| **APK firmado** | `app/build.gradle.kts` (`signingConfigs`, tipos `release` y `demo`), `keystore.properties.example`. | `.\gradlew.bat :app:assembleDemo` y `apksigner verify --print-certs`. |
| **Documentación técnica** | `README.md` (arquitectura, rutas de la API, instalación, firma) y esta carpeta. | — |

## Recursos nativos del teléfono

Cámara y selector de fotos (`device/ProfilePhotoStore.kt`, `CatalogPhotoStore.kt`), notificaciones con permiso (`NotificationHelper.kt`), compartir, llamar y WhatsApp (`ContactHelper.kt`).
