package io.github.pikatchu2k3.oneplusdebloat.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pikatchu2k3.oneplusdebloat.core.PkgState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(
    ui: UiState,
    vm: MainViewModel,
    listTab: Int,
    onListTab: (Int) -> Unit,
    onDetail: (String) -> Unit,
) {
    val t = LocalTxt.current
    var showMissing by rememberSaveable { mutableStateOf(false) }
    var onlyActive by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val ids = when (listTab) {
        0 -> vm.safeIds
        1 -> vm.optionalIds
        2 -> ui.custom
        3 -> vm.cautionIds
        else -> ui.deviceFrozen + ui.deviceRemoved
    }
    val all = ui.rowsOf(ids)
    val present = all.filter { it.state != PkgState.NOT_PRESENT }
    val activeCount = present.count { it.state == PkgState.ACTIVE }
    // Not offered on the "off" tab, and pointless where everything is active or nothing is.
    val offerActive = listTab != 4 && activeCount in 1 until present.size
    val shown = when {
        offerActive && onlyActive -> present.filter { it.state == PkgState.ACTIVE }
        showMissing -> all
        else -> present
    }.filter { it.matches(query) }
    // "Select all" means what is on screen: nothing gets ticked that a search or filter hides.
    val selectable = if (listTab < 3) shown.filter { it.bulkSelectable }.map { it.pkg } else emptyList()
    val allSelected = ui.selected.containsAll(selectable)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportCustom(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importCustom(uri)
    }

    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = listTab, edgePadding = 8.dp) {
            val titles = listOf(t.listSafe, t.listOptional, t.listCustom, t.listCaution, t.listOff)
            titles.forEachIndexed { index, title ->
                Tab(selected = listTab == index, onClick = { onListTab(index) }, text = { Text(title) })
            }
        }

        // Each list keeps its own scroll position instead of inheriting the one of the previous tab.
        val listStates = rememberSaveableStateHolder()
        Box(Modifier.weight(1f)) {
            listStates.SaveableStateProvider(listTab) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = rememberLazyListState(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    item {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(t.listIntro(listTab), style = MaterialTheme.typography.bodyMedium)
                            if (listTab == 2) {
                                // Wraps on narrow screens or large font sizes instead of squeezing "Export" into a column.
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Button(onClick = vm::openPicker) {
                                        Icon(Icons.Filled.Add, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(t.addApps)
                                    }
                                    TextButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text(t.importList, maxLines = 1) }
                                    TextButton(
                                        onClick = { exportLauncher.launch("oneplus-cleanup-liste.json") },
                                        enabled = ui.custom.isNotEmpty(),
                                    ) { Text(t.exportList, maxLines = 1) }
                                }
                            }
                            // Also while something is typed, or the search would go on filtering a short list unseen.
                            if (all.size > 6 || query.isNotEmpty()) {
                                OutlinedTextField(
                                    value = query, onValueChange = { query = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                                    trailingIcon = {
                                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, t.clearSearch) }
                                    },
                                    placeholder = { Text(t.searchHint) },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (offerActive) {
                                    FilterChip(
                                        selected = onlyActive, onClick = { onlyActive = !onlyActive },
                                        label = { Text(t.onlyActive(activeCount)) },
                                    )
                                }
                                if (all.size > present.size) {
                                    FilterChip(
                                        selected = showMissing, onClick = { showMissing = !showMissing },
                                        label = { Text(t.showMissing(all.size - present.size)) },
                                    )
                                }
                                if (selectable.isNotEmpty()) {
                                    TextButton(onClick = {
                                        if (allSelected) vm.deselect(selectable) else vm.selectAllActive(selectable)
                                    }) { Text(if (allSelected) t.selectNone else t.selectAllActive(selectable.size)) }
                                }
                            }
                            Text(t.listSummary(present.size, all.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                    if (!ui.loaded) {
                        item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    } else if (shown.isEmpty()) {
                        item {
                            Text(
                                when {
                                    query.isNotBlank() -> t.searchEmpty(query)
                                    listTab == 2 && all.isEmpty() -> t.customEmpty
                                    listTab == 4 -> t.offEmpty
                                    else -> t.listEmpty
                                },
                                modifier = Modifier.padding(24.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(shown, key = { it.pkg }) { row ->
                        AppRowItem(
                            row = row, vm = vm,
                            checked = row.pkg in ui.selected,
                            checkable = listTab < 3 && row.bulkSelectable,
                            onToggle = { vm.toggle(row.pkg) },
                            onClick = { onDetail(row.pkg) },
                        )
                    }
                }
            }
        }

        // The selection is kept across the tabs, so one tap freezes picks from several lists.
        if (ui.selected.isNotEmpty()) {
            Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = vm::clearSelection) { Icon(Icons.Filled.Close, t.selectNone) }
                        Text(t.selectedCount(ui.selected.size), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Button(onClick = { vm.freeze(ui.selected.toList()) }, enabled = ui.ready) { Text(t.freeze) }
                    }
                    if (!ui.ready) Text(t.needsShellShort, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun AppRow.matches(query: String): Boolean =
    query.isBlank() || label.contains(query.trim(), ignoreCase = true) || pkg.contains(query.trim(), ignoreCase = true)

@Composable
private fun AppRowItem(
    row: AppRow,
    vm: MainViewModel,
    checked: Boolean,
    checkable: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    val t = LocalTxt.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (checkable) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
        } else {
            Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                when {
                    row.isProtected -> Icon(Icons.Filled.Lock, t.locked, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    row.state == PkgState.ACTIVE && (row.isCaution || row.defaultRole != null) ->
                        Icon(Icons.Filled.Warning, t.listCaution, tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        AppIcon(row.pkg, row.label, vm)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PackageName(row.pkg)
        }
        Spacer(Modifier.width(8.dp))
        StateChip(row.state)
    }
}
