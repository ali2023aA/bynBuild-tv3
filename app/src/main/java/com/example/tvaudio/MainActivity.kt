package com.example.tvaudio

import android.app.Activity
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.*
import android.graphics.Color
import android.text.InputType
import java.io.IOException

class MainActivity : Activity() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var pendingStart: Runnable? = null
    private lateinit var urlInput: EditText
    private lateinit var status: TextView
    private lateinit var delayLabel: TextView
    private var delaySeconds = 0
    private val bg = Color.rgb(7, 27, 76)
    private val panel = Color.rgb(13, 49, 112)
    private val cyan = Color.rgb(46, 211, 224)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.keepScreenOn = true
        buildUi()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 16, 22, 18)
            setBackgroundColor(bg)
            gravity = Gravity.TOP
        }
        val heading = TextView(this).apply {
            text = "TV AUDIO"
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 18)
        }
        page.addView(heading)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 16, 18, 16)
            setBackgroundColor(panel)
        }
        urlInput = EditText(this).apply {
            hint = "أدخل رابط بث صوتي مباشر HTTPS أو HTTP"
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            singleLine = true
            setSelectAllOnFocus(false)
        }
        card.addView(urlInput, LinearLayout.LayoutParams(-1, 54))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        buttons.addView(makeButton("تشغيل") { startStream() }, weighted())
        buttons.addView(makeButton("إيقاف مؤقت") { pauseStream() }, weighted())
        buttons.addView(makeButton("إيقاف") { stopStream() }, weighted())
        card.addView(buttons)

        delayLabel = TextView(this).apply {
            text = "تأخير بدء التشغيل: 0 ثانية"
            textSize = 17f
            setTextColor(cyan)
            setPadding(4, 18, 4, 4)
        }
        card.addView(delayLabel)
        val seek = SeekBar(this).apply {
            max = 30
            progress = 0
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, value: Int, fromUser: Boolean) {
                    delaySeconds = value
                    delayLabel.text = "تأخير بدء التشغيل: $value ثانية"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        card.addView(seek)
        status = TextView(this).apply {
            text = "الحالة: جاهز"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(4, 16, 4, 4)
        }
        card.addView(status)
        page.addView(card, LinearLayout.LayoutParams(-1, -2))

        val note = TextView(this).apply {
            text = "نسخة أولية مستقلة — لا تحتاج كود تفعيل أو حساباً. أدخل رابط بث صوتي مباشر ثم اضغط تشغيل."
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(4, 18, 4, 4)
        }
        page.addView(note)
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun weighted() = LinearLayout.LayoutParams(0, 52, 1f).apply {
        setMargins(4, 12, 4, 4)
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isFocusable = true
            isFocusableInTouchMode = true
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(24, 83, 155))
            setOnClickListener { action() }
        }

    private fun startStream() {
        val url = urlInput.text.toString().trim()
        if (url.isEmpty() || !(url.startsWith("https://") || url.startsWith("http://"))) {
            status.text = "الحالة: أدخل رابط HTTP أو HTTPS صحيحاً"
            return
        }
        cancelPending()
        releasePlayer()
        status.text = if (delaySeconds > 0) "الحالة: بدء التشغيل بعد $delaySeconds ثانية..." else "الحالة: جارٍ الاتصال..."
        val task = Runnable { preparePlayer(url) }
        pendingStart = task
        handler.postDelayed(task, delaySeconds * 1000L)
    }

    private fun preparePlayer(url: String) {
        try {
            val mp = MediaPlayer()
            player = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setOnPreparedListener {
                it.start()
                status.text = "الحالة: يعمل"
            }
            mp.setOnErrorListener { _, what, extra ->
                status.text = "تعذر تشغيل البث (خطأ $what/$extra). تحقق من الرابط والصيغة."
                releasePlayer()
                true
            }
            mp.setOnCompletionListener { status.text = "الحالة: انتهى البث" }
            mp.setDataSource(url)
            mp.prepareAsync()
        } catch (e: IOException) {
            status.text = "تعذر فتح الرابط: ${e.localizedMessage ?: "خطأ اتصال"}"
            releasePlayer()
        } catch (e: Exception) {
            status.text = "خطأ أثناء التشغيل"
            releasePlayer()
        }
    }

    private fun pauseStream() {
        val mp = player
        if (mp?.isPlaying == true) {
            mp.pause()
            status.text = "الحالة: متوقف مؤقتاً"
        } else {
            status.text = "الحالة: لا يوجد بث يعمل"
        }
    }

    private fun stopStream() {
        cancelPending()
        releasePlayer()
        status.text = "الحالة: متوقف"
    }

    private fun cancelPending() {
        pendingStart?.let { handler.removeCallbacks(it) }
        pendingStart = null
    }

    private fun releasePlayer() {
        try { player?.setOnPreparedListener(null); player?.setOnErrorListener(null); player?.release() } catch (_: Exception) {}
        player = null
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Standard Android focus navigation supports common TV remotes.
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        cancelPending()
        releasePlayer()
        super.onDestroy()
    }
}
