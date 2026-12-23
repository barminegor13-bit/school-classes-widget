package com.schoolwidget.classes.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.schoolwidget.classes.data.BorderStyle
import com.schoolwidget.classes.data.GradientDirection
import com.schoolwidget.classes.data.SnowDensity
import com.schoolwidget.classes.data.WidgetStyleConfig
import kotlin.math.PI
import kotlin.math.max
import kotlin.random.Random

object WidgetGraphicsRenderer {

  data class FlakeSpec(
    val baseX: Float,
    val baseY: Float,
    val radiusRatio: Float,
    val speedCycles: Int,
    val swayAmp: Float,
    val swayPhase: Float,
    val alpha: Int,
    val isCrystal: Boolean,
    val initialAngleDeg: Float,
  )

  fun generateFlakeSpecs(density: SnowDensity): List<FlakeSpec> {
    val rng = Random(2027)
    return List(density.flakeCount) { idx ->
      val isCrystal = idx % 3 == 0
      FlakeSpec(
        baseX = rng.nextFloat(),
        baseY = rng.nextFloat(),
        radiusRatio = if (isCrystal) {
          0.032f + rng.nextFloat() * 0.022f
        } else {
          0.013f + rng.nextFloat() * 0.016f
        },
        speedCycles = if (isCrystal || idx % 4 == 1) 2 else 1,
        swayAmp = 0.012f + rng.nextFloat() * 0.018f,
        swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
        alpha = if (isCrystal) (165 + rng.nextInt(75)) else (105 + rng.nextInt(95)),
        isCrystal = isCrystal,
        initialAngleDeg = rng.nextFloat() * 60f,
      )
    }
  }

  private fun applyAlphaToColor(color: Int, alpha255: Int): Int {
    return Color.argb(
      alpha255.coerceIn(0, 255),
      Color.red(color),
      Color.green(color),
      Color.blue(color),
    )
  }

  /**
   * Renders a crisp high-DPI rounded background card with gradient & border.
   * Because snowfall is now 100% GPU vector AnimatedVectorDrawable (0 bytes IPC),
   * we can render the background card at high resolution (up to 720x520) for razor-sharp edges!
   */
  fun renderBackgroundBitmap(
    widthPx: Int,
    heightPx: Int,
    cornerRadiusPx: Float,
    style: WidgetStyleConfig,
    accentColor: Int,
  ): Bitmap {
    val w = widthPx.coerceIn(120, 760)
    val h = heightPx.coerceIn(80, 560)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val alpha = style.backgroundAlpha255()
    val strokeInset = max(2f, minOf(w, h) * 0.008f)
    val rect = RectF(strokeInset, strokeInset, w - strokeInset, h - strokeInset)
    val r = cornerRadiusPx.coerceIn(0f, minOf(w, h) / 2f)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
      this.style = Paint.Style.FILL
    }

    if (style.useGradient) {
      val cStart = applyAlphaToColor(style.gradientStartColorInt(), alpha)
      val cMid = style.gradientCenterColorIntOrNull()?.let { applyAlphaToColor(it, alpha) }
      val cEnd = applyAlphaToColor(style.gradientEndColorInt(), alpha)
      val colors = if (cMid != null) intArrayOf(cStart, cMid, cEnd) else intArrayOf(cStart, cEnd)
      val positions = if (cMid != null) floatArrayOf(0f, 0.5f, 1f) else null

      fillPaint.shader = when (style.gradientDirection) {
        GradientDirection.LEFT_RIGHT ->
          LinearGradient(0f, h / 2f, w.toFloat(), h / 2f, colors, positions, Shader.TileMode.CLAMP)
        GradientDirection.TOP_BOTTOM ->
          LinearGradient(w / 2f, 0f, w / 2f, h.toFloat(), colors, positions, Shader.TileMode.CLAMP)
        GradientDirection.TL_BR ->
          LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), colors, positions, Shader.TileMode.CLAMP)
        GradientDirection.BL_TR ->
          LinearGradient(0f, h.toFloat(), w.toFloat(), 0f, colors, positions, Shader.TileMode.CLAMP)
        GradientDirection.RADIAL ->
          RadialGradient(
            w / 2f,
            h / 2f,
            max(w, h) * 0.72f,
            colors,
            positions,
            Shader.TileMode.CLAMP,
          )
      }
    } else {
      fillPaint.color = applyAlphaToColor(style.backgroundColorInt(), alpha)
    }

    canvas.drawRoundRect(rect, r, r, fillPaint)

    if (style.borderStyle != BorderStyle.NONE) {
      val strokeWidth = max(2.2f, minOf(w, h) * 0.011f)
      val half = strokeWidth / 2f + 0.5f
      val borderRect = RectF(half, half, w - half, h - half)
      val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
      }
      when (style.borderStyle) {
        BorderStyle.SUBTLE_GLASS -> {
          borderPaint.color = Color.argb(52, 255, 255, 255)
        }
        BorderStyle.ACCENT_GLOW -> {
          borderPaint.color = applyAlphaToColor(accentColor, 185)
        }
        BorderStyle.GOLD_FESTIVE -> {
          borderPaint.shader = LinearGradient(
            0f,
            0f,
            w.toFloat(),
            h.toFloat(),
            intArrayOf(
              Color.parseColor("#FDE047"),
              Color.parseColor("#F59E0B"),
              Color.parseColor("#FEF08A"),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
          )
        }
        BorderStyle.NONE -> Unit
      }
      canvas.drawRoundRect(borderRect, r, r, borderPaint)
    }

    return bmp
  }
}
