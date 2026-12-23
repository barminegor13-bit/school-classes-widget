package com.schoolwidget.classes.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.schoolwidget.classes.MainActivity
import com.schoolwidget.classes.R
import com.schoolwidget.classes.data.CanvasElement
import com.schoolwidget.classes.data.CanvasElementKind
import com.schoolwidget.classes.data.ColorUtils
import com.schoolwidget.classes.data.RichTextFormatter
import com.schoolwidget.classes.data.SchoolData
import com.schoolwidget.classes.data.ScheduleEngine
import com.schoolwidget.classes.data.ScheduleRepository
import com.schoolwidget.classes.data.SnowDensity
import com.schoolwidget.classes.data.TextHorizontalAlign
import com.schoolwidget.classes.data.TimeUtils
import com.schoolwidget.classes.data.WidgetSnapshot
import java.time.LocalDate

abstract class BaseSchoolWidgetProvider(
  private val defaultPreset: WidgetSizePreset,
) : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    SchoolWidgetManager.ensureInitialized(context)
    SchoolWidgetManager.updateProviderWidgets(
      context = context,
      appWidgetManager = appWidgetManager,
      appWidgetIds = appWidgetIds,
      defaultPreset = defaultPreset,
    )
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    SchoolWidgetManager.ensureInitialized(context)
    SchoolWidgetManager.updateSingleWidget(
      context = context,
      appWidgetManager = appWidgetManager,
      appWidgetId = appWidgetId,
      options = newOptions,
      defaultPreset = defaultPreset,
    )
  }

  override fun onEnabled(context: Context) {
    super.onEnabled(context)
    SchoolWidgetManager.ensureInitialized(context)
    SchoolWidgetManager.refreshAll(context)
  }

  override fun onDisabled(context: Context) {
    super.onDisabled(context)
    if (!SchoolWidgetManager.hasAnyActiveWidgets(context)) {
      SchoolWidgetManager.cancelScheduledAlarm(context)
    }
  }
}

class SmallSchoolWidgetProvider : BaseSchoolWidgetProvider(WidgetSizePreset.SMALL)
class MediumSchoolWidgetProvider : BaseSchoolWidgetProvider(WidgetSizePreset.MEDIUM)
class LargeSchoolWidgetProvider : BaseSchoolWidgetProvider(WidgetSizePreset.LARGE)

class WidgetSystemReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    SchoolWidgetManager.ensureInitialized(context)
    SchoolWidgetManager.refreshAll(context)
  }
}

object SchoolWidgetManager {
  const val ACTION_WIDGET_ALARM_TICK = "com.schoolwidget.classes.ACTION_WIDGET_ALARM_TICK"
  private const val ALARM_REQUEST_CODE = 4201

  @Volatile
  private var initialized = false

  fun ensureInitialized(context: Context) {
    if (initialized) return
    synchronized(this) {
      if (!initialized) {
        WidgetBridge.onRefreshAll = { ctx -> refreshAll(ctx) }
        WidgetBridge.onRequestPin = { ctx, preset -> requestPin(ctx, preset) }
        initialized = true
      }
    }
  }

  fun hasAnyActiveWidgets(context: Context): Boolean {
    val mgr = AppWidgetManager.getInstance(context)
    return providerEntries().any { (cls, _) ->
      mgr.getAppWidgetIds(ComponentName(context, cls)).isNotEmpty()
    }
  }

  private fun providerEntries(): List<Pair<Class<out AppWidgetProvider>, WidgetSizePreset>> = listOf(
    SmallSchoolWidgetProvider::class.java to WidgetSizePreset.SMALL,
    MediumSchoolWidgetProvider::class.java to WidgetSizePreset.MEDIUM,
    LargeSchoolWidgetProvider::class.java to WidgetSizePreset.LARGE,
  )

  fun requestPin(context: Context, preset: WidgetSizePreset): Boolean {
    val mgr = AppWidgetManager.getInstance(context)
    if (!mgr.isRequestPinAppWidgetSupported) return false
    val providerClass = when (preset) {
      WidgetSizePreset.SMALL -> SmallSchoolWidgetProvider::class.java
      WidgetSizePreset.MEDIUM -> MediumSchoolWidgetProvider::class.java
      WidgetSizePreset.LARGE -> LargeSchoolWidgetProvider::class.java
    }
    return mgr.requestPinAppWidget(ComponentName(context, providerClass), null, null)
  }

