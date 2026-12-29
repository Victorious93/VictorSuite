package com.termux.victor.pc

import com.termux.victor.pc.agent.PcAgentSocketDir
import com.termux.victor.pc.agent.PcAgentSocketDir.PathState
import com.termux.victor.pc.agent.PcAgentSocketDir.Plan
import com.termux.victor.pc.agent.PcAgentSocketDir.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcAgentSocketDirTest {
    private val uid = 10123
    private val parent = PathState(true, isDirectory = true, ownerUid = uid, mode = 0b111_101_101) // 0755
    private val goodDir = PathState(true, isDirectory = true, ownerUid = uid, mode = 448)
    private val socket = PathState(true, isSocket = true, ownerUid = uid, mode = 384)

    private fun run(vararg steps: Step) = Plan.Run(steps.toList())
    private fun refused(p: Plan) = p is Plan.Refuse
    private fun plan(dir: PathState, sock: PathState = PathState.MISSING, par: PathState = parent, u: Int = uid) =
        PcAgentSocketDir.plan(u, par, dir, sock)

    @Test fun socketPathUsesThePlanLocation() {
        val prefix = "/data/data/com.termux/files/usr"
        assertEquals("$prefix/var/run/victorpc/agent.sock", PcAgentSocketDir.socketPath(prefix))
        assertEquals("$prefix/var/run/victorpc", PcAgentSocketDir.socketDir(prefix))
    }

    @Test fun unsafeOrTooLongPrefixGivesNoPath() {
        for (p in listOf("", "usr", "/a/../b", "/a/./b", "/a/b/", "/a b", "/a;b", "/a\nb", "/")) {
            assertNull("prefix <$p>", PcAgentSocketDir.socketPath(p))
        }
        val long = "/" + "a".repeat(100)
        assertNull(PcAgentSocketDir.socketPath(long))
        assertNull(PcAgentSocketDir.socketDir(long))
    }

    @Test fun pathLengthLimitIsInBytesAndExact() {
        val suffixLen = "/var/run/victorpc/agent.sock".length
        val fits = "/" + "a".repeat(PcAgentSocketDir.MAX_SOCKET_PATH_BYTES - suffixLen - 1)
        assertEquals(PcAgentSocketDir.MAX_SOCKET_PATH_BYTES, PcAgentSocketDir.socketPath(fits)!!.length)
        assertNull(PcAgentSocketDir.socketPath(fits + "a"))
    }

    @Test fun missingDirectoryIsCreated() {
        assertEquals(run(Step.CreateDir), plan(PathState.MISSING))
        // a socket the caller claims to see inside a directory that does not exist is ignored
        assertEquals(run(Step.CreateDir), plan(PathState.MISSING, socket))
    }

    @Test fun goodDirectoryAndNothingInItNeedsNoSteps() {
        assertEquals(run(), plan(goodDir))
    }

    @Test fun looseDirectoryModeIsTightened() {
        for (mode in listOf(493, 511, 504, 456, 0)) {
            assertEquals("mode $mode", run(Step.TightenDir), plan(goodDir.copy(mode = mode)))
        }
    }

    @Test fun fileTypeBitsAboveThePermissionBitsAreIgnored() {
        assertEquals(run(), plan(goodDir.copy(mode = 0x4000 or 448))) // S_IFDIR | 0700
    }

    @Test fun staleOwnSocketIsRemoved() {
        assertEquals(run(Step.RemoveStaleSocket), plan(goodDir, socket))
        assertEquals(run(Step.TightenDir, Step.RemoveStaleSocket), plan(goodDir.copy(mode = 493), socket))
    }

    @Test fun anythingElseAtTheSocketPathIsLeftAlone() {
        assertTrue(refused(plan(goodDir, PathState(true, ownerUid = uid, mode = 384)))) // regular file
        assertTrue(refused(plan(goodDir, PathState(true, isDirectory = true, ownerUid = uid, mode = 448))))
        assertTrue(refused(plan(goodDir, socket.copy(isSymlink = true))))
        assertTrue(refused(plan(goodDir, socket.copy(ownerUid = uid + 1))))
    }

    @Test fun directoryThatIsALinkOrFileOrForeignIsRefused() {
        assertTrue(refused(plan(goodDir.copy(isSymlink = true))))
        assertTrue(refused(plan(goodDir.copy(isDirectory = false))))
        assertTrue(refused(plan(goodDir.copy(ownerUid = uid + 1))))
        assertTrue(refused(plan(goodDir.copy(ownerUid = 0))))
    }

    @Test fun badParentOrUnknownUidIsRefusedBeforeAnythingIsPlanned() {
        assertTrue(refused(plan(PathState.MISSING, par = PathState.MISSING)))
        assertTrue(refused(plan(PathState.MISSING, par = parent.copy(isSymlink = true))))
        assertTrue(refused(plan(PathState.MISSING, par = parent.copy(isDirectory = false))))
        assertTrue(refused(plan(PathState.MISSING, par = parent.copy(ownerUid = uid + 1))))
        assertTrue(refused(plan(goodDir, u = -1)))
    }

    @Test fun refusalNeverNamesAPath() {
        val reasons = listOf(
            plan(goodDir.copy(isSymlink = true)), plan(goodDir, socket.copy(isSymlink = true)),
            plan(goodDir.copy(ownerUid = 0)), plan(PathState.MISSING, par = PathState.MISSING),
        ).map { (it as Plan.Refuse).reason }
        assertTrue(reasons.none { it.contains("/") })
    }

    @Test fun planStepsAreOnlyEverCreateTightenOrRemoveTheSocket() {
        // Whatever the caller saw, the plan never deletes the directory or anything but a socket of the app.
        val states = listOf(PathState.MISSING, goodDir, goodDir.copy(mode = 511), socket)
        for (d in states) for (s in states) {
            val p = plan(d, s)
            if (p is Plan.Run) assertTrue(p.steps.all { it is Step.CreateDir || it is Step.TightenDir || it is Step.RemoveStaleSocket })
        }
    }
}
