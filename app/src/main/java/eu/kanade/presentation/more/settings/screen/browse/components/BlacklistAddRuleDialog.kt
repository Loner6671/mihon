package eu.kanade.presentation.more.settings.screen.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.components.ruleTypeLabel
import mihon.domain.blacklist.model.BlacklistRuleType
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlacklistAddRuleDialog(
    onDismissRequest: () -> Unit,
    onAdd: (type: BlacklistRuleType, value: String) -> Unit,
) {
    val creatableTypes = remember {
        listOf(
            BlacklistRuleType.EXACT_TITLE,
            BlacklistRuleType.TITLE_CONTAINS,
            BlacklistRuleType.AUTHOR,
        )
    }
    var selectedType by remember { mutableStateOf(BlacklistRuleType.EXACT_TITLE) }
    var text by remember { mutableStateOf("") }

    val hintRes = when (selectedType) {
        BlacklistRuleType.EXACT_TITLE -> MR.strings.blacklist_value_hint_title
        BlacklistRuleType.TITLE_CONTAINS -> MR.strings.blacklist_value_hint_keyword
        BlacklistRuleType.AUTHOR -> MR.strings.blacklist_value_hint_author
        BlacklistRuleType.SOURCE_ENTRY -> MR.strings.blacklist_value_hint_title
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(text = stringResource(MR.strings.blacklist_add_rule_title))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    creatableTypes.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(text = ruleTypeLabel(type)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(text = stringResource(hintRes)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.trim().isNotEmpty(),
                onClick = { onAdd(selectedType, text.trim()) },
            ) {
                Text(text = stringResource(MR.strings.action_add))
            }
        },
    )
}

@Composable
fun BlacklistClearAllDialog(
    count: Int,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(text = stringResource(MR.strings.blacklist_clear_all))
        },
        text = {
            Text(text = stringResource(MR.strings.blacklist_clear_all_confirm, count))
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(MR.strings.action_delete))
            }
        },
    )
}
