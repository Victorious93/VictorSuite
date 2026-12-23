package com.termux.victor.terminalexplain

/**
 * Turns a model reply into an editable draft (plan AI-T1). Pure Kotlin.
 *
 * The draft is text for the user to read and edit. Nothing here runs, submits or pastes a command:
 * [command] is forced to a single line with no control characters, so inserting it into the input
 * line can never press Enter on its own, and [needsRoot] only labels it, it never asks for root.
 */
data class ExplainDraft(
    val explanation: String,
    val command: String,
    val effects: String,
    val risks: String,
    val needsRoot: Boolean,
) {
    companion object {
        private val labels = listOf("EXPLANATION", "COMMAND", "EFFECTS", "RISKS")
        private val labelLine = Regex("^\\s*(EXPLANATION|COMMAND|EFFECTS|RISKS)\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
        private val control = Regex("[\\u0000-\\u001F\\u007F\\u0080-\\u009F]")
        private val rootWord = Regex("(^|[\\s;&|(])(sudo|su|tsu|doas)(\\s|$)")

        const val MAX_FIELD = 2000
        const val MAX_COMMAND = 500

        /** Returns null when the reply has none of the labelled sections. */
        fun parse(reply: String): ExplainDraft? {
            val fields = linkedMapOf<String, StringBuilder>()
            var current: String? = null
            for (line in reply.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
                val m = labelLine.matchEntire(line)
                if (m != null) {
                    current = m.groupValues[1].uppercase()
                    fields.getOrPut(current) { StringBuilder() }.append(m.groupValues[2])
                } else if (current != null) {
                    fields.getValue(current).append('\n').append(line)
                }
            }
            if (fields.keys.none { it in labels }) return null
            fun text(k: String) = fields[k]?.toString().orEmpty().map { if (it == '\n') it else if (control.matches(it.toString())) ' ' else it }
                .joinToString("").trim().take(MAX_FIELD)
            val cmd = singleLineCommand(fields["COMMAND"]?.toString().orEmpty())
            return ExplainDraft(text("EXPLANATION"), cmd, text("EFFECTS"), text("RISKS"), rootWord.containsMatchIn(cmd))
        }

        /** First non-empty line, fences and backticks stripped, control characters removed, capped. */
        fun singleLineCommand(raw: String): String {
            val line = raw.lineSequence().map { it.trim() }
                .firstOrNull { it.isNotEmpty() && !it.startsWith("```") } ?: return ""
            return line.trim('`').replace(control, "").trim().take(MAX_COMMAND)
        }
    }
}