  fun refreshAll(context: Context) {
    val appCtx = context.applicationContext
    val mgr = AppWidgetManager.getInstance(appCtx)
    val data = ScheduleRepository(appCtx).load()
    val snapshot = ScheduleEngine.evaluate(data)

    var anyWidgets = false
    for ((cls, defaultPreset) in providerEntries()) {
      val ids = mgr.getAppWidgetIds(ComponentName(appCtx, cls))
      if (ids.isNotEmpty()) {
        anyWidgets = true
        for (id in ids) {
          val opts = mgr.getAppWidgetOptions(id)
          val views = buildRemoteViews(appCtx, data, snapshot, opts, defaultPreset)
          mgr.updateAppWidget(id, views)
        }
      }
    }

    if (anyWidgets) {
      scheduleNextTransition(appCtx, snapshot.nextTransitionEpochMillis)
    } else {
      cancelScheduledAlarm(appCtx)
    }
  }

  fun updateProviderWidgets(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
    defaultPreset: WidgetSizePreset,
  ) {
    val appCtx = context.applicationContext
    val data = ScheduleRepository(appCtx).load()
    val snapshot = ScheduleEngine.evaluate(data)
    for (id in appWidgetIds) {
      val opts = appWidgetManager.getAppWidgetOptions(id)
      val views = buildRemoteViews(appCtx, data, snapshot, opts, defaultPreset)
      appWidgetManager.updateAppWidget(id, views)
    }
    scheduleNextTransition(appCtx, snapshot.nextTransitionEpochMillis)
  }

