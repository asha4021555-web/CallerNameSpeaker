package com.asha4021555.callername

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private val prefs by lazy { getSharedPreferences("caller_settings", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildScreen()
        val needed = arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CONTACTS)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) requestPermissions(needed.toTypedArray(), 101)
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 28)
            layoutParams = ViewGroup.LayoutParams(-1, -1)
        }
        fun heading(text: String) {
            root.addView(TextView(this).apply {
                this.text = text
                textSize = 19f
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 16, 0, 6)
            })
        }
        fun addSwitch(title: String, key: String, default: Boolean) {
            root.addView(Switch(this).apply {
                text = title
                isChecked = prefs.getBoolean(key, default)
                setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
            })
        }
        fun addSlider(title: String, key: String, default: Int) {
            heading(title)
            val value = TextView(this).apply { textSize = 14f }
            root.addView(value)
            root.addView(SeekBar(this).apply {
                max = 100
                progress = prefs.getInt(key, default)
                value.text = "${progress}%"
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        value.text = "${progress}%"
                        if (fromUser) prefs.edit().putInt(key, progress).apply()
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            })
        }
        heading("إعدادات نطق اسم المتصل")
        addSwitch("النطق حتى لو الهاتف صامت أو اهتزاز", "speak_silent", false)
        addSwitch("خفض الرنة مؤقتًا أثناء النطق", "duck_ring", true)
        addSlider("مستوى صوت الرنة", "ring_volume", 70)
        addSlider("مستوى صوت النطق", "speech_volume", 100)
        addSlider("سرعة النطق", "speech_rate", 50)
        root.addView(Button(this).apply {
            text = "تجربة النطق"
            setOnClickListener {
                if (ttsReady) {
                    val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, prefs.getInt("speech_volume", 100) / 100f) }
                    tts.setSpeechRate(0.5f + prefs.getInt("speech_rate", 50) / 100f)
                    tts.speak("هذا اختبار لصوت نطق اسم المتصل", TextToSpeech.QUEUE_FLUSH, params, "preview")
                }
            }
        })
        root.addView(TextView(this).apply {
            text = "تنطق النسخة دي أسماء جهات الاتصال المحفوظة. الأرقام غير المسجلة تُنطق كرقم. لا يوجد اتصال مباشر بقاعدة بيانات Truecaller."
            textSize = 14f
            setPadding(0, 18, 0, 0)
        })
        setContentView(root)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale("ar"))
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
