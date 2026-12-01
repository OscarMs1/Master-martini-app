# Fuentes de recursos

Consulta: 1 de noviembre de 2026. Fotografías reales de Pexels, publicadas entre 2018 y 2020; revisión visual de los seis archivos. Convertidas a WebP, lado máximo 1200 px, calidad 84.

Licencia: https://www.pexels.com/license/ permite uso y modificación, sin atribución obligatoria. No redistribuir como biblioteca de stock, no insinuar respaldo de personas o marcas. Se conservan los créditos.

| Archivo en res/drawable-nodpi | Autor | Página de origen |
|---|---|---|
| photo_croissant.webp | Polina Tankilevitch | https://www.pexels.com/photo/close-up-shot-of-a-croissant-4109459/ |
| photo_cake.webp | Jonathan Nenemann | https://www.pexels.com/photo/close-up-shot-of-a-birthday-cake-5789543/ |
| photo_cookies.webp | ROMAN ODINTSOV | https://www.pexels.com/photo/close-up-of-cookies-5847099/ |
| photo_icecream.webp | Rawan Jo | https://www.pexels.com/photo/food-photography-of-chocolate-ice-cream-2677814/ |
| photo_chef.webp | Anna Shvets | https://www.pexels.com/photo/person-making-a-cake-5964565/ |
| photo_chocolate.webp | Shamia Casiano | https://www.pexels.com/photo/chocolate-coated-strawberries-874469/ |

## Identidad
https://mastermartini.cl/ consultado: verde #004D42 del CSS. Logotipo observado en https://mastermartini.cl/wp-content/uploads/2023/07/logo.png: lettering verde sobre cuadro dorado. No se incluye el archivo corporativo por falta de autorización académica adjunta. El monograma MM es provisional; crema, carbón y dorado #C9A55C son decisiones de interfaz, no colores oficiales certificados. No se encontró manual con espacios de protección.
Teléfono +56 2 26611700: contacto publicado en mastermartini.cl; se abre el marcador sin llamar automáticamente.

## Contenido
Frutillas: resumen propio de Liberty Mendez, https://www.bbcgoodfood.com/recipes/chocolate-dipped-strawberries .
Galletas: resumen propio de Sophie Godwin, https://www.bbcgoodfood.com/recipes/chocolate-chunk-cookies .
Se usan cantidades y procedimientos resumidos, sin copiar fotografías ni artículos. Los cursos y demás fichas son ejemplos didácticos, no cursos oficiales ni formulaciones industriales validadas.


## Fotografías del catálogo (actualización)

Se añadieron nueve fotografías **distintas, aportadas directamente por el equipo**, en formato WebP y encuadre cuadrado (720 × 720 px). Cada recurso corresponde a un archivo fotográfico diferente aportado por el equipo. Los recursos son **ilustrativos**: no representan envases oficiales de la empresa. Los encuadres son adaptaciones de las fotos suministradas, sin reemplazar su contenido.

| Producto | Archivo | Representación fotográfica |
|---|---|---|
| p-crema | `catalog_crema_vegetal.webp` | Crema batida en recipiente |
| p-cobertura | `catalog_cobertura_semiamarga.webp` | Chocolate oscuro en trozos |
| p-margarina | `catalog_margarina_hojaldre.webp` | Preparación de masa |
| p-brillo | `catalog_brillo_neutro.webp` | Glaseado en pastelería |
| p-manteca-cacao | `catalog_manteca_cacao.webp` | Manteca de cacao |
| p-mejorador | `catalog_mejorador_masas.webp` | Trabajo manual con masa |
| p-base-helado | `catalog_base_helado.webp` | Ingredientes para heladería |
| p-pasta-pistacho | `catalog_pasta_pistacho.webp` | Pasta cremosa de pistacho |
| p-salsa-bechamel | `catalog_salsa_bechamel.webp` | Salsa blanca preparada |

Algunas fotos muestran **preparaciones y aplicaciones**, no el ingrediente comercial exacto: margarina (mezcla para masa), mejorador (amasado), base para helado (ingredientes de preparación) y salsa bechamel (salsa blanca). Las imágenes y sus fuentes/licencias originales deben verificarse con quien las seleccionó antes de distribuir fuera del uso académico autorizado. No se atribuyen falsamente a Unsplash o Pexels.


## Inicio — distribución de imágenes de esta edición

La portada del video usa ahora un fotograma del MP4 que aportó el equipo. Las **dos recetas de temporada** muestran sus fotografías propias, sin reutilizar las de las especialidades. Las **cuatro especialidades** usan fotografías de recursos de catálogo ya aportados: `catalog_mejorador_masas`, `catalog_brillo_neutro`, `catalog_base_helado` y `catalog_pasta_pistacho`. Se reutilizan fotografías de catálogo de manera deliberada en las categorías, sin confundirlas con fotografías del detalle de las recetas. El contenido "Ganache de chocolate para relleno" usa `catalog_cobertura_semiamarga`, distinto de la foto previa de frutillas.

## Video de portada

El archivo `templado_chocolate.mp4` fue aportado por el equipo para la demostración académica y se reproduce desde `res/raw` mediante Media3 ExoPlayer. La imagen de portada `video_templado_portada.webp` procede de un fotograma del mismo video. La autorización del titular de derechos debe comprobarse antes de distribuirlo públicamente.

## API externa: TheMealDB

La sección *Aprende → Recetas con nuestros productos* consume la API pública gratuita de [TheMealDB](https://www.themealdb.com/api.php) (`filter.php?c=Dessert`, `filter.php?i=<ingrediente>` y `lookup.php?i=…`). Las recetas, fotografías y videos enlazados pertenecen a TheMealDB y a sus autores; la app muestra el crédito «Recetas de TheMealDB.com» en la lista y en cada receta. Los textos se traducen del inglés al español en el teléfono con [ML Kit Translation](https://developers.google.com/ml-kit/language/translation) de Google; si el traductor no está disponible se muestra el original.

## Editor de reseñas

El editor de texto enriquecido de las reseñas es [TipTap](https://tiptap.dev) (licencia MIT), el mismo de la página web. Se empaqueta en `app/src/main/assets/tiptap/editor.js` con `node tiptap-editor/build.mjs`.
