package mihon.domain.blacklist.interactor

import dev.zacsweers.metro.Inject
import mihon.domain.blacklist.model.BlacklistRuleType
import mihon.domain.blacklist.repository.BlacklistRepository
import mihon.domain.blacklist.service.BlacklistMatcher

@Inject
class AddBlacklistRule(
    private val repository: BlacklistRepository,
) {
    suspend fun await(
        type: BlacklistRuleType,
        value: String,
        sourceId: Long? = null,
        remoteUrl: String? = null,
    ): Long? {
        val trimmed = value.trim()
        val normalized = BlacklistMatcher.normalize(trimmed)
        if (type == BlacklistRuleType.SOURCE_ENTRY) {
            if (sourceId == null || remoteUrl.isNullOrBlank()) return null
        } else {
            if (normalized.isEmpty()) return null
        }
        return repository.upsert(
            type = type,
            value = trimmed.ifEmpty { remoteUrl.orEmpty() },
            normalizedValue = normalized,
            sourceId = sourceId,
            remoteUrl = remoteUrl,
        )
    }
}
