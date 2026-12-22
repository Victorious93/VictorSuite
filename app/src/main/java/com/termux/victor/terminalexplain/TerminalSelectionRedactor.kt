package com.termux.victor.terminalexplain

/**
 * Removes likely secrets from terminal text before the user reviews it for "Explain this" (plan AI-T1).
 *
 * Pure Kotlin, no Android APIs, nothing is sent anywhere. It is a best-effort filter, not a guarantee:
 * the review screen must still show the redacted text so the user can edit it before any model sees it.
 * [Result.count] lets the screen say how many spans were masked.
 */
object TerminalSelectionRedactor {

    const val MASK = "[redacted]"

    /** Redacted text and the number of spans that were masked. */
    data class Result(val text: String, val count: Int)

    // A shell word: single-quoted, double-quoted, or bare text.
    private const val WORD = "(?:'[^']*'|\"(?:[^\"\\\\]|\\\\.)*\"|\\S+)"

    private val privateKey = Regex(
        "-----BEGIN [A-Z0-9 ]*PRIVATE KEY(?: BLOCK)?-----[\\s\\S]*?(?:-----END [A-Z0-9 ]*PRIVATE KEY(?: BLOCK)?-----|\\z)"
    )

    // (pattern, group index of the part to keep as a prefix; the rest of the match is masked)
    private val keepPrefix: List<Regex> = listOf(
        // Authorization: Bearer xxx / Basic xxx
        Regex("((?i:authorization)\\s*[:=]\\s*(?i:bearer|basic|token)\\s+)\\S+"),
        // curl -u user:pass, --user user:pass
        Regex("((?:^|\\s)(?:-u|--user)(?:\\s+|=))$WORD"),
        // sshpass -p pw, SSHPASS=pw
        Regex("(sshpass\\s+-p\\s*)$WORD"),
        // --password pw, --token=xxx, --api-key xxx, --secret=xxx (flag forms)
        Regex("((?i:--?(?:password|passwd|pass|token|secret|api[-_]?key|access[-_]?key|auth))(?:\\s+|=))$WORD"),
        // KEY=value / key: value where the key name looks secret
        Regex(
            "((?i:\\b[A-Za-z0-9_.-]*(?:password|passwd|secret|token|api[-_]?key|access[-_]?key|private[-_]?key|credential)[A-Za-z0-9_.-]*)\\s*[=:]\\s*)$WORD"
        ),
        // user:password@host in URLs
        Regex("(\\b[a-z][a-z0-9+.-]*://[^\\s/:@]+:)[^\\s/@]+(?=@)"),
    )

    // Token shapes that are secret on their own.
    private val standalone: List<Regex> = listOf(
        Regex("\\bgh[pousr]_[A-Za-z0-9]{20,}\\b"),
        Regex("\\bgithub_pat_[A-Za-z0-9_]{20,}\\b"),
        Regex("\\bsk-[A-Za-z0-9_-]{20,}\\b"),
        Regex("\\bAKIA[0-9A-Z]{16}\\b"),
        Regex("\\bAIza[0-9A-Za-z_-]{30,}\\b"),
        Regex("\\bxox[abprs]-[A-Za-z0-9-]{10,}\\b"),
        Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b"),
    )

    fun redact(input: String): Result {
        if (input.isEmpty()) return Result(input, 0)
        var count = 0
        var out = privateKey.replace(input) { count++; MASK }
        for (re in keepPrefix) {
            out = re.replace(out) { m ->
                if (m.value.endsWith(MASK)) m.value else { count++; m.groupValues[1] + MASK }
            }
        }
        for (re in standalone) {
            out = re.replace(out) { count++; MASK }
        }
        return Result(out, count)
    }
}
