package io.github.pikatchu2k3.oneplusdebloat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pikatchu2k3.oneplusdebloat.core.ListKind
import io.github.pikatchu2k3.oneplusdebloat.core.PkgState
import io.github.pikatchu2k3.oneplusdebloat.shizuku.ShizukuBackend

/** Everything about one package: what it is, where it stands, and what can be done with it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailSheet(
    row: AppRow,
    ui: UiState,
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onFreeze: () -> Unit,
    onRemove: () -> Unit,
    onOtherWays: () -> Unit,
) {
    val t = LocalTxt.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val user = vm.userIdForCommands
    val inCustom = row.pkg in ui.custom
    // Locked system parts never; anything that is the phone's current default app not until replaced.
    val canSwitchOff = !row.isProtected && row.defaultRole == null

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(row.pkg, row.label, vm, size = 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    PackageName(row.pkg)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StateChip(row.state)
                val scheme = MaterialTheme.colorScheme
                when {
                    row.isProtected -> Pill(t.locked, scheme.errorContainer, scheme.onErrorContainer)
                    row.isCaution -> Pill(t.listCaution, scheme.errorContainer, scheme.onErrorContainer)
                    row.entry?.kind == ListKind.SAFE -> Pill(t.listSafe, scheme.secondaryContainer, scheme.onSecondaryContainer)
                    row.entry?.kind == ListKind.OPTIONAL -> Pill(t.listOptional, scheme.secondaryContainer, scheme.onSecondaryContainer)
                }
                if (inCustom) Pill(t.listCustom, scheme.secondaryContainer, scheme.onSecondaryContainer)
                if (row.isSystem) Pill(t.systemApp, scheme.surfaceVariant, scheme.onSurfaceVariant)
                row.defaultRole?.let { Pill(t.defaultRole(it), scheme.errorContainer, scheme.onErrorContainer) }
            }

            val description = row.entry?.description(t.german).orEmpty()
            Text(
                when {
                    description.isNotEmpty() -> description
                    row.pkg == ShizukuBackend.SHIZUKU_PACKAGE -> t.shizukuDescription
                    row.pkg in vm.catalog.systemBase -> t.criticalDescription
                    else -> t.noDescription
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(t.stateExplanation(row.state), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            // ---- actions
            val installed = row.state == PkgState.ACTIVE || row.state == PkgState.FROZEN || row.state == PkgState.SUSPENDED
            if (installed) {
                val hint = when {
                    row.isProtected -> t.protectedHint
                    row.defaultRole != null -> t.defaultHint(row.defaultRole)
                    row.isCaution && row.state == PkgState.ACTIVE -> t.cautionHint
                    else -> null
                }
                if (hint != null) {
                    Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when (row.state) {
                    PkgState.ACTIVE -> if (canSwitchOff) {
                        Button(onClick = { onDismiss(); onFreeze() }, enabled = ui.ready) { Text(t.freeze) }
                        if (row.isSystem) {
                            OutlinedButton(onClick = { onDismiss(); onRemove() }, enabled = ui.ready) { Text(t.remove) }
                        }
                        OutlinedButton(onClick = { onDismiss(); onOtherWays() }, enabled = ui.ready) { Text(t.otherWays) }
                    }
                    PkgState.FROZEN -> {
                        Button(onClick = { vm.undo(row.pkg); onDismiss() }, enabled = ui.ready) { Text(t.thaw) }
                        if (canSwitchOff && row.isSystem) {
                            OutlinedButton(onClick = { onDismiss(); onRemove() }, enabled = ui.ready) { Text(t.remove) }
                        }
                    }
                    PkgState.SUSPENDED -> {
                        Button(onClick = { vm.undo(row.pkg); onDismiss() }, enabled = ui.ready) { Text(t.thaw) }
                        if (canSwitchOff) {
                            // Worth another try later, e.g. once device owner is set up.
                            OutlinedButton(onClick = { onDismiss(); onOtherWays() }, enabled = ui.ready) { Text(t.otherWays) }
                        }
                    }
                    PkgState.REMOVED, PkgState.HIDDEN ->
                        Button(onClick = { vm.undo(row.pkg); onDismiss() }, enabled = ui.canUndo(row)) { Text(t.restore) }
                    PkgState.NOT_PRESENT -> Unit
                }
                if (installed) {
                    FilledTonalButton(onClick = { openAppSettings(context, row.pkg) }) { Text(t.systemSettings) }
                }
                if (inCustom) TextButton(onClick = { vm.removeCustom(row.pkg); onDismiss() }) { Text(t.removeFromList) }
            }
            if (row.state == PkgState.ACTIVE && canSwitchOff) {
                Text(if (row.isSystem) t.freezeVsRemove else t.userAppHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // ---- without Shizuku: how to do the same by hand
            if (!ui.canUndo(row) && row.state != PkgState.NOT_PRESENT) {
                val command = when (row.state) {
                    PkgState.ACTIVE -> if (!canSwitchOff) null else "adb shell pm disable-user --user $user ${row.pkg}"
                    PkgState.FROZEN -> "adb shell pm enable --user $user ${row.pkg}"
                    PkgState.REMOVED -> "adb shell pm install-existing --user $user ${row.pkg}"
                    PkgState.SUSPENDED -> "adb shell pm unsuspend --user $user ${row.pkg}"
                    // Only the device owner (this app) or root can unhide.
                    PkgState.HIDDEN, PkgState.NOT_PRESENT -> null
                }
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(t.manualTitle, fontWeight = FontWeight.SemiBold)
                    Text(t.manualBody, style = MaterialTheme.typography.bodyMedium)
                    if (command != null) {
                        Text(command, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        CopyButton(command)
                    }
                }
            }
        }
    }
}
