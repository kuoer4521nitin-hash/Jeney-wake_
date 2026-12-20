package com.jeney.ai

import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArraySet

object MoodController {
    @Volatile
    var currentMood: String = "neutral"
        private set

    private val main = Handler(Looper.getMainLooper())
    private val observers = CopyOnWriteArraySet<(String) -> Unit>()

    private val allowed = setOf(
        "happy", "upset", "shy", "surprised",
        "sad", "thinking", "laughing", "neutral"
    )

    fun setMood(value: String) {
        val mood = value.lowercase().takeIf { it in allowed } ?: "neutral"
        currentMood = mood
        main.post { observers.forEach { it(mood) } }
    }

    fun addObserver(observer: (String) -> Unit) {
        observers.add(observer)
        main.post { observer(currentMood) }
    }

    fun removeObserver(observer: (String) -> Unit) {
        observers.remove(observer)
    }
}
