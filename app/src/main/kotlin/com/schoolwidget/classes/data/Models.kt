package com.schoolwidget.classes.data

import android.graphics.Color as AndroidColor

data class BellSlot(
  val number: Int,
  val startMinutes: Int,
  val endMinutes: Int,
) {
  val durationMinutes: Int
    get() = (endMinutes - startMinutes).coerceAtLeast(0)

  fun startText(): String = TimeUtils.formatMinutes(startMinutes)
  fun endText(): String = TimeUtils.formatMinutes(endMinutes)
  fun rangeText(): String = "${startText()} – ${endText()}"
}

data class LessonEntry(
  val slotNumber: Int,
  val subject: String,
  val room: String = "",
)

enum class FontScaleMode(val scale: Float, val title: String) {
  COMPACT(0.88f, "Компактный"),
  NORMAL(1.0f, "Обычный"),
  LARGE(1.14f, "Крупный"),
}

enum class DemoMode(val title: String) {
  LIVE("Реальное время"),
  DEMO_LESSON("Тест: идёт урок"),
  DEMO_BREAK("Тест: перемена"),
}

enum class WidgetFontFamily(val systemName: String, val title: String) {
  SANS("sans-serif", "Стандартный"),
  CONDENSED("sans-serif-condensed", "Узкий"),
  SERIF("serif", "С засечками"),
  MONOSPACE("monospace", "Моно (Код)"),
  CURSIVE("cursive", "Рукописный"),
  CASUAL("casual", "Мягкий"),
  LIGHT("sans-serif-light", "Тонкий"),
  BLACK("sans-serif-black", "Массивный"),
}

enum class GradientDirection(val title: String) {
  TL_BR("Диагональ ↘"),
  LEFT_RIGHT("Горизонталь →"),
  TOP_BOTTOM("Вертикаль ↓"),
  BL_TR("Диагональ ↗"),
  RADIAL("От центра ◎"),
}

enum class BorderStyle(val title: String) {
  NONE("Без рамки"),
  SUBTLE_GLASS("Тонкое стекло"),
  ACCENT_GLOW("Под цвет урока"),
  GOLD_FESTIVE("Новогоднее золото ✨"),
}

enum class SnowDensity(val title: String, val flakeCount: Int) {
  LIGHT("Лёгкий снег", 14),
  MEDIUM("Снегопад", 24),
  BLIZZARD("Метель", 36),
}

enum class CanvasElementKind(val title: String, val isBuiltIn: Boolean) {
  BADGE("Статус (УРОК / ПЕРЕМЕНА)", true),
  TIMER("Таймер до звонка", true),
  CURRENT_TITLE("Текущий урок", true),
  CURRENT_TIME("Время текущего урока", true),
  NEXT_LESSON("Следующие уроки", true),
  CUSTOM_TEXT("Своя надпись", false),
}

enum class TextHorizontalAlign(val title: String) {
  LEFT("Слева"),
  CENTER("По центру"),
  RIGHT("Справа"),
}

data class CanvasElement(
  val id: String,
  val kind: CanvasElementKind,
  val visible: Boolean = true,
  val customText: String = "",
  val xPercent: Float = 6f,
  val yPercent: Float = 10f,
  val align: TextHorizontalAlign = TextHorizontalAlign.LEFT,
  val fontSizeSp: Float = 14f,
  val customColorHex: String = "",
  val fontOverride: String = "",
)

data class CustomLayoutConfig(
  val enabled: Boolean = false,
  val elements: List<CanvasElement> = defaultCanvasElements(),
) {
  companion object {
    fun defaultCanvasElements(): List<CanvasElement> = listOf(
      CanvasElement(
        id = "builtin_badge",
        kind = CanvasElementKind.BADGE,
        visible = true,
        xPercent = 5f,
        yPercent = 8f,
        align = TextHorizontalAlign.LEFT,
        fontSizeSp = 11f,
      ),
      CanvasElement(
        id = "builtin_timer",
        kind = CanvasElementKind.TIMER,
        visible = true,
        customText = "До звонка:",
        xPercent = 95f,
        yPercent = 8f,
        align = TextHorizontalAlign.RIGHT,
        fontSizeSp = 12.5f,
      ),
      CanvasElement(
        id = "builtin_current_title",
        kind = CanvasElementKind.CURRENT_TITLE,
        visible = true,
        xPercent = 5f,
        yPercent = 38f,
        align = TextHorizontalAlign.LEFT,
        fontSizeSp = 18.5f,
      ),
      CanvasElement(
        id = "builtin_current_time",
        kind = CanvasElementKind.CURRENT_TIME,
        visible = true,
        xPercent = 95f,
        yPercent = 40f,
        align = TextHorizontalAlign.RIGHT,
        fontSizeSp = 14.5f,
      ),
      CanvasElement(
        id = "builtin_next_lesson",
        kind = CanvasElementKind.NEXT_LESSON,
        visible = true,
        xPercent = 5f,
        yPercent = 54f,
        align = TextHorizontalAlign.LEFT,
        fontSizeSp = 12.5f,
      ),
    )
  }
}

