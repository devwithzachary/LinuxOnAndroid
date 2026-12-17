package com.devwithzachary.completelinuxinstaller.model

import java.io.File

data class AutoStartServiceDef(
    val id: String,
    val name: String,
    val description: String,
    val defaultPortLabel: String,
    val binaryPaths: List<String>,
    val processNames: List<String>
)

object ServiceAutoStartCatalog {

    val ALL_SERVICES: List<AutoStartServiceDef> = listOf(
        AutoStartServiceDef(
            id = "openssh_server",
            name = "OpenSSH Server",
            description = "Remote shell and SFTP access",
            defaultPortLabel = ":2222",
            binaryPaths = listOf("usr/sbin/sshd", "usr/bin/sshd"),
            processNames = listOf("sshd")
        ),
        AutoStartServiceDef(
            id = "nginx_web",
            name = "NGINX Web Server",
            description = "HTTP web server and reverse proxy",
            defaultPortLabel = ":8080",
            binaryPaths = listOf("usr/sbin/nginx", "usr/bin/nginx"),
            processNames = listOf("nginx")
        ),
        AutoStartServiceDef(
            id = "code_server",
            name = "VS Code Server",
            description = "Browser-based VS Code IDE",
            defaultPortLabel = ":8080",
            binaryPaths = listOf("usr/bin/code-server", "usr/local/bin/code-server"),
            processNames = listOf("code-server")
        ),
        AutoStartServiceDef(
            id = "web_terminal",
            name = "Web Terminal (ttyd)",
            description = "Share terminal over browser",
            defaultPortLabel = ":8080",
            binaryPaths = listOf("usr/bin/ttyd", "usr/local/bin/ttyd"),
            processNames = listOf("ttyd")
        ),
        AutoStartServiceDef(
            id = "redis_server",
            name = "Redis Server",
            description = "In-memory key-value data store",
            defaultPortLabel = ":6379",
            binaryPaths = listOf("usr/bin/redis-server", "usr/local/bin/redis-server"),
            processNames = listOf("redis-server")
        ),
        AutoStartServiceDef(
            id = "mariadb_db",
            name = "MariaDB / MySQL",
            description = "Relational SQL database server",
            defaultPortLabel = ":3306",
            binaryPaths = listOf("usr/sbin/mariadbd", "usr/bin/mariadbd", "usr/sbin/mysqld", "usr/bin/mysqld"),
            processNames = listOf("mariadbd", "mysqld")
        ),
        AutoStartServiceDef(
            id = "postgresql_db",
            name = "PostgreSQL",
            description = "Object-relational SQL database server",
            defaultPortLabel = ":5432",
            binaryPaths = listOf("usr/bin/postgres", "usr/bin/pg_ctl", "usr/lib/postgresql"),
            processNames = listOf("postgres")
        )
    )

    fun getById(id: String): AutoStartServiceDef? = ALL_SERVICES.firstOrNull { it.id == id }

    fun isServiceInstalled(rootfsDir: File, service: AutoStartServiceDef): Boolean {
        return service.binaryPaths.any { relPath ->
            SoftwarePackage.isBinaryPresent(rootfsDir, relPath) || File(rootfsDir, relPath).isDirectory
        }
    }

    fun formatSummary(serviceIds: List<String>, customCommand: String): String {
        val names = serviceIds.mapNotNull { getById(it)?.name }
        val hasCustom = customCommand.isNotBlank()
        if (names.isEmpty() && !hasCustom) return "Off"
        val parts = names.toMutableList()
        if (hasCustom) {
            parts.add("custom command")
        }
        return parts.joinToString(", ")
    }

