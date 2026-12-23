package com.schoolwidget.classes.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schoolwidget.classes.data.BorderStyle
import com.schoolwidget.classes.data.CanvasElement
import com.schoolwidget.classes.data.CanvasElementKind
import com.schoolwidget.classes.data.ColorUtils
import com.schoolwidget.classes.data.GradientDirection
import com.schoolwidget.classes.data.RichTextFormatter
import com.schoolwidget.classes.data.SchoolData
import com.schoolwidget.classes.data.ScheduleEngine
import com.schoolwidget.classes.data.SnowDensity
import com.schoolwidget.classes.data.TextHorizontalAlign
import com.schoolwidget.classes.data.TimeUtils
import com.schoolwidget.classes.data.WidgetStyleConfig
import com.schoolwidget.classes.widget.SchoolWidgetManager
import com.schoolwidget.classes.widget.WidgetGraphicsRenderer
import com.schoolwidget.classes.widget.WidgetSizePreset
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveWidgetPreviewCard(
  schoolData: SchoolData,
  sizePreset: WidgetSizePreset,
  modifier: Modifier = Modifier,
  forceCustomCanvas: Boolean = false,
  interactiveEdit: Boolean = false,
  selectedElementId: String? = null,
  onSelectElement: ((String) -> Unit)? = null,
  onDragElement: ((String, Float, Float) -> Unit)? = null,
) {
  var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      delay(1000L)
      nowMillis = System.currentTimeMillis()
    }
  }

  val nowLdt = remember(nowMillis) {
    LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
  }
  val snapshot = remember(schoolData, nowLdt) {
    ScheduleEngine.evaluate(schoolData, nowLdt)
  }

  val style = schoolData.style
  val scale = style.fontScaleMode.scale
  val alpha = (style.backgroundOpacityPercent.coerceIn(25, 100) / 100f)
  val primaryText = Color(style.primaryTextColorInt())
  val secondaryText = Color(style.secondaryTextColorInt())
  val accentColor = when {
    !snapshot.isAccentHighlighted -> primaryText
    snapshot.isBreakAccent -> Color(style.activeBreakColorInt())
    else -> Color(style.activeLessonColorInt())
  }

  val remainingText = snapshot.countdownTargetEpochMillis?.let { target ->
    val diffSec = ((target - nowMillis) / 1000L).coerceAtLeast(0L)
    val h = diffSec / 3600
    val m = (diffSec % 3600) / 60
    val s = diffSec % 60
    if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
  }

  val cornerShape = RoundedCornerShape(style.cornerRadiusDp.dp)
  val backgroundMod = remember(style, alpha) {
    buildWidgetBackgroundModifier(style, alpha, cornerShape)
  }
  val borderMod = remember(style.borderStyle, accentColor, cornerShape) {
    when (style.borderStyle) {
      BorderStyle.NONE -> Modifier
      BorderStyle.SUBTLE_GLASS -> Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), cornerShape)
      BorderStyle.ACCENT_GLOW -> Modifier.border(1.8.dp, accentColor.copy(alpha = 0.72f), cornerShape)
      BorderStyle.GOLD_FESTIVE -> Modifier.border(
        1.8.dp,
        Brush.linearGradient(listOf(Color(0xFFFDE047), Color(0xFFF59E0B), Color(0xFFFEF08A))),
        cornerShape,
      )
    }
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .background(
        Brush.linearGradient(
          colors = listOf(
            Color(0xFF1E3A8A),
            Color(0xFF312E81),
            Color(0xFF064E3B),
          )
        )
      )
      .padding(14.dp),
    contentAlignment = Alignment.Center,
  ) {
    val widgetWidthMod = if (sizePreset == WidgetSizePreset.SMALL && !interactiveEdit) {
      Modifier.width(230.dp)
    } else {
      Modifier.fillMaxWidth()
    }

    val useCustomCanvas = forceCustomCanvas || schoolData.customLayout.enabled
    val minHeightDp = when (sizePreset) {
      WidgetSizePreset.SMALL -> 92.dp
      WidgetSizePreset.MEDIUM -> if (interactiveEdit) 170.dp else 135.dp
      WidgetSizePreset.LARGE -> 230.dp
    }

    Box(
      modifier = widgetWidthMod
        .heightIn(min = minHeightDp)
        .clip(cornerShape)
        .then(backgroundMod)
        .then(borderMod)
    ) {
      if (style.snowflakesEnabled) {
        SnowfallComposeOverlay(
          density = style.snowDensity,
          modifier = Modifier.matchParentSize(),
        )
      }

      if (useCustomCanvas) {
        CustomCanvasPreviewContent(
          schoolData = schoolData,
          snapshot = snapshot,
          remainingText = remainingText,
          accentColor = accentColor,
          primaryText = primaryText,
          secondaryText = secondaryText,
          cardHeight = minHeightDp,
          sizePreset = sizePreset,
          interactiveEdit = interactiveEdit,
          selectedElementId = selectedElementId,
          onSelectElement = onSelectElement,
          onDragElement = onDragElement,
        )
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(
              start = if (sizePreset == WidgetSizePreset.SMALL) 12.dp else 16.dp,
              end = if (sizePreset == WidgetSizePreset.SMALL) 12.dp else 16.dp,
              top = if (sizePreset == WidgetSizePreset.SMALL) 6.dp else 8.dp,
              bottom = if (sizePreset == WidgetSizePreset.SMALL) 6.dp else 10.dp,
            )
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = RichTextFormatter.toComposeAnnotatedString(snapshot.badgeText, style, forceBaseBold = true),
              color = accentColor,
              fontSize = (11f * scale).sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (remainingText != null) {
              val timerLabel = if (sizePreset == WidgetSizePreset.SMALL) {
                "⏱ $remainingText"
              } else {
                "${snapshot.countdownPrefix}: $remainingText"
              }
              Text(
                text = RichTextFormatter.toComposeAnnotatedString(timerLabel, style, forceBaseBold = true),
                color = accentColor,
                fontSize = (12f * scale).sp,
                maxLines = 1,
              )
            }
          }

          Spacer(modifier = Modifier.height(if (sizePreset == WidgetSizePreset.SMALL) 3.dp else 4.dp))

          if (sizePreset == WidgetSizePreset.SMALL) {
            Text(
              text = RichTextFormatter.toComposeAnnotatedString(snapshot.currentTitle, style, forceBaseBold = true),
              color = accentColor,
              fontSize = (15f * scale).sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (snapshot.currentTimeRange.isNotBlank()) {
              Text(
                text = RichTextFormatter.toComposeAnnotatedString(snapshot.currentTimeRange, style, forceBaseBold = true),
                color = accentColor.copy(alpha = 0.92f),
                fontSize = (12f * scale).sp,
                maxLines = 1,
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            val compactUpcoming = snapshot.formatUpcomingLines(style.showBreakInNextLine).take(2).joinToString("\n")
            Text(
              text = RichTextFormatter.toComposeAnnotatedString(compactUpcoming, style),
              color = secondaryText.copy(alpha = 0.9f),
              fontSize = (10.5f * scale).sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Bottom,
            ) {
              Text(
                text = RichTextFormatter.toComposeAnnotatedString(snapshot.currentTitle, style, forceBaseBold = true),
                color = accentColor,
                fontSize = (19f * scale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              if (snapshot.currentTimeRange.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = RichTextFormatter.toComposeAnnotatedString(snapshot.currentTimeRange, style, forceBaseBold = true),
                  color = accentColor,
                  fontSize = (15f * scale).sp,
                  maxLines = 1,
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = secondaryText.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(4.dp))

            if (sizePreset == WidgetSizePreset.LARGE && snapshot.upcomingLessons.isNotEmpty()) {
              Text(
                text = RichTextFormatter.toComposeAnnotatedString(
                  "Следующие уроки (${snapshot.upcomingLessons.size}):",
                  style,
                  forceBaseBold = true,
                ),
                color = secondaryText,
                fontSize = (10.5f * scale).sp,
              )
              Spacer(modifier = Modifier.height(2.dp))
            }

            val maxRows = if (sizePreset == WidgetSizePreset.LARGE) 7 else 3
            if (snapshot.upcomingLessons.isNotEmpty()) {
              snapshot.upcomingLessons.take(maxRows).forEachIndexed { idx, item ->
                val prefix = if (idx == 0 && sizePreset == WidgetSizePreset.MEDIUM && snapshot.upcomingHeader.isNotBlank()) {
                  "${snapshot.upcomingHeader} "
                } else {
                  ""
                }
                val breakTag = if (idx == 0 && style.showBreakInNextLine && (item.breakBeforeMinutes ?: 0) > 0) {
                  " • пер.${item.breakBeforeMinutes}м"
                } else {
                  ""
                }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.5.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = RichTextFormatter.toComposeAnnotatedString(prefix + item.title, style),
                    color = secondaryText.copy(alpha = 0.90f),
                    fontSize = (12.2f * scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = RichTextFormatter.toComposeAnnotatedString(item.timeRange + breakTag, style),
                    color = secondaryText.copy(alpha = 0.80f),
                    fontSize = (11.2f * scale).sp,
                    maxLines = 1,
                  )
                }
              }
            } else {
              Text(
                text = RichTextFormatter.toComposeAnnotatedString(snapshot.nextLineText, style),
                color = secondaryText.copy(alpha = 0.88f),
                fontSize = (12.2f * scale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CustomCanvasPreviewContent(
  schoolData: SchoolData,
  snapshot: com.schoolwidget.classes.data.WidgetSnapshot,
  remainingText: String?,
  accentColor: Color,
  primaryText: Color,
  secondaryText: Color,
  cardHeight: Dp,
  sizePreset: WidgetSizePreset,
  interactiveEdit: Boolean,
  selectedElementId: String?,
  onSelectElement: ((String) -> Unit)?,
  onDragElement: ((String, Float, Float) -> Unit)?,
) {
  val style = schoolData.style
  val scale = style.fontScaleMode.scale
  val todayName = remember { TimeUtils.dayFullName(LocalDate.now().dayOfWeek.value) }
  val lessonsCount = snapshot.scheduleRows.size
  val density = LocalDensity.current
  val maxUpcoming = when (sizePreset) {
    WidgetSizePreset.SMALL -> 2
    WidgetSizePreset.MEDIUM -> 4
    WidgetSizePreset.LARGE -> 7
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxWidth()
      .height(cardHeight)
  ) {
    val boxW = maxWidth
    val boxH = maxHeight
    val boxWPx = with(density) { boxW.toPx().coerceAtLeast(1f) }
    val boxHPx = with(density) { boxH.toPx().coerceAtLeast(1f) }

    schoolData.customLayout.elements.forEach { element ->
      if (!element.visible) return@forEach

      val rawText = if (element.kind == CanvasElementKind.TIMER) {
        val timerVal = remainingText ?: if (interactiveEdit) "14:25" else return@forEach
        val prefix = if (element.customText.isNotBlank()) {
          "${element.customText.trim()} "
        } else if (snapshot.countdownPrefix.isNotBlank()) {
          "${snapshot.countdownPrefix}: "
        } else {
          ""
        }
        "$prefix$timerVal"
      } else {
        SchoolWidgetManager.resolveElementRawText(
          element = element,
          snapshot = snapshot,
          todayName = todayName,
          lessonsCount = lessonsCount,
          showBreakInfo = style.showBreakInNextLine,
          maxUpcoming = maxUpcoming,
        )
      }
      if (rawText.isBlank()) return@forEach

      val elColor = if (element.customColorHex.isNotBlank() && ColorUtils.isValidHex(element.customColorHex)) {
        Color(ColorUtils.parseHexOrDefault(element.customColorHex, 0xFFF8FAFC.toInt()))
      } else {
        when (element.kind) {
          CanvasElementKind.NEXT_LESSON -> secondaryText.copy(alpha = 0.90f)
          CanvasElementKind.CUSTOM_TEXT -> primaryText
          else -> accentColor
        }
      }

      val forceTopAnchor = element.kind == CanvasElementKind.NEXT_LESSON && element.yPercent < 80f
      val alignment = resolveComposeNineZoneAlignment(element.align, element.yPercent, forceTopAnchor)
      val (padL, padT, padR, padB) = computeComposeNineZonePadding(element, boxW, boxH, forceTopAnchor)
      val isSelected = interactiveEdit && selectedElementId == element.id
      val currentElementState by rememberUpdatedState(element)

      val dragModifier = if (interactiveEdit && onDragElement != null) {
        Modifier
          .clickable { onSelectElement?.invoke(element.id) }
          .pointerInput(element.id, boxWPx, boxHPx) {
            detectDragGestures(
              onDragStart = { onSelectElement?.invoke(element.id) },
              onDrag = { change, dragAmount ->
                change.consume()
                val cur = currentElementState
                val newX = (cur.xPercent + (dragAmount.x / boxWPx) * 100f).coerceIn(2f, 98f)
                val newY = (cur.yPercent + (dragAmount.y / boxHPx) * 100f).coerceIn(4f, 96f)
                onDragElement(cur.id, newX, newY)
              }
            )
          }
      } else {
        Modifier
      }

      val defaultBold = element.kind == CanvasElementKind.BADGE ||
        element.kind == CanvasElementKind.CURRENT_TITLE ||
        element.kind == CanvasElementKind.CURRENT_TIME ||
        element.kind == CanvasElementKind.TIMER

      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(start = padL, top = padT, end = padR, bottom = padB),
        contentAlignment = alignment,
      ) {
        val highlightMod = if (isSelected) {
          Modifier
            .border(1.5.dp, Color(0xFFFDE047), RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
        } else if (interactiveEdit) {
          Modifier
            .border(0.7.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp)
        } else {
          Modifier
        }

        Text(
          text = RichTextFormatter.toComposeAnnotatedString(
            raw = rawText,
            style = style,
            fontOverrideName = element.fontOverride,
            forceBaseBold = defaultBold,
          ),
          color = elColor,
          fontSize = (element.fontSizeSp * scale).sp,
          textAlign = when (element.align) {
            TextHorizontalAlign.LEFT -> TextAlign.Start
            TextHorizontalAlign.CENTER -> TextAlign.Center
            TextHorizontalAlign.RIGHT -> TextAlign.End
          },
          maxLines = if (element.kind == CanvasElementKind.NEXT_LESSON) 8 else 2,
          overflow = TextOverflow.Ellipsis,
          modifier = dragModifier.then(highlightMod),
        )
      }
    }
  }
}

private fun resolveComposeNineZoneAlignment(
  align: TextHorizontalAlign,
  yPercent: Float,
  forceTopAnchor: Boolean = false,
): Alignment {
  return when {
    forceTopAnchor || yPercent <= 35f -> when (align) {
      TextHorizontalAlign.LEFT -> Alignment.TopStart
      TextHorizontalAlign.CENTER -> Alignment.TopCenter
      TextHorizontalAlign.RIGHT -> Alignment.TopEnd
    }
    yPercent >= 65f -> when (align) {
      TextHorizontalAlign.LEFT -> Alignment.BottomStart
      TextHorizontalAlign.CENTER -> Alignment.BottomCenter
      TextHorizontalAlign.RIGHT -> Alignment.BottomEnd
    }
    else -> when (align) {
      TextHorizontalAlign.LEFT -> Alignment.CenterStart
      TextHorizontalAlign.CENTER -> Alignment.Center
      TextHorizontalAlign.RIGHT -> Alignment.CenterEnd
    }
  }
}

private data class QuadDp(val l: Dp, val t: Dp, val r: Dp, val b: Dp)

private fun computeComposeNineZonePadding(
  el: CanvasElement,
  w: Dp,
  h: Dp,
  forceTopAnchor: Boolean = false,
): QuadDp {
  val safeEdge = w * 0.03f
  val (padL, padR) = when (el.align) {
    TextHorizontalAlign.LEFT -> (w * (el.xPercent.coerceIn(0f, 92f) / 100f)) to safeEdge
    TextHorizontalAlign.RIGHT -> safeEdge to (w * ((100f - el.xPercent.coerceIn(8f, 100f)) / 100f))
    TextHorizontalAlign.CENTER -> {
      val dx = w * ((el.xPercent.coerceIn(5f, 95f) - 50f) / 100f)
      if (dx >= 0.dp) (dx * 2 to 0.dp) else (0.dp to (-dx * 2))
    }
  }
  val (padT, padB) = when {
    forceTopAnchor || el.yPercent <= 35f -> (h * (el.yPercent.coerceIn(0f, 92f) / 100f)) to 0.dp
    el.yPercent >= 65f -> 0.dp to (h * ((100f - el.yPercent.coerceAtMost(100f)) / 100f))
    else -> {
      val dy = h * ((el.yPercent - 50f) / 100f)
      if (dy >= 0.dp) (dy * 2 to 0.dp) else (0.dp to (-dy * 2))
    }
  }
  return QuadDp(padL, padT, padR, padB)
}

@Composable
private fun SnowfallComposeOverlay(
  density: SnowDensity,
  modifier: Modifier = Modifier,
) {
  val flakes = remember(density) { WidgetGraphicsRenderer.generateFlakeSpecs(density) }
  val transition = rememberInfiniteTransition(label = "snowfall")
  val progress by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 5600, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "snow_t",
  )

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    for (flake in flakes) {
      val normY = (flake.baseY + progress * flake.speedCycles) % 1.0f
      val sway = sin(2f * PI.toFloat() * progress + flake.swayPhase) * flake.swayAmp
      val normX = ((flake.baseX + sway) % 1.0f + 1.0f) % 1.0f
      val cx = normX * w
      val cy = normY * h
      val rad = (flake.radiusRatio * minDim).coerceAtLeast(2.2f)
      val alphaF = (flake.alpha / 255f).coerceIn(0.15f, 0.92f)

      if (flake.isCrystal) {
        val angleDeg = flake.initialAngleDeg + 60f * progress
        val strokeW = (rad * 0.18f).coerceAtLeast(1.3f)
        val crystalColor = Color.White.copy(alpha = alphaF)
        for (arm in 0 until 6) {
          val aRad = Math.toRadians((angleDeg + arm * 60f).toDouble())
          val cosA = cos(aRad).toFloat()
          val sinA = sin(aRad).toFloat()
          drawLine(
            color = crystalColor,
            start = Offset(cx, cy),
            end = Offset(cx + cosA * rad, cy + sinA * rad),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
          )
          // Delicate V-branches at 60% of arm length
          val bx = cx + cosA * (rad * 0.6f)
          val by = cy + sinA * (rad * 0.6f)
          val brLen = rad * 0.33f
          val lAng = aRad + Math.toRadians(45.0)
          val rAng = aRad - Math.toRadians(45.0)
          drawLine(
            color = crystalColor,
            start = Offset(bx, by),
            end = Offset(bx + cos(lAng).toFloat() * brLen, by + sin(lAng).toFloat() * brLen),
            strokeWidth = strokeW * 0.85f,
            cap = StrokeCap.Round,
          )
          drawLine(
            color = crystalColor,
            start = Offset(bx, by),
            end = Offset(bx + cos(rAng).toFloat() * brLen, by + sin(rAng).toFloat() * brLen),
            strokeWidth = strokeW * 0.85f,
            cap = StrokeCap.Round,
          )
        }
      } else {
        drawCircle(
          color = Color.White.copy(alpha = alphaF * 0.30f),
          radius = rad * 1.6f,
          center = Offset(cx, cy),
        )
        drawCircle(
          color = Color.White.copy(alpha = alphaF),
          radius = rad,
          center = Offset(cx, cy),
        )
      }
    }
  }
}

private fun buildWidgetBackgroundModifier(
  style: WidgetStyleConfig,
  alpha: Float,
  shape: RoundedCornerShape,
): Modifier {
  if (!style.useGradient) {
    return Modifier.background(Color(style.backgroundColorInt()).copy(alpha = alpha), shape)
  }
  val c1 = Color(style.gradientStartColorInt()).copy(alpha = alpha)
  val cMid = style.gradientCenterColorIntOrNull()?.let { Color(it).copy(alpha = alpha) }
  val c2 = Color(style.gradientEndColorInt()).copy(alpha = alpha)
  val colors = if (cMid != null) listOf(c1, cMid, c2) else listOf(c1, c2)

  val brush = when (style.gradientDirection) {
    GradientDirection.LEFT_RIGHT -> Brush.horizontalGradient(colors)
    GradientDirection.TOP_BOTTOM -> Brush.verticalGradient(colors)
    GradientDirection.TL_BR -> Brush.linearGradient(colors, start = Offset.Zero, end = Offset(900f, 500f))
    GradientDirection.BL_TR -> Brush.linearGradient(colors, start = Offset(0f, 500f), end = Offset(900f, 0f))
    GradientDirection.RADIAL -> Brush.radialGradient(colors, radius = 650f)
  }
  return Modifier.background(brush, shape)
}
