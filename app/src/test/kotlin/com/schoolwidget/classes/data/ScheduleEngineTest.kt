package com.schoolwidget.classes.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleEngineTest {

  @Test
  fun evaluatesTuesdayActiveLessonAndNextLessonProperly() {
    val data = SampleData.createDefaultSchoolData()
    val tuesdayDuringLesson2 = LocalDateTime.of(2026, 12, 22, 9, 40, 0)
    val snapshot = ScheduleEngine.evaluate(data, tuesdayDuringLesson2)

    assertEquals(StatusKind.IN_LESSON, snapshot.kind)
    assertTrue(snapshot.currentTitle.contains("Литература"))
    assertEquals("09:25 – 10:10", snapshot.currentTimeRange)
    assertTrue(snapshot.nextLineText.contains("Информатика"))
    assertNotNull(snapshot.countdownTargetEpochMillis)
  }

  @Test
  fun evaluatesBreakBetweenLessonsProperly() {
    val data = SampleData.createDefaultSchoolData()
    val tuesdayDuringBreak = LocalDateTime.of(2026, 12, 22, 10, 15, 0)
    val snapshot = ScheduleEngine.evaluate(data, tuesdayDuringBreak)

    assertEquals(StatusKind.IN_BREAK, snapshot.kind)
    assertTrue(snapshot.isBreakAccent)
    assertEquals("Перемена (15 мин)", snapshot.currentTitle)
    assertEquals("10:10 – 10:25", snapshot.currentTimeRange)
    assertTrue(snapshot.nextLineText.contains("Информатика"))
    assertNotNull(snapshot.countdownTargetEpochMillis)
  }

  @Test
  fun evaluatesDifferentCustomBellTimesPerDay() {
    val data = SampleData.createDefaultSchoolData()

    val mondayAt810 = LocalDateTime.of(2026, 12, 21, 8, 10, 0)
    val monSnap = ScheduleEngine.evaluate(data, mondayAt810)
    assertEquals(StatusKind.IN_LESSON, monSnap.kind)
    assertEquals("08:00 – 08:35", monSnap.currentTimeRange)

    val tuesdayAt810 = LocalDateTime.of(2026, 12, 22, 8, 10, 0)
    val tueSnap = ScheduleEngine.evaluate(data, tuesdayAt810)
    assertEquals(StatusKind.BEFORE_LESSONS, tueSnap.kind)
    assertEquals("08:30 – 09:15", tueSnap.currentTimeRange)

    val saturdayAt915 = LocalDateTime.of(2026, 12, 26, 9, 15, 0)
    val satSnap = ScheduleEngine.evaluate(data, saturdayAt915)
    assertEquals(StatusKind.IN_LESSON, satSnap.kind)
    assertEquals("09:00 – 09:35", satSnap.currentTimeRange)
  }

  @Test
  fun richTextWordFormattingAndStrippingWorksProperly() {
    var phrase = "Алгебра контрольная 🎄"
    phrase = RichTextFormatter.toggleWordSimpleTag(phrase, 0, "b")
    phrase = RichTextFormatter.toggleWordSimpleTag(phrase, 1, "u")
    phrase = RichTextFormatter.setWordParamTag(phrase, 1, "font", "serif")

    assertTrue(RichTextFormatter.hasFormattingTags(phrase))
    assertEquals("Алгебра контрольная 🎄", RichTextFormatter.stripTags(phrase))

    // Toggling bold again on word 0 removes <b>...</b>
    val unbolded = RichTextFormatter.toggleWordSimpleTag(phrase, 0, "b")
    val tokens = RichTextFormatter.tokenizeWords(unbolded)
    assertFalse(tokens[0].isBold)
    assertTrue(tokens[1].isUnderline)

    // Compose AnnotatedString keeps exact plain text length
    val annotated = RichTextFormatter.toComposeAnnotatedString(phrase, WidgetStyleConfig())
    assertEquals("Алгебра контрольная 🎄", annotated.text)
  }
}
