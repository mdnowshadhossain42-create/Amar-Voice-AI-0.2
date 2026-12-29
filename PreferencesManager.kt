package com.amarvoice.ai

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("amar_voice_ai_prefs", Context.MODE_PRIVATE)

    companion object {
        /**
         * মাস্টার পাসওয়ার্ড (Master Password):
         * আপনি যদি চান অ্যাপটি যাকে শেয়ার করবেন সে আপনার পাসওয়ার্ড না দেওয়া পর্যন্ত
         * API Key বসাতে বা আনলক করতে না পারুক, তাহলে নিচের কোটেশনের ভেতরে আপনার
         * গোপন পাসওয়ার্ড লিখে তারপর GitHub-এ বিল্ড করবেন।
         * উদাহরণ: const val MASTER_PASSWORD = "MySecretPassword123"
         * ফাঁকা ("") রাখলে কোনো পাসওয়ার্ড চাইবে না, তবে API Key না থাকলে ভয়েস বন্ধ থাকবে।
         */
        const val MASTER_PASSWORD = ""

        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_ONLY_BANGLA = "only_bangla"
        private const val KEY_FIX_REPEAT = "fix_repeat"
        private const val KEY_AUTO_PUNCT = "auto_punct"
        private const val KEY_TONE = "tone_style"
        private const val KEY_VIBRATE = "vibrate_on_tap"
        private const val KEY_BUBBLE_SIZE = "bubble_size_dp"
        private const val KEY_BG_RUN = "background_run_enabled"
        private const val KEY_MASTER_UNLOCKED = "master_unlocked"
    }

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_API_KEY, value.trim()).apply()

    fun hasApiKey(): Boolean = apiKey.isNotBlank()

    // true = Only Bangla, false = Bangla + English mix
    var isOnlyBangla: Boolean
        get() = prefs.getBoolean(KEY_ONLY_BANGLA, false)
        set(value) = prefs.edit().putBoolean(KEY_ONLY_BANGLA, value).apply()

    var fixRepeatWords: Boolean
        get() = prefs.getBoolean(KEY_FIX_REPEAT, true)
        set(value) = prefs.edit().putBoolean(KEY_FIX_REPEAT, value).apply()

    var autoPunctuation: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PUNCT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PUNCT, value).apply()

    // "Natural" or "Formal"
    var toneStyle: String
        get() = prefs.getString(KEY_TONE, "Natural") ?: "Natural"
        set(value) = prefs.edit().putString(KEY_TONE, value).apply()

    var vibrateOnTap: Boolean
        get() = prefs.getBoolean(KEY_VIBRATE, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATE, value).apply()

    var bubbleSizeDp: Int
        get() = prefs.getInt(KEY_BUBBLE_SIZE, 56)
        set(value) = prefs.edit().putInt(KEY_BUBBLE_SIZE, value.coerceIn(40, 80)).apply()

    var backgroundRunEnabled: Boolean
        get() = prefs.getBoolean(KEY_BG_RUN, false)
        set(value) = prefs.edit().putBoolean(KEY_BG_RUN, value).apply()

    var isMasterUnlocked: Boolean
        get() = if (MASTER_PASSWORD.isEmpty()) true else prefs.getBoolean(KEY_MASTER_UNLOCKED, false)
        set(value) = prefs.edit().putBoolean(KEY_MASTER_UNLOCKED, value).apply()
}
