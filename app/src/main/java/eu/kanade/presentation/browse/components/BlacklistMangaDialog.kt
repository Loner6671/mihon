package eu.kanade.presentation.browse.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mihon.domain.blacklist.model.BlacklistRule
import mihon.domain.blacklist.model.BlacklistRuleType
import mihon.domain.blacklist.service.BlacklistMatcher
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Person
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlacklistMangaDialog(
    manga: Manga,
    initialType: BlacklistRuleType = BlacklistRuleType.EXACT_TITLE,
    matchingRules: List<BlacklistRule> = emptyList(),
    onRemoveRule: ((Long) -> Unit)? = null,
    onDismissRequest: () -> Unit,
    onConfirm: (type: BlacklistRuleType, values: List<String>, sourceId: Long?, remoteUrl: String?) -> Unit,
) {
    val authors = remember(manga.author, manga.artist) {
        BlacklistMatcher.splitAuthors(manga.author, manga.artist)
    }
    val baseTitleSuggestion = remember(manga.title) {
        BlacklistMatcher.extractBaseTitleSuggestion(manga.title)
    }

    val effectiveInitialType = if (initialType == BlacklistRuleType.AUTHOR && authors.isEmpty()) {
        BlacklistRuleType.EXACT_TITLE
    } else {
        initialType
    }

    var selectedType by remember(manga.id, effectiveInitialType) { mutableStateOf(effectiveInitialType) }
    var keywordText by remember(manga.id, manga.title) { mutableStateOf(manga.title) }
    var selectedAuthors by remember(manga.id, authors) { mutableStateOf(authors.toSet()) }

    val canConfirm = when (selectedType) {
        BlacklistRuleType.EXACT_TITLE -> manga.title.isNotBlank()
        BlacklistRuleType.TITLE_CONTAINS -> keywordText.trim().isNotEmpty()
        BlacklistRuleType.AUTHOR -> selectedAuthors.isNotEmpty()
        BlacklistRuleType.SOURCE_ENTRY -> manga.url.isNotBlank()
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(text = stringResource(MR.strings.blacklist_dialog_title))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = manga.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (matchingRules.isNotEmpty() && onRemoveRule != null) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(
                            text = stringResource(MR.strings.blacklist_already_matched),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        matchingRules.forEach { rule ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${ruleTypeLabel(rule.type)}: ${rule.value}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = { onRemoveRule(rule.id) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Close,
                                        contentDescription = stringResource(MR.strings.action_remove),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // Mode 1: Exact normalized title (cross-source)
                BlacklistModeOption(
                    selected = selectedType == BlacklistRuleType.EXACT_TITLE,
                    title = stringResource(MR.strings.blacklist_mode_exact_title),
                    description = stringResource(MR.strings.blacklist_mode_exact_title_desc),
                    onClick = { selectedType = BlacklistRuleType.EXACT_TITLE },
                )

                // Mode 2: Title keyword (cross-source, catches variants like "XXXX XX版")
                BlacklistModeOption(
                    selected = selectedType == BlacklistRuleType.TITLE_CONTAINS,
                    title = stringResource(MR.strings.blacklist_mode_title_contains),
                    description = stringResource(MR.strings.blacklist_mode_title_contains_desc),
                    onClick = { selectedType = BlacklistRuleType.TITLE_CONTAINS },
                )

                if (selectedType == BlacklistRuleType.TITLE_CONTAINS) {
                    OutlinedTextField(
                        value = keywordText,
                        onValueChange = { keywordText = it },
                        label = { Text(text = stringResource(MR.strings.blacklist_keyword_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp),
                    )
                    if (baseTitleSuggestion != null && keywordText.trim() != baseTitleSuggestion) {
                        SuggestionChip(
                            onClick = { keywordText = baseTitleSuggestion },
                            label = {
                                Text(
                                    text = stringResource(MR.strings.blacklist_use_base_title, baseTitleSuggestion),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }

                // Mode 3: Author (cross-source), shown whenever author/artist metadata is available
                if (authors.isNotEmpty()) {
                    BlacklistModeOption(
                        selected = selectedType == BlacklistRuleType.AUTHOR,
                        title = stringResource(MR.strings.blacklist_mode_author),
                        description = stringResource(MR.strings.blacklist_mode_author_desc),
                        onClick = { selectedType = BlacklistRuleType.AUTHOR },
                    )

                    if (selectedType == BlacklistRuleType.AUTHOR) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(MR.strings.blacklist_select_authors),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                authors.forEach { authorName ->
                                    val isSelected = authorName in selectedAuthors
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedAuthors = if (isSelected) {
                                                selectedAuthors - authorName
                                            } else {
                                                selectedAuthors + authorName
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = MaterialSymbols.Rounded.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = { Text(text = authorName) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Mode 4: Single-source exact entry
                BlacklistModeOption(
                    selected = selectedType == BlacklistRuleType.SOURCE_ENTRY,
                    title = stringResource(MR.strings.blacklist_mode_source_entry),
                    description = stringResource(MR.strings.blacklist_mode_source_entry_desc),
                    onClick = { selectedType = BlacklistRuleType.SOURCE_ENTRY },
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
                enabled = canConfirm,
                onClick = {
                    val values = when (selectedType) {
                        BlacklistRuleType.EXACT_TITLE -> listOf(manga.title)
                        BlacklistRuleType.TITLE_CONTAINS -> listOf(keywordText.trim())
                        BlacklistRuleType.AUTHOR -> authors.filter { it in selectedAuthors }
                        BlacklistRuleType.SOURCE_ENTRY -> listOf(manga.title)
                    }
                    val sourceId = when (selectedType) {
                        BlacklistRuleType.EXACT_TITLE, BlacklistRuleType.SOURCE_ENTRY -> manga.source
                        BlacklistRuleType.TITLE_CONTAINS, BlacklistRuleType.AUTHOR -> null
                    }
                    val remoteUrl = when (selectedType) {
                        BlacklistRuleType.EXACT_TITLE, BlacklistRuleType.SOURCE_ENTRY -> manga.url
                        BlacklistRuleType.TITLE_CONTAINS, BlacklistRuleType.AUTHOR -> null
                    }
                    onDismissRequest()
                    onConfirm(selectedType, values, sourceId, remoteUrl)
                },
            ) {
                Text(text = stringResource(MR.strings.action_block))
            }
        },
    )
}

@Composable
private fun BlacklistModeOption(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ruleTypeLabel(type: BlacklistRuleType): String {
    return when (type) {
        BlacklistRuleType.EXACT_TITLE -> stringResource(MR.strings.blacklist_type_exact_title)
        BlacklistRuleType.TITLE_CONTAINS -> stringResource(MR.strings.blacklist_type_title_contains)
        BlacklistRuleType.AUTHOR -> stringResource(MR.strings.blacklist_type_author)
        BlacklistRuleType.SOURCE_ENTRY -> stringResource(MR.strings.blacklist_type_source_entry)
    }
}
