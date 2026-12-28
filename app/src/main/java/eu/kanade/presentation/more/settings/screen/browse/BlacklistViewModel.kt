package eu.kanade.presentation.more.settings.screen.browse

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mihon.domain.blacklist.interactor.AddBlacklistRule
import mihon.domain.blacklist.interactor.GetBlacklistRules
import mihon.domain.blacklist.interactor.RemoveBlacklistRule
import mihon.domain.blacklist.model.BlacklistRule
import mihon.domain.blacklist.model.BlacklistRuleType
import mihon.domain.blacklist.service.BlacklistMatcher
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class BlacklistViewModel(
    getBlacklistRules: GetBlacklistRules,
    private val addBlacklistRule: AddBlacklistRule,
    private val removeBlacklistRule: RemoveBlacklistRule,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedType = MutableStateFlow<BlacklistRuleType?>(null)
    private val dialog = MutableStateFlow<BlacklistDialog?>(null)

    val state: StateFlow<BlacklistScreenState> = combine(
        getBlacklistRules.subscribe(),
        searchQuery,
        selectedType,
        dialog,
    ) { rules, query, typeFilter, currentDialog ->
        val normalizedQuery = BlacklistMatcher.normalize(query)
        val filtered = rules.filter { rule ->
            val typeMatches = typeFilter == null || rule.type == typeFilter
            val queryMatches = normalizedQuery.isEmpty() ||
                rule.normalizedValue.contains(normalizedQuery) ||
                rule.value.contains(query, ignoreCase = true)
            typeMatches && queryMatches
        }
        BlacklistScreenState.Success(
            allRulesCount = rules.size,
            rules = filtered,
            searchQuery = query,
            selectedType = typeFilter,
            dialog = currentDialog,
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), BlacklistScreenState.Loading)

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectTypeFilter(type: BlacklistRuleType?) {
        selectedType.value = type
    }

    fun addRule(type: BlacklistRuleType, value: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val _ = addBlacklistRule.await(type = type, value = value)
            dismissDialog()
        }
    }

    fun restoreRule(rule: BlacklistRule) {
        viewModelScope.launch(Dispatchers.IO) {
            val _ = addBlacklistRule.await(
                type = rule.type,
                value = rule.value,
                sourceId = rule.sourceId,
                remoteUrl = rule.remoteUrl,
            )
        }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            removeBlacklistRule.await(id)
        }
    }

    fun clearAllRules() {
        viewModelScope.launch(Dispatchers.IO) {
            removeBlacklistRule.awaitAll()
            dismissDialog()
        }
    }

    fun showDialog(dialog: BlacklistDialog) {
        this.dialog.update { dialog }
    }

    fun dismissDialog() {
        dialog.update { null }
    }
}

sealed interface BlacklistDialog {
    data object AddRule : BlacklistDialog
    data object ClearAll : BlacklistDialog
}

sealed interface BlacklistScreenState {

    @Immutable
    data object Loading : BlacklistScreenState

    @Immutable
    data class Success(
        val allRulesCount: Int,
        val rules: List<BlacklistRule>,
        val searchQuery: String = "",
        val selectedType: BlacklistRuleType? = null,
        val dialog: BlacklistDialog? = null,
    ) : BlacklistScreenState {
        val isEmpty: Boolean
            get() = allRulesCount == 0
    }
}
