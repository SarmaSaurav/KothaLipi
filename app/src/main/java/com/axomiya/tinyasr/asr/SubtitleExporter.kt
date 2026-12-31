package com.axomiya.tinyasr.asr

import java.util.Locale

/**
 * Exports word-timestamped transcripts (from `tinyasr_file_next` or live sessions)
 * to SubRip (`.srt`) or WebVTT (`.vtt`) subtitle formats.
 */
object SubtitleExporter {
    data class Cue(
        val startSec: Double,
        val endSec: Double,
        val text: String,
    )

    fun buildCues(
        words: List<WordToken>,
        maxWordsPerCue: Int = 10,
        maxPauseGapSec: Double = 0.85,
        polisher: (String) -> String = { it },
    ): List<Cue> {
        val cleanWords = words.filter { it.text != "\n" && it.text != "\n\n" && it.text.isNotBlank() }
        if (cleanWords.isEmpty()) return emptyList()

        val cues = mutableListOf<Cue>()
        val bucket = mutableListOf<WordToken>()

        for (w in cleanWords) {
            val prev = bucket.lastOrNull()
            val gap = if (prev != null) w.start - prev.end else 0.0
            val sentenceEnded = prev != null && endsSentence(prev.text)
            if (bucket.isNotEmpty() && (sentenceEnded || gap >= maxPauseGapSec || bucket.size >= maxWordsPerCue)) {
                cues.add(flushCue(bucket, polisher))
                bucket.clear()
            }
            bucket.add(w)
        }
        if (bucket.isNotEmpty()) {
            cues.add(flushCue(bucket, polisher))
        }
        return cues
    }

    fun toSrt(words: List<WordToken>, polisher: (String) -> String = { it }): String {
        val cues = buildCues(words, polisher = polisher)
        if (cues.isEmpty()) return ""
        val sb = StringBuilder()
        cues.forEachIndexed { idx, cue ->
            sb.append(idx + 1).append('\n')
            sb.append(formatTimestamp(cue.startSec, srt = true))
                .append(" --> ")
                .append(formatTimestamp(cue.endSec, srt = true))
                .append('\n')
            sb.append(cue.text).append("\n\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    fun toVtt(words: List<WordToken>, polisher: (String) -> String = { it }): String {
        val cues = buildCues(words, polisher = polisher)
        if (cues.isEmpty()) return "WEBVTT\n"
        val sb = StringBuilder("WEBVTT\n\n")
        cues.forEach { cue ->
            sb.append(formatTimestamp(cue.startSec, srt = false))
                .append(" --> ")
                .append(formatTimestamp(cue.endSec, srt = false))
                .append('\n')
            sb.append(cue.text).append("\n\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    private fun flushCue(bucket: List<WordToken>, polisher: (String) -> String): Cue {
        val start = bucket.first().start.coerceAtLeast(0.0)
        val rawEnd = bucket.last().end
        val end = if (rawEnd > start) rawEnd else start + 0.5
        val text = polisher(TranscriptAssembler.renderWords(bucket)).trim()
        return Cue(start, end, text)
    }

    private fun endsSentence(text: String): Boolean {
        val last = text.trimEnd().lastOrNull() ?: return false
        return last == '।' || last == '.' || last == '?' || last == '!'
    }

    private fun formatTimestamp(seconds: Double, srt: Boolean): String {
        val totalMs = (seconds.coerceAtLeast(0.0) * 1000.0).toLong()
        val hours = totalMs / 3_600_000L
        val mins = (totalMs % 3_600_000L) / 60_000L
        val secs = (totalMs % 60_000L) / 1_000L
        val ms = totalMs % 1_000L
        val sep = if (srt) ',' else '.'
        return String.format(Locale.US, "%02d:%02d:%02d%c%03d", hours, mins, secs, sep, ms)
    }
}
