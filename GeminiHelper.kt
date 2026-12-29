package com.amarvoice.ai

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object GeminiHelper {

    /**
     * Gemini API ব্যবহার করে কাঁচা ভয়েস টেক্সট সংশোধন করে সুন্দর লাইনে রূপান্তর করে।
     * API Key না থাকলে null রিটার্ন করবে।
     */
    fun cleanText(
        rawText: String,
        apiKey: String,
        onlyBangla: Boolean,
        fixRepeatWords: Boolean,
        autoPunctuation: Boolean,
        toneStyle: String
    ): String? {
        if (apiKey.isBlank() || rawText.isBlank()) return null

        val langRule = if (onlyBangla) {
            "Convert EVERYTHING (including any English words) into clean, natural Bengali script (বাংলা). Do NOT leave English words."
        } else {
            "Keep Bengali words in Bengali script and keep English words in English script (mixed Bangla + English style). Example: 'আমার আজকে problem হয়েছে'."
        }

        val repeatRule = if (fixRepeatWords) {
            "Remove accidental repeated words, stutters, filler words, and self-corrections (e.g. 'আমি আমি কালকে যাব' -> 'আমি কালকে যাব')."
        } else {
            "Preserve the user's exact wording while fixing obvious transcription errors."
        }

        val punctRule = if (autoPunctuation) {
            "Add accurate punctuation marks (দাঁড়ি '।', কমা ',', প্রশ্নবোধক '?')."
        } else {
            "Keep punctuation minimal."
        }

        val toneRule = if (toneStyle.equals("Formal", ignoreCase = true)) {
            "Use a polite, formal tone."
        } else {
            "Use a natural, conversational tone."
        }

        val prompt = buildString {
            appendLine("You are a voice-to-text cleanup assistant for a mobile keyboard/overlay.")
            appendLine("Clean and polish the following raw speech transcript.")
            appendLine("Rules:")
            appendLine("1. $langRule")
            appendLine("2. $repeatRule")
            appendLine("3. $punctRule")
            appendLine("4. $toneRule")
            appendLine("5. Return ONLY the final cleaned sentence with NO explanations, NO quotes, and NO extra text.")
            appendLine()
            appendLine("Raw speech: $rawText")
        }

        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey"

        var conn: HttpURLConnection? = null
        return try {
            val url = URL(endpoint)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
            }

            val body = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", prompt)
                    ))
                ))
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
                writer.flush()
            }

            if (conn.responseCode in 200..299) {
                val responseText = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8))
                    .use { it.readText() }
                val json = JSONObject(responseText)
                val text = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                if (!text.isNullOrBlank()) text else rawText
            } else {
                rawText
            }
        } catch (_: Exception) {
            rawText
        } finally {
            conn?.disconnect()
        }
    }
}
