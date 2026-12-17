package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

enum class TerminalLinkType {
    URL,
    FILE_PATH
}

data class TerminalLinkMatch(
    val text: String,
    val type: TerminalLinkType,
    val startCol: Int,
    val endCol: Int
)

object TerminalLinkDetector {

    private val URL_REGEX = Regex("""https?://[^\s<>'"`\]\[{}]+""")
    private val FILE_PATH_REGEX = Regex(
        """(?:(?<=^)|(?<=[\s"'(\[=,:]))(?:~/[\w./@+-]+|\.\.?/[\w./@+-]+|/(?:[\w.@+-]+/)*[\w.@+-]+)"""
    )
    private val WELL_KNOWN_ROOT_PREFIXES = listOf(
        "/etc/", "/home/", "/var/", "/tmp/", "/usr/", "/opt/", "/root/",
        "/sdcard/", "/storage/", "/bin/", "/sbin/", "/proc/", "/sys/", "/dev/"
    )
    private val TRAILING_URL_PUNCTUATION = setOf('.', ',', ';', ':', '!', '?')
    private val TRAILING_PATH_PUNCTUATION = setOf(':', ',', ';', '.')

    fun findLinksInLine(line: String): List<TerminalLinkMatch> {
        if (line.isBlank()) return emptyList()

        val results = mutableListOf<TerminalLinkMatch>()
        val occupiedRanges = mutableListOf<IntRange>()

        for (match in URL_REGEX.findAll(line)) {
            var end = match.range.last
            while (end > match.range.first) {
                val ch = line[end]
                if (ch in TRAILING_URL_PUNCTUATION) {
                    end--
                } else if (ch == ')') {
                    val sub = line.substring(match.range.first, end + 1)
                    if (sub.count { it == ')' } > sub.count { it == '(' }) {
                        end--
                    } else {
                        break
                    }
                } else {
                    break
                }
            }
            val text = line.substring(match.range.first, end + 1)
            if (text.length > "https://".length || (text.startsWith("http://") && text.length > "http://".length)) {
                results.add(
                    TerminalLinkMatch(
                        text = text,
                        type = TerminalLinkType.URL,
                        startCol = match.range.first,
                        endCol = end
                    )
                )
                occupiedRanges.add(match.range.first..end)
            }
        }

        for (match in FILE_PATH_REGEX.findAll(line)) {
            val start = match.range.first
            var end = match.range.last
            while (end > start && line[end] in TRAILING_PATH_PUNCTUATION) {
                end--
            }
            if (end <= start) continue
            if (occupiedRanges.any { start <= it.last && end >= it.first }) continue

            val text = line.substring(start, end + 1)
            val isRelativeOrHome = text.startsWith("~/") || text.startsWith("./") || text.startsWith("../")
            val hasMultipleSegments = text.count { it == '/' } >= 2
            val hasKnownRoot = WELL_KNOWN_ROOT_PREFIXES.any { text.startsWith(it) }
            if (isRelativeOrHome || hasMultipleSegments || hasKnownRoot) {
                results.add(
                    TerminalLinkMatch(
                        text = text,
                        type = TerminalLinkType.FILE_PATH,
                        startCol = start,
                        endCol = end
                    )
                )
            }
        }

        return results.sortedBy { it.startCol }
    }

    fun findLinkAt(line: String, col: Int): TerminalLinkMatch? {
        return findLinksInLine(line).firstOrNull { col in it.startCol..it.endCol }
    }
}
