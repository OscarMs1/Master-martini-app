package cl.duoc.mastermartini.ui.screens.home

import cl.duoc.mastermartini.data.model.LearnItem

/**
 * Dos recetas para Inicio: primero las de temporada (torta y frutillas) si el backend las tiene,
 * y si falta alguna se completa con otras recetas reales. Nunca se inventa contenido.
 */
internal fun featuredSeasonalRecipes(recipes: List<LearnItem>): List<LearnItem> {
    val preferred = listOf("r-kuchen", "r-bombones").mapNotNull { id -> recipes.firstOrNull { it.id == id } }
    return (preferred + recipes.filterNot { it in preferred }).take(2)
}

/** Curso destacado de Inicio: pastelería de vitrina o, si no está, el primer curso publicado. */
internal fun featuredCourse(courses: List<LearnItem>): LearnItem? =
    courses.firstOrNull { it.id == "c-vitrina" } ?: courses.firstOrNull()
