package com.schoolwidget.classes.data

object SampleData {
  fun defaultBells(): List<BellSlot> = listOf(
    BellSlot(1, 8 * 60 + 30, 9 * 60 + 15),   // 08:30 – 09:15 (пер. 10 мин)
    BellSlot(2, 9 * 60 + 25, 10 * 60 + 10),  // 09:25 – 10:10 (пер. 15 мин)
    BellSlot(3, 10 * 60 + 25, 11 * 60 + 10), // 10:25 – 11:10 (пер. 20 мин)
    BellSlot(4, 11 * 60 + 30, 12 * 60 + 15), // 11:30 – 12:15 (пер. 15 мин)
    BellSlot(5, 12 * 60 + 30, 13 * 60 + 15), // 12:30 – 13:15 (пер. 10 мин)
    BellSlot(6, 13 * 60 + 25, 14 * 60 + 10), // 13:25 – 14:10 (пер. 10 мин)
    BellSlot(7, 14 * 60 + 20, 15 * 60 + 5),  // 14:20 – 15:05
  )

  fun mondayBellsExample(): List<BellSlot> = listOf(
    BellSlot(1, 8 * 60 + 0, 8 * 60 + 35),    // 08:00 – 08:35 (кл. час)
    BellSlot(2, 8 * 60 + 45, 9 * 60 + 30),   // 08:45 – 09:30
    BellSlot(3, 9 * 60 + 45, 10 * 60 + 30),  // 09:45 – 10:30
    BellSlot(4, 10 * 60 + 50, 11 * 60 + 35), // 10:50 – 11:35
    BellSlot(5, 11 * 60 + 50, 12 * 60 + 35), // 11:50 – 12:35
    BellSlot(6, 12 * 60 + 45, 13 * 60 + 30), // 12:45 – 13:30
    BellSlot(7, 13 * 60 + 40, 14 * 60 + 25), // 13:40 – 14:25
  )

  fun saturdayShortBellsExample(): List<BellSlot> = listOf(
    BellSlot(1, 9 * 60 + 0, 9 * 60 + 35),    // 09:00 – 09:35 (сокр. суббота)
    BellSlot(2, 9 * 60 + 45, 10 * 60 + 20),  // 09:45 – 10:20
    BellSlot(3, 10 * 60 + 30, 11 * 60 + 5),  // 10:30 – 11:05
    BellSlot(4, 11 * 60 + 15, 11 * 60 + 50), // 11:15 – 11:50
    BellSlot(5, 12 * 60 + 0, 12 * 60 + 35),  // 12:00 – 12:35
  )

  fun defaultDailyBells(): Map<Int, List<BellSlot>> {
    val standard = defaultBells()
    return mapOf(
      1 to mondayBellsExample(),
      2 to standard,
      3 to standard,
      4 to standard,
      5 to standard,
      6 to saturdayShortBellsExample(),
      7 to standard,
    )
  }

  fun defaultSchedule(): Map<Int, List<LessonEntry>> = mapOf(
    1 to listOf(
      LessonEntry(1, "Разговоры о важном", "204"),
      LessonEntry(2, "Алгебра", "301"),
      LessonEntry(3, "Русский язык", "212"),
      LessonEntry(4, "Физика", "308"),
      LessonEntry(5, "История", "115"),
      LessonEntry(6, "Английский язык", "206"),
      LessonEntry(7, "", ""),
    ),
    2 to listOf(
      LessonEntry(1, "Геометрия", "301"),
      LessonEntry(2, "Литература", "212"),
      LessonEntry(3, "Информатика", "402"),
      LessonEntry(4, "Химия", "310"),
      LessonEntry(5, "Физкультура", "Зал"),
      LessonEntry(6, "Биология", "209"),
      LessonEntry(7, "", ""),
    ),
    3 to listOf(
      LessonEntry(1, "Алгебра", "301"),
      LessonEntry(2, "Физика", "308"),
      LessonEntry(3, "Английский язык", "206"),
      LessonEntry(4, "География", "118"),
      LessonEntry(5, "Обществознание", "115"),
      LessonEntry(6, "Русский язык", "212"),
      LessonEntry(7, "", ""),
    ),
    4 to listOf(
      LessonEntry(1, "История", "115"),
      LessonEntry(2, "Геометрия", "301"),
      LessonEntry(3, "Химия", "310"),
      LessonEntry(4, "Литература", "212"),
      LessonEntry(5, "Информатика", "402"),
      LessonEntry(6, "Физкультура", "Зал"),
      LessonEntry(7, "", ""),
    ),
    5 to listOf(
      LessonEntry(1, "Английский язык", "206"),
      LessonEntry(2, "Алгебра", "301"),
      LessonEntry(3, "Биология", "209"),
      LessonEntry(4, "Физика", "308"),
      LessonEntry(5, "Литература", "212"),
      LessonEntry(6, "ОБЖ", "104"),
      LessonEntry(7, "", ""),
    ),
    6 to listOf(
      LessonEntry(1, "Проектная деятельность", "204"),
      LessonEntry(2, "География", "118"),
      LessonEntry(3, "Физкультура", "Зал"),
      LessonEntry(4, "Музыка / МХК", "107"),
      LessonEntry(5, "", ""),
    ),
    7 to emptyList(),
  )

