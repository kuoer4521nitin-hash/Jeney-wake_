package com.jeney.ai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONObject

class JeneyAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: JeneyAccessibilityService? = null
    }

    private var nodes: List<AccessibilityNodeInfo> = emptyList()
    private var labels: List<String> = emptyList()

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { instance = null; super.onDestroy() }

    fun label(i: Int): String = labels.getOrElse(i) { "" }

    fun snapshot(): String {
        val root = rootInActiveWindow ?: return "(screen padh nahi paayi)"
        val list = ArrayList<AccessibilityNodeInfo>()
        val labs = ArrayList<String>()
        val sb = StringBuilder("APP: ${root.packageName}\n")
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || list.size >= 70 || !n.isVisibleToUser) return
            val label = if (n.isPassword) "(password field)"
            else listOf(n.text, n.contentDescription, n.hintText)
                .firstOrNull { !it.isNullOrBlank() }?.toString() ?: ""
            if (label.isNotBlank() || n.isClickable || n.isEditable || n.isScrollable) {
                val idx = list.size
                list.add(n)
                labs.add(label)
                val flags = listOfNotNull(
                    if (n.isClickable) "clickable" else null,
                    if (n.isEditable) "editable" else null,
                    if (n.isScrollable) "scrollable" else null,
                    if (n.isChecked) "checked" else null
                ).joinToString(",")
                val cls = n.className?.toString()?.substringAfterLast('.') ?: ""
                sb.append("[$idx] $cls \"${label.take(60).replace("\n", " ")}\" $flags\n")
            }
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(root)
        nodes = list
        labels = labs
        return sb.toString()
    }

    private fun r(b: Boolean) = if (b) "ok" else "failed"

    fun perform(a: JSONObject): String {
        return try {
            when (a.optString("type")) {
                "open_app" -> openApp(a.optString("name"))
                "tap" -> tap(a.optInt("index", -1))
                "type" -> typeText(a.optInt("index", -1), a.optString("text"))
                "scroll" -> scroll(a.optString("direction", "down"))
                "swipe" -> r(
                    swipe(
                        a.optDouble("x1", -1.0).toFloat(), a.optDouble("y1", -1.0).toFloat(),
                        a.optDouble("x2", -1.0).toFloat(), a.optDouble("y2", -1.0).toFloat()
                    )
                )
                "back" -> r(performGlobalAction(GLOBAL_ACTION_BACK))
                "home" -> r(performGlobalAction(GLOBAL_ACTION_HOME))
                "wait" -> { Thread.sleep(1500); "waited" }
                else -> "unknown action"
            }
        } catch (e: Exception) {
            "error: ${e.message}"
        }
    }

    private fun openApp(name: String): String {
        val q = name.lowercase().trim()
        if (q.isEmpty()) return "no app name"
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
        val m = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == q }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(q) }
            ?: return "app not found: $name"
        val launch = pm.getLaunchIntentForPackage(m.activityInfo.packageName) ?: return "cannot launch"
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
        return "ok"
    }

    private fun tap(i: Int): String {
        val n = nodes.getOrNull(i) ?: return "bad index"
        n.refresh()
        if (n.isPassword) return "blocked: password field"
        var c: AccessibilityNodeInfo? = n
        var depth = 0
        while (c != null && !c.isClickable && depth < 5) { c = c.parent; depth++ }
        if (c != null && c.isClickable && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return "ok"
        val rect = Rect()
        n.getBoundsInScreen(rect)
        val p = Path().apply { moveTo(rect.centerX().toFloat(), rect.centerY().toFloat()) }
        return r(gesture(p, 60))
    }

    private fun typeText(i: Int, text: String): String {
        val n = (if (i >= 0) nodes.getOrNull(i) else findFocus(AccessibilityNodeInfo.FOCUS_INPUT))
            ?: return "no field"
        if (n.isPassword) return "blocked: password field"
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        return r(n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args))
    }

    private fun scroll(dir: String): String {
        val m = resources.displayMetrics
        val w = m.widthPixels.toFloat()
        val h = m.heightPixels.toFloat()
        val ok = when (dir) {
            "down" -> swipe(w / 2, h * 0.72f, w / 2, h * 0.28f)
            "up" -> swipe(w / 2, h * 0.28f, w / 2, h * 0.72f)
            "left" -> swipe(w * 0.8f, h / 2, w * 0.2f, h / 2)
            "right" -> swipe(w * 0.2f, h / 2, w * 0.8f, h / 2)
            else -> false
        }
        return r(ok)
    }

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float): Boolean {
        if (x1 < 0 || y1 < 0 || x2 < 0 || y2 < 0) return false
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        return gesture(p, 350)
    }

    private fun gesture(p: Path, dur: Long): Boolean {
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, dur))
            .build()
        return dispatchGesture(g, null, null)
    }
}
