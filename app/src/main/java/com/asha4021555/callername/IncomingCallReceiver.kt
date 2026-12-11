package com.asha4021555.callername

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.speech.tts.TextToSpeech
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.Locale

class IncomingCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val prefs = context.getSharedPreferences("caller_settings", Context.MODE_PRIVATE)
        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            prefs.edit().remove("last_spoken_number").apply()
            return
        }
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()
        if (number.isBlank() || prefs.getString("last_spoken_number", null) == number) return
        prefs.edit().putString("last_spoken_number", number).apply()

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        if (audio.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL && !prefs.getBoolean("speak_silent", false)) return
        val spokenName = findName(context, number) ?: number
        val pending = goAsync()
        var speaker: TextToSpeech? = null
        val handler = Handler(Looper.getMainLooper())
        val timeout = Runnable {
            try { speaker?.shutdown() } catch (_: Exception) {}
            try { pending.finish() } catch (_: Exception) {}
        }
        speaker = TextToSpeech(context.applicationContext) { status ->
            val tts = speaker
            if (status != TextToSpeech.SUCCESS || tts == null) {
                handler.post(timeout)
                return@TextToSpeech
            }
            try {
                val lang = tts.setLanguage(Locale("ar"))
                if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.getDefault())
                tts.setSpeechRate(0.5f + prefs.getInt("speech_rate", 50) / 100f)
                tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { handler.post(timeout) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { handler.post(timeout) }
                })
                val args = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, prefs.getInt("speech_volume", 100) / 100f) }
                tts.speak(spokenName, TextToSpeech.QUEUE_FLUSH, args, "caller_name")
                handler.postDelayed(timeout, 12000)
            } catch (_: Exception) { handler.post(timeout) }
        }
    }

    private fun findName(context: Context, number: String): String? = try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (_: Exception) { null }
}
