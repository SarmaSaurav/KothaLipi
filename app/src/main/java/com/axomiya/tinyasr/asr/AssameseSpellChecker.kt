package com.axomiya.tinyasr.asr

import android.content.Context
import kotlin.math.abs

/**
 * Lightweight, 100% offline Assamese spell checker powered by the 18,347-word
 * `chaipau/Assamese-Spellchecker` wordlist (`assets/dict/as_IN.dic`, ~85 KB compressed).
 *
 * Uses Assamese-aware Unicode normalization, common agglutinative suffix stripping
 * (to avoid false positives on valid inflected nouns/verbs), a phonetic-confusable
 * index (`স/শ/ষ`, `ণ/ন`, `ি/ী`, `ু/ূ`, `ব/ৱ`, `য/য়`), and weighted edit distance.
 */
class AssameseSpellChecker(private val context: Context) {
    @Volatile
    private var loaded = false
    private val loadLock = Any()

    private lateinit var exactWords: HashSet<String>
    private lateinit var phoneticIndex: HashMap<String, MutableList<String>>
    private lateinit var byLength: HashMap<Int, MutableList<String>>

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(loadLock) {
            if (loaded) return
            val words = HashSet<String>(24_000)
            val phon = HashMap<String, MutableList<String>>(16_000)
            val lens = HashMap<Int, MutableList<String>>(32)

            context.assets.open(DICT_ASSET_PATH).bufferedReader(Charsets.UTF_8).use { reader ->
                var firstLine = true
                reader.forEachLine { raw ->
                    val line = raw.trim()
                    if (firstLine) {
                        firstLine = false
                        if (line.all { it.isDigit() }) return@forEachLine
                    }
                    if (line.isEmpty()) return@forEachLine
                    val word = normalizeForLookup(line.substringBefore('/'))
                    if (word.isEmpty()) return@forEachLine
                    if (words.add(word)) {
                        val key = phoneticKey(word)
                        phon.getOrPut(key) { mutableListOf() }.add(word)
                        lens.getOrPut(word.length) { mutableListOf() }.add(word)
                    }
                }
            }

            exactWords = words
            phoneticIndex = phon
            byLength = lens
            loaded = true
        }
    }

    /** Returns `true` if the word (or its root after stripping common Assamese suffixes) is known. */
    fun isKnown(rawWord: String): Boolean {
        ensureLoaded()
        val word = normalizeForLookup(rawWord)
        if (word.length <= 1) return true
        if (exactWords.contains(word)) return true

        // Strip one or two common Assamese case/plural/classifier suffixes.
        for (suffix in COMMON_SUFFIXES) {
            if (word.length > suffix.length + 1 && word.endsWith(suffix)) {
                val stem = word.dropLast(suffix.length)
                if (exactWords.contains(stem)) return true
                // Handle common classifier + case stacking (e.g., নৱবৰ্ষ + টো + ৱে).
                for (s2 in STACKED_CLASSIFIERS) {
                    if (stem.length > s2.length + 1 && stem.endsWith(s2)) {
                        if (exactWords.contains(stem.dropLast(s2.length))) return true
                    }
                }
            }
        }
        return false
    }

    /** Returns up to [maxSuggestions] ranked Assamese spelling corrections for an unknown word. */
    fun suggest(rawWord: String, maxSuggestions: Int = 3): List<String> {
        ensureLoaded()
        val word = normalizeForLookup(rawWord)
        if (word.length <= 1) return emptyList()

        val scored = linkedMapOf<String, Float>()

        // 1) Exact phonetic-skeleton hits (highest priority: sibilants, matra length, ণ/ন, ব/ৱ).
        val pKey = phoneticKey(word)
        phoneticIndex[pKey]?.forEach { cand ->
            if (cand != word) {
                val d = weightedDistance(word, cand)
                if (d <= 2.5f) {
                    scored[cand] = d
                }
            }
        }

        // 2) Suffix-preserving phonetic/edit check (e.g., "নৱবৰ্ষতীয়ে" -> "নৱবৰ্ষটোৱে").
        for (suffix in ASR_SUFFIX_FIXES) {
            if (word.length > suffix.first.length + 1 && word.endsWith(suffix.first)) {
                val fixed = word.dropLast(suffix.first.length) + suffix.second
                if (fixed != word && isKnown(fixed)) {
                    scored[fixed] = 0.6f
                }
            }
        }

        // 3) Bounded weighted Damerau-Levenshtein over nearby word lengths if few hits.
        if (scored.size < maxSuggestions) {
            val minLen = (word.length - 1).coerceAtLeast(2)
            val maxLen = word.length + 1
            for (len in minLen..maxLen) {
                val bucket = byLength[len] ?: continue
                for (cand in bucket) {
                    if (cand == word || scored.containsKey(cand)) continue
                    if (abs(cand.length - word.length) > 1) continue
                    // Fast first-char filter unless first chars are confusable.
                    if (cand[0] != word[0] && !areConfusable(cand[0], word[0])) continue
                    val d = weightedDistance(word, cand)
                    if (d <= 1.5f) {
                        scored[cand] = d + 0.25f
                    }
                }
            }
        }

        return scored.entries
            .sortedBy { it.value }
            .take(maxSuggestions)
            .map { it.key }
    }

    private fun normalizeForLookup(input: String): String =
        input.trim()
            .replace('\u09B0', '\u09F0')          // Bengali RA -> Assamese RA
            .replace("\u09AF\u09BC", "\u09DF")    // decomposed য় -> precomposed য় (matches dict)
            .replace("\u09A1\u09BC", "\u09DC")    // decomposed ড় -> precomposed ড়
            .replace("\u09A2\u09BC", "\u09DD")    // decomposed ঢ় -> precomposed ঢ়

    private fun phoneticKey(word: String): String {
        val sb = StringBuilder(word.length)
        for (ch in word) {
            sb.append(
                when (ch) {
                    'শ', 'ষ', 'স' -> 'স'
                    'ণ', 'ন' -> 'ন'
                    'ী', 'ি' -> 'ি'
                    'ূ', 'ু' -> 'ু'
                    'য়', 'য' -> 'য'
                    'ৰ', 'র' -> 'ৰ'
                    'ৱ', 'ব' -> 'ব'
                    'ঙ', 'ং' -> 'ং'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    private fun areConfusable(a: Char, b: Char): Boolean {
        if (a == b) return true
        return CONFUSABLE_GROUPS.any { g -> a in g && b in g }
    }

    private fun weightedDistance(a: String, b: String): Float {
        val m = a.length
        val n = b.length
        if (abs(m - n) > 2) return 99f
        var prev = FloatArray(n + 1) { it.toFloat() }
        var curr = FloatArray(n + 1)
        for (i in 1..m) {
            curr[0] = i.toFloat()
            val ca = a[i - 1]
            for (j in 1..n) {
                val cb = b[j - 1]
                val subCost = when {
                    ca == cb -> 0f
                    areConfusable(ca, cb) -> 0.4f
                    else -> 1f
                }
                val del = prev[j] + 1f
                val ins = curr[j - 1] + 1f
                val sub = prev[j - 1] + subCost
                curr[j] = minOf(del, ins, sub)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    companion object {
        private const val DICT_ASSET_PATH = "dict/as_IN.dic"

        private val CONFUSABLE_GROUPS = listOf(
            "শষস",
            "ণন",
            "িী",
            "ুূ",
            "বৱ",
            "যয়",
            "ৰর",
            "ঙং",
            "টত",
            "ডদ",
            "ঢ়ড়",
        )

        private val COMMON_SUFFIXES = listOf(
            "টোৱে", "টোৰ", "টোলৈ", "টোত", "টোক", "টো",
            "খনৰ", "খনলৈ", "খনত", "খনে", "খন",
            "বোৰৰ", "বোৰলৈ", "বোৰত", "বোৰে", "বোৰ",
            "সমূহৰ", "সমূহলৈ", "সমূহত", "সমূহে", "সমূহ",
            "গৰাকীয়ে", "গৰাকীৰ", "গৰাকী",
            "জনে", "জনৰ", "জন",
            "খিনি", "সকল", "সকলো", "সকলোলৈ", "সকলোকে", "সকলোৱে", "সকলোৰ",
            "পৰা", "লৈকে", "তকৈ", "দৰে", "আছে", "হৈছে", "কৰি", "কৰিছে",
            "য়ে", "ৱে", "লৈ", "এৰে", "ৰে", "তে", "কে", "ৰ", "ত", "ক", "ও", "ই", "এ", "ে",
        )

        private val STACKED_CLASSIFIERS = listOf(
            "টো", "খন", "জন", "ডাল", "পাট", "বোৰ", "সমূহ", "খিনি",
        )

        private val ASR_SUFFIX_FIXES = listOf(
            "তীয়ে" to "টোৱে",
            "তীয়ে" to "টোৱে",
            "টিয়ে" to "টোৱে",
            "টিয়ে" to "টোৱে",
            "টোএ" to "টোৱে",
            "টোয়ে" to "টোৱে",
            "খণ" to "খন",
            "লৈকে" to "লৈ",
        )
    }
}
