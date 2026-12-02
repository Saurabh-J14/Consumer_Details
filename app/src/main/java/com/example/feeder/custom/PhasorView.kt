package com.example.feeder.custom

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import com.example.feeder.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class PhasorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var needleAngle = 0f
        set(value) {
            field = value.coerceIn(0f, 360f)
            invalidate()
        }

    private var onRotationComplete: (() -> Unit)? = null

    private val isDarkMode: Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun themeColor(resId: Int): Int = ContextCompat.getColor(context, resId)

    private val inkColor = themeColor(R.color.ble_ink)
    private val lineColor = themeColor(R.color.ble_line)
    private val tickColor = themeColor(R.color.ble_tick)
    private val tickStrongColor = themeColor(R.color.ble_tick_strong)
    private val fanColor = themeColor(R.color.ble_fan)
    private val needleBaseColor = themeColor(R.color.ble_needle)

    private val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val faceStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f
        color = lineColor
    }
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sectorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sectorEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = if (isDarkMode) Color.argb(130, 0, 0, 0) else Color.argb(160, 20, 25, 40)
    }
    private val fanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fanColor
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tickStrongColor
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val phaseLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val hubOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = if (isDarkMode) Color.parseColor("#3A4568") else Color.parseColor("#475569")
    }
    private val hubInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val hubShinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(180, 255, 255, 255)
    }

    private val phaseColors = mapOf(
        "R" to Color.parseColor("#D32F2F"),
        "Y" to Color.parseColor("#FFEB3B"),
        "B" to Color.parseColor("#1976D2")
    )

    private val angleOffset = -90.0

    fun setOnRotationCompleteListener(listener: () -> Unit) {
        onRotationComplete = listener
    }

    fun startFiveSecondRotation(targetPhase: String) {
        val targetAngle = when (targetPhase.uppercase()) {
            "R" -> 0f
            "Y" -> 120f
            "B" -> 240f
            else -> 0f
        }

        ValueAnimator.ofFloat(needleAngle, targetAngle).apply {
            duration = 5000L
            addUpdateListener { anim ->
                needleAngle = anim.animatedValue as Float
            }
            doOnEnd { onRotationComplete?.invoke() }
            start()
        }
    }

    private fun nearestPhaseColor(angle: Float): Int {
        val targets = listOf(0f to "R", 120f to "Y", 240f to "B")
        val closest = targets.minByOrNull { (target, _) ->
            val diff = abs(angle - target) % 360f
            min(diff, 360f - diff)
        }
        return phaseColors[closest?.second] ?: needleBaseColor
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val size = min(width, height).toFloat()
        val rOuter = size * 0.46f
        val rFace = size * 0.40f
        val radius = size * 0.355f
        val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        // Outer bezel ring with a dark defined metallic sheen
        bezelPaint.strokeWidth = size * 0.028f
        bezelPaint.shader = LinearGradient(
            cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter,
            if (isDarkMode)
                intArrayOf(Color.parseColor("#475569"), Color.parseColor("#0C1220"), Color.parseColor("#1E293B"))
            else
                intArrayOf(Color.parseColor("#64748B"), Color.parseColor("#1E293B"), Color.parseColor("#334155")),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, rOuter, bezelPaint)

        // Dial face
        facePaint.shader = RadialGradient(
            cx, cy - rFace * 0.15f, rFace * 1.05f,
            if (isDarkMode) Color.parseColor("#1C2946") else Color.parseColor("#FFFFFF"),
            if (isDarkMode) Color.parseColor("#0C1424") else Color.parseColor("#E7ECF7"),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, rFace, facePaint)
        canvas.drawCircle(cx, cy, rFace, faceStrokePaint)

        // Sectors
        fun drawSector(startDeg: Float, sweepDeg: Float, color: Int) {
            sectorPaint.color = color
            canvas.drawArc(oval, startDeg, sweepDeg, true, sectorPaint)
            canvas.drawArc(oval, startDeg, sweepDeg, true, sectorEdgePaint)
        }
        drawSector(-60f + angleOffset.toFloat(), 120f, phaseColors["R"]!!)
        drawSector(60f + angleOffset.toFloat(), 120f, phaseColors["Y"]!!)
        drawSector(180f + angleOffset.toFloat(), 120f, phaseColors["B"]!!)

        // Dial track circle enclosing sectors
        canvas.drawCircle(cx, cy, radius, faceStrokePaint)

        // Glass highlight
        canvas.save()
        val clipPath = Path().apply { addCircle(cx, cy, rFace, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        glassPaint.shader = RadialGradient(
            cx - rFace * 0.3f, cy - rFace * 0.6f, rFace * 1.1f,
            if (isDarkMode) Color.argb(40, 255, 255, 255) else Color.argb(100, 255, 255, 255),
            Color.argb(0, 255, 255, 255),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cx - rFace, cy - rFace, cx + rFace, cy + rFace * 0.3f, glassPaint)
        canvas.restore()

        // Highlight fan centered on the needle
        val adjustedNeedleAngle = needleAngle + angleOffset.toFloat()
        canvas.drawArc(oval, adjustedNeedleAngle - 60f, 120f, true, fanPaint)

        // Sweep progress trail
        val trailColor = nearestPhaseColor(needleAngle)
        trailPaint.color = trailColor
        trailPaint.setShadowLayer(8f, 0f, 0f, trailColor)
        canvas.drawArc(
            cx - (radius + size * 0.035f), cy - (radius + size * 0.035f),
            cx + (radius + size * 0.035f), cy + (radius + size * 0.035f),
            angleOffset.toFloat(), needleAngle, false, trailPaint
        )

        // Ticks: minor every 10deg, major every 30deg
        var deg = 0
        while (deg < 360) {
            val isMajor = deg % 30 == 0
            val isCardinal = deg % 90 == 0
            val adjustedDeg = deg + angleOffset.toFloat()
            val rad = Math.toRadians(adjustedDeg.toDouble())
            val r1 = radius
            val r2 = radius - if (isMajor) size * 0.05f else size * 0.028f

            val x1 = cx + r1 * cos(rad).toFloat()
            val y1 = cy + r1 * sin(rad).toFloat()
            val x2 = cx + r2 * cos(rad).toFloat()
            val y2 = cy + r2 * sin(rad).toFloat()

            tickPaint.strokeWidth = if (isCardinal) 2.6f else if (isMajor) 1.8f else 1.1f
            tickPaint.color = if (isCardinal) tickStrongColor else tickColor
            canvas.drawLine(x1, y1, x2, y2, tickPaint)

            if (isMajor) {
                val labelX = cx + (radius + size * 0.05f) * cos(rad).toFloat()
                val labelY = cy + (radius + size * 0.05f) * sin(rad).toFloat() + size * 0.014f
                tickTextPaint.textSize = size * 0.044f
                canvas.drawText(deg.toString(), labelX, labelY, tickTextPaint)
            }
            deg += 10
        }

        // Phase labels
        phaseLabelPaint.textSize = size * 0.06f
        drawPhaseLabel(canvas, cx, cy, radius * 0.55f, (0f + angleOffset).toFloat(), "R", Color.WHITE)
        drawPhaseLabel(canvas, cx, cy, radius * 0.72f, (120f + angleOffset).toFloat(), "Y", Color.parseColor("#3B2E00"))
        drawPhaseLabel(canvas, cx, cy, radius * 0.55f, (240f + angleOffset).toFloat(), "B", Color.WHITE)

        drawArrow(canvas, cx, cy, radius * 0.9f, size)

        // Hub
        canvas.drawCircle(cx, cy, size * 0.032f, hubOuterPaint)
        hubInnerPaint.color = needleBaseColor
        canvas.drawCircle(cx, cy, size * 0.018f, hubInnerPaint)
        canvas.drawCircle(cx - size * 0.006f, cy - size * 0.006f, size * 0.006f, hubShinePaint)
    }

    private fun drawArrow(canvas: Canvas, cx: Float, cy: Float, length: Float, size: Float) {
        val rad = Math.toRadians(needleAngle + angleOffset)

        val bodyLength = length * 0.55f
        val headLength = length * 0.28f
        val bodyWidth = size * 0.028f
        val headWidth = size * 0.078f

        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        val bodyEndX = cx + bodyLength * cosA
        val bodyEndY = cy + bodyLength * sinA

        val tipX = cx + (bodyLength + headLength) * cosA
        val tipY = cy + (bodyLength + headLength) * sinA

        val perpCos = cos(rad + Math.PI / 2).toFloat()
        val perpSin = sin(rad + Math.PI / 2).toFloat()

        val path = Path().apply {
            moveTo(cx + bodyWidth / 2 * perpCos, cy + bodyWidth / 2 * perpSin)
            lineTo(cx - bodyWidth / 2 * perpCos, cy - bodyWidth / 2 * perpSin)
            lineTo(bodyEndX - bodyWidth / 2 * perpCos, bodyEndY - bodyWidth / 2 * perpSin)
            lineTo(bodyEndX - headWidth / 2 * perpCos, bodyEndY - headWidth / 2 * perpSin)
            lineTo(tipX, tipY)
            lineTo(bodyEndX + headWidth / 2 * perpCos, bodyEndY + headWidth / 2 * perpSin)
            lineTo(bodyEndX + bodyWidth / 2 * perpCos, bodyEndY + bodyWidth / 2 * perpSin)
            close()
        }

        needlePaint.shader = LinearGradient(
            cx + bodyWidth * perpCos, cy + bodyWidth * perpSin,
            cx - bodyWidth * perpCos, cy - bodyWidth * perpSin,
            intArrayOf(needleBaseColor, if (isDarkMode) Color.parseColor("#7D8BB8") else Color.parseColor("#3D4A6B"), needleBaseColor),
            null,
            Shader.TileMode.CLAMP
        )
        val glowColor = nearestPhaseColor(needleAngle)
        needlePaint.setShadowLayer(14f, 0f, 0f, glowColor)
        canvas.drawPath(path, needlePaint)
    }

    private fun drawPhaseLabel(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        deg: Float,
        label: String,
        color: Int
    ) {
        val rad = Math.toRadians(deg.toDouble())
        val x = cx + r * cos(rad).toFloat()
        val y = cy + r * sin(rad).toFloat() + phaseLabelPaint.textSize * 0.35f
        phaseLabelPaint.color = color
        canvas.drawText(label, x, y, phaseLabelPaint)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val dim = min(
            MeasureSpec.getSize(widthMeasureSpec),
            MeasureSpec.getSize(heightMeasureSpec)
        )
        setMeasuredDimension(dim, dim)
    }
}
