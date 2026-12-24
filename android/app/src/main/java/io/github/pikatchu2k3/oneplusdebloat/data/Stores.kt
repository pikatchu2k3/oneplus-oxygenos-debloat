package io.github.pikatchu2k3.oneplusdebloat.data

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import io.github.pikatchu2k3.oneplusdebloat.core.Journal
import io.github.pikatchu2k3.oneplusdebloat.core.PackageSource
import io.github.pikatchu2k3.oneplusdebloat.core.PkgState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class DefaultRole { KEYBOARD, DIALER, SMS, LAUNCHER }

/** Reads package states through the normal PackageManager; needs no special rights. */
class AndroidPackageSource(context: Context) : PackageSource {
    private val context: Context = context.applicationContext
    private val pm: PackageManager = context.applicationContext.packageManager

    private val labels = ConcurrentHashMap<String, String>()

    override fun stateOf(pkg: String): PkgState = stateOf(infoOf(pkg))

    private fun stateOf(info: ApplicationInfo?, visible: (String) -> Boolean = ::isVisible): PkgState {
        if (info == null) return PkgState.NOT_PRESENT
        if (info.flags and ApplicationInfo.FLAG_INSTALLED == 0) return PkgState.REMOVED
        if (!info.enabled) return PkgState.FROZEN
        if (info.flags and ApplicationInfo.FLAG_SUSPENDED != 0) return PkgState.SUSPENDED
        // A hidden package is still "installed", but only shows up when uninstalled ones are included.
        return if (visible(info.packageName)) PkgState.ACTIVE else PkgState.HIDDEN
    }

    override fun isSystemApp(pkg: String): Boolean =
        infoOf(pkg)?.let { it.flags and ApplicationInfo.FLAG_SYSTEM != 0 } == true

    override fun sharesUid(pkg: String): Boolean {
        val uid = infoOf(pkg)?.uid ?: return true
        if (uid % PER_USER_RANGE < Process.FIRST_APPLICATION_UID) return true
        return (pm.getPackagesForUid(uid)?.size ?: 0) != 1
    }

    /** Every package known to the phone with its state, read in one go instead of one call per package. */
    fun readAll(): Map<String, Installed> {
        val visible = pm.getInstalledApplications(0).mapTo(HashSet()) { it.packageName }
        return pm.getInstalledApplications(PackageManager.MATCH_UNINSTALLED_PACKAGES)
            .associate { info -> info.packageName to Installed(info, stateOf(info) { it in visible || isVisible(it) }) }
    }

    private fun isVisible(pkg: String): Boolean = try {
        pm.getApplicationInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Also finds packages that were removed for the user but still sit in the system image. */
    fun infoOf(pkg: String): ApplicationInfo? = try {
        pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /** Reading a label opens the app's resources, which is slow; it is kept until the language changes. */
    fun labelOf(info: ApplicationInfo): String =
        labels.getOrPut(Locale.getDefault().toLanguageTag() + " " + info.packageName) { info.loadLabel(pm).toString() }

    /**
     * The packages that currently do a job as the phone's default app.
     * Freezing the default keyboard, dialer, SMS app or launcher can lock the user out.
     */
    fun defaultRoles(): Map<String, DefaultRole> {
        val roles = LinkedHashMap<String, DefaultRole>()
        // One by one: if a lookup fails on some phone, the others must still protect their app.
        fun add(role: DefaultRole, lookup: () -> List<String?>) {
            val found = try {
                lookup()
            } catch (_: Exception) {
                emptyList()
            }
            for (pkg in found.filterNotNull()) if (pkg.isNotEmpty()) roles.putIfAbsent(pkg, role)
        }
        add(DefaultRole.KEYBOARD) {
            listOf(
                Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                    ?.substringBefore('/'),
            )
        }
        add(DefaultRole.DIALER) {
            listOf((context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage)
        }
        add(DefaultRole.SMS) { listOf(Telephony.Sms.getDefaultSmsPackage(context)) }
        add(DefaultRole.LAUNCHER) { launchers() }
        return roles
    }

    /** The default launcher - or every launcher while the user has not settled on one of several. */
    private fun launchers(): List<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val current = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        return if (current != null && current != CHOOSER) listOf(current)
        else pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.packageName }
    }

    private companion object {
        /** Android answers with its own "choose an app" dialog when there is no default. */
        const val CHOOSER = "android"
        const val PER_USER_RANGE = 100_000
    }
}

/** A package as the phone reports it, together with what that means for this app. */
class Installed(val info: ApplicationInfo, val state: PkgState) {
    val isSystem: Boolean get() = info.flags and ApplicationInfo.FLAG_SYSTEM != 0
}

@Serializable
private data class Saved(
    val frozen: Set<String> = emptySet(),
    val removed: Set<String> = emptySet(),
    val hidden: Set<String> = emptySet(),
    val neutralized: Set<String> = emptySet(),
    val custom: Set<String> = emptySet(),
    val log: List<String> = emptyList(),
    /** App-ops left on "default" by versions up to 0.3.3 were looked for and repaired. */
    val opsRepaired: Boolean = false,
)

/** Journal, custom list and a short activity log, kept in one small JSON file. */
class AppStore(private val file: File) : Journal {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var saved: Saved = load()

