package com.jeney.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread
import org.vosk.android.RecognitionListener as VoskListener

class WakeService : Service() {
    companion object {
        var onStatus: ((String) -> Unit)? = null
        private const val CH = "jeney"
        private const val BASE = "http://127.0.0.1:8765"
        private const val SPEECH_LANG = "hi-IN"
        private const val WAKE = "hey jenny"
    }

    private val main = Handler(Looper.getMainLooper())
    private var model: Model? = null
    private var speech: SpeechService? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var busy = false
    private var running = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH, "JENEY", NotificationManager.IMPORTANCE_LOW))
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
                ttsReady = true
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = notification("Starting...")
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, n)
        if (!running) { running = true; loadModelAndStart() }
        return START_NOT_STICKY
    }

    private fun notification(text: String): Notification =
        Notification.Builder(this, CH)
            .setContentTitle("JENEY AI")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()

    fun status(s: String) {
        getSystemService(NotificationManager::class.java).notify(1, notification(s))
        onStatus?.invoke(s)
    }

    private fun copyAssets(src: String, dst: File) {
        val list = assets.list(src) ?: return
        if (list.isEmpty()) {
            dst.parentFile?.mkdirs()
            assets.open(src).use { i -> dst.outputStream().use { o -> i.copyTo(o) } }
        } else {
            dst.mkdirs()
            for (n in list) copyAssets("$src/$n", File(dst, n))
        }
    }

    private fun loadModelAndStart() {
        status("Model load ho raha hai (pehli baar thoda time lagega)...")
        thread {
            try {
                val dir = File(filesDir, "model")
                val done = File(dir, ".done")
                if (!done.exists()) {
                    dir.deleteRecursively()
                    copyAssets("model", dir)
                    done.writeText("ok")
                }
                model = Model(dir.absolutePath)
                main.post { startVosk() }
            } catch (e: Exception) {
                status("Model error: ${e.message}")
            }
        }
    }

    private fun startVosk() {
        try {
            val m = model ?: return
            val rec = Recognizer(m, 16000.0f, "[\"$WAKE\", \"[unk]\"]")
            val s = SpeechService(rec, 16000.0f)
            speech = s
            s.startListening(object : VoskListener {
                override fun onPartialResult(h: String?) { check(h) }
                override fun onResult(h: String?) { check(h) }
                override fun onFinalResult(h: String?) {}
                override fun onError(e: Exception?) { status("Vosk error: ${e?.message}") }
                override fun onTimeout() {}
            })
            status("Listening for 'Hey Jenny'")
        } catch (e: Exception) {
            status("Wake error: ${e.message}")
        }
    }

    private fun stopVosk() {
        try { speech?.stop(); speech?.shutdown() } catch (_: Exception) {}
        speech = null
    }

    private fun check(h: String?) {
        if (h != null && h.contains(WAKE)) main.post { onWake() }
    }

    private fun onWake() {
        if (busy) return
        busy = true
        stopVosk()
        main.postDelayed({ listen() }, 400)
    }

    private fun listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status("Speech recognition available nahi")
            resume()
            return
        }
        status("Boliye, sun rahi hoon...")
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onError(e: Int) { cleanup(); resume() }
            override fun onResults(res: Bundle?) {
                val t = res?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                cleanup()
                if (t.isNullOrBlank()) resume() else ask(t)
            }
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, SPEECH_LANG)
        })
    }

    private fun cleanup() {
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
    }

    fun post(path: String, json: String, readMs: Int): String? {
        val token = getSharedPreferences("jeney", MODE_PRIVATE).getString("token", "") ?: ""
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 5000
            c.readTimeout = readMs
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("X-Jeney-Token", token)
            c.outputStream.use { it.write(json.toByteArray()) }
            if (c.responseCode != 200) return null
            return c.inputStream.bufferedReader().readText()
        } finally {
            c.disconnect()
        }
    }

    private fun ask(text: String) {
        status("Soch rahi hoon...")
        thread {
            var reply: String? = null
            try {
                val raw = post("/chat", JSONObject().put("text", text).toString(), 90000)
                if (raw != null) {
                    val j = JSONObject(raw)
                    val task = j.optString("task", "")
                    if (task.isNotBlank() && task != "null") {
                        Agent.run(this, task)
                        return@thread
                    }
                    reply = j.getString("reply")
                    MoodController.setMood(j.optString("mood", "neutral"))
                }
            } catch (_: Exception) {}
            if (reply == null) {
                speakLocal("Backend se connect nahi ho pa raha. Termux me jeney chalu karo.")
                return@thread
            }
            status("Bol rahi hoon...")
            var ok = false
            try {
                ok = post("/speak", JSONObject().put("text", reply).toString(), 180000) != null
            } catch (_: Exception) {}
            if (ok) main.post { resume() } else speakLocal(reply)
        }
    }

    private fun speakLocal(text: String) {
        main.post {
            if (!ttsReady) { resume(); return@post }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { main.post { resume() } }
                override fun onError(id: String?) { main.post { resume() } }
            })
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jeney")
        }
    }

    fun endTask(say: String) { speakLocal(say) }

    private fun isYes(t: String?): Boolean {
        val s = (t ?: "").lowercase()
        val words = s.split(Regex("\\s+"))
        val neg = setOf("nahi", "nahin", "no", "mat", "ruk", "stop", "na", "नहीं", "मत", "रुक")
        if (words.any { it in neg }) return false
        val pos = setOf("haan", "han", "ha", "yes", "yeah", "ok", "okay", "karo", "kardo",
            "theek", "bilkul", "sure", "हाँ", "हां", "करो", "ठीक")
        return words.any { it in pos } || s.contains("kar do") || s.contains("कर दो")
    }

    fun confirm(prompt: String): Boolean {
        val latch = java.util.concurrent.CountDownLatch(1)
        var answer = false
        main.post {
            fun listenNow() {
                if (!SpeechRecognizer.isRecognitionAvailable(this)) { latch.countDown(); return }
                status("Haan ya nahi bolo...")
                val r = SpeechRecognizer.createSpeechRecognizer(this)
                r.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(p: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(v: Float) {}
                    override fun onBufferReceived(b: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(p: Bundle?) {}
                    override fun onEvent(t: Int, p: Bundle?) {}
                    override fun onError(e: Int) {
                        try { r.destroy() } catch (_: Exception) {}
                        latch.countDown()
                    }
                    override fun onResults(res: Bundle?) {
                        answer = isYes(res?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
                        try { r.destroy() } catch (_: Exception) {}
                        latch.countDown()
                    }
                })
                r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, SPEECH_LANG)
                })
            }
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { main.post { listenNow() } }
                    override fun onError(id: String?) { main.post { listenNow() } }
                })
                tts?.speak(prompt, TextToSpeech.QUEUE_FLUSH, null, "confirm")
            } else {
                listenNow()
            }
        }
        latch.await(45, java.util.concurrent.TimeUnit.SECONDS)
        return answer
    }

    private fun resume() {
        busy = false
        startVosk()
    }

    override fun onDestroy() {
        stopVosk()
        try { model?.close() } catch (_: Exception) {}
        cleanup()
        tts?.shutdown()
        running = false
        onStatus?.invoke("Stopped")
        super.onDestroy()
    }
}
