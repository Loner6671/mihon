package mihon.domain.blacklist.repository

import kotlinx.coroutines.flow.Flow
import mihon.domain.blacklist.model.BlacklistRule
import mihon.domain.blacklist.model.BlacklistRuleType

interface BlacklistRepository {

    fun subscribeAll(): Flow<List<BlacklistRule>>

    fun subscribeCount(): Flow<Long>

    suspend fun getAll(): List<BlacklistRule>

    suspend fun upsert(
        type: BlacklistRuleType,
        value: String,
        normalizedValue: String,
        sourceId: Long?,
        remoteUrl: String?,
    ): Long

    suspend fun delete(id: Long)

    suspend fun deleteAll()
}
