package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.asString
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.ui.design.controls.ConnectedButtonGroup
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteType
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.LocalEmberbytePalette
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.PlanFlowType
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * The Advanced part of the plan editor: which apps a plan counts and in which hours. Collapsed unless the plan is
 * already scoped, so a plain plan never sees it. Taps only.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScopeSection(
    scope: AppScope,
    countedHours: CountedHours?,
    availableApps: List<AppChoiceUi>,
    errors: Map<String, UiText>,
    initiallyExpanded: Boolean,
    onEvent: (PlanEditorEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalEmberbytePalette.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ENGLISH
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }

    EditorSectionCard(title = stringResource(R.string.plan_editor_advanced), modifier = modifier.testTag("scope_section")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable { expanded = !expanded }
                .testTag("scope_advanced_toggle")
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.plan_editor_advanced_summary),
                style = EmberbyteType.heading(PlanFlowType.Body),
                color = palette.text,
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) stringResource(R.string.plan_editor_collapse) else stringResource(R.string.plan_editor_expand),
                tint = palette.muted,
            )
        }
        if (!expanded) return@EditorSectionCard

        Text(stringResource(R.string.plan_editor_apps_counted), style = EmberbyteType.heading(PlanFlowType.Caption), color = palette.muted)
        ConnectedButtonGroup(
            options = listOf(
                stringResource(R.string.plan_editor_all_apps),
                stringResource(R.string.plan_editor_only_these_apps),
                stringResource(R.string.plan_editor_all_except),
            ),
            selectedIndex = scope.mode.ordinal,
            onSelect = { onEvent(PlanEditorEvent.SetScopeMode(AppScopeMode.entries[it])) },
        )
        if (scope.mode != AppScopeMode.ALL) {
            val labelByPackage = availableApps.associate { it.packageName to it.label }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // A chosen app that is no longer installed is not in availableApps; it shows by package name.
                scope.packages.sorted().forEach { pkg ->
                    FilterChip(
                        selected = true,
                        onClick = { onEvent(PlanEditorEvent.ToggleScopePackage(pkg)) },
                        label = { Text(labelByPackage[pkg] ?: pkg, maxLines = 1) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(stringResource(R.string.plan_editor_add_an_app), modifier = Modifier.padding(start = 6.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    availableApps.filter { it.packageName !in scope.packages }.forEach { app ->
                        DropdownMenuItem(
                            text = { Text(app.label) },
                            onClick = {
                                menuOpen = false
                                onEvent(PlanEditorEvent.ToggleScopePackage(app.packageName))
                            },
                        )
                    }
                }
            }
            errors["scope.packages"]?.let { ErrorLine(it.asString()) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.plan_editor_counted_hours), style = EmberbyteType.heading(PlanFlowType.Body), color = palette.text)
            Switch(
                checked = countedHours != null,
                onCheckedChange = { onEvent(PlanEditorEvent.SetCountedHoursEnabled(it)) },
                modifier = Modifier.testTag("counted_hours_switch"),
            )
        }
        if (countedHours != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("counted_hours_days")) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day in countedHours.days,
                        onClick = { onEvent(PlanEditorEvent.ToggleCountedDay(day)) },
                        label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    )
                }
            }
            errors["countedHours.days"]?.let { ErrorLine(it.asString()) }
            TimeField(
                label = stringResource(R.string.plan_editor_hours_from),
                time = countedHours.start,
                onChange = { onEvent(PlanEditorEvent.SetCountedStart(it)) },
            )
            TimeField(
                label = stringResource(R.string.plan_editor_hours_to),
                time = countedHours.end,
                onChange = { onEvent(PlanEditorEvent.SetCountedEnd(it)) },
            )
            errors["countedHours.time"]?.let { ErrorLine(it.asString()) }
        }
    }
}

@Composable
private fun ErrorLine(message: String) {
    Text(text = message, style = MaterialTheme.typography.bodyMedium, color = LocalEmberbytePalette.current.danger)
}
