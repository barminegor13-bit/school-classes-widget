package com.schoolwidget.classes.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class StatusKind {
  IN_LESSON,
  IN_BREAK,
  BEFORE_LESSONS,
  AFTER_LESSONS,
  DAY_OFF,
}

data class ScheduleRowDisplay(
  val slotNumber: Int,
  val title: String,
  val timeRange: String,
  val breakAfterMinutes: Int?,
  val isCurrent: Boolean,
  val isPast: Boolean,
)

data class UpcomingLessonDisplay(
  val title: String,
  val timeRange: String,
  val breakBeforeMinutes: Int? = null,
)

data class WidgetSnapshot(
  val kind: StatusKind,
  val badgeText: String,
  val dayHeaderText: String,
  val currentTitle: String,
  val currentTimeRange: String,
  val nextLineText: String,
  val upcomingHeader: String,
  val upcomingLessons: List<UpcomingLessonDisplay>,
  val countdownPrefix: String,
  val countdownTargetEpochMillis: Long?,
  val nextTransitionEpochMillis: Long,
  val isAccentHighlighted: Boolean,
  val isBreakAccent: Boolean,
  val scheduleListTitle: String,
  val scheduleRows: List<ScheduleRowDisplay>,
) {
  /**
   * Formats all upcoming lessons as multi-line strings (used in Custom Layout canvas & fallback lines).
   */
  fun formatUpcomingLines(showBreakInfo: Boolean, customFirstPrefix: String? = null): List<String> {
    if (upcomingLessons.isEmpty()) {
      return if (nextLineText.isNotBlank()) listOf(nextLineText) else emptyList()
    }
    return upcomingLessons.mapIndexed { index, item ->
      val prefix = if (index == 0) {
        val p = customFirstPrefix?.trim()?.takeIf { it.isNotEmpty() } ?: upcomingHeader
        if (p.isNotBlank()) "$p " else ""
      } else {
        ""
      }
      val breakTag = if (index == 0 && showBreakInfo && (item.breakBeforeMinutes ?: 0) > 0) {
        " (пер. ${item.breakBeforeMinutes} мин)"
      } else {
        ""
      }
      val timePart = if (item.timeRange.isNotBlank()) " • ${item.timeRange}" else ""
      "$prefix${item.title}$timePart$breakTag"
    }
  }
}

object ScheduleEngine {

  private data class ScheduledSlot(
    val bell: BellSlot,
    val entry: LessonEntry,
  )

  fun evaluate(
    data: SchoolData,
    now: LocalDateTime = LocalDateTime.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): WidgetSnapshot {
    val effectiveNow = when (data.demoMode) {
      DemoMode.LIVE -> now
      DemoMode.DEMO_LESSON -> buildDemoTime(data, now, wantBreak = false)
      DemoMode.DEMO_BREAK -> buildDemoTime(data, now, wantBreak = true)
    }
    return evaluateAt(data, effectiveNow, now, zoneId)
  }

  private fun buildDemoTime(data: SchoolData, realNow: LocalDateTime, wantBreak: Boolean): LocalDateTime {
    val currentDow = realNow.dayOfWeek.value
    val preferredDays = listOf(currentDow) + (1..7).filter { it != currentDow }
    val demoDay = preferredDays.firstOrNull { day ->
      activeSlotsForDay(data, day).size >= 2
    } ?: preferredDays.firstOrNull { day ->
      activeSlotsForDay(data, day).isNotEmpty()
    } ?: 1

    val sortedBells = data.bellsForDay(demoDay)
    val demoDate = realNow.toLocalDate().plusDays((demoDay - currentDow).toLong())
    val active = activeSlotsForDay(data, demoDay)

    if (active.isEmpty() && sortedBells.isEmpty()) return realNow

    return if (!wantBreak) {
      val slot = active.firstOrNull()?.bell ?: sortedBells.first()
      val midMinute = slot.startMinutes + (slot.durationMinutes / 3).coerceAtLeast(1)
      LocalDateTime.of(demoDate, LocalTime.of(midMinute / 60, midMinute % 60, 25))
    } else {
      if (active.size >= 2) {
        val breakStart = active[0].bell.endMinutes
        val breakEnd = active[1].bell.startMinutes
        val mid = breakStart + ((breakEnd - breakStart) / 2).coerceAtLeast(0)
        LocalDateTime.of(demoDate, LocalTime.of((mid / 60).coerceIn(0, 23), (mid % 60).coerceIn(0, 59), 15))
      } else {
        val slot = active.firstOrNull()?.bell ?: sortedBells.first()
        val endMin = slot.endMinutes.coerceAtMost(23 * 60 + 50)
        LocalDateTime.of(demoDate, LocalTime.of(endMin / 60, (endMin % 60 + 2).coerceAtMost(59), 15))
      }
    }
  }

