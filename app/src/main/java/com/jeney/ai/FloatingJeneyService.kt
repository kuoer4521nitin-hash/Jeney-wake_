package com.jeney.ai

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class FloatingJeneyService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val avatar = JeneyAvatarView(this)
        val label = TextView(this).apply {
            text = "JENEY"; textSize = 10f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(8, 8, 8, 5)
            background = GradientDrawable().apply {
                setColor(Color.argb(225, 24, 27, 61)); cornerRadius = 24f
                setStroke(2, Color.rgb(104, 173, 255))
            }
            addView(avatar, LinearLayout.LayoutParams(128, 132)); addView(label)
        }
        box.setOnClickListener { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(150, 175, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 18; y = 180 }
        box.setOnTouchListener(object : android.view.View.OnTouchListener {
            private var sx = 0f; private var sy = 0f; private var ox = 0; private var oy = 0; private var moved = false
            override fun onTouch(v: android.view.View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=lp.x; oy=lp.y; moved=false; return true }
                    MotionEvent.ACTION_MOVE -> { val dx=(e.rawX-sx).toInt(); val dy=(e.rawY-sy).toInt(); if (kotlin.math.abs(dx)+kotlin.math.abs(dy)>8) moved=true; lp.x=(ox-dx).coerceAtLeast(0); lp.y=(oy+dy).coerceAtLeast(0); wm.updateViewLayout(box,lp); return true }
                    MotionEvent.ACTION_UP -> { if (!moved) startActivity(Intent(this@FloatingJeneyService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true }
                }
                return false
            }
        })
        bubble = box; params = lp
        try { wm.addView(box, lp) } catch (_: Exception) { stopSelf() }
    }
    override fun onDestroy() { bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }; bubble=null; super.onDestroy() }
}
