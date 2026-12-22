package com.termux.victor.terminalexplain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalSelectionRedactorTest {

    private fun r(s: String) = TerminalSelectionRedactor.redact(s)

    @Test fun plainTextUntouched() {
        val s = "ls: cannot access '/foo': No such file or directory"
        assertEquals(TerminalSelectionRedactor.Result(s, 0), r(s))
    }

    @Test fun emptyInput() = assertEquals(0, r("").count)

    @Test fun envAssignment() {
        val out = r("export API_TOKEN=abc123def")
        assertEquals("export API_TOKEN=[redacted]", out.text)
        assertEquals(1, out.count)
    }

    @Test fun quotedPassword() {
        val out = r("DB_PASSWORD=\"hunter 2\" ./run")
        assertFalse(out.text.contains("hunter"))
        assertTrue(out.text.endsWith("./run"))
    }

    @Test fun passwordFlag() {
        assertEquals("mysql --password=[redacted] db", r("mysql --password=s3cr3t db").text)
        assertEquals("tool --token [redacted]", r("tool --token abcdef").text)
    }

    @Test fun sshpass() {
        assertEquals("sshpass -p [redacted] ssh me@host", r("sshpass -p 'pw 1' ssh me@host").text)
    }

    @Test fun curlUserAndBearer() {
        assertFalse(r("curl -u admin:pw https://x").text.contains("admin:pw"))
        val out = r("Authorization: Bearer abc.def.ghi")
        assertEquals("Authorization: Bearer [redacted]", out.text)
    }

    @Test fun urlCredentials() {
        assertEquals("git clone https://bob:[redacted]@github.com/x/y", r("git clone https://bob:pw123@github.com/x/y").text)
    }

    @Test fun standaloneTokens() {
        val gh = "ghp_" + "a".repeat(36)
        val aws = "AKIA" + "ABCDEFGHIJKLMNOP"
        val out = r("found $gh and $aws in log")
        assertEquals("found [redacted] and [redacted] in log", out.text)
        assertEquals(2, out.count)
    }

    @Test fun jwt() {
        assertEquals("t=[redacted]", r("t=eyJhbGciOiJI.eyJzdWIiOiIx.SflKxwRJSMeKKF2QT4")).text)
    }

    @Test fun privateKeyBlock() {
        val pem = "before\n-----BEGIN OPENSSH PRIVATE KEY-----\nAAAA\nBBBB\n-----END OPENSSH PRIVATE KEY-----\nafter"
        val out = r(pem)
        assertEquals("before\n[redacted]\nafter", out.text)
        assertEquals(1, out.count)
    }

    @Test fun truncatedPrivateKeyStillMasked() {
        val out = r("x\n-----BEGIN RSA PRIVATE KEY-----\nMIIEow")
        assertFalse(out.text.contains("MIIEow"))
    }

    @Test fun idempotent() {
        val once = r("API_KEY=abc ghp_" + "b".repeat(30)).text
        assertEquals(once, r(once).text)
    }
}