  private fun activeSlotsForDay(data: SchoolData, dayOfWeek: Int): List<ScheduledSlot> {
    val sortedBells = data.bellsForDay(dayOfWeek)
    val entriesBySlot = data.weeklySchedule[dayOfWeek].orEmpty().associateBy { it.slotNumber }
    return sortedBells.mapNotNull { bell ->
      val entry = entriesBySlot[bell.number]
      if (entry != null && RichTextFormatter.stripTags(entry.subject).isNotBlank()) {
        ScheduledSlot(bell, entry)
      } else {
        null
      }
    }
  }

  private fun formatLessonTitle(slot: ScheduledSlot, style: WidgetStyleConfig, includeNumber: Boolean = true): String {
    val prefix = if (includeNumber) "${slot.bell.number}. " else ""
    val roomSuffix = if (style.showRoomNumbers && slot.entry.room.isNotBlank()) {
      " (каб. ${slot.entry.room})"
    } else {
      ""
    }
    return "$prefix${slot.entry.subject}$roomSuffix"
  }

  private fun buildUpcomingList(
    slots: List<ScheduledSlot>,
    fromIndex: Int,
    style: WidgetStyleConfig,
    previousEndMinutes: Int? = null,
  ): List<UpcomingLessonDisplay> {
    if (fromIndex >= slots.size) return emptyList()
    return (fromIndex until slots.size).map { idx ->
      val s = slots[idx]
      val prevEnd = if (idx == fromIndex) previousEndMinutes else slots[idx - 1].bell.endMinutes
      val breakBefore = prevEnd?.let { (s.bell.startMinutes - it).coerceAtLeast(0) }?.takeIf { it > 0 }
      UpcomingLessonDisplay(
        title = formatLessonTitle(s, style, includeNumber = true),
        timeRange = s.bell.rangeText(),
        breakBeforeMinutes = breakBefore,
      )
    }
  }

  private fun buildRowsForDay(
    slots: List<ScheduledSlot>,
    style: WidgetStyleConfig,
    currentSecondsOfDay: Int?,
  ): List<ScheduleRowDisplay> {
    return slots.mapIndexed { idx, slot ->
      val startSec = slot.bell.startMinutes * 60
      val endSec = slot.bell.endMinutes * 60
      val nextSlot = slots.getOrNull(idx + 1)
      val breakMins = nextSlot?.let { (it.bell.startMinutes - slot.bell.endMinutes).coerceAtLeast(0) }
      val isCurrent = currentSecondsOfDay != null && currentSecondsOfDay in startSec until endSec
      val isPast = currentSecondsOfDay != null && currentSecondsOfDay >= endSec
      ScheduleRowDisplay(
        slotNumber = slot.bell.number,
        title = formatLessonTitle(slot, style, includeNumber = true),
        timeRange = slot.bell.rangeText(),
        breakAfterMinutes = breakMins?.takeIf { it > 0 },
        isCurrent = isCurrent,
        isPast = isPast,
      )
    }
  }

  private fun epochMillisAt(date: LocalDate, minutesFromMidnight: Int, zoneId: ZoneId): Long {
    val clamped = minutesFromMidnight.coerceIn(0, 23 * 60 + 59)
    val ldt = LocalDateTime.of(date, LocalTime.of(clamped / 60, clamped % 60, 0))
    return ldt.atZone(zoneId).toInstant().toEpochMilli()
  }

  private fun nextMidnightEpochMillis(realNow: LocalDateTime, zoneId: ZoneId): Long {
    val tomorrow = realNow.toLocalDate().plusDays(1)
    return LocalDateTime.of(tomorrow, LocalTime.of(0, 0, 5))
      .atZone(zoneId)
      .toInstant()
      .toEpochMilli()
  }

