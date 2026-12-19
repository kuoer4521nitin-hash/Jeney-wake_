package com.jeney.ai

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.sin

/** Lightweight animated holographic avatar drawn locally; no network image required. */
class JeneyAvatarView(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    init {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2600; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener { phase = it.animatedValue as Float; invalidate() }; start()
        }
        contentDescription = "Animated JENEY holographic female avatar"
    }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val cx = width / 2f; val cy = height * .48f
        val scale = resources.displayMetrics.density
        val bob = sin(phase * Math.PI * 2).toFloat() * 4f * scale
        val r = width.coerceAtMost(height).toFloat() * .39f
        p.shader = RadialGradient(cx, cy + bob, r * 1.5f,
            intArrayOf(Color.argb(95, 83, 75, 255), Color.argb(0, 40, 180, 255)), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy + bob, r * 1.5f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * scale; p.color = Color.rgb(103, 207, 255)
        c.drawCircle(cx, cy + bob, r * (1.08f + phase * .025f), p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(83, 73, 171); c.drawOval(cx-r*.67f, cy-r*.72f+bob, cx+r*.67f, cy+r*.95f+bob, p)
        p.color = Color.rgb(246, 198, 190); c.drawOval(cx-r*.48f, cy-r*.52f+bob, cx+r*.48f, cy+r*.64f+bob, p)
        // Hair cap and side locks
        p.color = Color.rgb(40, 30, 74)
        c.drawOval(cx-r*.52f, cy-r*.68f+bob, cx+r*.52f, cy+r*.10f+bob, p)
        c.drawRoundRect(cx-r*.52f, cy-r*.22f+bob, cx-r*.35f, cy+r*.55f+bob, r*.12f, r*.12f, p)
        c.drawRoundRect(cx+r*.35f, cy-r*.22f+bob, cx+r*.52f, cy+r*.55f+bob, r*.12f, r*.12f, p)
        // Face details
        p.color = Color.rgb(47, 40, 75)
        c.drawCircle(cx-r*.19f, cy+r*.03f+bob, 2.8f*scale, p)
        c.drawCircle(cx+r*.19f, cy+r*.03f+bob, 2.8f*scale, p)
        p.color = Color.rgb(210, 103, 139); p.strokeWidth = 2f*scale; p.style = Paint.Style.STROKE
        c.drawArc(cx-r*.13f, cy+r*.12f+bob, cx+r*.13f, cy+r*.35f+bob, 15f, 150f, false, p)
        p.style = Paint.Style.FILL
        // shoulders / outfit
        p.color = Color.rgb(80, 113, 218)
        c.drawRoundRect(cx-r*.72f, cy+r*.68f+bob, cx+r*.72f, cy+r*1.25f+bob, r*.35f, r*.35f, p)
        p.color = Color.rgb(130, 225, 255)
        c.drawCircle(cx, cy+r*.82f+bob, 4f*scale, p)
    }
}
