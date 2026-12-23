package com.schoolwidget.classes.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.schoolwidget.classes.data.BorderStyle
import com.schoolwidget.classes.data.GradientDirection
import com.schoolwidget.classes.data.SnowDensity
import com.schoolwidget.classes.data.WidgetStyleConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

object WidgetGraphicsRenderer {

  data class FlakeSpec(
    val baseX: Float,       // 0..1
    val baseY: Float,       // 0..1
    val radiusRatio: Float, // relative to min(w, h)
    val speedCycles: Int,   // 1 or 2 cycles per loop (seamless!)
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
          0.032f + rng.nextFloat() * 0.024f
        } else {
          0.012f + rng.nextFloat() * 0.018f
        },
        speedCycles = if (isCrystal || idx % 4 == 1) 2 else 1,
        swayAmp = 0.012f + rng.nextFloat() * 0.02f,
        swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
        alpha = if (isCrystal) (155 + rng.nextInt(80)) else (95 + rng.nextInt(95)),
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

  fun renderBackgroundBitmap(
    widthPx: Int,
    heightPx: Int,
    cornerRadiusPx: Float,
    style: WidgetStyleConfig,
    accentColor: Int,
  ): Bitmap {
    val w = widthPx.coerceIn(64, 600)
    val h = heightPx.coerceIn(48, 500)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val alpha = style.backgroundAlpha255()
    val rect = RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f)
    val r = cornerRadiusPx.coerceIn(0f, minOf(w, h) / 2f)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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
      val strokeWidth = max(1.5f, minOf(w, h) * 0.014f)
      val borderRect = RectF(
        strokeWidth,
        strokeWidth,
        w - strokeWidth,
        h - strokeWidth,
      )
      val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
      }
      when (style.borderStyle) {
        BorderStyle.SUBTLE_GLASS -> {
          borderPaint.color = Color.argb(46, 255, 255, 255)
        }
        BorderStyle.ACCENT_GLOW -> {
          borderPaint.color = applyAlphaToColor(accentColor, 175)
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

  /**
   * Renders [frameCount] seamless looping snowfall frames for Android's native ViewFlipper.
   * Because vertical travel is an integer multiple (1x or 2x) of height across [frameCount]
   * and 6-pointed crystals rotate by 60°/frameCount per step, frame N-1 -> frame 0 is 100% seamless!
   */
  fun renderSnowfallFrames(
    widthPx: Int,
    heightPx: Int,
    cornerRadiusPx: Float,
    density: SnowDensity,
    frameCount: Int = 6,
  ): List<Bitmap> {
    val w = widthPx.coerceIn(64, 360)
    val h = heightPx.coerceIn(48, 260)
    val minDim = minOf(w, h).toFloat()
    val r = cornerRadiusPx.coerceIn(0f, minDim / 2f)
    val specs = generateFlakeSpecs(density)

    val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = Color.WHITE
    }
    val crystalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      color = Color.WHITE
    }

    return List(frameCount) { frameIdx ->
      val t = frameIdx.toFloat() / frameCount.toFloat() // 0 .. (N-1)/N
      val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)

      val clipPath = Path().apply {
        addRoundRect(RectF(2f, 2f, w - 2f, h - 2f), r, r, Path.Direction.CW)
      }
      canvas.save()
      canvas.clipPath(clipPath)

      for (flake in specs) {
        val normY = (flake.baseY + t * flake.speedCycles) % 1.0f
        val sway = sin(2f * PI.toFloat() * t + flake.swayPhase) * flake.swayAmp
        val normX = ((flake.baseX + sway) % 1.0f + 1.0f) % 1.0f

        val cx = normX * w
        val cy = normY * h
        val rad = (flake.radiusRatio * minDim).coerceAtLeast(1.4f)

        // Draw wrapped vertically near top/bottom edges so large flakes don't pop in abruptly
        val yPositions = when {
          cy < rad * 1.5f -> floatArrayOf(cy, cy + h)
          cy > h - rad * 1.5f -> floatArrayOf(cy, cy - h)
          else -> floatArrayOf(cy)
        }

        for (drawY in yPositions) {
          if (flake.isCrystal) {
            // 60° symmetry -> rotating by 60° * t loops seamlessly at t = 1.0!
            val angleDeg = flake.initialAngleDeg + 60f * t
            drawSnowCrystal(canvas, cx, drawY, rad, angleDeg, flake.alpha, crystalPaint)
          } else {
            // Soft layered glow flake
            softPaint.alpha = (flake.alpha * 0.35f).toInt().coerceIn(15, 90)
            canvas.drawCircle(cx, drawY, rad * 1.55f, softPaint)
            softPaint.alpha = flake.alpha
            canvas.drawCircle(cx, drawY, rad, softPaint)
          }
        }
      }

      canvas.restore()
      bmp
    }
  }

  private fun drawSnowCrystal(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    radius: Float,
    angleDeg: Float,
    alpha: Int,
    paint: Paint,
  ) {
    paint.alpha = alpha
    paint.strokeWidth = (radius * 0.22f).coerceAtLeast(1.1f)

    for (arm in 0 until 6) {
      val radAngle = Math.toRadians((angleDeg + arm * 60f).toDouble())
      val cosA = cos(radAngle).toFloat()
      val sinA = sin(radAngle).toFloat()
      val ex = cx + cosA * radius
      val ey = cy + sinA * radius
      canvas.drawLine(cx, cy, ex, ey, paint)

      // Tiny V-branches at 62% of each arm
      val bx = cx + cosA * (radius * 0.6f)
      val by = cy + sinA * (radius * 0.6f)
      val branchLen = radius * 0.34f
      val leftAng = radAngle + Math.toRadians(45.0)
      val rightAng = radAngle - Math.toRadians(45.0)
      canvas.drawLine(
        bx,
        by,
        bx + cos(leftAng).toFloat() * branchLen,
        by + sin(leftAng).toFloat() * branchLen,
        paint,
      )
      canvas.drawLine(
        bx,
        by,
        bx + cos(rightAng).toFloat() * branchLen,
        by + sin(rightAng).toFloat() * branchLen,
        paint,
      )
    }
  }
}
