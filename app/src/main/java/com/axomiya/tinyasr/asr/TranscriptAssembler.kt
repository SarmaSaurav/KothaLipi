package com.axomiya.tinyasr.asr

import org.json.JSONArray
import org.json.JSONObject

data class WordToken(
    val text: String,
    val start: Double,
    val end: Double,
    val join: Boolean,
)

/**
 * Applies TinyASR JSON event arrays (`commit`, `replace`, `partial`, `eou`) to a
 * single recording session, keeping any pre-existing user-edited `baseText` untouched.
 */
class TranscriptAssembler(private val baseText: String = "") {
    private val committed = mutableListOf<WordToken>()
    private var partialOpen: List<WordToken> = emptyList()
    private var partialTail: List<WordToken> = emptyList()

    fun applyEventsJson(json: String) {
        if (json.isBlank() || json == "[]") return
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            when (obj.optString("type")) {
                "commit" -> {
                    val ws = parseWords(obj.optJSONArray("words"))
                    committed.addAll(ws)
                }
                "replace" -> {
                    val ws = parseWords(obj.optJSONArray("words"))
                    committed.clear()
                    committed.addAll(ws)
                    partialOpen = emptyList()
                    partialTail = emptyList()
                }
                "partial" -> {
                    partialOpen = parseWords(obj.optJSONArray("open"))
                    partialTail = parseWords(obj.optJSONArray("tail"))
                }
                "eou" -> Unit
            }
        }
    }

    fun clearPartial() {
        partialOpen = emptyList()
        partialTail = emptyList()
    }

    fun finalizedText(): String {
        val sessionText = renderWords(committed)
        return joinBaseAndSession(baseText, sessionText)
    }

    fun partialText(): String {
        val combined = ArrayList<WordToken>(partialOpen.size + partialTail.size)
        combined.addAll(partialOpen)
        combined.addAll(partialTail)
        return renderWords(combined)
    }

    fun needsSpaceBeforePartial(): Boolean {
        val fin = finalizedText()
        if (fin.isEmpty()) return false
        val last = fin.last()
        if (last.isWhitespace()) return false
        val firstPartial = partialOpen.firstOrNull() ?: partialTail.firstOrNull() ?: return false
        if (firstPartial.join || firstPartial.text.startsWith("\n")) return false
        return true
    }

    private fun parseWords(arr: JSONArray?): List<WordToken> {
        if (arr == null || arr.length() == 0) return emptyList()
        val out = ArrayList<WordToken>(arr.length())
        for (i in 0 until arr.length()) {
            val w: JSONObject = arr.optJSONObject(i) ?: continue
            val text = w.optString("text")
            if (text.isEmpty()) continue
            out.add(
                WordToken(
                    text = text,
                    start = w.optDouble("start", 0.0),
                    end = w.optDouble("end", 0.0),
                    join = w.optBoolean("join", false),
                )
            )
        }
        return out
    }

    companion object {
        fun renderWords(words: List<WordToken>): String {
            if (words.isEmpty()) return ""
            val sb = StringBuilder()
            for (w in words) {
                val t = w.text
                if (t == "\n" || t == "\n\n") {
                    // Trim trailing horizontal spaces before a paragraph/line break.
                    while (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
                        sb.deleteCharAt(sb.length - 1)
                    }
                    sb.append(t)
                    continue
                }
                if (sb.isNotEmpty() && !w.join) {
                    val last = sb[sb.length - 1]
                    if (!last.isWhitespace() && !t.startsWith("\n")) {
                        sb.append(' ')
                    }
                }
                sb.append(t)
            }
            return sb.toString()
        }

        fun joinBaseAndSession(base: String, session: String): String {
            if (base.isEmpty()) return session
            if (session.isEmpty()) return base
            val baseEnd = base.last()
            val sessionStart = session.first()
            return if (baseEnd.isWhitespace() || sessionStart.isWhitespace()) {
                base + session
            } else {
                "$base $session"
            }
        }
    }
}
