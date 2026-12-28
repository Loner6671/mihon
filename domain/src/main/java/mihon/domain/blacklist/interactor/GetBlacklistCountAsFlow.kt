package mihon.domain.blacklist.interactor

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import mihon.domain.blacklist.repository.BlacklistRepository

@Inject
class GetBlacklistCountAsFlow(
    private val repository: BlacklistRepository,
) {
    operator fun invoke(): Flow<Long> = repository.subscribeCount()
}