  fun updateSingleWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    options: Bundle?,
    defaultPreset: WidgetSizePreset,
  ) {
    val appCtx = context.applicationContext
    val data = ScheduleRepository(appCtx).load()
    val snapshot = ScheduleEngine.evaluate(data)
    val views = buildRemoteViews(appCtx, data, snapshot, options, defaultPreset)
    appWidgetManager.updateAppWidget(appWidgetId, views)
    scheduleNextTransition(appCtx, snapshot.nextTransitionEpochMillis)
  }

  private fun resolveEffectivePreset(options: Bundle?, defaultPreset: WidgetSizePreset): WidgetSizePreset {
    if (options == null) return defaultPreset
    val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
    val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
    val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
    val portraitH = maxOf(minH, maxH)
    if (minW <= 0 || portraitH <= 0) return defaultPreset

    // Keep Large preset large unless user explicitly resized it very short
    if (defaultPreset == WidgetSizePreset.LARGE && portraitH >= 140 && minW >= 180) {
      return WidgetSizePreset.LARGE
    }
    return when {
      portraitH >= 175 && minW >= 195 -> WidgetSizePreset.LARGE
      minW < 185 || portraitH < 85 -> WidgetSizePreset.SMALL
      else -> WidgetSizePreset.MEDIUM
    }
  }

  private fun resolvePortraitDimensionsDp(options: Bundle?, preset: WidgetSizePreset): Pair<Int, Int> {
    val defaultDims = when (preset) {
      WidgetSizePreset.SMALL -> 165 to 88
      WidgetSizePreset.MEDIUM -> 320 to 135
      WidgetSizePreset.LARGE -> 320 to 235
    }
    if (options == null) return defaultDims
    val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
    val hMax = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
    val hMin = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
    val h = maxOf(hMax, hMin)
    return if (w > 0 && h > 0) (w to h) else defaultDims
  }

  private fun applyBackgroundAndSnow(
    context: Context,
    views: RemoteViews,
    data: SchoolData,
    preset: WidgetSizePreset,
    accentColor: Int,
  ) {
    val style = data.style
    // High-DPI background bitmaps for razor-sharp borders, rounded corners, and gradients
    val (bgW, bgH) = when (preset) {
      WidgetSizePreset.SMALL -> 440 to 220
      WidgetSizePreset.MEDIUM -> 680 to 300
      WidgetSizePreset.LARGE -> 680 to 490
    }
    val density = context.resources.displayMetrics.density.coerceIn(1f, 3.5f)
    val approxWidgetWidthPx = (when (preset) {
      WidgetSizePreset.SMALL -> 165f
      else -> 320f
    }) * density
    val bitmapScale = bgW.toFloat() / approxWidgetWidthPx.coerceAtLeast(1f)
    val radiusInBgPx = style.cornerRadiusDp * density * bitmapScale

    views.setInt(R.id.widget_bg_image, "setColorFilter", 0)
    views.setInt(R.id.widget_bg_image, "setImageAlpha", 255)

    val bgBitmap = WidgetGraphicsRenderer.renderBackgroundBitmap(
      widthPx = bgW,
      heightPx = bgH,
      cornerRadiusPx = radiusInBgPx,
      style = style,
      accentColor = accentColor,
    )
    views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

    // Hardware-accelerated 60 FPS vector snowfall via AnimatedVectorDrawable layers
    if (style.snowflakesEnabled) {
      val clipDrawableRes = when {
        style.cornerRadiusDp <= 4 -> R.drawable.widget_snow_clip_sharp
        style.cornerRadiusDp <= 16 -> R.drawable.widget_snow_clip_medium
        style.cornerRadiusDp <= 24 -> R.drawable.widget_snow_clip_round
        else -> R.drawable.widget_snow_clip_pill
      }
      views.setInt(R.id.widget_snow_container, "setBackgroundResource", clipDrawableRes)
      views.setViewVisibility(R.id.widget_snow_container, View.VISIBLE)
      views.setViewVisibility(R.id.snow_layer_slow, View.VISIBLE)
      views.setViewVisibility(
        R.id.snow_layer_medium,
        if (style.snowDensity == SnowDensity.MEDIUM || style.snowDensity == SnowDensity.BLIZZARD) {
          View.VISIBLE
        } else {
          View.GONE
        },
      )
      views.setViewVisibility(
        R.id.snow_layer_fast,
        if (style.snowDensity == SnowDensity.BLIZZARD) View.VISIBLE else View.GONE,
      )
    } else {
      views.setViewVisibility(R.id.widget_snow_container, View.GONE)
    }
  }

  private fun buildRemoteViews(
    context: Context,
    data: SchoolData,
    snapshot: WidgetSnapshot,
    options: Bundle?,
    defaultPreset: WidgetSizePreset,
  ): RemoteViews {
    val preset = resolveEffectivePreset(options, defaultPreset)
    val style = data.style
    val primaryColor = style.primaryTextColorInt()
    val secondaryColor = style.secondaryTextColorInt()
    val accentColor = when {
      !snapshot.isAccentHighlighted -> primaryColor
      snapshot.isBreakAccent -> style.activeBreakColorInt()
      else -> style.activeLessonColorInt()
    }

    if (data.customLayout.enabled) {
      return buildCustomCanvasRemoteViews(
        context = context,
        data = data,
        snapshot = snapshot,
        options = options,
        preset = preset,
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        accentColor = accentColor,
      )
    }

    val layoutId = when (preset) {
      WidgetSizePreset.SMALL -> R.layout.widget_small
      WidgetSizePreset.MEDIUM -> R.layout.widget_medium
      WidgetSizePreset.LARGE -> R.layout.widget_large
    }

    val views = RemoteViews(context.packageName, layoutId)
    val scale = style.fontScaleMode.scale
    val dimmedNextColor = applyAlpha(secondaryColor, 0.90f)

    applyBackgroundAndSnow(context, views, data, preset, accentColor)
    attachOpenAppClick(context, views)

    // Badge
    views.setTextViewText(
      R.id.widget_badge,
      RichTextFormatter.toRemoteViewsSpanned(snapshot.badgeText, style, forceBaseBold = true),
    )
    views.setTextColor(R.id.widget_badge, accentColor)
    views.setTextViewTextSize(
      R.id.widget_badge,
      TypedValue.COMPLEX_UNIT_SP,
      (if (preset == WidgetSizePreset.SMALL) 10f else 11f) * scale,
    )

    // Live countdown Chronometer
    val targetEpoch = snapshot.countdownTargetEpochMillis
    if (targetEpoch != null) {
      val remainingMillis = (targetEpoch - System.currentTimeMillis()).coerceAtLeast(0L)
      val baseElapsed = SystemClock.elapsedRealtime() + remainingMillis
      views.setViewVisibility(R.id.widget_chronometer, View.VISIBLE)
      views.setChronometerCountDown(R.id.widget_chronometer, true)
      views.setChronometer(R.id.widget_chronometer, baseElapsed, null, true)
      views.setTextColor(R.id.widget_chronometer, accentColor)
      views.setTextViewTextSize(
        R.id.widget_chronometer,
        TypedValue.COMPLEX_UNIT_SP,
        (if (preset == WidgetSizePreset.SMALL) 12f else 13f) * scale,
      )

      if (preset != WidgetSizePreset.SMALL) {
        val prefix = if (snapshot.countdownPrefix.isNotBlank()) "${snapshot.countdownPrefix}: " else ""
        views.setViewVisibility(R.id.widget_countdown_prefix, View.VISIBLE)
        views.setTextViewText(
          R.id.widget_countdown_prefix,
          RichTextFormatter.toRemoteViewsSpanned(prefix, style, forceBaseBold = true),
        )
        views.setTextColor(R.id.widget_countdown_prefix, accentColor)
        views.setTextViewTextSize(R.id.widget_countdown_prefix, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
      }
    } else {
      views.setChronometer(R.id.widget_chronometer, SystemClock.elapsedRealtime(), null, false)
      views.setViewVisibility(R.id.widget_chronometer, View.GONE)
      if (preset != WidgetSizePreset.SMALL) {
        views.setViewVisibility(R.id.widget_countdown_prefix, View.GONE)
      }
    }

    // Highlighted current lesson / break and its active time
    views.setTextViewText(
      R.id.widget_current_title,
      RichTextFormatter.toRemoteViewsSpanned(snapshot.currentTitle, style, forceBaseBold = true),
    )
    views.setTextColor(R.id.widget_current_title, accentColor)
    views.setTextViewTextSize(
      R.id.widget_current_title,
      TypedValue.COMPLEX_UNIT_SP,
      (if (preset == WidgetSizePreset.SMALL) 15f else 18.5f) * scale,
    )

    if (snapshot.currentTimeRange.isNotBlank()) {
      views.setViewVisibility(R.id.widget_current_time, View.VISIBLE)
      views.setTextViewText(
        R.id.widget_current_time,
        RichTextFormatter.toRemoteViewsSpanned(snapshot.currentTimeRange, style, forceBaseBold = true),
      )
      views.setTextColor(R.id.widget_current_time, accentColor)
      views.setTextViewTextSize(
        R.id.widget_current_time,
        TypedValue.COMPLEX_UNIT_SP,
        (if (preset == WidgetSizePreset.SMALL) 12f else 14.5f) * scale,
      )
    } else {
      views.setViewVisibility(R.id.widget_current_time, View.GONE)
    }

    // Upcoming lessons list!
    if (preset == WidgetSizePreset.SMALL) {
      val compactUpcoming = snapshot.formatUpcomingLines(style.showBreakInNextLine).take(2).joinToString("\n")
      views.setTextViewText(
        R.id.widget_next_line,
        RichTextFormatter.toRemoteViewsSpanned(compactUpcoming, style, forceBaseBold = false),
      )
      views.setTextColor(R.id.widget_next_line, dimmedNextColor)
      views.setTextViewTextSize(R.id.widget_next_line, TypedValue.COMPLEX_UNIT_SP, 10.5f * scale)
    } else {
      views.setInt(R.id.widget_divider, "setColorFilter", secondaryColor or 0xFF000000.toInt())
      views.setInt(R.id.widget_divider, "setImageAlpha", 65)

      if (preset == WidgetSizePreset.LARGE) {
        val headerText = if (snapshot.upcomingLessons.isNotEmpty()) {
          "Следующие уроки (${snapshot.upcomingLessons.size}):"
        } else {
          snapshot.scheduleListTitle
        }
        views.setTextViewText(
          R.id.widget_schedule_header,
          RichTextFormatter.toRemoteViewsSpanned(headerText, style, forceBaseBold = true),
        )
        views.setTextColor(R.id.widget_schedule_header, secondaryColor)
        views.setTextViewTextSize(R.id.widget_schedule_header, TypedValue.COMPLEX_UNIT_SP, 10.5f * scale)
      }

      views.removeAllViews(R.id.widget_upcoming_container)
      val maxUpcoming = resolveMaxUpcomingRows(options, preset)

      if (snapshot.upcomingLessons.isNotEmpty()) {
        snapshot.upcomingLessons.take(maxUpcoming).forEachIndexed { idx, item ->
          val rowViews = RemoteViews(context.packageName, R.layout.widget_schedule_row)
          val prefix = if (idx == 0 && preset == WidgetSizePreset.MEDIUM && snapshot.upcomingHeader.isNotBlank()) {
            "${snapshot.upcomingHeader} "
          } else {
            ""
          }
          val breakTag = if (idx == 0 && style.showBreakInNextLine && (item.breakBeforeMinutes ?: 0) > 0) {
            " • пер.${item.breakBeforeMinutes}м"
          } else {
            ""
          }

          rowViews.setTextViewText(
            R.id.row_subject,
            RichTextFormatter.toRemoteViewsSpanned(prefix + item.title, style, forceBaseBold = false),
          )
          rowViews.setTextColor(R.id.row_subject, dimmedNextColor)
          rowViews.setTextViewTextSize(R.id.row_subject, TypedValue.COMPLEX_UNIT_SP, 12.2f * scale)

          rowViews.setTextViewText(
            R.id.row_time,
            RichTextFormatter.toRemoteViewsSpanned(item.timeRange + breakTag, style, forceBaseBold = false),
          )
          rowViews.setTextColor(R.id.row_time, applyAlpha(secondaryColor, 0.80f))
          rowViews.setTextViewTextSize(R.id.row_time, TypedValue.COMPLEX_UNIT_SP, 11.2f * scale)

          views.addView(R.id.widget_upcoming_container, rowViews)
        }
      } else {
        val emptyRow = RemoteViews(context.packageName, R.layout.widget_schedule_row)
        emptyRow.setTextViewText(
          R.id.row_subject,
          RichTextFormatter.toRemoteViewsSpanned(snapshot.nextLineText, style, forceBaseBold = false),
        )
        emptyRow.setTextColor(R.id.row_subject, dimmedNextColor)
        emptyRow.setTextViewTextSize(R.id.row_subject, TypedValue.COMPLEX_UNIT_SP, 12f * scale)
        emptyRow.setTextViewText(R.id.row_time, "")
        views.addView(R.id.widget_upcoming_container, emptyRow)
      }
    }

    return views
  }

  private fun buildCustomCanvasRemoteViews(
    context: Context,
    data: SchoolData,
    snapshot: WidgetSnapshot,
    options: Bundle?,
    preset: WidgetSizePreset,
    primaryColor: Int,
    secondaryColor: Int,
    accentColor: Int,
  ): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_custom_canvas)
    applyBackgroundAndSnow(context, views, data, preset, accentColor)
    attachOpenAppClick(context, views)

    views.removeAllViews(R.id.widget_canvas_container)

    val (wDp, hDp) = resolvePortraitDimensionsDp(options, preset)
    val density = context.resources.displayMetrics.density
    val wPx = (wDp * density).toInt().coerceAtLeast(120)
    val hPx = (hDp * density).toInt().coerceAtLeast(60)
    val scale = data.style.fontScaleMode.scale
    val todayName = TimeUtils.dayFullName(LocalDate.now().dayOfWeek.value)
    val lessonsCount = snapshot.scheduleRows.size
    val maxUpcoming = resolveMaxUpcomingRows(options, preset)

    for (element in data.customLayout.elements) {
      if (!element.visible) continue

      val forceTopAnchor = element.kind == CanvasElementKind.NEXT_LESSON && element.yPercent < 80f
      val itemLayoutId = resolveNineZoneLayoutId(element.align, element.yPercent, forceTopAnchor)
      val itemRv = RemoteViews(context.packageName, itemLayoutId)
      val (padL, padT, padR, padB) = computeNineZonePaddingPx(element, wPx, hPx, forceTopAnchor)
      itemRv.setViewPadding(R.id.canvas_item_box, padL, padT, padR, padB)

      val elementColor = if (element.customColorHex.isNotBlank() && ColorUtils.isValidHex(element.customColorHex)) {
        ColorUtils.parseHexOrDefault(element.customColorHex, accentColor)
      } else {
        when (element.kind) {
          CanvasElementKind.NEXT_LESSON -> applyAlpha(secondaryColor, 0.90f)
          CanvasElementKind.CUSTOM_TEXT -> primaryColor
          else -> accentColor
        }
      }
      val sizeSp = (element.fontSizeSp * scale).coerceIn(8f, 38f)

      if (element.kind == CanvasElementKind.TIMER) {
        val targetEpoch = snapshot.countdownTargetEpochMillis
        if (targetEpoch == null) {
          continue
        }
        val prefixRaw = if (element.customText.isNotBlank()) {
          "${element.customText.trim()} "
        } else if (snapshot.countdownPrefix.isNotBlank()) {
          "${snapshot.countdownPrefix}: "
        } else {
          ""
        }
        itemRv.setTextViewText(
          R.id.canvas_item_text,
          RichTextFormatter.toRemoteViewsSpanned(
            prefixRaw,
            data.style,
            fontOverrideName = element.fontOverride,
            forceBaseBold = true,
          ),
        )
        itemRv.setTextColor(R.id.canvas_item_text, elementColor)
        itemRv.setTextViewTextSize(R.id.canvas_item_text, TypedValue.COMPLEX_UNIT_SP, sizeSp)

        val remainingMillis = (targetEpoch - System.currentTimeMillis()).coerceAtLeast(0L)
        val baseElapsed = SystemClock.elapsedRealtime() + remainingMillis
        itemRv.setViewVisibility(R.id.canvas_item_chrono, View.VISIBLE)
        itemRv.setChronometerCountDown(R.id.canvas_item_chrono, true)
        itemRv.setChronometer(R.id.canvas_item_chrono, baseElapsed, null, true)
        itemRv.setTextColor(R.id.canvas_item_chrono, elementColor)
        itemRv.setTextViewTextSize(R.id.canvas_item_chrono, TypedValue.COMPLEX_UNIT_SP, sizeSp)
      } else {
        val rawContent = resolveElementRawText(
          element = element,
          snapshot = snapshot,
          todayName = todayName,
          lessonsCount = lessonsCount,
          showBreakInfo = data.style.showBreakInNextLine,
          maxUpcoming = maxUpcoming,
        )
        if (rawContent.isBlank()) continue

        val defaultBold = element.kind == CanvasElementKind.BADGE ||
          element.kind == CanvasElementKind.CURRENT_TITLE ||
          element.kind == CanvasElementKind.CURRENT_TIME

        itemRv.setViewVisibility(R.id.canvas_item_chrono, View.GONE)
        itemRv.setTextViewText(
          R.id.canvas_item_text,
          RichTextFormatter.toRemoteViewsSpanned(
            raw = rawContent,
            style = data.style,
            fontOverrideName = element.fontOverride,
            forceBaseBold = defaultBold,
          ),
        )
        itemRv.setTextColor(R.id.canvas_item_text, elementColor)
        itemRv.setTextViewTextSize(R.id.canvas_item_text, TypedValue.COMPLEX_UNIT_SP, sizeSp)
      }

      views.addView(R.id.widget_canvas_container, itemRv)
    }

    return views
  }

  fun resolveElementRawText(
    element: CanvasElement,
    snapshot: WidgetSnapshot,
    todayName: String,
    lessonsCount: Int,
    showBreakInfo: Boolean = true,
    maxUpcoming: Int = 6,
  ): String {
    return when (element.kind) {
      CanvasElementKind.BADGE ->
        if (element.customText.isNotBlank()) {
          RichTextFormatter.expandVariables(element.customText, todayName, lessonsCount)
        } else {
          snapshot.badgeText
        }
      CanvasElementKind.CURRENT_TITLE ->
        if (element.customText.isNotBlank()) {
          "${element.customText.trim()} ${snapshot.currentTitle}"
        } else {
          snapshot.currentTitle
        }
      CanvasElementKind.CURRENT_TIME -> snapshot.currentTimeRange
      CanvasElementKind.NEXT_LESSON -> {
        val lines = snapshot.formatUpcomingLines(
          showBreakInfo = showBreakInfo,
          customFirstPrefix = element.customText.takeIf { it.isNotBlank() },
        )
        lines.take(maxUpcoming).joinToString("\n")
      }
      CanvasElementKind.CUSTOM_TEXT ->
        RichTextFormatter.expandVariables(element.customText, todayName, lessonsCount)
      CanvasElementKind.TIMER -> element.customText
    }
  }

  private fun resolveNineZoneLayoutId(
    align: TextHorizontalAlign,
    yPercent: Float,
    forceTopAnchor: Boolean = false,
  ): Int {
    return when {
      forceTopAnchor || yPercent <= 35f -> when (align) {
        TextHorizontalAlign.LEFT -> R.layout.widget_item_tl
        TextHorizontalAlign.CENTER -> R.layout.widget_item_tc
        TextHorizontalAlign.RIGHT -> R.layout.widget_item_tr
      }
      yPercent >= 65f -> when (align) {
        TextHorizontalAlign.LEFT -> R.layout.widget_item_bl
        TextHorizontalAlign.CENTER -> R.layout.widget_item_bc
        TextHorizontalAlign.RIGHT -> R.layout.widget_item_br
      }
      else -> when (align) {
        TextHorizontalAlign.LEFT -> R.layout.widget_item_cl
        TextHorizontalAlign.CENTER -> R.layout.widget_item_cc
        TextHorizontalAlign.RIGHT -> R.layout.widget_item_cr
      }
    }
  }

  private data class QuadPx(val l: Int, val t: Int, val r: Int, val b: Int)

  private fun computeNineZonePaddingPx(
    el: CanvasElement,
    wPx: Int,
    hPx: Int,
    forceTopAnchor: Boolean = false,
  ): QuadPx {
    val safeEdge = (wPx * 0.03f).toInt()
    val (padL, padR) = when (el.align) {
      TextHorizontalAlign.LEFT -> {
        val l = (el.xPercent.coerceIn(0f, 92f) / 100f * wPx).toInt()
        l to safeEdge
      }
      TextHorizontalAlign.RIGHT -> {
        val r = ((100f - el.xPercent.coerceIn(8f, 100f)) / 100f * wPx).toInt()
        safeEdge to r
      }
      TextHorizontalAlign.CENTER -> {
        val dx = ((el.xPercent.coerceIn(5f, 95f) - 50f) / 100f * wPx).toInt()
        if (dx >= 0) (dx * 2 to 0) else (0 to -dx * 2)
      }
    }

    val (padT, padB) = when {
      forceTopAnchor || el.yPercent <= 35f -> {
        val t = (el.yPercent.coerceIn(0f, 92f) / 100f * hPx).toInt()
        t to 0
      }
      el.yPercent >= 65f -> {
        val b = ((100f - el.yPercent.coerceAtMost(100f)) / 100f * hPx).toInt()
        0 to b
      }
      else -> {
        val dy = ((el.yPercent - 50f) / 100f * hPx).toInt()
        if (dy >= 0) (dy * 2 to 0) else (0 to -dy * 2)
      }
    }
    return QuadPx(padL, padT, padR, padB)
  }

  private fun attachOpenAppClick(context: Context, views: RemoteViews) {
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val openPendingIntent = PendingIntent.getActivity(
      context,
      0,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent)
  }

  private fun resolveMaxUpcomingRows(options: Bundle?, preset: WidgetSizePreset): Int {
    val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
    val maxH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0
    val portraitH = maxOf(minH, maxH)
    if (portraitH <= 0) {
      return when (preset) {
        WidgetSizePreset.SMALL -> 2
        WidgetSizePreset.MEDIUM -> 3
        WidgetSizePreset.LARGE -> 7
      }
    }
    return when {
      portraitH >= 260 -> 8
      portraitH >= 200 -> 6
      portraitH >= 165 -> 5
      portraitH >= 115 -> 3
      else -> 2
    }
  }

  private fun applyAlpha(color: Int, factor: Float): Int {
    val baseAlpha = Color.alpha(color)
    val newAlpha = (baseAlpha * factor).toInt().coerceIn(0, 255)
    return Color.argb(newAlpha, Color.red(color), Color.green(color), Color.blue(color))
  }

  private fun scheduleNextTransition(context: Context, triggerAtEpochMillis: Long) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val now = System.currentTimeMillis()
    val safeTrigger = (triggerAtEpochMillis + 500L).coerceAtLeast(now + 2_000L)

    val intent = Intent(context, WidgetSystemReceiver::class.java).apply {
      action = ACTION_WIDGET_ALARM_TICK
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      ALARM_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    try {
      val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        alarmManager.canScheduleExactAlarms()
      } else {
        true
      }
      if (canExact) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
      } else {
        alarmManager.setWindow(AlarmManager.RTC_WAKEUP, safeTrigger, 10_000L, pendingIntent)
      }
    } catch (_: SecurityException) {
      alarmManager.set(AlarmManager.RTC, safeTrigger, pendingIntent)
    }
  }

  fun cancelScheduledAlarm(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
    val intent = Intent(context, WidgetSystemReceiver::class.java).apply {
      action = ACTION_WIDGET_ALARM_TICK
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      ALARM_REQUEST_CODE,
      intent,
      PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
    }
  }
}
