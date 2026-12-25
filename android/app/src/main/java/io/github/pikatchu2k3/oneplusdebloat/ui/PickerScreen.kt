package io.github.pikatchu2k3.oneplusdebloat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pikatchu2k3.oneplusdebloat.core.PkgState
import io.github.pikatchu2k3.oneplusdebloat.core.isValidPackageName

/** State filter of the "add apps" picker. REMOVED also covers apps hidden by a device owner. */
enum class PickerFilter(val states: Set<PkgState>) {
    ALL(emptySet()),
    ACTIVE(setOf(PkgState.ACTIVE)),
    FROZEN(setOf(PkgState.FROZEN)),
    SUSPENDED(setOf(PkgState.SUSPENDED)),
    REMOVED(setOf(PkgState.REMOVED, PkgState.HIDDEN));

    fun matches(state: PkgState) = this == ALL || state in states
}

/** Origin filter of the picker: everything, only apps the user installed, or only pre-installed ones. */
enum class PickerSource {
    ALL, USER, SYSTEM;

    fun matches(isSystem: Boolean) = when (this) {
        ALL -> true
        USER -> !isSystem
        SYSTEM -> isSystem
    }
}

private const val PICKER_INTRO = "#intro"   // "#" cannot be part of a package name, the key of the app rows
private const val PICKER_SEARCH = "#search"
private const val PICKER_FILTERS = "#filters"
private const val FIRST_RESULT = 3

/**
 * Full-screen chooser for adding any installed app to the user's own list; [apps] is null while they
 * are being read. A screen instead of a dialog, so that it reliably keeps clear of the system bars and
 * of the keyboard (the field for typing a package name is at the very bottom).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PickerScreen(
    apps: List<PickerApp>?,
    already: Set<String>,
    vm: MainViewModel,
    onAdd: (Collection<String>) -> Unit,
    onClose: () -> Unit,
) {
    val t = LocalTxt.current
    var query by rememberSaveable { mutableStateOf("") }
    // "All" by default: switched-off apps are nearly always system apps and should not hide behind a switch.
    var source by rememberSaveable { mutableStateOf(PickerSource.ALL) }
    var filter by rememberSaveable { mutableStateOf(PickerFilter.ALL) }
    var picked by rememberSaveable(
        stateSaver = Saver<Set<String>, ArrayList<String>>(save = { ArrayList(it) }, restore = { it.toSet() }),
    ) { mutableStateOf(emptySet()) }
    var manual by rememberSaveable { mutableStateOf("") }
    BackHandler(onBack = onClose)
    // Search applies to every chip; each chip counts exactly what tapping it shows.
    val searched = apps.orEmpty().filter {
        it.pkg !in already && (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true))
    }
    // Each row of chips counts what tapping it would show, given the other row's choice.
    val stateCounts = PickerFilter.entries.associateWith { f -> searched.count { f.matches(it.state) && source.matches(it.isSystem) } }
    val sourceCounts = PickerSource.entries.associateWith { s -> searched.count { s.matches(it.isSystem) && filter.matches(it.state) } }
    val shown = searched.filter { filter.matches(it.state) && source.matches(it.isSystem) }

    // While typing, the matches move up right below the search field instead of staying behind the keyboard.
    val list = rememberLazyListState()
    var scrolledFor by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) {
        if (query == scrolledFor) return@LaunchedEffect
        scrolledFor = query
        val search = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == PICKER_SEARCH }?.size ?: 0
        if (query.isBlank()) list.scrollToItem(0) else list.scrollToItem(FIRST_RESULT, -search)
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, t.cancel) }
                Text(t.pickerTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Button(
                    onClick = { onAdd(picked) },
                    enabled = picked.isNotEmpty(),
                ) { Text(t.addCount(picked.size)) }
            }
            // Only the title and the search stay put. Intro and filters scroll away with the apps, otherwise
            // they leave the list a few rows on small screens, with large fonts or above the keyboard.
            LazyColumn(Modifier.weight(1f), state = list) {
                item(key = PICKER_INTRO) {
                    Text(
                        t.pickerIntro,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                stickyHeader(key = PICKER_SEARCH) {
                    Surface(Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, t.clearSearch) }
                            },
                            placeholder = { Text(t.searchHint) },
                        )
                    }
                }
                item(key = PICKER_FILTERS) {
                    Column {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (s in PickerSource.entries) {
                                    FilterChip(
                                        selected = source == s,
                                        onClick = { source = s },
                                        label = { Text(t.pickerSource(s, sourceCounts.getValue(s))) },
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (f in PickerFilter.entries) {
                                    FilterChip(
                                        selected = filter == f,
                                        onClick = { filter = f },
                                        label = { Text(t.pickerFilter(f, stateCounts.getValue(f))) },
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
                if (apps == null) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                } else if (shown.isEmpty()) {
                    item {
                        Text(
                            if (query.isBlank()) t.pickerNothing else t.searchEmpty(query),
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(shown, key = { it.pkg }) { app ->
                    Row(
                        modifier = Modifier.fillMaxWidth().toggleable(value = app.pkg in picked, role = Role.Checkbox) { on ->
                            picked = if (on) picked + app.pkg else picked - app.pkg
                        }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = app.pkg in picked, onCheckedChange = null)
                        Spacer(Modifier.width(12.dp))
                        AppIcon(app.pkg, app.label, vm, size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(app.label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (app.state != PkgState.ACTIVE) StateChip(app.state)
                                    if (app.isSystem) Pill(t.systemApp, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            // Full width and room to wrap: system overlays differ only at the end of their long names.
                            // Two lines do for nearly all of them, three for the longest with a large font.
                            PackageName(app.pkg, maxLines = 3)
                        }
                    }
                }
                if (apps != null) item {
                    // For packages that do not show up, e.g. ones already removed for the user.
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(t.manualAddTitle, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = manual, onValueChange = { manual = it.trim() },
                                modifier = Modifier.weight(1f), singleLine = true,
                                placeholder = { Text("com.example.app") },
                            )
                            FilledTonalButton(
                                onClick = { onAdd(picked + manual) },
                                enabled = isValidPackageName(manual),
                            ) { Text(t.add) }
                        }
                    }
                }
            }
        }
    }
}