data class WidgetStyleConfig(
  val activeLessonColorHex: String = "#34D399",
  val activeBreakColorHex: String = "#FBBF24",
  val backgroundColorHex: String = "#141824",
  val backgroundOpacityPercent: Int = 92,
  val primaryTextColorHex: String = "#F8FAFC",
  val secondaryTextColorHex: String = "#94A3B8",
  val fontScaleMode: FontScaleMode = FontScaleMode.NORMAL,
  val showRoomNumbers: Boolean = true,
  val showBreakInNextLine: Boolean = true,
  // New v2.0 visual & font customization fields:
  val useGradient: Boolean = false,
  val gradientStartHex: String = "#0F172A",
  val gradientCenterHex: String = "",
  val gradientEndHex: String = "#064E3B",
  val gradientDirection: GradientDirection = GradientDirection.TL_BR,
  val cornerRadiusDp: Int = 20,
  val borderStyle: BorderStyle = BorderStyle.SUBTLE_GLASS,
  val textShadow: Boolean = false,
  val globalFont: WidgetFontFamily = WidgetFontFamily.SANS,
  val globalBold: Boolean = false,
  val globalItalic: Boolean = false,
  val globalUnderline: Boolean = false,
  val snowflakesEnabled: Boolean = false,
  val snowDensity: SnowDensity = SnowDensity.MEDIUM,
) {
  fun activeLessonColorInt(): Int = ColorUtils.parseHexOrDefault(activeLessonColorHex, 0xFF34D399.toInt())
  fun activeBreakColorInt(): Int = ColorUtils.parseHexOrDefault(activeBreakColorHex, 0xFFFBBF24.toInt())
  fun backgroundColorInt(): Int = ColorUtils.parseHexOrDefault(backgroundColorHex, 0xFF141824.toInt())
  fun gradientStartColorInt(): Int = ColorUtils.parseHexOrDefault(gradientStartHex, 0xFF0F172A.toInt())
  fun gradientCenterColorIntOrNull(): Int? =
    if (gradientCenterHex.isNotBlank() && ColorUtils.isValidHex(gradientCenterHex)) {
      ColorUtils.parseHexOrDefault(gradientCenterHex, 0xFF1E1B4B.toInt())
    } else {
      null
    }
  fun gradientEndColorInt(): Int = ColorUtils.parseHexOrDefault(gradientEndHex, 0xFF064E3B.toInt())
  fun primaryTextColorInt(): Int = ColorUtils.parseHexOrDefault(primaryTextColorHex, 0xFFF8FAFC.toInt())
  fun secondaryTextColorInt(): Int = ColorUtils.parseHexOrDefault(secondaryTextColorHex, 0xFF94A3B8.toInt())
  fun backgroundAlpha255(): Int = ((backgroundOpacityPercent.coerceIn(25, 100) / 100f) * 255f).toInt().coerceIn(64, 255)
}

data class SchoolData(
  val bells: List<BellSlot>,
  val dailyBells: Map<Int, List<BellSlot>> = emptyMap(),
  val weeklySchedule: Map<Int, List<LessonEntry>>,
  val style: WidgetStyleConfig = WidgetStyleConfig(),
  val customLayout: CustomLayoutConfig = CustomLayoutConfig(),
  val demoMode: DemoMode = DemoMode.LIVE,
) {
  fun bellsForDay(dayOfWeek: Int): List<BellSlot> {
    val dayList = dailyBells[dayOfWeek]
    val chosen = if (!dayList.isNullOrEmpty()) dayList else bells
    return chosen.sortedBy { it.startMinutes }
  }
}

object TimeUtils {
  fun formatMinutes(totalMinutes: Int): String {
    val normalized = totalMinutes.coerceIn(0, 23 * 60 + 59)
    val h = normalized / 60
    val m = normalized % 60
    return "%02d:%02d".format(h, m)
  }

  fun parseTimeOrNull(raw: String): Int? {
    val cleaned = raw.trim().replace('.', ':').replace('-', ':')
    val parts = cleaned.split(':')
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
  }

  fun dayShortName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "Пн"
    2 -> "Вт"
    3 -> "Ср"
    4 -> "Чт"
    5 -> "Пт"
    6 -> "Сб"
    7 -> "Вс"
    else -> "Пн"
  }

  fun dayFullName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "Понедельник"
    2 -> "Вторник"
    3 -> "Среда"
    4 -> "Четверг"
    5 -> "Пятница"
    6 -> "Суббота"
    7 -> "Воскресенье"
    else -> "Понедельник"
  }

  fun dayAccusativeName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> "В понедельник"
    2 -> "Во вторник"
    3 -> "В среду"
    4 -> "В четверг"
    5 -> "В пятницу"
    6 -> "В субботу"
    7 -> "В воскресенье"
    else -> "Скоро"
  }
}

object ColorUtils {
  fun parseHexOrDefault(hex: String, defaultColor: Int): Int {
    val cleaned = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
    return try {
      if (cleaned.length == 7 || cleaned.length == 9) {
        AndroidColor.parseColor(cleaned)
      } else {
        defaultColor
      }
    } catch (_: Exception) {
      defaultColor
    }
  }

  fun isValidHex(hex: String): Boolean {
    val cleaned = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
    if (cleaned.length != 7) return false
    return cleaned.drop(1).all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
  }
}
