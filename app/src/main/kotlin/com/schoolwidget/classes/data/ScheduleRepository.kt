package com.schoolwidget.classes.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ScheduleRepository(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun load(): SchoolData {
    val raw = prefs.getString(KEY_SCHOOL_DATA_JSON, null)
    if (raw.isNullOrBlank()) {
      val initial = SampleData.createDefaultSchoolData()
      save(initial)
      return initial
    }
    return try {
      deserialize(raw)
    } catch (_: Exception) {
      SampleData.createDefaultSchoolData()
    }
  }

  fun save(data: SchoolData) {
    val fallbackBells = data.bells
      .ifEmpty { SampleData.defaultBells() }
      .sortedBy { it.startMinutes }
      .mapIndexed { index, slot -> slot.copy(number = index + 1) }

    val normalizedDailyBells = mutableMapOf<Int, List<BellSlot>>()
    val normalizedSchedule = mutableMapOf<Int, List<LessonEntry>>()

    for (day in 1..7) {
      val rawDayBells = data.dailyBells[day]?.takeIf { it.isNotEmpty() } ?: fallbackBells
      val sortedRaw = rawDayBells.sortedBy { it.startMinutes }
      val dayBells = sortedRaw.mapIndexed { index, slot -> slot.copy(number = index + 1) }
      val oldToNewNumber = sortedRaw.mapIndexed { index, oldSlot -> oldSlot.number to (index + 1) }.toMap()

      normalizedDailyBells[day] = dayBells

      val existingEntries = data.weeklySchedule[day].orEmpty()
      val byNewSlot = existingEntries.associateBy { oldToNewNumber[it.slotNumber] ?: it.slotNumber }
      normalizedSchedule[day] = dayBells.map { bell ->
        val found = byNewSlot[bell.number]
        LessonEntry(
          slotNumber = bell.number,
          subject = found?.subject?.trim().orEmpty(),
          room = found?.room?.trim().orEmpty(),
        )
      }
    }

    val normalized = data.copy(
      bells = normalizedDailyBells[2] ?: fallbackBells,
      dailyBells = normalizedDailyBells,
      weeklySchedule = normalizedSchedule,
    )
    prefs.edit().putString(KEY_SCHOOL_DATA_JSON, serialize(normalized)).apply()
  }

  private fun serializeBellsArray(bells: List<BellSlot>): JSONArray {
    val bellsArr = JSONArray()
    for (bell in bells) {
      bellsArr.put(
        JSONObject()
          .put("number", bell.number)
          .put("startMinutes", bell.startMinutes)
          .put("endMinutes", bell.endMinutes)
      )
    }
    return bellsArr
  }

  private fun deserializeBellsArray(bellsArr: JSONArray?): List<BellSlot> {
    if (bellsArr == null) return emptyList()
    val bells = mutableListOf<BellSlot>()
    for (i in 0 until bellsArr.length()) {
      val obj = bellsArr.getJSONObject(i)
      bells.add(
        BellSlot(
          number = obj.optInt("number", i + 1),
          startMinutes = obj.optInt("startMinutes", 8 * 60 + 30),
          endMinutes = obj.optInt("endMinutes", 9 * 60 + 15),
        )
      )
    }
    return bells
  }

  private fun serialize(data: SchoolData): String {
    val root = JSONObject()
    root.put("bells", serializeBellsArray(data.bells))

    val dailyBellsObj = JSONObject()
    for (day in 1..7) {
      dailyBellsObj.put(day.toString(), serializeBellsArray(data.bellsForDay(day)))
    }
    root.put("dailyBells", dailyBellsObj)

    val scheduleObj = JSONObject()
    for (day in 1..7) {
      val arr = JSONArray()
      for (entry in data.weeklySchedule[day].orEmpty()) {
        arr.put(
          JSONObject()
            .put("slotNumber", entry.slotNumber)
            .put("subject", entry.subject)
            .put("room", entry.room)
        )
      }
      scheduleObj.put(day.toString(), arr)
    }
    root.put("weeklySchedule", scheduleObj)

    val style = data.style
    root.put(
      "style",
      JSONObject()
        .put("activeLessonColorHex", style.activeLessonColorHex)
        .put("activeBreakColorHex", style.activeBreakColorHex)
        .put("backgroundColorHex", style.backgroundColorHex)
        .put("backgroundOpacityPercent", style.backgroundOpacityPercent)
        .put("primaryTextColorHex", style.primaryTextColorHex)
        .put("secondaryTextColorHex", style.secondaryTextColorHex)
        .put("fontScaleMode", style.fontScaleMode.name)
        .put("showRoomNumbers", style.showRoomNumbers)
        .put("showBreakInNextLine", style.showBreakInNextLine)
        .put("useGradient", style.useGradient)
        .put("gradientStartHex", style.gradientStartHex)
        .put("gradientCenterHex", style.gradientCenterHex)
        .put("gradientEndHex", style.gradientEndHex)
        .put("gradientDirection", style.gradientDirection.name)
        .put("cornerRadiusDp", style.cornerRadiusDp)
        .put("borderStyle", style.borderStyle.name)
        .put("textShadow", style.textShadow)
        .put("globalFont", style.globalFont.name)
        .put("globalBold", style.globalBold)
        .put("globalItalic", style.globalItalic)
        .put("globalUnderline", style.globalUnderline)
        .put("snowflakesEnabled", style.snowflakesEnabled)
        .put("snowDensity", style.snowDensity.name)
    )

    val layoutObj = JSONObject()
    layoutObj.put("enabled", data.customLayout.enabled)
    val elemsArr = JSONArray()
    for (el in data.customLayout.elements) {
      elemsArr.put(
        JSONObject()
          .put("id", el.id)
          .put("kind", el.kind.name)
          .put("visible", el.visible)
          .put("customText", el.customText)
          .put("xPercent", el.xPercent.toDouble())
          .put("yPercent", el.yPercent.toDouble())
          .put("align", el.align.name)
          .put("fontSizeSp", el.fontSizeSp.toDouble())
          .put("customColorHex", el.customColorHex)
          .put("fontOverride", el.fontOverride)
      )
    }
    layoutObj.put("elements", elemsArr)
    root.put("customLayout", layoutObj)

    root.put("demoMode", data.demoMode.name)
    return root.toString()
  }

  private fun deserialize(raw: String): SchoolData {
    val root = JSONObject(raw)

    val parsedFallbackBells = deserializeBellsArray(root.optJSONArray("bells"))
    val finalFallbackBells = if (parsedFallbackBells.isEmpty()) SampleData.defaultBells() else parsedFallbackBells

    val dailyBellsObj = root.optJSONObject("dailyBells")
    val dailyBellsMap = mutableMapOf<Int, List<BellSlot>>()
    for (day in 1..7) {
      val parsedDay = deserializeBellsArray(dailyBellsObj?.optJSONArray(day.toString()))
      dailyBellsMap[day] = if (parsedDay.isNotEmpty()) {
        parsedDay
      } else {
        finalFallbackBells.map { it.copy() }
      }
    }

    val scheduleObj = root.optJSONObject("weeklySchedule") ?: JSONObject()
    val scheduleMap = mutableMapOf<Int, List<LessonEntry>>()
    for (day in 1..7) {
      val arr = scheduleObj.optJSONArray(day.toString())
      if (arr != null) {
        val list = mutableListOf<LessonEntry>()
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          list.add(
            LessonEntry(
              slotNumber = obj.optInt("slotNumber", i + 1),
              subject = obj.optString("subject", ""),
              room = obj.optString("room", ""),
            )
          )
        }
        scheduleMap[day] = list
      } else {
        scheduleMap[day] = emptyList()
      }
    }

    val styleObj = root.optJSONObject("style")
    val defaultStyle = WidgetStyleConfig()
    val style = if (styleObj != null) {
      val scaleName = styleObj.optString("fontScaleMode", FontScaleMode.NORMAL.name)
      val scaleMode = FontScaleMode.entries.firstOrNull { it.name == scaleName } ?: FontScaleMode.NORMAL
      val gradDirName = styleObj.optString("gradientDirection", defaultStyle.gradientDirection.name)
      val gradDir = GradientDirection.entries.firstOrNull { it.name == gradDirName } ?: defaultStyle.gradientDirection
      val borderName = styleObj.optString("borderStyle", defaultStyle.borderStyle.name)
      val border = BorderStyle.entries.firstOrNull { it.name == borderName } ?: defaultStyle.borderStyle
      val fontName = styleObj.optString("globalFont", defaultStyle.globalFont.name)
      val globalFont = WidgetFontFamily.entries.firstOrNull { it.name == fontName } ?: defaultStyle.globalFont
      val snowName = styleObj.optString("snowDensity", defaultStyle.snowDensity.name)
      val snowDensity = SnowDensity.entries.firstOrNull { it.name == snowName } ?: defaultStyle.snowDensity

      WidgetStyleConfig(
        activeLessonColorHex = styleObj.optString("activeLessonColorHex", defaultStyle.activeLessonColorHex),
        activeBreakColorHex = styleObj.optString("activeBreakColorHex", defaultStyle.activeBreakColorHex),
        backgroundColorHex = styleObj.optString("backgroundColorHex", defaultStyle.backgroundColorHex),
        backgroundOpacityPercent = styleObj.optInt("backgroundOpacityPercent", defaultStyle.backgroundOpacityPercent),
        primaryTextColorHex = styleObj.optString("primaryTextColorHex", defaultStyle.primaryTextColorHex),
        secondaryTextColorHex = styleObj.optString("secondaryTextColorHex", defaultStyle.secondaryTextColorHex),
        fontScaleMode = scaleMode,
        showRoomNumbers = styleObj.optBoolean("showRoomNumbers", defaultStyle.showRoomNumbers),
        showBreakInNextLine = styleObj.optBoolean("showBreakInNextLine", defaultStyle.showBreakInNextLine),
        useGradient = styleObj.optBoolean("useGradient", defaultStyle.useGradient),
        gradientStartHex = styleObj.optString("gradientStartHex", defaultStyle.gradientStartHex),
        gradientCenterHex = styleObj.optString("gradientCenterHex", defaultStyle.gradientCenterHex),
        gradientEndHex = styleObj.optString("gradientEndHex", defaultStyle.gradientEndHex),
        gradientDirection = gradDir,
        cornerRadiusDp = styleObj.optInt("cornerRadiusDp", defaultStyle.cornerRadiusDp).coerceIn(0, 36),
        borderStyle = border,
        textShadow = styleObj.optBoolean("textShadow", defaultStyle.textShadow),
        globalFont = globalFont,
        globalBold = styleObj.optBoolean("globalBold", defaultStyle.globalBold),
        globalItalic = styleObj.optBoolean("globalItalic", defaultStyle.globalItalic),
        globalUnderline = styleObj.optBoolean("globalUnderline", defaultStyle.globalUnderline),
        snowflakesEnabled = styleObj.optBoolean("snowflakesEnabled", defaultStyle.snowflakesEnabled),
        snowDensity = snowDensity,
      )
    } else {
      defaultStyle
    }

    val layoutObj = root.optJSONObject("customLayout")
    val customLayout = if (layoutObj != null) {
      val enabled = layoutObj.optBoolean("enabled", false)
      val arr = layoutObj.optJSONArray("elements")
      val parsedElements = mutableListOf<CanvasElement>()
      if (arr != null) {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val kindName = obj.optString("kind", CanvasElementKind.CUSTOM_TEXT.name)
          val kind = CanvasElementKind.entries.firstOrNull { it.name == kindName } ?: CanvasElementKind.CUSTOM_TEXT
          val alignName = obj.optString("align", TextHorizontalAlign.LEFT.name)
          val align = TextHorizontalAlign.entries.firstOrNull { it.name == alignName } ?: TextHorizontalAlign.LEFT
          val rawY = obj.optDouble("yPercent", 10.0).toFloat().coerceIn(0f, 100f)
          // Migrate legacy v2.0 bottom-pinned single next-lesson (y=88%) so multi-line upcoming list fits cleanly
          val migratedY = if (kind == CanvasElementKind.NEXT_LESSON && rawY >= 85f) 54f else rawY
          parsedElements.add(
            CanvasElement(
              id = obj.optString("id", "el_$i"),
              kind = kind,
              visible = obj.optBoolean("visible", true),
              customText = obj.optString("customText", ""),
              xPercent = obj.optDouble("xPercent", 5.0).toFloat().coerceIn(0f, 100f),
              yPercent = migratedY,
              align = align,
              fontSizeSp = obj.optDouble("fontSizeSp", 14.0).toFloat().coerceIn(8f, 36f),
              customColorHex = obj.optString("customColorHex", ""),
              fontOverride = obj.optString("fontOverride", ""),
            )
          )
        }
      }
      // Ensure all built-in elements exist in the list (even if hidden) so user can always restore them
      val existingBuiltIns = parsedElements.map { it.kind }.toSet()
      val missingBuiltIns = CustomLayoutConfig.defaultCanvasElements().filter { it.kind !in existingBuiltIns }
      CustomLayoutConfig(
        enabled = enabled,
        elements = if (parsedElements.isEmpty()) CustomLayoutConfig.defaultCanvasElements() else (parsedElements + missingBuiltIns),
      )
    } else {
      CustomLayoutConfig()
    }

    val demoName = root.optString("demoMode", DemoMode.LIVE.name)
    val demoMode = DemoMode.entries.firstOrNull { it.name == demoName } ?: DemoMode.LIVE

    return SchoolData(
      bells = finalFallbackBells,
      dailyBells = dailyBellsMap,
      weeklySchedule = scheduleMap,
      style = style,
      customLayout = customLayout,
      demoMode = demoMode,
    )
  }

  companion object {
    private const val PREFS_NAME = "school_widget_prefs"
    private const val KEY_SCHOOL_DATA_JSON = "school_data_v1"
  }
}