    constructor(context: Context) : this(File(context.applicationContext.filesDir, "state.json"))

    override val frozen: Set<String> get() = saved.frozen
    override val removed: Set<String> get() = saved.removed
    override val hidden: Set<String> get() = saved.hidden
    override val neutralized: Set<String> get() = saved.neutralized
    val custom: Set<String> get() = saved.custom
    val log: List<String> get() = saved.log
    val opsRepaired: Boolean get() = saved.opsRepaired

    override fun markFrozen(pkg: String) = update { it.copy(frozen = it.frozen + pkg) }
    override fun unmarkFrozen(pkg: String) = update { it.copy(frozen = it.frozen - pkg) }
    override fun markRemoved(pkg: String) = update { it.copy(removed = it.removed + pkg) }
    override fun unmarkRemoved(pkg: String) = update { it.copy(removed = it.removed - pkg) }
    override fun markHidden(pkg: String) = update { it.copy(hidden = it.hidden + pkg) }
    override fun unmarkHidden(pkg: String) = update { it.copy(hidden = it.hidden - pkg) }
    override fun markNeutralized(pkg: String) = update { it.copy(neutralized = it.neutralized + pkg) }
    override fun unmarkNeutralized(pkg: String) = update { it.copy(neutralized = it.neutralized - pkg) }

    fun addCustom(pkgs: Collection<String>) = update { it.copy(custom = it.custom + pkgs) }
    fun removeCustom(pkg: String) = update { it.copy(custom = it.custom - pkg) }

    fun appendLog(line: String) = update { it.copy(log = (it.log + line).takeLast(MAX_LOG)) }
    fun clearLog() = update { it.copy(log = emptyList()) }
    fun markOpsRepaired() = update { it.copy(opsRepaired = true) }

    @Synchronized
    private fun update(change: (Saved) -> Saved) {
        val next = change(saved)
        if (next == saved) return
        saved = next
        try {
            val tmp = File(file.parentFile, file.name + ".tmp")
            FileOutputStream(tmp).use {
                it.write(json.encodeToString(Saved.serializer(), next).toByteArray())
                // On disk before it replaces the old file, or a sudden power-off could leave an empty one.
                it.fd.sync()
            }
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
            // Keeping the state in memory is the best we can do if the disk is full.
        }
    }

    private fun load(): Saved = try {
        if (file.exists()) json.decodeFromString(Saved.serializer(), file.readText()) else Saved()
    } catch (_: Exception) {
        // This file is the only record of what was switched off: keep the unreadable one for a rescue.
        file.renameTo(File(file.parentFile, file.name + ".broken"))
        Saved()
    }

    private companion object {
        const val MAX_LOG = 300
    }
}
