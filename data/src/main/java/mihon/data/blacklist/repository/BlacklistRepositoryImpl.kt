package mihon.data.blacklist.repository

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.shareIn
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import mihon.domain.blacklist.model.BlacklistRule
import mihon.domain.blacklist.model.BlacklistRuleType
import mihon.domain.blacklist.repository.BlacklistRepository
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.data.subscribeToList
import tachiyomi.data.subscribeToOne
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class BlacklistRepositoryImpl(
    @AppCoroutineScope scope: CoroutineScope,
    private val database: Database,
) : BlacklistRepository {

    private val rules = database.blacklist_ruleQueries.getAll(::blacklistRuleMapper)
        .subscribeToList()
        .catch {
            logcat(LogPriority.ERROR, it) { "Failed to query blacklist rules" }
            emit(emptyList())
        }
        .shareIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(
                stopTimeout = 5.seconds,
                replayExpiration = Duration.ZERO,
            ),
            replay = 1,
        )

    override fun subscribeAll(): Flow<List<BlacklistRule>> = rules

    override fun subscribeCount(): Flow<Long> {
        return database.blacklist_ruleQueries
            .getCount()
            .subscribeToOne()
    }

    override suspend fun getAll(): List<BlacklistRule> {
        return database.blacklist_ruleQueries.getAll(::blacklistRuleMapper).awaitAsList()
    }

    override suspend fun upsert(
        type: BlacklistRuleType,
        value: String,
        normalizedValue: String,
        sourceId: Long?,
        remoteUrl: String?,
    ): Long {
        val now = Clock.System.now()
        return database.transactionWithResult {
            val existingId = if (type == BlacklistRuleType.SOURCE_ENTRY && sourceId != null && remoteUrl != null) {
                database.blacklist_ruleQueries
                    .findBySourceEntry(ruleType = type, sourceId = sourceId, remoteUrl = remoteUrl)
                    .awaitAsOneOrNull()
            } else {
                database.blacklist_ruleQueries
                    .findByTypeAndNormalizedValue(ruleType = type, normalizedValue = normalizedValue)
                    .awaitAsOneOrNull()
            }

            if (existingId != null) {
                database.blacklist_ruleQueries.updateValueAndSource(
                    value = value,
                    sourceId = sourceId,
                    remoteUrl = remoteUrl,
                    createdAt = now,
                    id = existingId,
                )
                existingId
            } else {
                database.blacklist_ruleQueries.insertReturningId(
                    ruleType = type,
                    value = value,
                    normalizedValue = normalizedValue,
                    sourceId = sourceId,
                    remoteUrl = remoteUrl,
                    createdAt = now,
                ).awaitAsOne()
            }
        }
    }

    override suspend fun delete(id: Long) {
        database.blacklist_ruleQueries.deleteById(id)
    }

    override suspend fun deleteAll() {
        database.blacklist_ruleQueries.deleteAll()
    }

    private fun blacklistRuleMapper(
        id: Long,
        ruleType: BlacklistRuleType,
        value: String,
        normalizedValue: String,
        sourceId: Long?,
        remoteUrl: String?,
        createdAt: Instant,
    ): BlacklistRule = BlacklistRule(
        id = id,
        type = ruleType,
        value = value,
        normalizedValue = normalizedValue,
        sourceId = sourceId,
        remoteUrl = remoteUrl,
        createdAt = createdAt,
    )
}
