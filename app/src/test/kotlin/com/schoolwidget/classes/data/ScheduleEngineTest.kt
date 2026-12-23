package com.schoolwidget.classes.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ScheduleEngineTest {

  @Test
  fun evaluatesTuesdayActiveLessonAndAllRemainingUpcomingLessons() {
    val data = SampleData.createDefaultSchoolData()
    // Tuesday has 6 lessons; at 09:40 Lesson 2 (Литература) is active -> Lessons 3, 4, 5, 6 must all be in upcomingLessons!
    val tuesdayDuringLesson2 = LocalDateTime.of(2026, 12, 22, 9, 40, 0)
    val snapshot = ScheduleEngine.evaluate(data, tuesdayDuringLesson2)

    assertEquals(StatusKind.IN_LESSON, snapshot.kind)
    assertTrue(snapshot.currentTitle.contains("Литература"))
    assertEquals("09:25 – 10:10", snapshot.currentTimeRange)
    assertEquals(4, snapshot.upcomingLessons.size)
    assertTrue(snapshot.upcomingLessons[0].title.contains("3. Информатика"))
    assertTrue(snapshot.upcomingLessons[1].title.contains("4. Химия"))
    assertTrue(snapshot.upcomingLessons[2].title.contains("5. Физкультура"))
    assertTrue(snapshot.upcomingLessons[3].title.contains("6. Биология"))
    assertNotNull(snapshot.countdownTargetEpochMillis)
  }

  @Test
  fun evaluatesAfterLessonsWithAllNextDayUpcomingLessons() {
    val data = SampleData.createDefaultSchoolData()
    // Tuesday at 19:00 -> after lessons -> shows Tomorrow (Wednesday): 1st lesson as primary, and lessons 2..6 (5 items) in upcomingLessons!
    val tuesdayEvening = LocalDateTime.of(2026, 12, 22, 19, 0, 0)
    val snapshot = ScheduleEngine.evaluate(data, tuesdayEvening)

    assertEquals(StatusKind.AFTER_LESSONS, snapshot.kind)
    assertTrue(snapshot.currentTitle.contains("1. Алгебра"))
    assertEquals(5, snapshot.upcomingLessons.size)
    assertTrue(snapshot.upcomingLessons[0].title.contains("2. Физика"))
    assertTrue(snapshot.upcomingLessons[4].title.contains("6. Русский язык"))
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
    assertEquals(4, snapshot.upcomingLessons.size)
    assertTrue(snapshot.upcomingLessons[0].title.contains("3. Информатика"))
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

    val unbolded = RichTextFormatter.toggleWordSimpleTag(phrase, 0, "b")
    val tokens = RichTextFormatter.tokenizeWords(unbolded)
    assertFalse(tokens[0].isBold)
    assertTrue(tokens[1].isUnderline)

    val annotated = RichTextFormatter.toComposeAnnotatedString(phrase, WidgetStyleConfig())
    assertEquals("Алгебра контрольная 🎄", annotated.text)
  }
}
