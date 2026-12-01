# Plan de pruebas y verificación · Master Martini Mobile

## Comandos

Con Android Studio (SDK 35) o desde la terminal del proyecto:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleDemo      # APK firmado (requiere keystore.properties, ver README)
```

El informe de las pruebas queda en `app/build/reports/tests/testDebugUnitTest/index.html`.

## Pruebas unitarias incluidas (37)

| Archivo (`app/src/test/java/cl/duoc/mastermartini/`) | Pruebas | Qué verifica |
|---|---:|---|
| `domain/validation/ValidatorsTest.kt` | 8 | Reglas de formularios: nombre, correo, RUN chileno, teléfono, contraseña, cantidades, fechas hábiles. |
| `domain/validation/LearnFiltersTest.kt` | 6 | Búsqueda y filtros de Aprende. |
| `data/remote/ApiClientTest.kt` | 5 | Conexión con el backend Spring Boot (MockWebServer): token JWT, renovación con refresh token, cierre de sesión si se revoca, mensajes de error. |
| `data/remote/WorldRecipeRepositoryTest.kt` | 5 | API externa TheMealDB (MockWebServer): lista y caché, ingredientes y pasos, traducción al español (y texto original si falla), recetas por producto del catálogo, errores 404/503. |
| `ProductRecipeLinksTest.kt` | 2 | Relación entre productos del catálogo e ingredientes de las recetas. |
| `RecommendationsTest.kt` | 4 | Sugerencias del carrito: productos que se usan juntos, misma línea, sin stock, clases relacionadas. |
| `ReviewHtmlTest.kt` | 3 | Reseñas con formato: listas con viñetas y numeradas, texto plano. |
| `LearningTest.kt` | 2 | Progreso de cursos. |
| `ui/screens/home/HomeContentSelectionTest.kt` | 2 | Selección de contenidos de Inicio. |

Las pruebas no necesitan internet ni el backend: las respuestas HTTP se simulan con MockWebServer.

## Lista de comprobación en emulador

Con el backend corriendo (`docker compose up -d --build` en el repositorio del backend):

- [ ] Registro con datos inválidos: cada campo muestra su error. Registro e inicio de sesión correctos.
- [ ] Inicio: reproducir, adelantar y retroceder el video; ver próximas clases.
- [ ] Aprende: buscar, filtrar, marcar favoritos y avanzar un curso; reiniciar la app y comprobar que se conservan.
- [ ] Aprende → Recetas con nuestros productos: recetas en español por producto, «Todos los postres», búsqueda y detalle con «Prepárala con productos Master Martini». Sin internet: mensaje y botón «Reintentar».
- [ ] Catálogo: ♥ favorito, filtro «Favoritos», agregar al carrito.
- [ ] Carrito: «Completa tu pedido» y clases sugeridas; inscribirse desde el carrito.
- [ ] Compra con despacho a una región extrema (p. ej. Magallanes) y «Guardar en Mis direcciones».
- [ ] Mi cuenta: pedidos, «Repetir pedido», direcciones (máximo 5), favoritos e inscripciones.
- [ ] Ver opiniones: publicar con negrita y lista, editar y borrar la propia; revisar la misma reseña en la web.
- [ ] Administrador: editar un producto y su foto; con cuenta de cliente el panel no aparece.
- [ ] Alto contraste, texto grande, botón atrás y teclado.
- [ ] Instalar `app-demo.apk` firmado y verificar la firma con `apksigner verify --print-certs`.
