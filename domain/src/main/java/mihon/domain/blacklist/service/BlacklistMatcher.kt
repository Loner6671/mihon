package mihon.domain.blacklist.service

import mihon.domain.blacklist.model.BlacklistRule
import mihon.domain.blacklist.model.BlacklistRuleType
import tachiyomi.domain.manga.model.Manga

/**
 * Matches manga against user-defined [BlacklistRule]s.
 *
 * Cross-source title matching normalizes case, whitespace, and full-width/half-width variants
 * while preserving edition/version suffixes (e.g. "XXXX XX版") so exact rules do not accidentally
 * hide the original work or unrelated editions unless the user explicitly uses [BlacklistRuleType.TITLE_CONTAINS].
 */
class BlacklistMatcher(
    val rules: List<BlacklistRule>,
) {

    private val exactTitles: Set<String>
    private val exactSourceUrls: Set<Pair<Long, String>>
    private val titleKeywords: List<String>
    private val authors: Set<String>

    init {
        val exactTitleSet = HashSet<String>()
        val sourceUrlSet = HashSet<Pair<Long, String>>()
        val keywordList = ArrayList<String>()
        val authorSet = HashSet<String>()

        for (rule in rules) {
            val normalized = rule.normalizedValue.ifBlank { normalize(rule.value) }
            when (rule.type) {
                BlacklistRuleType.EXACT_TITLE -> {
                    if (normalized.isNotEmpty()) {
                        exactTitleSet.add(normalized)
                    }
                    if (rule.sourceId != null && !rule.remoteUrl.isNullOrBlank()) {
                        sourceUrlSet.add(rule.sourceId to rule.remoteUrl)
                    }
                }
                BlacklistRuleType.TITLE_CONTAINS -> {
                    if (normalized.isNotEmpty()) {
                        keywordList.add(normalized)
                    }
                }
                BlacklistRuleType.AUTHOR -> {
                    if (normalized.isNotEmpty()) {
                        authorSet.add(normalized)
                    }
                }
                BlacklistRuleType.SOURCE_ENTRY -> {
                    if (rule.sourceId != null && !rule.remoteUrl.isNullOrBlank()) {
                        sourceUrlSet.add(rule.sourceId to rule.remoteUrl)
                    }
                }
            }
        }

        exactTitles = exactTitleSet
        exactSourceUrls = sourceUrlSet
        titleKeywords = keywordList
        authors = authorSet
    }

    val isEmpty: Boolean
        get() = rules.isEmpty()

    fun matches(manga: Manga): Boolean {
        if (isEmpty) return false

        if ((manga.source to manga.url) in exactSourceUrls) {
            return true
        }

        val normalizedTitle = normalize(manga.title)
        if (normalizedTitle.isNotEmpty()) {
            if (normalizedTitle in exactTitles) {
                return true
            }
            if (titleKeywords.any { normalizedTitle.contains(it) }) {
                return true
            }
        }

        if (authors.isNotEmpty() && (!manga.author.isNullOrBlank() || !manga.artist.isNullOrBlank())) {
            val candidateAuthors = extractNormalizedAuthorTokens(manga.author, manga.artist)
            if (candidateAuthors.any { it in authors }) {
                return true
            }
        }

        return false
    }

    fun findMatchingRules(manga: Manga): List<BlacklistRule> {
        if (isEmpty) return emptyList()

        val normalizedTitle = normalize(manga.title)
        val candidateAuthors = if (authors.isNotEmpty() &&
            (!manga.author.isNullOrBlank() || !manga.artist.isNullOrBlank())
        ) {
            extractNormalizedAuthorTokens(manga.author, manga.artist)
        } else {
            emptySet()
        }

        return rules.filter { rule ->
            val normalized = rule.normalizedValue.ifBlank { normalize(rule.value) }
            when (rule.type) {
                BlacklistRuleType.EXACT_TITLE -> {
                    (normalized.isNotEmpty() && normalizedTitle == normalized) ||
                        (
                            rule.sourceId != null && rule.remoteUrl != null && rule.sourceId == manga.source &&
                                rule.remoteUrl == manga.url
                            )
                }
                BlacklistRuleType.TITLE_CONTAINS -> {
                    normalized.isNotEmpty() && normalizedTitle.contains(normalized)
                }
                BlacklistRuleType.AUTHOR -> {
                    normalized.isNotEmpty() && normalized in candidateAuthors
                }
                BlacklistRuleType.SOURCE_ENTRY -> {
                    rule.sourceId != null && rule.remoteUrl != null && rule.sourceId == manga.source &&
                        rule.remoteUrl == manga.url
                }
            }
        }
    }

    companion object {
        val EMPTY = BlacklistMatcher(emptyList())

        private val WHITESPACE_REGEX = Regex("\\s+")
        private val SPACE_BEFORE_OPEN_BRACKET = Regex("\\s+([(\\[])")
        private val SPACE_AFTER_OPEN_BRACKET = Regex("([(\\[])\\s+")
        private val SPACE_BEFORE_CLOSE_BRACKET = Regex("\\s+([)\\]])")
        private val AUTHOR_SPLIT_REGEX = Regex("[,，、/;；&＆\\n]+")

        private val TRAILING_BRACKET_SUFFIX_REGEX = Regex(
            "(?:\\s*[(\\[（【「『《〈][^)\\]）】」』》〉]{1,24}[)\\]）】」』》〉])+$",
        )
        private val TRAILING_EDITION_SUFFIX_REGEX = Regex(
            "(?i)(?:\\s*[-—–·:：]\\s*|\\s+)(?:" +
                "[^\\s]{1,8}版|" +
                "番外篇?|外传|剧场版|轻小说|小说版?|同人志?|官推|官方同人|" +
                "全彩|彩漫|彩色|无修|未删减|重制|重绘|" +
                "(?:official\\s+|digital\\s+)?colored|full\\s+color|" +
                "remake|remastered|web(?:\\s+version)?|anthology|" +
                "spin-?off|side\\s+story|extra|oneshot|one-shot" +
                ")$",
        )

        /**
         * Normalizes text for cross-source comparison:
         * - Converts full-width ASCII & common CJK brackets/punctuation to canonical half-width forms
         * - Collapses whitespace and normalizes spaces around brackets
         * - Lowercases
         */
        fun normalize(text: String): String {
            if (text.isBlank()) return ""

            val sb = StringBuilder(text.length)
            for (ch in text) {
                val mapped = when (ch) {
                    '\u3000' -> ' '
                    in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar()
                    '【', '「', '『', '《', '〈' -> '['
                    '】', '」', '』', '》', '〉' -> ']'
                    '（' -> '('
                    '）' -> ')'
                    '：' -> ':'
                    '，' -> ','
                    '、' -> ','
                    '；' -> ';'
                    '～' -> '~'
                    '—', '–', '−', '－' -> '-'
                    '‘', '’' -> '\''
                    '“', '”' -> '"'
                    else -> ch
                }
                sb.append(mapped)
            }

            return sb.toString()
                .trim()
                .replace(WHITESPACE_REGEX, " ")
                .replace(SPACE_BEFORE_OPEN_BRACKET, "$1")
                .replace(SPACE_AFTER_OPEN_BRACKET, "$1")
                .replace(SPACE_BEFORE_CLOSE_BRACKET, "$1")
                .lowercase()
        }

        /**
         * Suggests a stripped base title when a manga title appears to be an edition/variant
         * (e.g. "海贼王（全彩版）" -> "海贼王", "进击的巨人 彩漫版" -> "进击的巨人").
         * Returns null if no clear edition suffix is detected or the resulting base is too short.
         */
        fun extractBaseTitleSuggestion(title: String): String? {
            val trimmed = title.trim()
            if (trimmed.isEmpty()) return null

            var candidate = trimmed
            // Iteratively strip trailing bracketed suffixes or known edition suffixes
            repeat(2) {
                val withoutBrackets = candidate.replace(TRAILING_BRACKET_SUFFIX_REGEX, "").trim()
                if (withoutBrackets.isNotEmpty() && withoutBrackets != candidate) {
                    candidate = withoutBrackets
                }
                val withoutEdition = candidate.replace(TRAILING_EDITION_SUFFIX_REGEX, "").trim()
                if (withoutEdition.isNotEmpty() && withoutEdition != candidate) {
                    candidate = withoutEdition
                }
            }

            if (candidate.length < 2) return null
            if (normalize(candidate) == normalize(trimmed)) return null
            return candidate
        }

        /**
         * Splits raw author & artist strings into distinct display names for UI selection and matching.
         */
        fun splitAuthors(author: String?, artist: String?): List<String> {
            val seen = HashSet<String>()
            val result = ArrayList<String>()

            fun addParts(raw: String?) {
                if (raw.isNullOrBlank()) return
                raw.split(AUTHOR_SPLIT_REGEX)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { part ->
                        val norm = normalize(part)
                        if (norm.isNotEmpty() && seen.add(norm)) {
                            result.add(part)
                        }
                    }
            }

            addParts(author)
            addParts(artist)
            return result
        }

        private fun extractNormalizedAuthorTokens(author: String?, artist: String?): Set<String> {
            val tokens = HashSet<String>()
            fun collect(raw: String?) {
                if (raw.isNullOrBlank()) return
                val full = normalize(raw)
                if (full.isNotEmpty()) {
                    tokens.add(full)
                }
                raw.split(AUTHOR_SPLIT_REGEX).forEach { part ->
                    val norm = normalize(part)
                    if (norm.isNotEmpty()) {
                        tokens.add(norm)
                    }
                }
            }
            collect(author)
            collect(artist)
            return tokens
        }
    }
}
