package cl.duoc.mastermartini
import org.junit.Test
import org.junit.Assert.*
import cl.duoc.mastermartini.data.local.LearningState
import cl.duoc.mastermartini.data.model.LearnKind
import cl.duoc.mastermartini.ui.screens.services.coursesAsServices
class LearningTest {
 @Test fun progressCountsOnlyValidModules() {
  val s=LearningState(modules=setOf("a:0","a:2","a:99","b:1"))
  assertEquals(2f/3f,s.progress("a",3),0.001f)
  assertEquals(0f,s.progress("a",0),0f)
  assertEquals(0f,s.progress("c",3),0f)
 }
 @Test fun coursesOfServicesComeFromCourseContentAndKeepProgress() {
  val items=SampleContent.learnItems
  val state=LearningState(modules=setOf("c-hoja:0"))
  val services=coursesAsServices(items,state)
  assertEquals(items.count { it.kind==LearnKind.COURSE },services.size)
  services.forEach { s -> assertNotNull(items.firstOrNull { it.id==s.learnId }) }
  assertEquals(1f/3f,services.first { it.learnId=="c-hoja" }.progress!!,0.001f)
 }
}
