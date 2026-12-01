package cl.duoc.mastermartini.ui.screens.home

import cl.duoc.mastermartini.SampleContent
import cl.duoc.mastermartini.data.model.LearnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeContentSelectionTest {
    private val recipes = SampleContent.learnItems.filter { it.kind == LearnKind.RECIPE }

    @Test fun `seasonal recipes are two different items`() {
        val result = featuredSeasonalRecipes(recipes)
        assertEquals(listOf("r-kuchen", "r-bombones"), result.map { it.id })
    }

    @Test fun `seasonal recipes do not invent missing content`() {
        assertTrue(featuredSeasonalRecipes(emptyList()).isEmpty())
    }

    @Test fun `if a seasonal recipe is missing another real recipe fills the slot`() {
        val result = featuredSeasonalRecipes(recipes.filterNot { it.id == "r-kuchen" })
        assertEquals(2, result.size)
        assertEquals("r-bombones", result.first().id)
    }

    @Test fun `featured course prefers vitrina and otherwise the first course`() {
        val courses = SampleContent.learnItems.filter { it.kind == LearnKind.COURSE }
        assertEquals("c-vitrina", featuredCourse(courses)?.id)
        assertEquals(courses.first { it.id != "c-vitrina" }.id, featuredCourse(courses.filterNot { it.id == "c-vitrina" })?.id)
        assertEquals(null, featuredCourse(emptyList()))
    }
}
