package io.github.pikatchu2k3.oneplusdebloat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.pikatchu2k3.oneplusdebloat.core.Outcome

enum class Tab { HOME, APPS, TELEMETRY, HELP }

@Composable
fun CleanupApp(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val t = LocalTxt.current
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var listTab by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf<List<String>?>(null) }
    var confirmHard by remember { mutableStateOf<List<String>?>(null) }
    // A replaceable core app (dialer, keyboard ...) and what is to be done with it after the warning.
    var caution by remember { mutableStateOf<Pair<String, CautionAction>?>(null) }
    val snackbar = remember { SnackbarHostState() }

    // Coming back from Shizuku or the system settings: states may have changed.
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    // Consumed only after it was shown: doing it before restarts this effect and takes the snackbar away.
    LaunchedEffect(ui.notice) {
        val notice = ui.notice ?: return@LaunchedEffect
        snackbar.showSnackbar(t.message(notice), duration = SnackbarDuration.Long)
        vm.consumeNotice(notice)
    }
    // Keeps scroll position, search text and filters of the tabs that are not on screen.
    val tabStates = rememberSaveableStateHolder()

    if (ui.pickerOpen) {
        PickerScreen(
            apps = ui.picker, already = ui.custom.toSet(), vm = vm,
            onAdd = { vm.addCustom(it); vm.closePicker() },
            onClose = vm::closePicker,
        )
        return
    }
    BackHandler(enabled = tab != Tab.HOME) { tab = Tab.HOME }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == Tab.HOME, onClick = { tab = Tab.HOME },
                    icon = { Icon(Icons.Filled.Home, null) }, label = { Text(t.tabHome) },
                )
                NavigationBarItem(
                    selected = tab == Tab.APPS, onClick = { tab = Tab.APPS },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text(t.tabApps) },
                )
                NavigationBarItem(
                    selected = tab == Tab.TELEMETRY, onClick = { tab = Tab.TELEMETRY },
                    icon = { Icon(Icons.Filled.Lock, null) }, label = { Text(t.tabTelemetry) },
                )
                NavigationBarItem(
                    selected = tab == Tab.HELP, onClick = { tab = Tab.HELP },
                    icon = { Icon(Icons.Filled.Info, null) }, label = { Text(t.tabHelp) },
                )
            }
        },
    ) { padding ->
        // The window no longer shrinks for the keyboard (edge-to-edge), so the content has to make room.
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            tabStates.SaveableStateProvider(tab) {
                when (tab) {
                    Tab.HOME -> HomeScreen(
                        ui = ui, vm = vm,
                        onOpenList = { index -> listTab = index; tab = Tab.APPS },
                        onOpenHelp = { tab = Tab.HELP },
                        onDetail = { detail = it },
                    )
                    Tab.APPS -> AppsScreen(
                        ui = ui, vm = vm, listTab = listTab,
                        onListTab = { listTab = it },
                        onDetail = { detail = it },
                    )
                    Tab.TELEMETRY -> TelemetryScreen(ui = ui, vm = vm, onOpenHelp = { tab = Tab.HELP })
                    Tab.HELP -> HelpScreen(ui = ui, vm = vm)
                }
            }
        }
    }

    ui.progress?.let { ProgressDialog(it, onStop = vm::stopBatch) }

    ui.report?.let { report ->
        ReportDialog(
            report = report,
            ui = ui,
            onDismiss = vm::dismissReport,
            onOtherWays = {
                confirmHard = report.stubborn
                vm.dismissReport()
            },
        )
    }

    confirmRemove?.let { pkgs ->
        RemoveConfirmDialog(
            pkgs = pkgs, ui = ui,
            onConfirm = { confirmRemove = null; vm.remove(pkgs) },
            onDismiss = { confirmRemove = null },
        )
    }

    confirmHard?.let { pkgs ->
        OtherWaysDialog(
            pkgs = pkgs, ui = ui,
            onConfirm = { confirmHard = null; vm.switchOffHard(pkgs) },
            onDismiss = { confirmHard = null },
        )
    }

    detail?.let { pkg ->
        // Missing only while the phone is still being read, e.g. after Android restarted the app.
        val row = ui.rows[pkg]
        if (row != null) DetailSheet(
            row = row, ui = ui, vm = vm,
            onDismiss = { detail = null },
            onFreeze = { if (row.isCaution) caution = pkg to CautionAction.FREEZE else vm.freeze(listOf(pkg)) },
            onRemove = { if (row.isCaution) caution = pkg to CautionAction.REMOVE else confirmRemove = listOf(pkg) },
            onOtherWays = { if (row.isCaution) caution = pkg to CautionAction.OTHER_WAYS else confirmHard = listOf(pkg) },
        )
    }

    caution?.let { (pkg, action) ->
        AlertDialog(
            onDismissRequest = { caution = null },
            title = { Text(t.cautionTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ui.rows[pkg]?.label ?: pkg, fontWeight = FontWeight.SemiBold)
                    PackageName(pkg)
                    ui.rows[pkg]?.entry?.description(t.german)?.takeIf { it.isNotEmpty() }?.let { Text(it) }
                    Text(t.cautionBody)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    caution = null
                    when (action) {
                        CautionAction.FREEZE -> vm.freeze(listOf(pkg))
                        CautionAction.REMOVE -> confirmRemove = listOf(pkg)
                        CautionAction.OTHER_WAYS -> confirmHard = listOf(pkg)
                    }
                }) { Text(t.cautionConfirm) }
            },
            dismissButton = { TextButton(onClick = { caution = null }) { Text(t.cancel) } },
        )
    }
}

