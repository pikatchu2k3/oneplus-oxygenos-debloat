package io.github.pikatchu2k3.oneplusdebloat

import io.github.pikatchu2k3.oneplusdebloat.core.runShell
import io.github.pikatchu2k3.oneplusdebloat.data.AppStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShellAndStoreTest {
    @get:Rule
    val dir = TemporaryFolder()

    @Test
    fun commandsReturnExitCodeAndBothOutputs() {
        assertEquals("3\nout\nerr\n", runShell("echo out; echo err >&2; exit 3"))
    }

    @Test
    fun moreOutputThanAPipeHoldsIsNoProblem() {
        assertEquals(300_002, runShell("head -c 300000 /dev/zero | tr '\\0' x").length)
    }

    @Test
    fun aHangingCommandIsGivenUp() {
        val start = System.nanoTime()
        assertTrue(runShell("exec sleep 30", timeoutMs = 300).startsWith("-1\n"))
        assertTrue((System.nanoTime() - start) / 1_000_000 < 10_000)
    }

    @Test
    fun theJournalSurvivesARestart() {
        val file = dir.root.resolve("state.json")
        AppStore(file).apply {
            markFrozen("com.a")
            markHidden("com.b")
            addCustom(listOf("com.c"))
        }
        val again = AppStore(file)
        assertEquals(setOf("com.a"), again.frozen)
        assertEquals(setOf("com.b"), again.hidden)
        assertEquals(setOf("com.c"), again.custom)
    }

    @Test
    fun anUnreadableJournalIsKeptForARescue() {
        val file = dir.root.resolve("state.json").apply { writeText("{\"frozen\":[\"com.a\"") }
        AppStore(file).markFrozen("com.b")
        assertEquals("{\"frozen\":[\"com.a\"", dir.root.resolve("state.json.broken").readText())
        assertEquals(setOf("com.b"), AppStore(file).frozen)
    }
}
