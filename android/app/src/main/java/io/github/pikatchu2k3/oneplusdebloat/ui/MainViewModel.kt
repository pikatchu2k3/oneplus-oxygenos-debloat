package io.github.pikatchu2k3.oneplusdebloat.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.pikatchu2k3.oneplusdebloat.core.ActionResult
import io.github.pikatchu2k3.oneplusdebloat.core.Catalog
import io.github.pikatchu2k3.oneplusdebloat.core.CatalogEntry
import io.github.pikatchu2k3.oneplusdebloat.core.CustomList
import io.github.pikatchu2k3.oneplusdebloat.core.DebloatEngine
import io.github.pikatchu2k3.oneplusdebloat.core.DriftEntry
import io.github.pikatchu2k3.oneplusdebloat.core.ListKind
import io.github.pikatchu2k3.oneplusdebloat.core.OpOutcome
import io.github.pikatchu2k3.oneplusdebloat.core.OpResult
import io.github.pikatchu2k3.oneplusdebloat.core.OpStatus
import io.github.pikatchu2k3.oneplusdebloat.core.Outcome
import io.github.pikatchu2k3.oneplusdebloat.core.OwnerSetup
import io.github.pikatchu2k3.oneplusdebloat.core.PkgState
import io.github.pikatchu2k3.oneplusdebloat.core.ShellUnavailableException
import io.github.pikatchu2k3.oneplusdebloat.core.isValidPackageName
import io.github.pikatchu2k3.oneplusdebloat.data.AndroidDeviceOwner
import io.github.pikatchu2k3.oneplusdebloat.data.AndroidPackageSource
import io.github.pikatchu2k3.oneplusdebloat.data.AppStore
import io.github.pikatchu2k3.oneplusdebloat.data.DefaultRole
import io.github.pikatchu2k3.oneplusdebloat.data.Installed
import io.github.pikatchu2k3.oneplusdebloat.shizuku.ShizukuBackend
import io.github.pikatchu2k3.oneplusdebloat.shizuku.ShizukuState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One line in an app list. */
data class AppRow(
    val pkg: String,
    val label: String,
    val state: PkgState,
    val isSystem: Boolean,
    val entry: CatalogEntry?,
    /** System base or locked system component: never frozen or removed. */
    val isProtected: Boolean,
    /** Replaceable core app (dialer, keyboard ...): allowed after a warning, one at a time. */
    val isCaution: Boolean = false,
    /** Set while this package is the phone's default for a job; freezing is refused until replaced. */
    val defaultRole: DefaultRole? = null,
) {
    /** May be ticked for a batch freeze. */
    val bulkSelectable: Boolean
        get() = state == PkgState.ACTIVE && !isProtected && !isCaution && defaultRole == null
}

/** An installed app offered in the "add to my list" picker. */
data class PickerApp(val pkg: String, val label: String, val isSystem: Boolean, val state: PkgState)

enum class BatchKind { FREEZE, REMOVE, RESET, REAPPLY, HARD }

data class Progress(
    val kind: BatchKind,
    val done: Int,
    val total: Int,
    val current: String,
    /** The user pressed stop; the current package is still finished. */
    val stopping: Boolean = false,
)

/**
 * What a batch did; shown in a result dialog. [notDone] counts the packages it did not get to because
 * the user stopped it or the connection was lost.
 */
data class Report(val kind: BatchKind, val results: List<ActionResult>, val notDone: Int = 0) {
    fun count(vararg outcomes: Outcome) = results.count { it.outcome in outcomes }
    val ignored: List<ActionResult> get() = results.filter { it.outcome == Outcome.FREEZE_IGNORED }
    val failed: List<ActionResult>
        get() = results.filter { it.isFailure && it.outcome != Outcome.FREEZE_IGNORED && it.attempts.isEmpty() }

    /** Packages the vendor will not let go the normal way: candidates for the "other ways". */
    val stubborn: List<String>
        get() = if (kind == BatchKind.HARD) emptyList()
        else results.filter { it.outcome == Outcome.FREEZE_IGNORED || it.outcome == Outcome.REMOVE_FAILED }.map { it.pkg }

    /** Results of the "other ways", step by step. */
    val chains: List<ActionResult> get() = results.filter { it.attempts.isNotEmpty() }
}

