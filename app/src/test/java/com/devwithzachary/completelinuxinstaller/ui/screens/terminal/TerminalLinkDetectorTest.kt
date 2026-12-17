package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TerminalLinkDetectorTest {

    @Test
    fun findLinksInLine_detectsUrlsAndStripsTrailingPunctuation() {
        val line = "See https://example.com/docs?q=1&b=2, or (https://foo.bar/a(b))!"
        val links = TerminalLinkDetector.findLinksInLine(line)

        assertEquals(2, links.size)
        assertEquals(TerminalLinkType.URL, links[0].type)
        assertEquals("https://example.com/docs?q=1&b=2", links[0].text)
        assertEquals(TerminalLinkType.URL, links[1].type)
        assertEquals("https://foo.bar/a(b)", links[1].text)
    }

    @Test
    fun findLinksInLine_detectsUnixAndHomePathsWithoutOverlappingUrls() {
        val line = "Edited /etc/apt/sources.list, ~/notes.txt, ./run.sh and https://deb.debian.org/debian"
        val links = TerminalLinkDetector.findLinksInLine(line)

        assertEquals(4, links.size)
        assertEquals("/etc/apt/sources.list", links[0].text)
        assertEquals(TerminalLinkType.FILE_PATH, links[0].type)
        assertEquals("~/notes.txt", links[1].text)
        assertEquals("./run.sh", links[2].text)
        assertEquals("https://deb.debian.org/debian", links[3].text)
        assertEquals(TerminalLinkType.URL, links[3].type)
    }

    @Test
    fun findLinkAt_returnsMatchingLinkForColumn() {
        val line = "Open /var/log/syslog now"
        val match = TerminalLinkDetector.findLinkAt(line, 10)
        assertNotNull(match)
        assertEquals("/var/log/syslog", match!!.text)
        assertNull(TerminalLinkDetector.findLinkAt(line, 0))
    }
}
