package mihon.domain.blacklist.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import mihon.domain.blacklist.model.BlacklistRule
import mihon.domain.blacklist.repository.BlacklistRepository

@Inject
class GetBlacklistRules(
    private val repository: BlacklistRepository,
) {
    fun subscribe(): Flow<List<BlacklistRule>> = repository.subscribeAll()

    suspend fun await(): List<BlacklistRule> = repository.getAll()
}
