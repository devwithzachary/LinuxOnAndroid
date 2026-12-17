package com.devwithzachary.completelinuxinstaller.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ServiceAutoStartCatalogTest {

    @Test
    fun allServicesHaveUniqueIdsAndValidDefinitions() {
        val ids = ServiceAutoStartCatalog.ALL_SERVICES.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (svc in ServiceAutoStartCatalog.ALL_SERVICES) {
            assertTrue(svc.name.isNotBlank())
            assertTrue(svc.binaryPaths.isNotEmpty())
            assertTrue(svc.processNames.isNotEmpty())
        }
    }

    @Test
    fun isServiceInstalledDetectsBinariesAndPostgresDir() {
        val tempDir = Files.createTempDirectory("autostart_detect_test").toFile()
        try {
            File(tempDir, "usr/sbin").mkdirs()
            File(tempDir, "usr/sbin/sshd").writeText("#!/bin/sh\n")
            File(tempDir, "usr/lib/postgresql").mkdirs()

            val sshSvc = ServiceAutoStartCatalog.getById("openssh_server")!!
            val nginxSvc = ServiceAutoStartCatalog.getById("nginx_web")!!
            val pgSvc = ServiceAutoStartCatalog.getById("postgresql_db")!!

            assertTrue(ServiceAutoStartCatalog.isServiceInstalled(tempDir, sshSvc))
            assertFalse(ServiceAutoStartCatalog.isServiceInstalled(tempDir, nginxSvc))
            assertTrue(ServiceAutoStartCatalog.isServiceInstalled(tempDir, pgSvc))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun buildAutoStartScriptReturnsEmptyWhenDisabledAndIdempotentShellWhenEnabled() {
        val emptyContainer = ContainerInstance(
            id = "c1",
            name = "Ubuntu",
            distroId = "ubuntu_26_04",
            distroName = "Ubuntu",
            rootDirPath = "/tmp/c1"
        )
        assertEquals("", ServiceAutoStartCatalog.buildAutoStartScript(emptyContainer))

        val configured = emptyContainer.copy(
            autoStartServices = listOf("openssh_server", "nginx_web"),
            autoStartCustomCommand = "python3 -m http.server 9000",
            codeServerLanAccess = true
        )
        val script = ServiceAutoStartCatalog.buildAutoStartScript(configured, sshPort = 2299)
        assertTrue(script.contains("#!/bin/sh"))
        assertTrue(script.contains("pgrep -x"))
        assertTrue(script.contains("/usr/sbin/sshd -p 2299"))
        assertTrue(script.contains("nginx"))
        assertTrue(script.contains("python3 -m http.server 9000"))
        assertFalse("Must never use pkill -f inside container scripts", script.contains("pkill -f"))
    }

    @Test
    fun formatSummaryFormatsOffServicesAndCustomCommand() {
        assertEquals("Off", ServiceAutoStartCatalog.formatSummary(emptyList(), ""))
        assertEquals(
            "OpenSSH Server",
            ServiceAutoStartCatalog.formatSummary(listOf("openssh_server"), "")
        )
        assertEquals(
            "OpenSSH Server, NGINX Web Server, custom command",
            ServiceAutoStartCatalog.formatSummary(
                listOf("openssh_server", "nginx_web"),
                "echo hello"
            )
        )
    }
}
