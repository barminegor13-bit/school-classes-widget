package com.schoolwidget.classes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.schoolwidget.classes.data.BellSlot
import com.schoolwidget.classes.data.CanvasElement
import com.schoolwidget.classes.data.CanvasElementKind
import com.schoolwidget.classes.data.ColorUtils
import com.schoolwidget.classes.data.CustomLayoutConfig
import com.schoolwidget.classes.data.DemoMode
import com.schoolwidget.classes.data.FontScaleMode
import com.schoolwidget.classes.data.LessonEntry
import com.schoolwidget.classes.data.SampleData
import com.schoolwidget.classes.data.SchoolData
import com.schoolwidget.classes.data.ScheduleRepository
import com.schoolwidget.classes.data.SnowDensity
import com.schoolwidget.classes.data.TextHorizontalAlign
import com.schoolwidget.classes.data.WidgetStyleConfig
import com.schoolwidget.classes.widget.WidgetBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.util.UUID

class EditorViewModel(application: Application) : AndroidViewModel(application) {
  private val repo = ScheduleRepository(application)

  private val _schoolData = MutableStateFlow(repo.load())
  val schoolData: StateFlow<SchoolData> = _schoolData.asStateFlow()

  private val _selectedDay = MutableStateFlow(
    LocalDate.now().dayOfWeek.value.let { if (it == 7) 1 else it }
  )
  val selectedDay: StateFlow<Int> = _selectedDay.asStateFlow()

  private fun persistAndRefresh(updated: SchoolData) {
    repo.save(updated)
    val reloaded = repo.load()
    _schoolData.value = reloaded
    WidgetBridge.refreshAllWidgets(getApplication())
  }

  fun selectDay(day: Int) {
    _selectedDay.value = day.coerceIn(1, 7)
  }

  fun setDemoMode(mode: DemoMode) {
    persistAndRefresh(_schoolData.value.copy(demoMode = mode))
  }

  fun loadSampleSchedule() {
    val currentStyle = _schoolData.value.style
    val currentLayout = _schoolData.value.customLayout
    val sample = SampleData.createDefaultSchoolData().copy(
      style = currentStyle,
      customLayout = currentLayout,
    )
    persistAndRefresh(sample)
  }

  fun updateBellTimeForDay(dayOfWeek: Int, slotNumber: Int, newStartMinutes: Int, newEndMinutes: Int) {
    val validStart = newStartMinutes.coerceIn(0, 23 * 60 + 50)
    val validEnd = newEndMinutes.coerceAtLeast(validStart + 5).coerceAtMost(23 * 60 + 59)
    val currentDayBells = _schoolData.value.bellsForDay(dayOfWeek)
    val updatedDayBells = currentDayBells.map { bell ->
      if (bell.number == slotNumber) {
        bell.copy(startMinutes = validStart, endMinutes = validEnd)
      } else {
        bell
      }
    }
    val updatedMap = _schoolData.value.dailyBells.toMutableMap()
    updatedMap[dayOfWeek] = updatedDayBells
    persistAndRefresh(_schoolData.value.copy(dailyBells = updatedMap))
  }

  fun addBellSlotForDay(dayOfWeek: Int) {
    val currentBells = _schoolData.value.bellsForDay(dayOfWeek)
    if (currentBells.size >= 12) return
    val nextNumber = currentBells.size + 1
    val lastDuration = currentBells.lastOrNull()?.durationMinutes?.coerceIn(20, 90) ?: 45
    val lastEnd = currentBells.lastOrNull()?.endMinutes ?: (8 * 60 + 20)
    val newStart = (lastEnd + 10).coerceAtMost(23 * 60 + 10)
    val newEnd = (newStart + lastDuration).coerceAtMost(23 * 60 + 55)
    val updatedDayBells = currentBells + BellSlot(nextNumber, newStart, newEnd)
    val updatedMap = _schoolData.value.dailyBells.toMutableMap()
    updatedMap[dayOfWeek] = updatedDayBells
    persistAndRefresh(_schoolData.value.copy(dailyBells = updatedMap))
  }

