package mihon.domain.blacklist.model

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

@Immutable
data class BlacklistRule(
    val id: Long = 0L,
    val type: BlacklistRuleType,
    val value: String,
    val normalizedValue: String,
    val sourceId: Long? = null,
    val remoteUrl: String? = null,
    val createdAt: Instant,
)

enum class BlacklistRuleType(val code: Int) {
    /**
     * Cross-source exact title match (after whitespace/case/width normalization).
     * Blocks "XXXX" across all sources without blocking "XXXX XX版", and blocks "XXXX XX版"
     * without blocking "XXXX". Also matches the recorded (sourceId, remoteUrl) entry if present.
     */
    EXACT_TITLE(0),

    /**
     * Cross-source title keyword match (after normalization).
     * Blocks any manga whose title contains the keyword (e.g., blocking "XXXX" also hides "XXXX XX版").
     */
    TITLE_CONTAINS(1),

    /**
     * Cross-source author / artist match (after normalization & creator token splitting).
     */
    AUTHOR(2),

    /**
     * Single-source exact entry match by (sourceId, remoteUrl) only.
     */
    SOURCE_ENTRY(3),
    ;

    companion object {
        fun fromCode(code: Int): BlacklistRuleType = entries.firstOrNull { it.code == code } ?: EXACT_TITLE
    }
}