  fun createDefaultSchoolData(): SchoolData = SchoolData(
    bells = defaultBells(),
    dailyBells = defaultDailyBells(),
    weeklySchedule = defaultSchedule(),
    style = WidgetStyleConfig(),
    customLayout = CustomLayoutConfig(),
    demoMode = DemoMode.LIVE,
  )

  data class ColorPreset(val name: String, val hex: String)
  data class GradientPreset(
    val name: String,
    val startHex: String,
    val centerHex: String,
    val endHex: String,
    val isLight: Boolean = false,
  )

  val activeLessonPalette = listOf(
    ColorPreset("Изумруд", "#34D399"),
    ColorPreset("Небо", "#38BDF8"),
    ColorPreset("Фиалка", "#A78BFA"),
    ColorPreset("Янтарь", "#FBBF24"),
    ColorPreset("Коралл", "#FB7185"),
    ColorPreset("Лайм", "#A3E635"),
    ColorPreset("Мята", "#2DD4BF"),
    ColorPreset("Золото", "#FDE047"),
    ColorPreset("Белый", "#FFFFFF"),
  )

  val breakPalette = listOf(
    ColorPreset("Янтарь", "#FBBF24"),
    ColorPreset("Мандарин", "#FB923C"),
    ColorPreset("Бирюза", "#2DD4BF"),
    ColorPreset("Голубой", "#60A5FA"),
    ColorPreset("Розовый", "#F472B6"),
    ColorPreset("Сирень", "#C084FC"),
  )

  val backgroundPalette = listOf(
    ColorPreset("Графит", "#141824"),
    ColorPreset("AMOLED", "#000000"),
    ColorPreset("Полночь", "#0F172A"),
    ColorPreset("Хвоя", "#08201B"),
    ColorPreset("Индиго", "#1E1B4B"),
    ColorPreset("Бордо", "#2A0A18"),
    ColorPreset("Светлый", "#F8FAFC"),
  )

  val gradientPresets = listOf(
    GradientPreset("🎄 Новогодняя ночь", "#091526", "#16324F", "#0A3622"),
    GradientPreset("🌌 Северное сияние", "#0F172A", "#1E1B4B", "#064E3B"),
    GradientPreset("❄️ Морозный лёд", "#082F49", "#0C4A6E", "#1E1B4B"),
    GradientPreset("🔥 Зимний закат", "#2E1065", "#701A75", "#7C2D12"),
    GradientPreset("💎 Кибер-неон", "#090D16", "#0F172A", "#164E63"),
    GradientPreset("🌲 Хвойный лес", "#052E16", "#064E3B", "#0F172A"),
    GradientPreset("🍬 Снежная пастель", "#E0F2FE", "#F3E8FF", "#FCE7F3", isLight = true),
  )

  data class EmojiGroup(val title: String, val emojis: List<String>)

  val emojiGroups = listOf(
    EmojiGroup("❄️ Новый год", listOf("❄️", "🎄", "🎅", "⛄", "🎁", "✨", "🔔", "🎆", "🍊", "🧣", "🦌", "🌟")),
    EmojiGroup("📚 Школа", listOf("📐", "🧮", "📖", "✍️", "🧪", "🔬", "🌍", "💻", "🎨", "🎵", "🏀", "🇬🇧", "📜", "🧬")),
    EmojiGroup("🔥 Значки", listOf("🔥", "⚡", "⭐", "💡", "🎯", "🚀", "❤️", "😎", "👍", "☕", "⏰", "📌", "✅", "⚠️")),
  )
}
