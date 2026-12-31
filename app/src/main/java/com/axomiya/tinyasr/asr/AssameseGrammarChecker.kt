package com.axomiya.tinyasr.asr

enum class IssueKind {
    DUPLICATE_WORD,
    ORTHOGRAPHY,
    PUNCTUATION,
    SPELLING,
}

data class GrammarIssue(
    val id: String,
    val kind: IssueKind,
    val start: Int,
    val end: Int,
    val original: String,
    val suggestions: List<String>,
    val noteEn: String,
    val noteAs: String,
)

/**
 * Lightweight, 100% offline rule-based Assamese grammar & spelling checker.
 * Combines high-precision speech-to-text rules with [AssameseSpellChecker].
 */
object AssameseGrammarChecker {
    // Matches Assamese words (U+0980..U+09FF plus ZWJ/ZWNJ inside conjuncts).
    private val ASSAMESE_WORD = Regex("[\\u0980-\\u09FF]+")
    private val DUPLICATE_WORD = Regex("([\\u0980-\\u09FF]{2,})[ \\t]+\\1(?=$|[\\s\\u0964,?!;:])")
    private val BENGALI_RA_WORD = Regex("[\\u0980-\\u09FF]*\\u09B0[\\u0980-\\u09FF]*")
    private val ORPHAN_PERIOD = Regex("([\\u0980-\\u09FF\\u0964])[ \\t]*\\.(?!\\.)(?=$|\\s|[\"'”’)\\]])")

    fun check(text: String, spellChecker: AssameseSpellChecker): List<GrammarIssue> {
        if (text.isBlank()) return emptyList()
        val issues = mutableListOf<GrammarIssue>()
        val coveredRanges = mutableListOf<IntRange>()

        fun overlaps(start: Int, end: Int): Boolean =
            coveredRanges.any { it.first < end && start < it.last + 1 }

        // 1) Repeated consecutive words (e.g., "আৰু আৰু" -> "আৰু").
        DUPLICATE_WORD.findAll(text).forEach { m ->
            val word = m.groupValues[1]
            // Skip intentional Assamese reduplication like "ঘৰে ঘৰে" / "লাহে লাহে"?
            if (word !in INTENTIONAL_REDUPLICATIONS) {
                issues.add(
                    GrammarIssue(
                        id = "dup_${m.range.first}_${m.range.last}",
                        kind = IssueKind.DUPLICATE_WORD,
                        start = m.range.first,
                        end = m.range.last + 1,
                        original = m.value,
                        suggestions = listOf(word),
                        noteEn = "Repeated word",
                        noteAs = "একেটা শব্দ দুবাৰ আহিছে",
                    )
                )
                coveredRanges.add(m.range)
            }
        }

        // 2) Bengali RA (র) inside an Assamese word -> Assamese RA (ৰ).
        BENGALI_RA_WORD.findAll(text).forEach { m ->
            if (overlaps(m.range.first, m.range.last + 1)) return@forEach
            val fixed = m.value.replace('\u09B0', '\u09F0')
            issues.add(
                GrammarIssue(
                    id = "ra_${m.range.first}_${m.range.last}",
                    kind = IssueKind.ORTHOGRAPHY,
                    start = m.range.first,
                    end = m.range.last + 1,
                    original = m.value,
                    suggestions = listOf(fixed),
                    noteEn = "Use Assamese ৰ (U+09F0)",
                    noteAs = "অসমীয়া ৰ ব্যৱহাৰ কৰক",
                )
            )
            coveredRanges.add(m.range)
        }

        // 3) Pause period / orphan period after Assamese word or dari.
        ORPHAN_PERIOD.findAll(text).forEach { m ->
            val start = m.range.first
            val end = m.range.last + 1
            if (overlaps(start, end)) return@forEach
            val lead = m.groupValues[1]
            val fixed = if (lead == "\u0964") "\u0964" else "$lead\u0964"
            issues.add(
                GrammarIssue(
                    id = "dari_${start}_${end}",
                    kind = IssueKind.PUNCTUATION,
                    start = start,
                    end = end,
                    original = m.value,
                    suggestions = listOf(fixed),
                    noteEn = "Use Assamese dari (।)",
                    noteAs = "অসমীয়া দাঁড়ি (।) ব্যৱহাৰ কৰক",
                )
            )
            coveredRanges.add(m.range)
        }

        // 4) Offline dictionary + phonetic-confusable spelling check (only high-confidence hits).
        var spellCount = 0
        for (m in ASSAMESE_WORD.findAll(text)) {
            if (spellCount >= MAX_SPELLING_ISSUES) break
            val start = m.range.first
            val end = m.range.last + 1
            if (overlaps(start, end)) continue
            val word = m.value
            // Skip pure Assamese numerals or single characters.
            if (word.length <= 2 || word.all { it in '\u09E6'..'\u09EF' }) continue
            if (spellChecker.isKnown(word)) continue

            val suggestions = spellChecker.suggest(word, maxSuggestions = 3)
                .filter { it != word }
            if (suggestions.isNotEmpty()) {
                issues.add(
                    GrammarIssue(
                        id = "sp_${start}_${end}",
                        kind = IssueKind.SPELLING,
                        start = start,
                        end = end,
                        original = word,
                        suggestions = suggestions,
                        noteEn = "Possible spelling fix",
                        noteAs = "বানানৰ সম্ভাব্য শুধৰণি",
                    )
                )
                coveredRanges.add(m.range)
                spellCount++
            }
        }

        return issues.sortedBy { it.start }
    }

    /** Replaces one issue's span cleanly if the text still matches `issue.original`. */
    fun applyIssue(text: String, issue: GrammarIssue, replacement: String): String {
        if (issue.start in 0..text.length && issue.end in issue.start..text.length) {
            if (text.substring(issue.start, issue.end) == issue.original) {
                return text.replaceRange(issue.start, issue.end, replacement)
            }
        }
        val idx = text.indexOf(issue.original)
        return if (idx >= 0) text.replaceRange(idx, idx + issue.original.length, replacement) else text
    }

    private const val MAX_SPELLING_ISSUES = 20

    // Common grammatical reduplications in Assamese that are NOT mistakes.
    private val INTENTIONAL_REDUPLICATIONS = setOf(
        "ঘৰে", "দিনে", "লাহে", "কমে", "বাৰে", "খোজ", "ধীৰে", "সৰু", "ডাঙৰ",
        "ভাল", "বেয়া", "মাজে", "সময়ে", "ঠায়ে", "ঘনে", "নিজে", "সবে",
    )
}
