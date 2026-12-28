package mihon.domain.blacklist.interactor

import dev.zacsweers.metro.Inject
import mihon.domain.blacklist.repository.BlacklistRepository

@Inject
class RemoveBlacklistRule(
    private val repository: BlacklistRepository,
) {
    suspend fun await(id: Long) {
        repository.delete(id)
    }

    suspend fun awaitAll() {
        repository.deleteAll()
    }
}