    fun buildAutoStartScript(container: ContainerInstance, sshPort: Int = 2222): String {
        if (!container.hasAutoStartProfile) return ""

        val sb = StringBuilder()
        sb.append("#!/bin/sh\n")
        sb.append("export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\n")
        sb.append("_loa_run() {\n")
        sb.append("  if [ \"\$(id -u)\" = \"0\" ]; then\n")
        sb.append("    sh -c \"\$1\"\n")
        sb.append("  elif command -v sudo >/dev/null 2>&1; then\n")
        sb.append("    sudo -n sh -c \"\$1\" 2>/dev/null || sh -c \"\$1\"\n")
        sb.append("  else\n")
        sb.append("    sh -c \"\$1\"\n")
        sb.append("  fi\n")
        sb.append("}\n")
        sb.append("_loa_running() {\n")
        sb.append("  for _p in \"\$@\"; do\n")
        sb.append("    if pgrep -x \"\$_p\" >/dev/null 2>&1 || pidof \"\$_p\" >/dev/null 2>&1; then\n")
        sb.append("      return 0\n")
        sb.append("    fi\n")
        sb.append("  done\n")
        sb.append("  return 1\n")
        sb.append("}\n")

        for (serviceId in container.autoStartServices.distinct()) {
            val svc = getById(serviceId) ?: continue
            val procArgs = svc.processNames.joinToString(" ") { "\"$it\"" }
            val launchCmd = buildServiceStartCommand(svc.id, container, sshPort) ?: continue
            val binaryCheck = buildBinaryPresenceCondition(svc)

            sb.append("\n# Auto-start: ${svc.name}\n")
            sb.append("if _loa_running $procArgs; then\n")
            sb.append("  echo \"[Auto-Start] ${svc.name}: already running\"\n")
            sb.append("elif $binaryCheck; then\n")
            sb.append("  _loa_run ").append(shellSingleQuote(launchCmd))
                .append(" >/tmp/loa_autostart_${svc.id}.log 2>&1 &\n")
            sb.append("  echo \"[Auto-Start] ${svc.name}: started\"\n")
            sb.append("else\n")
            sb.append("  echo \"[Auto-Start] ${svc.name}: not installed, skipping\"\n")
            sb.append("fi\n")
        }

        val customCmd = container.autoStartCustomCommand.trim()
        if (customCmd.isNotEmpty()) {
            sb.append("\n# Auto-start: Custom command\n")
            sb.append("echo \"[Auto-Start] Running custom startup command...\"\n")
            sb.append("( ").append(customCmd).append(" ) >/tmp/loa_autostart_custom.log 2>&1 &\n")
        }

        return sb.toString()
    }

    private fun buildBinaryPresenceCondition(service: AutoStartServiceDef): String {
        val checks = service.binaryPaths.map { rel ->
            "[ -e \"/${rel.removePrefix("/")}\" ]"
        }
        return checks.joinToString(" || ")
    }

    private fun buildServiceStartCommand(
        serviceId: String,
        container: ContainerInstance,
        sshPort: Int
    ): String? {
        return when (serviceId) {
            "openssh_server" -> SoftwarePackage.buildSshLaunchCommand(sshPort)
            "nginx_web" -> SoftwarePackage.buildNginxLaunchCommand(8080)
            "code_server" -> SoftwarePackage.buildCodeServerLaunchCommand(
                port = 8080,
                lanAccess = container.codeServerLanAccess,
                password = container.codeServerPassword
            )
            "web_terminal" -> SoftwarePackage.buildTtydLaunchCommand(
                port = 8080,
                lanAccess = container.webTerminalLanAccess,
                username = container.defaultUser,
                password = container.userPassword
            )
            "redis_server" -> "redis-server --daemonize yes"
            "mariadb_db" -> "mkdir -p /run/mysqld && chmod 777 /run/mysqld 2>/dev/null || true; service mariadb start 2>/dev/null || service mysql start 2>/dev/null || (mariadbd --user=mysql --daemonize 2>/dev/null || mysqld --user=mysql --daemonize 2>/dev/null || mariadbd --user=root --daemonize 2>/dev/null || true)"
            "postgresql_db" -> "mkdir -p /var/run/postgresql && chmod 777 /var/run/postgresql 2>/dev/null || true; service postgresql start 2>/dev/null || (/usr/lib/postgresql/*/bin/pg_ctl -D /var/lib/postgresql/*/main start 2>/dev/null || true)"
            else -> null
        }
    }

    private fun shellSingleQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }
}