/** Where the device owner set-up stands, and the phone's last answer. */
data class OwnerUi(
    val isOwner: Boolean = false,
    val busy: Boolean = false,
    val lastResult: OwnerSetup.Result? = null,
    val phoneSays: String = "",
    /** Giving up device owner did not work (it stays set). */
    val releaseFailed: Boolean = false,
)

data class OpsReport(val blocking: Boolean, val results: List<OpResult>) {
    fun count(outcome: OpOutcome) = results.count { it.outcome == outcome }
    val refusedPackages: List<String>
        get() = results.filter { it.outcome == OpOutcome.REFUSED }.map { it.pkg }.distinct()
}

data class UiState(
    val shizuku: ShizukuState = ShizukuState.NOT_INSTALLED,
    val rows: Map<String, AppRow> = emptyMap(),
    val custom: List<String> = emptyList(),
    val journalFrozen: Set<String> = emptySet(),
    val journalRemoved: Set<String> = emptySet(),
    val journalHidden: Set<String> = emptySet(),
    val journalNeutralized: Set<String> = emptySet(),
    val owner: OwnerUi = OwnerUi(),
    /** Everything disabled / removed for the user on this phone, whoever did it. */
    val deviceFrozen: List<String> = emptyList(),
    val deviceRemoved: List<String> = emptyList(),
    val selected: Set<String> = emptySet(),
    val drift: List<DriftEntry> = emptyList(),
    val progress: Progress? = null,
    val report: Report? = null,
    val ops: List<OpStatus>? = null,
    val opsBusy: Boolean = false,
    val opsReport: OpsReport? = null,
    val log: List<String> = emptyList(),
    /** The "add apps" chooser is open; [picker] stays null until the apps are read. */
    val pickerOpen: Boolean = false,
    val picker: List<PickerApp>? = null,
    /** One-shot message for a snackbar. */
    val notice: Notice? = null,
    val loaded: Boolean = false,
) {
    val ready: Boolean get() = shizuku == ShizukuState.READY

    /** Everything this app switched off and "Reset everything" would undo. */
    val journalCount: Int
        get() = (journalFrozen + journalRemoved + journalHidden + journalNeutralized).size

    /** Unhiding goes through the device policy API, so as device owner it works without Shizuku. */
    fun canUndo(row: AppRow): Boolean = ready || (row.state == PkgState.HIDDEN && owner.isOwner)

    fun rowsOf(pkgs: List<String>): List<AppRow> = pkgs.mapNotNull { rows[it] }
}

enum class Message {
    NEEDS_SHELL,
    CONNECTION_LOST,

    /** Shizuku will not ask again; access has to be allowed inside its app. */
    ACCESS_DENIED,
    IMPORTED,
    IMPORT_FAILED,
    EXPORTED,
    EXPORT_FAILED,
    NOTHING_SELECTED,

    /** Packages that were not taken over into the custom list because they are locked. */
    LOCKED_LEFT_OUT,
    BACKGROUND_REPAIRED,
}