  private fun evaluateAt(
    data: SchoolData,
    evalNow: LocalDateTime,
    realNow: LocalDateTime,
    zoneId: ZoneId,
  ): WidgetSnapshot {
    val style = data.style
    val todayDow = evalNow.dayOfWeek.value
    val todayDate = evalNow.toLocalDate()
    val realNowMillis = realNow.atZone(zoneId).toInstant().toEpochMilli()
    val evalNowMillis = evalNow.atZone(zoneId).toInstant().toEpochMilli()
    val demoClockShift = realNowMillis - evalNowMillis

    val todaySlots = activeSlotsForDay(data, todayDow)
    val currentSec = evalNow.toLocalTime().toSecondOfDay()
    val demoTag = when (data.demoMode) {
      DemoMode.LIVE -> ""
      DemoMode.DEMO_LESSON -> " • ТЕСТ"
      DemoMode.DEMO_BREAK -> " • ТЕСТ"
    }

    if (todaySlots.isEmpty()) {
      return buildNextDayPreviewSnapshot(
        data = data,
        todayDow = todayDow,
        badge = "ВЫХОДНОЙ$demoTag",
        kind = StatusKind.DAY_OFF,
        realNow = realNow,
        zoneId = zoneId,
      )
    }

    val first = todaySlots.first()
    val firstStartSec = first.bell.startMinutes * 60
    val todayHeader = "${TimeUtils.dayFullName(todayDow)} • ${todaySlots.size} ${lessonsWord(todaySlots.size)}"

    // 1. Before lessons start today (first lesson is highlighted; remaining lessons 2..N are in upcomingLessons)
    if (currentSec < firstStartSec) {
      val targetEvalMillis = epochMillisAt(todayDate, first.bell.startMinutes, zoneId)
      val targetRealMillis = targetEvalMillis + demoClockShift
      val upcoming = buildUpcomingList(todaySlots, fromIndex = 1, style = style, previousEndMinutes = first.bell.endMinutes)
      val second = todaySlots.getOrNull(1)
      val nextLine = if (second != null) {
        "Далее: ${formatLessonTitle(second, style)} • ${second.bell.rangeText()}"
      } else {
        "Далее: сегодня только один урок"
      }
      return WidgetSnapshot(
        kind = StatusKind.BEFORE_LESSONS,
        badgeText = "ДО УРОКОВ$demoTag",
        dayHeaderText = todayHeader,
        currentTitle = formatLessonTitle(first, style),
        currentTimeRange = first.bell.rangeText(),
        nextLineText = nextLine,
        upcomingHeader = "Далее:",
        upcomingLessons = upcoming,
        countdownPrefix = "Начало через",
        countdownTargetEpochMillis = targetRealMillis,
        nextTransitionEpochMillis = if (data.demoMode == DemoMode.LIVE) targetRealMillis else realNowMillis + 3600_000L,
        isAccentHighlighted = true,
        isBreakAccent = false,
        scheduleListTitle = "Расписание на сегодня (${TimeUtils.dayShortName(todayDow)})",
        scheduleRows = buildRowsForDay(todaySlots, style, currentSec),
      )
    }

    // 2. Check active lesson or break between lessons
    for (i in todaySlots.indices) {
      val slot = todaySlots[i]
      val startSec = slot.bell.startMinutes * 60
      val endSec = slot.bell.endMinutes * 60

      if (currentSec in startSec until endSec) {
        val targetEvalMillis = epochMillisAt(todayDate, slot.bell.endMinutes, zoneId)
        val targetRealMillis = targetEvalMillis + demoClockShift
        val upcoming = buildUpcomingList(todaySlots, fromIndex = i + 1, style = style, previousEndMinutes = slot.bell.endMinutes)
        val next = todaySlots.getOrNull(i + 1)
        val nextLine = if (next != null) {
          val breakMins = (next.bell.startMinutes - slot.bell.endMinutes).coerceAtLeast(0)
          val breakInfo = if (style.showBreakInNextLine && breakMins > 0) " (пер. $breakMins мин)" else ""
          "Далее: ${formatLessonTitle(next, style)} • ${next.bell.rangeText()}$breakInfo"
        } else {
          "Далее: это последний урок на сегодня"
        }

        return WidgetSnapshot(
          kind = StatusKind.IN_LESSON,
          badgeText = "ИДЁТ ${slot.bell.number}-Й УРОК$demoTag",
          dayHeaderText = todayHeader,
          currentTitle = formatLessonTitle(slot, style),
          currentTimeRange = slot.bell.rangeText(),
          nextLineText = nextLine,
          upcomingHeader = "Далее:",
          upcomingLessons = upcoming,
          countdownPrefix = "До звонка",
          countdownTargetEpochMillis = targetRealMillis,
          nextTransitionEpochMillis = if (data.demoMode == DemoMode.LIVE) targetRealMillis else realNowMillis + 3600_000L,
          isAccentHighlighted = true,
          isBreakAccent = false,
          scheduleListTitle = "Сегодня (${TimeUtils.dayShortName(todayDow)})",
          scheduleRows = buildRowsForDay(todaySlots, style, currentSec),
        )
      }

      val next = todaySlots.getOrNull(i + 1)
      if (next != null) {
        val nextStartSec = next.bell.startMinutes * 60
        if (currentSec in endSec until nextStartSec) {
          val breakStartMin = slot.bell.endMinutes
          val breakEndMin = next.bell.startMinutes
          val breakDuration = (breakEndMin - breakStartMin).coerceAtLeast(0)
          val targetEvalMillis = epochMillisAt(todayDate, breakEndMin, zoneId)
          val targetRealMillis = targetEvalMillis + demoClockShift
          val upcoming = buildUpcomingList(todaySlots, fromIndex = i + 1, style = style, previousEndMinutes = null)

          return WidgetSnapshot(
            kind = StatusKind.IN_BREAK,
            badgeText = "ПЕРЕМЕНА$demoTag",
            dayHeaderText = todayHeader,
            currentTitle = "Перемена ($breakDuration мин)",
            currentTimeRange = "${TimeUtils.formatMinutes(breakStartMin)} – ${TimeUtils.formatMinutes(breakEndMin)}",
            nextLineText = "Следующий: ${formatLessonTitle(next, style)} • ${next.bell.rangeText()}",
            upcomingHeader = "Следующий:",
            upcomingLessons = upcoming,
            countdownPrefix = "До урока",
            countdownTargetEpochMillis = targetRealMillis,
            nextTransitionEpochMillis = if (data.demoMode == DemoMode.LIVE) targetRealMillis else realNowMillis + 3600_000L,
            isAccentHighlighted = true,
            isBreakAccent = true,
            scheduleListTitle = "Сегодня (${TimeUtils.dayShortName(todayDow)})",
            scheduleRows = buildRowsForDay(todaySlots, style, currentSec),
          )
        }
      }
    }

    // 3. After today's lessons finished
    return buildNextDayPreviewSnapshot(
      data = data,
      todayDow = todayDow,
      badge = "УРОКИ ОКОНЧЕНЫ$demoTag",
      kind = StatusKind.AFTER_LESSONS,
      realNow = realNow,
      zoneId = zoneId,
    )
  }