  fun removeBellSlotForDay(dayOfWeek: Int, slotNumber: Int) {
    val currentBells = _schoolData.value.bellsForDay(dayOfWeek)
    if (currentBells.size <= 1) return
    val updatedDayBells = currentBells.filterNot { it.number == slotNumber }
    val updatedMap = _schoolData.value.dailyBells.toMutableMap()
    updatedMap[dayOfWeek] = updatedDayBells
    persistAndRefresh(_schoolData.value.copy(dailyBells = updatedMap))
  }

  fun copyDayBells(fromDay: Int, toDay: Int) {
    if (fromDay == toDay) return
    val sourceBells = _schoolData.value.bellsForDay(fromDay).map { it.copy() }
    val updatedMap = _schoolData.value.dailyBells.toMutableMap()
    updatedMap[toDay] = sourceBells
    persistAndRefresh(_schoolData.value.copy(dailyBells = updatedMap))
  }

  fun applyDayBellsToDays(fromDay: Int, targetDays: List<Int>) {
    val sourceBells = _schoolData.value.bellsForDay(fromDay)
    val updatedMap = _schoolData.value.dailyBells.toMutableMap()
    for (day in targetDays) {
      if (day in 1..7) {
        updatedMap[day] = sourceBells.map { it.copy() }
      }
    }
    persistAndRefresh(_schoolData.value.copy(dailyBells = updatedMap))
  }

  fun updateLesson(dayOfWeek: Int, slotNumber: Int, subject: String, room: String) {
    val currentMap = _schoolData.value.weeklySchedule.toMutableMap()
    val dayList = currentMap[dayOfWeek].orEmpty().toMutableList()
    val idx = dayList.indexOfFirst { it.slotNumber == slotNumber }
    val newEntry = LessonEntry(slotNumber = slotNumber, subject = subject, room = room)
    if (idx >= 0) {
      dayList[idx] = newEntry
    } else {
      dayList.add(newEntry)
    }
    currentMap[dayOfWeek] = dayList
    val updated = _schoolData.value.copy(weeklySchedule = currentMap)
    _schoolData.value = updated
    repo.save(updated)
    WidgetBridge.refreshAllWidgets(getApplication())
  }

  fun clearDay(dayOfWeek: Int) {
    val currentMap = _schoolData.value.weeklySchedule.toMutableMap()
    currentMap[dayOfWeek] = _schoolData.value.bellsForDay(dayOfWeek).map { bell ->
      LessonEntry(bell.number, "", "")
    }
    persistAndRefresh(_schoolData.value.copy(weeklySchedule = currentMap))
  }

  fun copyDaySchedule(fromDay: Int, toDay: Int, alsoCopyBells: Boolean = false) {
    if (fromDay == toDay) return
    val currentScheduleMap = _schoolData.value.weeklySchedule.toMutableMap()
    currentScheduleMap[toDay] = _schoolData.value.weeklySchedule[fromDay].orEmpty().map { it.copy() }

    val currentBellsMap = _schoolData.value.dailyBells.toMutableMap()
    if (alsoCopyBells) {
      currentBellsMap[toDay] = _schoolData.value.bellsForDay(fromDay).map { it.copy() }
    }

    persistAndRefresh(
      _schoolData.value.copy(
        dailyBells = currentBellsMap,
        weeklySchedule = currentScheduleMap,
      )
    )
  }

  // --- Style, Gradients & Snowflakes ---

  fun updateStyle(transform: (WidgetStyleConfig) -> WidgetStyleConfig) {
    val updatedStyle = transform(_schoolData.value.style)
    persistAndRefresh(_schoolData.value.copy(style = updatedStyle))
  }

  fun setBackgroundPreset(hex: String) {
    if (!ColorUtils.isValidHex(hex)) return
    val isLightBg = hex.equals("#F8FAFC", ignoreCase = true) || hex.equals("#FFFFFF", ignoreCase = true)
    updateStyle { old ->
      old.copy(
        useGradient = false,
        backgroundColorHex = hex.uppercase(),
        primaryTextColorHex = if (isLightBg) "#0F172A" else "#F8FAFC",
        secondaryTextColorHex = if (isLightBg) "#64748B" else "#94A3B8",
      )
    }
  }

