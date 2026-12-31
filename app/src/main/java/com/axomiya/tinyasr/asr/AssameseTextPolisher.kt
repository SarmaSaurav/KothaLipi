package com.axomiya.tinyasr.asr

enum class NumeralStyle {
    KEEP,
    ASSAMESE,
    ASCII,
}

data class PolishOptions(
    val normalizeRa: Boolean = true,
    val useDari: Boolean = true,
    val fixPunctuationSpacing: Boolean = true,
    val numeralStyle: NumeralStyle = NumeralStyle.KEEP,
)

/**
 * Lightweight, deterministic Assamese orthography & punctuation polisher.
 *
 * - Converts Bengali RA (`র`, U+09B0) to Assamese RA (`ৰ`, U+09F0).
 * - Converts sentence-ending periods (`.`) and single pipes (`|`) after Assamese words
 *   into the Assamese dari/danda (`।`, U+0964), preserving ellipses (`...`), decimals
 *   (`৩.৫`, `3.14`), and Latin filenames/URLs.
 * - Cleans spacing around danda (`।`, U+0964) and standard punctuation marks.
 * - Optionally converts digits between ASCII (`0-9`) and Assamese (`০-৯`).
 */
object AssameseTextPolisher {
    private const val BENGALI_RA = '\u09B0'
    private const val ASSAMESE_RA = '\u09F0'
    private const val DANDA = '\u0964'
    private const val ASSAMESE_ZERO = '\u09E6'
    private const val ASSAMESE_NINE = '\u09EF'

    // Match single `.` or `|` after an Assamese/Bengali character when ending a sentence/clause.
    // Preserves ellipses (`...`), decimals (`৩.৫`), and ASCII words/filenames (`file.ogg`).
    private val PERIOD_AFTER_ASSAMESE = Regex("([\\u0980-\\u09FF])[ \\t]*\\.(?!\\.)(?=$|\\s|[\"'”’)\\]])")
    private val PIPE_AFTER_ASSAMESE = Regex("([\\u0980-\\u09FF])[ \\t]*\\|(?!\\|)(?=$|\\s|[\"'”’)\\]])")
    // TinyASR occasionally emits an orphan `.` after an existing `।` (e.g. "কৰিলোঁ। . আশা").
    private val REDUNDANT_AFTER_DARI = Regex("\\u0964(?:[ \\t]*(?:\\.(?!\\.)|\\|(?!\\|)|\\u0964))+(?=$|\\s|[\"'”’)\\]])")

    private val SPACE_BEFORE_PUNCT = Regex("[ \\t]+([\\u0964,?!:;])")
    private val MISSING_SPACE_AFTER_PUNCT = Regex("([\\u0964,?!;])([^\\s\\u0964,?!:;\"')\\]])")
    private val MULTI_SPACES = Regex("[ \\t]{2,}")

    fun polish(input: String, options: PolishOptions = PolishOptions()): String {
        if (input.isEmpty()) return input
        var text = input

        if (options.normalizeRa) {
            text = text.replace(BENGALI_RA, ASSAMESE_RA)
        }

        if (options.useDari) {
            text = PERIOD_AFTER_ASSAMESE.replace(text, "$1$DANDA")
            text = PIPE_AFTER_ASSAMESE.replace(text, "$1$DANDA")
            text = REDUNDANT_AFTER_DARI.replace(text, "$DANDA")
        }

        if (options.fixPunctuationSpacing) {
            text = SPACE_BEFORE_PUNCT.replace(text, "$1")
            text = MISSING_SPACE_AFTER_PUNCT.replace(text, "$1 $2")
            // Collapse accidental repeated spaces on each line without collapsing paragraph newlines.
            text = text.lines().joinToString("\n") { line ->
                MULTI_SPACES.replace(line, " ").trimEnd()
            }
        }

        text = when (options.numeralStyle) {
            NumeralStyle.KEEP -> text
            NumeralStyle.ASSAMESE -> convertDigitsToAssamese(text)
            NumeralStyle.ASCII -> convertDigitsToAscii(text)
        }

        return text
    }

    private fun convertDigitsToAssamese(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append((ASSAMESE_ZERO.code + (ch - '0')).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun convertDigitsToAscii(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in ASSAMESE_ZERO..ASSAMESE_NINE) {
                sb.append(('0'.code + (ch - ASSAMESE_ZERO)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun hasBengaliRa(text: String): Boolean = text.indexOf(BENGALI_RA) >= 0

    fun normalizeDanda(text: String): String = text.replace('|', DANDA)
}
