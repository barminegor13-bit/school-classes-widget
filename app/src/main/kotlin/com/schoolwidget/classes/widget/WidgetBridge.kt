package com.schoolwidget.classes.widget

import android.content.Context

enum class WidgetSizePreset(val title: String, val subtitle: String) {
  SMALL("Малый (2×1)", "Компактный: урок, таймер и следующий"),
  MEDIUM("Средний (4×2)", "Стандартный: крупный урок, время и следующий"),
  LARGE("Большой (4×3)", "Полный: текущий урок + всё расписание дня"),
}

object WidgetBridge {
  var onRefreshAll: ((Context) -> Unit)? = null
  var onRequestPin: ((Context, WidgetSizePreset) -> Boolean)? = null

  fun refreshAllWidgets(context: Context) {
    onRefreshAll?.invoke(context.applicationContext)
  }

  fun requestPinWidget(context: Context, preset: WidgetSizePreset): Boolean {
    return onRequestPin?.invoke(context, preset) ?: false
  }
}