data class Notice(val message: Message, val count: Int = 0)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val catalog: Catalog = Catalog.parse(app.assets.open("catalog.json").bufferedReader().use { it.readText() })
    private val packages = AndroidPackageSource(app)
    private val store = AppStore(app)
    private val shizuku = ShizukuBackend(app)
    private val owner = AndroidDeviceOwner(app)
    private val userId = android.os.Process.myUid() / 100_000
    /** Never frozen or removed: the system base, Shizuku and this app itself - nobody could undo it. */
    private val protectedPackages: Set<String> = catalog.protectedPackages + app.packageName
    private val engine = DebloatEngine(
        shizuku, packages, store, protectedPackages, userId,
        isDefaultApp = { it in packages.defaultRoles() },
        owner = owner,
    )
    private val icons = object : LruCache<String, Bitmap>(ICON_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    private var refreshJob: Job? = null

    @Volatile
    private var stopRequested = false

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    val safeIds = catalog.ofKind(ListKind.SAFE).map { it.id }
    val optionalIds = catalog.ofKind(ListKind.OPTIONAL).map { it.id }
    /** The "caution" tab: replaceable core apps first, then the locked system parts. */
    val cautionIds = catalog.ofKind(ListKind.NEVER).sortedBy { it.locked }.map { it.id } + catalog.systemBase
    val userIdForCommands: Int get() = userId
    /** For `dpm set-device-owner` from a PC. */
    val ownerCommand: String get() = "adb shell " + OwnerSetup.command(userId, owner.component)

    init {
        viewModelScope.launch {
            shizuku.state.collect { s ->
                _ui.update { it.copy(shizuku = s) }
                if (s == ShizukuState.READY) {
                    if (_ui.value.ops == null) loadOps()
                    if (!store.opsRepaired) repairOps()
                }
            }
        }
        shizuku.start()
        refresh()
    }

    override fun onCleared() {
        shizuku.stop()
    }

    /** Re-reads everything that needs no shell: package states, journal, drift. */
    fun refresh() {
        shizuku.refresh()
        // Only the latest reading counts; an older one must not overwrite it when it finishes late.
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val read = withContext(Dispatchers.IO) { readPhone() }
            _ui.update {
                it.copy(
                    rows = read.rows,
                    custom = read.custom,
                    journalFrozen = store.frozen,
                    journalRemoved = store.removed,
                    journalHidden = store.hidden,
                    journalNeutralized = store.neutralized,
                    owner = it.owner.copy(isOwner = read.isOwner),
                    deviceFrozen = read.frozen,
                    deviceRemoved = read.removed,
                    drift = read.drift,
                    log = store.log,
                    selected = it.selected.filter { p -> read.rows[p]?.bulkSelectable == true }.toSet(),
                    loaded = true,
                )
            }
        }
    }

    private class Reading(
        val rows: Map<String, AppRow>,
        val custom: List<String>,
        val frozen: List<String>,
        val removed: List<String>,
        val drift: List<DriftEntry>,
        val isOwner: Boolean,
    )

    private fun readPhone(): Reading {
        val rows = buildRows()
        val byLabel = rows.values.sortedBy { it.label.lowercase() }
        return Reading(
            rows = rows,
            custom = store.custom.sortedBy { rows[it]?.label?.lowercase() ?: it },
            frozen = byLabel.filter { it.state == PkgState.FROZEN || it.state == PkgState.SUSPENDED }.map { it.pkg },
            removed = byLabel.filter { it.state == PkgState.REMOVED || it.state == PkgState.HIDDEN }.map { it.pkg },
            drift = engine.drift(),
            isOwner = owner.isOwner,
        )
    }

    private fun buildRows(): Map<String, AppRow> {
        val installed = packages.readAll()
        val roles = packages.defaultRoles()
        val ids = LinkedHashSet<String>()
        ids += catalog.packages.map { it.id }
        ids += catalog.systemBase
        ids += store.custom
        ids += store.frozen
        ids += store.removed
        ids += store.hidden
        ids += store.neutralized
        // Also everything that is already disabled or removed on this phone - by the PC script,
        // Canta, the user or the factory - so the counters and the "Off" tab show the real picture.
        val own = getApplication<Application>().packageName
        for ((pkg, app) in installed) {
            if (pkg != own && app.state != PkgState.ACTIVE && isValidPackageName(pkg)) ids += pkg
        }
        return ids.associateWith { pkg -> rowOf(pkg, installed[pkg], roles[pkg]) }
    }

    private fun rowOf(pkg: String, app: Installed?, role: DefaultRole?): AppRow {
        val entry = catalog.find(pkg)
        return AppRow(
            pkg = pkg,
            label = app?.let { packages.labelOf(it.info) }?.takeIf { it.isNotBlank() && it != pkg }
                ?: entry?.name?.takeIf { it.isNotBlank() } ?: pkg,
            state = app?.state ?: PkgState.NOT_PRESENT,
            isSystem = app?.isSystem == true,
            entry = entry,
            isProtected = pkg in protectedPackages,
            isCaution = entry?.kind == ListKind.NEVER && !entry.locked,
            defaultRole = role,
        )
    }

    /** The icon if it was loaded before; spares a placeholder flashing by while scrolling. */
    fun cachedIcon(pkg: String): Bitmap? = icons.get(pkg)

    fun iconOf(pkg: String): Bitmap? {
        cachedIcon(pkg)?.let { return it }
        val info = packages.infoOf(pkg) ?: return null
        return try {
            info.loadIcon(getApplication<Application>().packageManager).toBitmap(ICON_PX, ICON_PX)
                .also { icons.put(pkg, it) }
        } catch (_: Exception) {
            null
        }
    }

    fun requestShizukuPermission() {
        if (!shizuku.requestPermission()) notify(Message.ACCESS_DENIED)
    }

    fun reconnectShizuku() = shizuku.reconnect()

    /** Call once [notice] was shown; a newer one stays. */
    fun consumeNotice(notice: Notice) = _ui.update { if (it.notice === notice) it.copy(notice = null) else it }
    private fun notify(message: Message, count: Int = 0) = _ui.update { it.copy(notice = Notice(message, count)) }
    fun dismissReport() = _ui.update { it.copy(report = null) }
    fun dismissOpsReport() = _ui.update { it.copy(opsReport = null) }

    // ---- selection

    fun toggle(pkg: String) = _ui.update {
        it.copy(selected = if (pkg in it.selected) it.selected - pkg else it.selected + pkg)
    }

    fun selectAllActive(pkgs: List<String>) = _ui.update { s ->
        s.copy(selected = s.selected + pkgs.filter { p -> s.rows[p]?.bulkSelectable == true })
    }

    fun clearSelection() = _ui.update { it.copy(selected = emptySet()) }
    fun deselect(pkgs: Collection<String>) = _ui.update { it.copy(selected = it.selected - pkgs.toSet()) }

    /** Everything from the given lists that is still active and may be frozen in a batch. */
    fun bulkCandidates(safe: Boolean, optional: Boolean, custom: Boolean): List<String> {
        val s = _ui.value
        val ids = LinkedHashSet<String>()
        if (safe) ids += safeIds
        if (optional) ids += optionalIds
        if (custom) ids += s.custom
        return ids.filter { s.rows[it]?.bulkSelectable == true }
    }

    // ---- actions that need the shell

    fun freeze(pkgs: Collection<String>) = batch(BatchKind.FREEZE, pkgs.toList()) { engine.freeze(it) }
    fun remove(pkgs: Collection<String>) = batch(BatchKind.REMOVE, pkgs.toList()) { engine.remove(it) }
    /** The "other ways": remove, hide as device owner, neutralize - stops at the first that works. */
    fun switchOffHard(pkgs: Collection<String>) = batch(BatchKind.HARD, pkgs.toList()) { engine.switchOffHard(it) }

    /** Release, bring back or unhide - whichever way the package was switched off. */
    fun undo(pkg: String) {
        val row = _ui.value.rows[pkg]
        val needsShell = row == null || !_ui.value.canUndo(row)
        batch(BatchKind.RESET, listOf(pkg), silent = true, needsShell = needsShell) { engine.undo(it) }
    }

    fun resetAll() = batch(BatchKind.RESET, engine.journalAll) { engine.undo(it) }

    /** Switches off again, the same way as before, whatever an update brought back. */
    fun reapplyDrift() = batch(BatchKind.REAPPLY, _ui.value.drift.map { it.pkg }) { engine.reapply(it) }

    /** The other answer to an update bringing apps back: leave them on and stop asking. */
    fun keepDrift() {
        val pkgs = _ui.value.drift.map { it.pkg }
        viewModelScope.launch {
            val left = withContext(Dispatchers.IO) {
                pkgs.count { pkg ->
                    try {
                        engine.keep(pkg)
                        false
                    } catch (_: ShellUnavailableException) {
                        true
                    }
                }
            }
            if (left > 0) notify(Message.NEEDS_SHELL)
            refresh()
        }
    }

    /** Ends the running batch after the package it is working on. */
    fun stopBatch() {
        stopRequested = true
        _ui.update { it.copy(progress = it.progress?.copy(stopping = true)) }
    }

    // ---- device owner (optional, for the "other ways")

    /** `dpm set-device-owner` through Shizuku; success only counts if Android then says we are owner. */
    fun setupOwner() {
        if (!shizuku.isReady) {
            notify(Message.NEEDS_SHELL)
            return
        }
        if (_ui.value.owner.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(owner = it.owner.copy(busy = true, releaseFailed = false)) }
            val raw = try {
                withContext(Dispatchers.IO) { shizuku.exec(OwnerSetup.command(userId, owner.component)).output.trim() }
            } catch (_: ShellUnavailableException) {
                notify(Message.CONNECTION_LOST)
                null
            }
            val isOwner = owner.isOwner
            val result = when {
                raw == null -> null
                isOwner -> OwnerSetup.Result.OK
                else -> OwnerSetup.classify(raw).let { if (it == OwnerSetup.Result.OK) OwnerSetup.Result.OTHER else it }
            }
            if (raw != null) store.appendLog("${now()}  DEVICE_OWNER ${result ?: ""}  (${raw.lineSequence().firstOrNull().orEmpty()})")
            _ui.update {
                it.copy(owner = OwnerUi(isOwner = isOwner, lastResult = result, phoneSays = raw.orEmpty()), log = store.log)
            }
        }
    }

    /** Shows every app hidden by us first, then gives up device owner. Needs no Shizuku. */
    fun releaseOwner() {
        if (_ui.value.owner.busy) return
        viewModelScope.launch {
            _ui.update { it.copy(owner = it.owner.copy(busy = true)) }
            val results = withContext(Dispatchers.IO) {
                store.hidden.toList().map { pkg ->
                    try {
                        engine.undo(pkg)
                    } catch (_: ShellUnavailableException) {
                        ActionResult(pkg, Outcome.RESTORE_FAILED)
                    }
                }
            }
            withContext(Dispatchers.IO) { results.filter { it.changedSomething || it.isFailure }.forEach(::log) }
            // Never give up device owner while an app is still hidden - nobody could bring it back.
            val released = store.hidden.isEmpty() && withContext(Dispatchers.IO) { owner.release() }
            _ui.update {
                it.copy(
                    owner = OwnerUi(isOwner = owner.isOwner, releaseFailed = !released),
                    report = if (results.isEmpty()) it.report else Report(BatchKind.RESET, results),
                )
            }
            refresh()
        }
    }

    private fun batch(
        kind: BatchKind,
        pkgs: List<String>,
        silent: Boolean = false,
        needsShell: Boolean = true,
        action: suspend (String) -> ActionResult,
    ) {
        if (pkgs.isEmpty()) {
            notify(Message.NOTHING_SELECTED)
            return
        }
        if (needsShell && !shizuku.isReady) {
            notify(Message.NEEDS_SHELL)
            return
        }
        if (_ui.value.progress != null) return
        stopRequested = false
        viewModelScope.launch {
            val results = mutableListOf<ActionResult>()
            try {
                for ((i, pkg) in pkgs.withIndex()) {
                    if (stopRequested) break
                    _ui.update { it.copy(progress = Progress(kind, i, pkgs.size, pkg, stopRequested)) }
                    results += withContext(Dispatchers.IO) {
                        action(pkg).also { if (it.changedSomething || it.isFailure) log(it) }
                    }
                }
            } catch (_: ShellUnavailableException) {
                notify(Message.CONNECTION_LOST)
            }
            _ui.update {
                it.copy(
                    progress = null,
                    // What was not reached stays ticked, so the batch can be continued.
                    selected = it.selected - results.map { r -> r.pkg }.toSet(),
                    report = if (results.isEmpty() || (silent && results.none { r -> r.isFailure })) it.report
                    else Report(kind, results, notDone = pkgs.size - results.size),
                )
            }
            refresh()
            if (_ui.value.ops != null) loadOps()
        }
    }

    private fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    private fun log(r: ActionResult) {
        val extra = if (r.phoneSays.isNotEmpty()) "  (${r.phoneSays})" else ""
        val steps = if (r.attempts.isEmpty()) "" else "  [" + r.attempts.joinToString(" ") {
            "${it.way}:" + when {
                it.ok -> "ok"
                it.skipped -> "skip"
                else -> "no"
            }
        } + "]"
        store.appendLog("${now()}  ${r.outcome}  ${r.pkg}$steps$extra")
    }

    fun clearLog() {
        store.clearLog()
        _ui.update { it.copy(log = emptyList()) }
    }

    // ---- app-ops (telemetry lock)

    fun loadOps() {
        if (!shizuku.isReady || _ui.value.opsBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(opsBusy = true) }
            val list = try {
                withContext(Dispatchers.IO) {
                    catalog.appOpsPackages.flatMap { pkg -> catalog.appOps.map { op -> engine.readOp(pkg, op) } }
                }
            } catch (_: ShellUnavailableException) {
                null
            }
            _ui.update { it.copy(ops = list ?: it.ops, opsBusy = false) }
        }
    }

    fun setOps(block: Boolean) {
        if (!shizuku.isReady) {
            notify(Message.NEEDS_SHELL)
            return
        }
        if (_ui.value.opsBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(opsBusy = true) }
            val results = try {
                withContext(Dispatchers.IO) {
                    catalog.appOpsPackages.flatMap { pkg -> catalog.appOps.map { op -> engine.setOp(pkg, op, block) } }
                }
            } catch (_: ShellUnavailableException) {
                notify(Message.CONNECTION_LOST)
                null
            }
            _ui.update { it.copy(opsBusy = false, opsReport = results?.let { r -> OpsReport(block, r) }) }
            loadOps()
        }
    }

    /** Once per phone: lifts background limits that earlier versions left behind when releasing apps. */
    private fun repairOps() {
        viewModelScope.launch {
            val repaired = try {
                withContext(Dispatchers.IO) {
                    val ops = (DebloatEngine.NEUTRALIZE_OPS + catalog.appOps).distinct()
                    engine.repairDefaultModes(ops, catalog.appOpsPackages).also { pkgs ->
                        for (pkg in pkgs) store.appendLog("${now()}  BACKGROUND_REPAIRED  $pkg")
                        store.markOpsRepaired()
                    }
                }
            } catch (_: ShellUnavailableException) {
                return@launch   // next time
            }
            if (repaired.isNotEmpty()) {
                _ui.update { it.copy(log = store.log) }
                notify(Message.BACKGROUND_REPAIRED, repaired.size)
            }
        }
    }

    // ---- custom list

    fun openPicker() {
        _ui.update { it.copy(pickerOpen = true) }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                packages.readAll().filterKeys { it !in protectedPackages && isValidPackageName(it) }
                    .map { (pkg, app) -> PickerApp(pkg, packages.labelOf(app.info), app.isSystem, app.state) }
                    .sortedBy { it.label.lowercase() }
            }
            _ui.update { if (it.pickerOpen) it.copy(picker = apps) else it }
        }
    }

    fun closePicker() = _ui.update { it.copy(pickerOpen = false, picker = null) }

    fun addCustom(pkgs: Collection<String>) {
        val allowed = pkgs.filter { isValidPackageName(it) && it !in protectedPackages }
        store.addCustom(allowed)
        if (allowed.size < pkgs.size) notify(Message.LOCKED_LEFT_OUT, pkgs.size - allowed.size)
        refresh()
    }

    fun removeCustom(pkg: String) {
        store.removeCustom(pkg)
        _ui.update { it.copy(selected = it.selected - pkg) }
        refresh()
    }

    fun exportCustom(target: Uri) {
        viewModelScope.launch {
            val ok = onFile {
                val out = resolver.openOutputStream(target) ?: throw IOException("no stream")
                out.use { it.write(CustomList.encode(store.custom).toByteArray()) }
                true
            }
            notify(if (ok == true) Message.EXPORTED else Message.EXPORT_FAILED)
        }
    }

    fun importCustom(source: Uri) {
        viewModelScope.launch {
            val names = onFile {
                val input = resolver.openInputStream(source) ?: throw IOException("no stream")
                CustomList.decode(input.use { readLimited(it) }.decodeToString())
            }.orEmpty()
            val allowed = names.filter { it !in protectedPackages }
            if (allowed.isEmpty()) {
                notify(Message.IMPORT_FAILED)
            } else {
                store.addCustom(allowed)
                notify(Message.IMPORTED, allowed.size)
                refresh()
            }
        }
    }

    private val resolver get() = getApplication<Application>().contentResolver

    /** Runs [work] off the main thread; null if the file could not be read, written or understood. */
    private suspend fun <T> onFile(work: () -> T): T? = withContext(Dispatchers.IO) {
        try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** A list is a few kilobytes; whatever is much larger was picked by mistake and is not read whole. */
    private fun readLimited(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            if (out.size() > MAX_IMPORT_BYTES) throw IOException("file too large")
        }
    }

    private companion object {
        const val ICON_PX = 128
        const val ICON_CACHE_KB = 16 * 1024
        const val MAX_IMPORT_BYTES = 1_000_000
    }
}
