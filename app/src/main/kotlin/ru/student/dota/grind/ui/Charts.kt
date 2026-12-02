package ru.student.dota.grind.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import ru.student.dota.grind.model.Stats
import ru.student.dota.grind.model.TrendPoint

internal class HorizontalBar(context: Context, private val fraction: Double?, private val color: Int) :
    View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        minimumHeight = Ui.dp(context, 8)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val corner = height / 2f
        paint.color = Ui.background
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, paint)
        val fill = (fraction ?: return).coerceIn(0.0, 1.0).toFloat() * width
        paint.color = color
        canvas.drawRoundRect(0f, 0f, fill, height.toFloat(), corner, corner, paint)
    }
}

internal class TrendChart(
    context: Context,
    private val points: List<TrendPoint>,
    metric: String,
    private val inspect: (TrendPoint) -> Unit,
) : View(context) {
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Ui.stroke; strokeWidth = Ui.dp(context, 1).toFloat() }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.lime
        style = Paint.Style.STROKE
        strokeWidth = Ui.dp(context, 2).toFloat()
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val marker = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Ui.lime }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.quiet
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics)
    }
    private val path = Path()
    private var selected = points.last()
    private var touchX: Float? = null
    private val start = points.first().seconds
    private val duration = (points.last().seconds - start).coerceAtLeast(1)
    private val amplitude = points.maxOf { abs(it.value.toLong()) }.coerceAtLeast(1)
    private val left get() = Ui.dp(context, 43).toFloat()
    private val right get() = (width - Ui.dp(context, 7)).toFloat()

    init {
        minimumHeight = Ui.dp(context, 168)
        contentDescription = "Диаграмма по минутам. " + metric + ". Нажмите для выбора точки."
        isClickable = true
        isFocusable = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val top = Ui.dp(context, 13).toFloat()
        val bottom = height - Ui.dp(context, 26).toFloat()
        if (right <= left || bottom <= top) return
        val center = (top + bottom) / 2
        val scale = (bottom - top) / (amplitude * 2f)
        fun y(value: Int) = center - value * scale
        listOf(top, center, bottom).forEach { canvas.drawLine(left, it, right, it, grid) }
        val tick = axisValue(amplitude)
        canvas.drawText("+" + tick, 0f, top + label.textSize / 3, label)
        canvas.drawText("0", 0f, center + label.textSize / 3, label)
        canvas.drawText("−" + tick, 0f, bottom + label.textSize / 3, label)
        path.reset()
        points.forEachIndexed { index, point ->
            if (index == 0) path.moveTo(x(point.seconds), y(point.value))
            else path.lineTo(x(point.seconds), y(point.value))
        }
        canvas.drawPath(path, line)
        val position = x(selected.seconds)
        canvas.drawLine(position, top, position, bottom, grid)
        canvas.drawCircle(position, y(selected.value), Ui.dp(context, 4).toFloat(), marker)

        val baseline = height - Ui.dp(context, 5).toFloat()
        canvas.drawText(if (start == 0) "0" else Stats.duration(start), left, baseline, label)
        val endTime = points.last().seconds
        val end = if (endTime % 60 == 0) (endTime / 60).toString() + " мин" else Stats.duration(endTime)
        canvas.drawText(end, right - label.measureText(end), baseline, label)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> true
            MotionEvent.ACTION_UP -> {
                touchX = event.x
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> true
            else -> super.onTouchEvent(event)
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        val position = touchX ?: (x(selected.seconds) - (right - left) / (points.size - 1))
        touchX = null
        selected = points.minBy { abs(x(it.seconds) - position) }
        inspect(selected)
        invalidate()
        return true
    }

    private fun x(seconds: Int) = left + (seconds - start) * (right - left) / duration

    private fun axisValue(value: Long) = if (value >= 1_000) {
        val whole = value / 1_000
        val fraction = value % 1_000 / 100
        if (fraction == 0L) whole.toString() + "k" else "$whole,${fraction}k"
    } else value.toString()
}