private enum class CautionAction { FREEZE, REMOVE, OTHER_WAYS }

@Composable
private fun ProgressDialog(progress: Progress, onStop: () -> Unit) {
    val t = LocalTxt.current
    AlertDialog(
        onDismissRequest = { },
        confirmButton = {
            if (progress.total > 1) {
                TextButton(onClick = onStop, enabled = !progress.stopping) {
                    Text(if (progress.stopping) t.stopping else t.stop)
                }
            }
        },
        title = { Text(t.progressTitle(progress.kind)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LinearProgressIndicator(
                    progress = { if (progress.total == 0) 0f else progress.done.toFloat() / progress.total },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("${progress.done + 1} / ${progress.total}", style = MaterialTheme.typography.labelLarge)
                PackageName(progress.current)
                Text(t.progressHint, style = MaterialTheme.typography.bodySmall)
            }
        },
    )
}

@Composable
internal fun ReportDialog(report: Report, ui: UiState, onDismiss: () -> Unit, onOtherWays: () -> Unit) {
    val t = LocalTxt.current
    val ignored = report.ignored
    val stubborn = report.stubborn
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t.reportTitle) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (line in t.reportLines(report)) Text(line)
                if (report.notDone > 0) Text(t.reportNotDone(report.notDone), fontWeight = FontWeight.SemiBold)
                if (ignored.isNotEmpty()) {
                    Text(t.reportIgnoredTitle(ignored.size), fontWeight = FontWeight.SemiBold)
                    Text(t.reportIgnoredBody, style = MaterialTheme.typography.bodyMedium)
                    for (r in ignored) FailureLine(ui.rows[r.pkg]?.label ?: r.pkg, r.pkg, r.phoneSays)
                }
                val chains = report.chains
                if (chains.isNotEmpty()) {
                    Text(t.reportChainsTitle, fontWeight = FontWeight.SemiBold)
                    for (r in chains) {
                        Column {
                            Text(ui.rows[r.pkg]?.label ?: r.pkg, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            PackageName(r.pkg)
                            for (a in r.attempts) Text(t.attemptLine(a), style = MaterialTheme.typography.bodySmall)
                            Text(t.outcome(r.outcome), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    val ownerWouldHelp = !ui.owner.isOwner &&
                        chains.any { it.outcome == Outcome.NEUTRALIZED || it.outcome == Outcome.NOTHING_WORKED }
                    if (ownerWouldHelp) Text(t.reportOwnerTip, style = MaterialTheme.typography.bodyMedium)
                    if (chains.any { it.outcome == Outcome.NEUTRALIZED }) {
                        Text(t.reportNeutralizedNote, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (report.failed.isNotEmpty()) {
                    Text(t.reportFailedTitle(report.failed.size), fontWeight = FontWeight.SemiBold)
                    for (r in report.failed) {
                        FailureLine(ui.rows[r.pkg]?.label ?: r.pkg, r.pkg, r.phoneSays.ifEmpty { t.outcome(r.outcome) })
                    }
                }
                if (report.count(Outcome.NOT_RESTORABLE) > 0) {
                    Text(t.reportNotRestorable(report.count(Outcome.NOT_RESTORABLE)), style = MaterialTheme.typography.bodyMedium)
                }
                if (report.count(Outcome.DEFAULT_APP) > 0) {
                    Text(t.reportDefaultApp(report.count(Outcome.DEFAULT_APP)), style = MaterialTheme.typography.bodyMedium)
                }
                if (report.count(Outcome.PROTECTED) > 0) {
                    Text(t.reportProtected(report.count(Outcome.PROTECTED)), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (stubborn.isNotEmpty()) TextButton(onClick = onOtherWays) { Text(t.tryOtherWays(stubborn.size)) }
            else TextButton(onClick = onDismiss) { Text(t.ok) }
        },
        dismissButton = {
            if (stubborn.isNotEmpty()) TextButton(onClick = onDismiss) { Text(t.notNow) }
        },
    )
}

@Composable
private fun FailureLine(label: String, pkg: String, phoneSays: String) {
    val t = LocalTxt.current
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        PackageName(pkg)
        if (phoneSays.isNotEmpty()) {
            Text(t.phoneSays(phoneSays), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun RemoveConfirmDialog(pkgs: List<String>, ui: UiState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val t = LocalTxt.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t.removeTitle(pkgs.size)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(t.removeBody)
                for (pkg in pkgs) {
                    Column {
                        Text(ui.rows[pkg]?.label ?: pkg, fontWeight = FontWeight.Medium)
                        PackageName(pkg)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(t.removeConfirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.cancel) } },
    )
}

/** Confirms the "other ways" and says up front which steps will run on this phone. */
@Composable
fun OtherWaysDialog(pkgs: List<String>, ui: UiState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val t = LocalTxt.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t.otherWaysTitle(pkgs.size)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(t.otherWaysBody)
                for (step in t.otherWaysSteps(ui.owner.isOwner)) Text(step, style = MaterialTheme.typography.bodyMedium)
                Text(t.otherWaysUndo, style = MaterialTheme.typography.bodySmall)
                for (pkg in pkgs) {
                    Column {
                        Text(ui.rows[pkg]?.label ?: pkg, fontWeight = FontWeight.Medium)
                        PackageName(pkg)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(t.otherWaysConfirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.cancel) } },
    )
}
