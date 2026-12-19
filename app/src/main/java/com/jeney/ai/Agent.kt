package com.jeney.ai

import org.json.JSONArray
import org.json.JSONObject

object Agent {
    @Volatile var cancel = false

    private val RISKY = listOf(
        "send", "bhej", "pay", "transfer", "buy", "order", "purchase", "delete", "remove",
        "uninstall", "password", "otp", "pin", "post", "call", "dial", "logout", "log out",
        "sign out", "factory", "reset", "confirm", "submit", "place order", "भेज", "हटा", "खरीद"
    )

    private fun isRisky(s: String): Boolean {
        val t = s.lowercase()
        return t.isNotBlank() && RISKY.any { t.contains(it) }
    }

    fun run(svc: WakeService, goal: String) {
        cancel = false
        val a11y = JeneyAccessibilityService.instance
        if (a11y == null) {
            svc.endTask("Accessibility ON nahi hai. Settings me Accessibility me JENEY AI ko ON karo.")
            return
        }
        val history = ArrayList<String>()
        var last = ""
        for (step in 1..12) {
            if (cancel) { svc.endTask("Theek hai, kaam rok diya."); return }
            val screen = a11y.snapshot()
            if (history.isNotEmpty()) {
                val note = if (screen == last) "screen did NOT change" else "screen changed"
                history[history.size - 1] = history.last() + " => " + note
            }
            last = screen
            svc.status("Kaam: $goal (step $step)")
            val d: JSONObject = try {
                val body = JSONObject().put("goal", goal).put("screen", screen)
                    .put("history", JSONArray(history)).put("step", step)
                val raw = svc.post("/agent/step", body.toString(), 90000)
                if (raw == null) { svc.endTask("Backend se jawab nahi mila."); return }
                JSONObject(raw)
            } catch (e: Exception) {
                svc.endTask("Kuch gadbad ho gayi, kaam ruk gaya.")
                return
            }
            if (d.optBoolean("done", false)) {
                val say = d.optString("say", "")
                svc.endTask(if (say.isBlank() || say == "null") "Ho gaya." else say)
                return
            }
            val action = d.optJSONObject("action")
            if (action == null) { svc.endTask("Samajh nahi paayi, ruk rahi hoon."); return }
            val type = action.optString("type")
            val tapLabel = if (type == "tap") a11y.label(action.optInt("index", -1)) else ""
            if (d.optBoolean("sensitive", false) || isRisky(tapLabel)) {
                val what = if (type == "type") action.optString("text") else tapLabel
                if (!svc.confirm("Kya main ye kar doon? $type $what")) {
                    svc.endTask("Theek hai, nahi kiya.")
                    return
                }
            }
            val res = a11y.perform(action)
            history.add("step $step: $action -> $res")
            Thread.sleep(1500)
        }
        svc.endTask("12 step me kaam poora nahi hua, ruk gayi.")
    }
}
