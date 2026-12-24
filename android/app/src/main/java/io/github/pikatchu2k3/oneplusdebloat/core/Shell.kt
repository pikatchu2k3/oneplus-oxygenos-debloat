package io.github.pikatchu2k3.oneplusdebloat.core

import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/** Result of one shell command run with adb-shell rights. */
data class ShellResult(val exitCode: Int, val output: String) {
    /** First non-blank line, for showing "the phone says: ..." to the user. */
    val firstLine: String
        get() = output.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: ""
}

/**
 * Something that can run commands with the rights of `adb shell`.
 * Shizuku is the first implementation; wireless ADB will be the second.
 */
interface ShellExecutor {
    /** True if commands can be run right now. */
    val isReady: Boolean

    /** Runs the command. Throws [ShellUnavailableException] if the backend went away. */
    suspend fun exec(command: String): ShellResult
}

class ShellUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Where a package stands for the current user. */
enum class PkgState {
    /** Not part of this phone's system image and not installed. */
    NOT_PRESENT,

    /** Removed for the user with `pm uninstall -k --user`; the system copy is still there. */
    REMOVED,
    ACTIVE,

    /** Disabled (`pm disable-user`), by this app or by anything else. */
    FROZEN,

    /**
     * Hidden for the user (device owner, `DevicePolicyManager.setApplicationHidden`). Like REMOVED:
     * the app is gone for the user, the copy in the system and the data stay.
     */
    HIDDEN,

    /**
     * Suspended (`pm suspend`): installed and enabled, but it cannot be opened. Used as the last
     * resort when the vendor blocks freezing and removing; Digital Wellbeing's "pause app" ends up here too.
     */
    SUSPENDED,
}

/**
 * Runs "sh -c <command>" and returns "<exit code>\n<stdout and stderr>". A command that hangs is killed
 * after [timeoutMs], so that a batch reports it and goes on instead of waiting forever.
 */
fun runShell(command: String, timeoutMs: Long = 60_000): String = try {
    val process = ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start()
    process.outputStream.close()
    val output = FutureTask { process.inputStream.bufferedReader().use { it.readText() } }
    Thread(output, "shell-output").start()
    if (process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
        "${process.exitValue()}\n${output.get(5, TimeUnit.SECONDS)}"
    } else {
        process.destroyForcibly()
        "-1\nNo answer after ${timeoutMs / 1000} s"
    }
} catch (e: Exception) {
    "-1\n${e.javaClass.simpleName}: ${e.message}"
}

/** Read-only view of the installed packages. Works without any special rights. */
interface PackageSource {
    fun stateOf(pkg: String): PkgState

    /**
     * Part of the system image. Only these leave a copy behind when removed for the user; removing
     * any other app deletes it for good, and `pm install-existing` cannot bring it back.
     */
    fun isSystemApp(pkg: String): Boolean

    /** Runs under a platform uid or one shared with other packages: a uid-wide setting would hit all of them. */
    fun sharesUid(pkg: String): Boolean
}

private val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

/**
 * Device owner rights of this app (`dpm set-device-owner`). A device owner may hide any app through
 * the device policy API - a different code path from the shell commands that some vendors block.
 */
interface DeviceOwner {
    val isOwner: Boolean

    /** Hides or shows the package. Returns the system's reason on failure, null otherwise. */
    fun setHidden(pkg: String, hidden: Boolean): String?
}

/** Package names are pasted into shell commands, so nothing else may get through. */
fun isValidPackageName(name: String): Boolean = name.length <= 255 && PACKAGE_NAME.matches(name)