  fun applyGradientPreset(preset: SampleData.GradientPreset) {
    updateStyle { old ->
      old.copy(
        useGradient = true,
        gradientStartHex = preset.startHex,
        gradientCenterHex = preset.centerHex,
        gradientEndHex = preset.endHex,
        primaryTextColorHex = if (preset.isLight) "#0F172A" else "#F8FAFC",
        secondaryTextColorHex = if (preset.isLight) "#475569" else "#CBD5E1",
      )
    }
  }

  fun setFontScale(mode: FontScaleMode) {
    updateStyle { it.copy(fontScaleMode = mode) }
  }

  fun setSnowflakesEnabled(enabled: Boolean) {
    updateStyle { it.copy(snowflakesEnabled = enabled) }
  }

  fun setSnowDensity(density: SnowDensity) {
    updateStyle { it.copy(snowDensity = density) }
  }

  fun resetStyleToDefault() {
    persistAndRefresh(_schoolData.value.copy(style = WidgetStyleConfig()))
  }

  // --- Custom Widget Layout Constructor (Макет) ---

  fun setCustomLayoutEnabled(enabled: Boolean) {
    val updatedLayout = _schoolData.value.customLayout.copy(enabled = enabled)
    persistAndRefresh(_schoolData.value.copy(customLayout = updatedLayout))
  }

  fun updateCanvasElement(elementId: String, transform: (CanvasElement) -> CanvasElement) {
    val current = _schoolData.value.customLayout
    val updatedElements = current.elements.map { el ->
      if (el.id == elementId) transform(el) else el
    }
    val updated = _schoolData.value.copy(
      customLayout = current.copy(enabled = true, elements = updatedElements)
    )
    _schoolData.value = updated
    repo.save(updated)
    WidgetBridge.refreshAllWidgets(getApplication())
  }

  fun moveCanvasElement(elementId: String, newXPercent: Float, newYPercent: Float) {
    updateCanvasElement(elementId) { el ->
      el.copy(
        xPercent = newXPercent.coerceIn(0f, 100f),
        yPercent = newYPercent.coerceIn(0f, 100f),
      )
    }
  }

  fun removeOrHideCanvasElement(elementId: String) {
    val current = _schoolData.value.customLayout
    val target = current.elements.firstOrNull { it.id == elementId } ?: return
    val updatedElements = if (target.kind.isBuiltIn) {
      current.elements.map { if (it.id == elementId) it.copy(visible = false) else it }
    } else {
      current.elements.filterNot { it.id == elementId }
    }
    persistAndRefresh(
      _schoolData.value.copy(
        customLayout = current.copy(enabled = true, elements = updatedElements)
      )
    )
  }

  fun restoreBuiltInElement(elementId: String) {
    updateCanvasElement(elementId) { it.copy(visible = true) }
  }

  fun addCustomTextElement(initialText: String = "🎄 С Новым годом! ✨"): String {
    val current = _schoolData.value.customLayout
    val newId = "custom_${UUID.randomUUID().toString().take(8)}"
    val customCount = current.elements.count { it.kind == CanvasElementKind.CUSTOM_TEXT }
    val newElement = CanvasElement(
      id = newId,
      kind = CanvasElementKind.CUSTOM_TEXT,
      visible = true,
      customText = initialText,
      xPercent = 50f,
      yPercent = (62f + (customCount % 3) * 8f).coerceIn(10f, 90f),
      align = TextHorizontalAlign.CENTER,
      fontSizeSp = 13.5f,
      customColorHex = "#FDE047",
    )
    val updated = _schoolData.value.copy(
      customLayout = current.copy(
        enabled = true,
        elements = current.elements + newElement,
      )
    )
    persistAndRefresh(updated)
    return newId
  }

  fun resetCustomLayoutToDefault() {
    persistAndRefresh(
      _schoolData.value.copy(
        customLayout = CustomLayoutConfig(
          enabled = _schoolData.value.customLayout.enabled,
          elements = CustomLayoutConfig.defaultCanvasElements(),
        )
      )
    )
  }
}
