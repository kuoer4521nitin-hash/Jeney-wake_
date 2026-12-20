package com.jeney.ai

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

class JeneyAvatarView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private var mood = "neutral"

    private val moodObserver: (String) -> Unit = {
        mood = it
        invalidate()
    }

    private val animator = ValueAnimator.ofFloat(0f, 6.28318f).apply {
        duration = 2600
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        MoodController.addObserver(moodObserver)
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        MoodController.removeObserver(moodObserver)
        animator.cancel()
        super.onDetachedFromWindow()
    }

    private fun color(c: Canvas, value: Int, style: Paint.Style = Paint.Style.FILL) {
        paint.color = value
        paint.style = style
        paint.strokeWidth = 3f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val s = minOf(width / 200f, height / 220f)
        if (s <= 0f) return

        val c = canvas
        c.save()
        c.translate((width - 200f * s) / 2f, (height - 220f * s) / 2f)
        c.scale(s, s)
        c.translate(0f, sin(phase) * 3f)

        // Hair behind head
        color(c, Color.rgb(45, 30, 55))
        c.drawOval(42f, 18f, 158f, 145f, paint)

        // Neck and shoulders
        color(c, Color.rgb(245, 190, 180))
        c.drawRoundRect(82f, 125f, 118f, 158f, 12f, 12f, paint)

        color(c, Color.rgb(120, 95, 210))
        c.drawRoundRect(35f, 150f, 165f, 235f, 48f, 48f, paint)

        // Face
        color(c, Color.rgb(255, 220, 200))
        c.drawOval(48f, 25f, 152f, 145f, paint)

        // Front hair
        color(c, Color.rgb(45, 30, 55))
        val hair = Path().apply {
            moveTo(48f, 85f)
            quadTo(35f, 20f, 100f, 18f)
            quadTo(170f, 15f, 152f, 90f)
            quadTo(130f, 55f, 105f, 65f)
            quadTo(75f, 48f, 48f, 85f)
            close()
        }
        c.drawPath(hair, paint)

        val happy = mood == "happy" || mood == "laughing"
        val sad = mood == "sad" || mood == "upset"
        val surprised = mood == "surprised"
        val thinking = mood == "thinking"

        // Eyes
        color(c, Color.rgb(55, 40, 55))
        if (happy || mood == "laughing") {
            c.drawArc(67f, 77f, 91f, 95f, 190f, 160f, false, paint)
            c.drawArc(109f, 77f, 133f, 95f, 190f, 160f, false, paint)
        } else {
            val eyeHeight = if (surprised) 15f else 9f
            c.drawOval(69f, 80f, 89f, 80f + eyeHeight, paint)
            c.drawOval(111f, 80f, 131f, 80f + eyeHeight, paint)

            if (thinking) {
                color(c, Color.WHITE)
                c.drawCircle(82f, 85f, 3f, paint)
                c.drawCircle(124f, 85f, 3f, paint)
            }
        }

        // Eyebrows
        color(c, Color.rgb(65, 40, 50), Paint.Style.STROKE)
        if (sad) {
            c.drawLine(67f, 70f, 89f, 76f, paint)
            c.drawLine(111f, 76f, 133f, 70f, paint)
        } else if (surprised) {
            c.drawLine(68f, 65f, 90f, 63f, paint)
            c.drawLine(110f, 63f, 132f, 65f, paint)
        } else {
            c.drawLine(68f, 72f, 89f, 71f, paint)
            c.drawLine(111f, 71f, 132f, 72f, paint)
        }

        // Blush for shy / happy
        if (mood == "shy" || happy) {
            color(c, Color.rgb(245, 145, 155))
            paint.alpha = 130
            c.drawOval(55f, 105f, 78f, 115f, paint)
            c.drawOval(122f, 105f, 145f, 115f, paint)
            paint.alpha = 255
        }

        // Mouth
        color(c, Color.rgb(145, 55, 75), Paint.Style.STROKE)
        paint.strokeWidth = 3.5f

        when {
            mood == "laughing" -> {
                color(c, Color.rgb(145, 55, 75))
                c.drawOval(85f, 111f, 115f, 133f, paint)
            }
            surprised -> {
                color(c, Color.rgb(145, 55, 75))
                c.drawOval(91f, 108f, 109f, 130f, paint)
            }
            sad || mood == "upset" -> {
                c.drawArc(83f, 119f, 117f, 141f, 200f, 140f, false, paint)
            }
            happy -> {
                c.drawArc(80f, 105f, 120f, 135f, 10f, 160f, false, paint)
            }
            else -> {
                val path = Path()
                if (thinking) {
                    path.moveTo(91f, 120f)
                    path.quadTo(101f, 115f, 110f, 120f)
                } else if (mood == "shy") {
                    path.moveTo(91f, 119f)
                    path.quadTo(100f, 124f, 109f, 119f)
                } else {
                    path.moveTo(91f, 119f)
                    path.lineTo(109f, 119f)
                }
                c.drawPath(path, paint)
            }
        }

        c.restore()
    }
}
