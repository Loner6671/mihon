package mihon.domain.blacklist.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mihon.domain.blacklist.repository.BlacklistRepository
import mihon.domain.blacklist.service.BlacklistMatcher

@Inject
class GetBlacklistMatcher(
    private val repository: BlacklistRepository,
) {
    fun subscribe(): Flow<BlacklistMatcher> = repository.subscribeAll().map(::BlacklistMatcher)

    suspend fun await(): BlacklistMatcher = BlacklistMatcher(repository.getAll())
}