  private fun buildNextDayPreviewSnapshot(
    data: SchoolData,
    todayDow: Int,
    badge: String,
    kind: StatusKind,
    realNow: LocalDateTime,
    zoneId: ZoneId,
  ): WidgetSnapshot {
    val style = data.style
    for (offset in 1..7) {
      val candidateDow = ((todayDow - 1 + offset) % 7) + 1
      val candidateSlots = activeSlotsForDay(data, candidateDow)
      if (candidateSlots.isNotEmpty()) {
        val dayPrefix = if (offset == 1) {
          "Завтра (${TimeUtils.dayShortName(candidateDow)})"
        } else {
          TimeUtils.dayAccusativeName(candidateDow)
        }
        val first = candidateSlots.first()
        val upcoming = buildUpcomingList(candidateSlots, fromIndex = 1, style = style, previousEndMinutes = first.bell.endMinutes)
        val second = candidateSlots.getOrNull(1)
        val nextLine = if (second != null) {
          "Далее: ${formatLessonTitle(second, style)} • ${second.bell.rangeText()}"
        } else {
          "Всего 1 урок (${first.bell.rangeText()})"
        }
        return WidgetSnapshot(
          kind = kind,
          badgeText = badge,
          dayHeaderText = "$dayPrefix • ${candidateSlots.size} ${lessonsWord(candidateSlots.size)}",
          currentTitle = "$dayPrefix: ${formatLessonTitle(first, style)}",
          currentTimeRange = first.bell.rangeText(),
          nextLineText = nextLine,
          upcomingHeader = "Далее:",
          upcomingLessons = upcoming,
          countdownPrefix = "",
          countdownTargetEpochMillis = null,
          nextTransitionEpochMillis = nextMidnightEpochMillis(realNow, zoneId),
          isAccentHighlighted = false,
          isBreakAccent = false,
          scheduleListTitle = "Расписание: ${dayPrefix.lowercase()}",
          scheduleRows = buildRowsForDay(candidateSlots, style, currentSecondsOfDay = null),
        )
      }
    }

    return WidgetSnapshot(
      kind = StatusKind.DAY_OFF,
      badgeText = "НЕТ УРОКОВ",
      dayHeaderText = TimeUtils.dayFullName(todayDow),
      currentTitle = "Расписание пусто",
      currentTimeRange = "",
      nextLineText = "Нажмите на виджет, чтобы заполнить уроки и звонки",
      upcomingHeader = "",
      upcomingLessons = emptyList(),
      countdownPrefix = "",
      countdownTargetEpochMillis = null,
      nextTransitionEpochMillis = nextMidnightEpochMillis(realNow, zoneId),
      isAccentHighlighted = false,
      isBreakAccent = false,
      scheduleListTitle = "Расписание не заполнено",
      scheduleRows = emptyList(),
    )
  }

  private fun lessonsWord(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
      mod100 in 11..19 -> "уроков"
      mod10 == 1 -> "урок"
      mod10 in 2..4 -> "урока"
      else -> "уроков"
    }
  }
}
