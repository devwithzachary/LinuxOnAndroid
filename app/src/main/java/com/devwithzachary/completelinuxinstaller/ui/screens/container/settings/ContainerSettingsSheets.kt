package com.devwithzachary.completelinuxinstaller.ui.screens.container.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.devwithzachary.completelinuxinstaller.BuildConfig
import com.devwithzachary.completelinuxinstaller.engine.ContainerManager
import com.devwithzachary.completelinuxinstaller.engine.UpgradeState
import com.devwithzachary.completelinuxinstaller.model.ContainerInstance
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaBottomSheet
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaSegmentedGroup
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaStatusBadge
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaStatusTone
import com.devwithzachary.completelinuxinstaller.ui.theme.LoaMonoTextStyle
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RootPasswordSheet(
    container: ContainerInstance,
    onVerifyRootPassword: suspend (String) -> Boolean,
    onChangeRootPassword: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val hasExistingRootPassword = container.hasRootPassword
    var currentPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var showCurrentPwd by remember { mutableStateOf(false) }
    var showNewPwd by remember { mutableStateOf(false) }
    var showConfirmPwd by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LoaBottomSheet(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        title = if (hasExistingRootPassword) "Change Root Password" else "Set Root Password",
        subtitle = if (hasExistingRootPassword) {
            "Verify your current root password before updating ${container.name}."
        } else {
            "Create a root administrator password for ${container.name}."
        }
    ) {
        if (hasExistingRootPassword) {
            OutlinedTextField(
                value = currentPwd,
                onValueChange = {
                    currentPwd = it
                    errorMessage = null
                },
                label = { Text("Current Root Password") },
                singleLine = true,
                enabled = !isVerifying,
                visualTransformation = if (showCurrentPwd) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false
                ),
                trailingIcon = {
                    IconButton(onClick = { showCurrentPwd = !showCurrentPwd }) {
                        Icon(
                            imageVector = if (showCurrentPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showCurrentPwd) "Hide current password" else "Show current password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        OutlinedTextField(
            value = newPwd,
            onValueChange = {
                newPwd = it
                errorMessage = null
            },
            label = { Text("New Root Password") },
            singleLine = true,
            enabled = !isVerifying,
            visualTransformation = if (showNewPwd) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false
            ),
            trailingIcon = {
                IconButton(onClick = { showNewPwd = !showNewPwd }) {
                    Icon(
                        imageVector = if (showNewPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showNewPwd) "Hide new password" else "Show new password"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = confirmPwd,
            onValueChange = {
                confirmPwd = it
                errorMessage = null
            },
            label = { Text("Confirm New Password") },
            singleLine = true,
            enabled = !isVerifying,
            visualTransformation = if (showConfirmPwd) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false
            ),
            trailingIcon = {
                IconButton(onClick = { showConfirmPwd = !showConfirmPwd }) {
                    Icon(
                        imageVector = if (showConfirmPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showConfirmPwd) "Hide confirm password" else "Show confirm password"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage != null) {
            Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onDismiss,
                enabled = !isVerifying
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    if (newPwd.isBlank()) {
                        errorMessage = "Password cannot be empty"
                        return@Button
                    }
                    if (newPwd != confirmPwd) {
                        errorMessage = "Passwords do not match"
                        return@Button
                    }
                    if (hasExistingRootPassword) {
                        if (currentPwd.isBlank()) {
                            errorMessage = "Current password is required"
                            return@Button
                        }
                        isVerifying = true
                        scope.launch {
                            val valid = onVerifyRootPassword(currentPwd)
                            isVerifying = false
                            if (valid) {
                                onChangeRootPassword(newPwd)
                                onDismiss()
                            } else {
                                errorMessage = "Current password is incorrect"
                            }
                        }
                    } else {
                        onChangeRootPassword(newPwd)
                        onDismiss()
                    }
                },
                enabled = !isVerifying
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(if (hasExistingRootPassword) "Update Password" else "Set Password")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddUserSheet(
    onCreateUser: (username: String, password: String, isSudo: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var newUsername by remember { mutableStateOf("") }
    var newUserPwd by remember { mutableStateOf("") }
    var showNewUserPwd by remember { mutableStateOf(false) }
    var isSudoUser by remember { mutableStateOf(true) }

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "Add Linux User",
        subtitle = "Create a user account with optional sudo access"
    ) {
        OutlinedTextField(
            value = newUsername,
            onValueChange = { input ->
                newUsername = input.lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            },
            label = { Text("Username") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = newUserPwd,
            onValueChange = { newUserPwd = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = if (showNewUserPwd) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false
            ),
            trailingIcon = {
                IconButton(onClick = { showNewUserPwd = !showNewUserPwd }) {
                    Icon(
                        imageVector = if (showNewUserPwd) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showNewUserPwd) "Hide user password" else "Show user password"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Grant Sudo Privileges",
                style = MaterialTheme.typography.bodyLarge
            )
            Switch(
                checked = isSudoUser,
                onCheckedChange = { isSudoUser = it }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    if (newUsername.isNotBlank() && newUserPwd.isNotBlank()) {
                        onCreateUser(newUsername, newUserPwd, isSudoUser)
                        onDismiss()
                    }
                },
                enabled = newUsername.isNotBlank() && newUserPwd.isNotBlank()
            ) {
                Text("Create User")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportExternalFileSheet(
    files: List<File>,
    onSelectFile: (File) -> Unit,
    onDismiss: () -> Unit
) {
    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "Export File from /external",
        subtitle = if (files.isEmpty()) {
            "No files found in /external to export."
        } else {
            "Select a file to save to Android storage"
        }
    ) {
        if (files.isEmpty()) {
            Text(
                text = "Place files inside /external in your container (for example: cp myfile.sh /external/), then export them here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                item {
                    LoaSegmentedGroup {
                        files.forEach { file ->
                            val sizeKb = (file.length() / 1024L).coerceAtLeast(1L)
                            row(
                                title = file.name,
                                subtitle = "$sizeKb KB",
                                leadingIcon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = { onSelectFile(file) }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DnsConfigSheet(
    dnsServers: List<String>,
    onSetDnsServers: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var dnsInput by remember(dnsServers) { mutableStateOf(dnsServers.joinToString(", ")) }

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "DNS Nameservers",
        subtitle = "Configures nameservers in /etc/resolv.conf"
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = dnsServers == listOf("1.1.1.1", "1.0.0.1"),
                onClick = {
                    val preset = listOf("1.1.1.1", "1.0.0.1")
                    onSetDnsServers(preset)
                    dnsInput = preset.joinToString(", ")
                },
                label = { Text("Cloudflare") }
            )
            FilterChip(
                selected = dnsServers == listOf("8.8.8.8", "8.8.4.4"),
                onClick = {
                    val preset = listOf("8.8.8.8", "8.8.4.4")
                    onSetDnsServers(preset)
                    dnsInput = preset.joinToString(", ")
                },
                label = { Text("Google") }
            )
            FilterChip(
                selected = dnsServers == listOf("9.9.9.9", "149.112.112.112"),
                onClick = {
                    val preset = listOf("9.9.9.9", "149.112.112.112")
                    onSetDnsServers(preset)
                    dnsInput = preset.joinToString(", ")
                },
                label = { Text("Quad9") }
            )
        }

        OutlinedTextField(
            value = dnsInput,
            onValueChange = { dnsInput = it },
            label = { Text("Custom Nameservers") },
            placeholder = { Text("e.g. 1.1.1.1, 8.8.8.8") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val servers = dnsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    if (servers.isNotEmpty()) {
                        onSetDnsServers(servers)
                        onDismiss()
                    }
                }
            ) {
                Text("Save")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CodeServerPasswordSheet(
    currentPassword: String,
    onSavePassword: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var passwordInput by remember { mutableStateOf(currentPassword) }
    var passwordVisible by remember { mutableStateOf(false) }

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "VS Code Server Password",
        subtitle = "Password for code-server over LAN or external browsers"
    ) {
        OutlinedTextField(
            value = passwordInput,
            onValueChange = { passwordInput = it },
            label = { Text("Password") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false
            ),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                    )
                }
            }
        )

        OutlinedButton(
            onClick = {
                passwordInput = ContainerManager.generateSecurePassword()
                passwordVisible = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Generate Secure Password")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val trimmed = passwordInput.trim()
                    if (trimmed.isNotBlank()) {
                        onSavePassword(trimmed)
                        Toast.makeText(context, "VS Code Server password updated", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                },
                enabled = passwordInput.trim().isNotBlank()
            ) {
                Text("Save")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VncPasswordSheet(
    currentPassword: String,
    userPassword: String,
    onSavePassword: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var passwordInput by remember { mutableStateOf(currentPassword) }
    var passwordVisible by remember { mutableStateOf(false) }

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "VNC Server Password",
        subtitle = "Password for TigerVNC remote desktop clients"
    ) {
        OutlinedTextField(
            value = passwordInput,
            onValueChange = { passwordInput = it },
            label = { Text("VNC Password") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false
            ),
            supportingText = {
                Text("Standard VNC authentication uses up to 8 characters.")
            },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (passwordVisible) "Hide VNC password" else "Show VNC password"
                    )
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    passwordInput = ContainerManager.generateSecurePassword().take(8)
                    passwordVisible = true
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Random (8 chars)")
            }

            OutlinedButton(
                onClick = {
                    passwordInput = userPassword
                    passwordVisible = true
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("User Password")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val trimmed = passwordInput.trim()
                    if (trimmed.isNotBlank()) {
                        onSavePassword(trimmed)
                        Toast.makeText(context, "VNC Server password updated", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                },
                enabled = passwordInput.trim().isNotBlank()
            ) {
                Text("Save")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpgradeResultSheet(
    containerName: String,
    upgradeState: UpgradeState,
    onDismiss: () -> Unit
) {
    val isSuccess = upgradeState is UpgradeState.Success
    val logs = when (upgradeState) {
        is UpgradeState.Success -> upgradeState.logs
        is UpgradeState.Error -> upgradeState.logs
        else -> emptyList()
    }

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = if (isSuccess) "RootFS Verified & Up to Date" else "RootFS Upgrade Error"
    ) {
        LoaStatusBadge(
            label = if (isSuccess) "Success" else "Error",
            tone = if (isSuccess) LoaStatusTone.Running else LoaStatusTone.Error
        )

        if (isSuccess) {
            Text(
                text = "RootFS for $containerName is verified on runtime v${BuildConfig.VERSION_NAME} (b${BuildConfig.VERSION_CODE}).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (upgradeState is UpgradeState.Error) {
            Text(
                text = upgradeState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (logs.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                LazyColumn(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(logs) { logLine ->
                        Text(
                            text = logLine,
                            style = LoaMonoTextStyle,
                            color = if (logLine.contains("FAIL") || logLine.contains("ERROR")) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CloneContainerSheet(
    container: ContainerInstance,
    suggestedName: String,
    onConfirmClone: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var cloneName by remember(suggestedName) { mutableStateOf(suggestedName) }
    val sizeLabel = if (container.storageUsedMb >= 1024L) {
        String.format(java.util.Locale.US, "~%.1f GB", container.storageUsedMb / 1024.0)
    } else if (container.storageUsedMb > 0L) {
        "~${container.storageUsedMb} MB"
    } else {
        "Unknown"
    }

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "Clone Container",
        subtitle = "Duplicate rootfs, packages, accounts, and settings into an independent container"
    ) {
        OutlinedTextField(
            value = cloneName,
            onValueChange = { cloneName = it },
            label = { Text("New Container Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Source: ${container.name} (${container.distroName})\nEstimated disk space needed: $sizeLabel. The /external shared folder starts fresh for the cloned container.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val trimmed = cloneName.trim()
                    if (trimmed.isNotEmpty()) {
                        onConfirmClone(trimmed)
                        onDismiss()
                    }
                },
                enabled = cloneName.trim().isNotEmpty()
            ) {
                Text("Clone Container")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AutoStartProfileSheet(
    container: ContainerInstance,
    sshPort: Int,
    onSaveProfile: (serviceIds: List<String>, customCommand: String) -> Unit,
    onRunProfileNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isInspection = androidx.compose.ui.platform.LocalInspectionMode.current

    var selectedIds by remember(container.id, container.autoStartServices) {
        mutableStateOf(container.autoStartServices.toSet())
    }
    var customCmd by remember(container.id, container.autoStartCustomCommand) {
        mutableStateOf(container.autoStartCustomCommand)
    }

    val servicesWithStatus = remember(container.rootDirPath, isInspection) {
        com.devwithzachary.completelinuxinstaller.model.ServiceAutoStartCatalog.ALL_SERVICES
            .map { svc ->
                val installed = if (isInspection) {
                    svc.id == "openssh_server"
                } else {
                    com.devwithzachary.completelinuxinstaller.model.ServiceAutoStartCatalog.isServiceInstalled(
                        container.rootDir,
                        svc
                    )
                }
                svc to installed
            }
            .sortedByDescending { it.second }
    }

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "Service Auto-Start Profile",
        subtitle = "Services to start automatically when ${container.name} launches"
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(servicesWithStatus, key = { it.first.id }) { (svc, installed) ->
                val isChecked = svc.id in selectedIds
                val portLabel = if (svc.id == "openssh_server") ":$sshPort" else svc.defaultPortLabel
                Surface(
                    onClick = {
                        selectedIds = if (isChecked) selectedIds - svc.id else selectedIds + svc.id
                    },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = svc.name,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaMonospaceChip(
                                    text = portLabel
                                )
                            }
                            Text(
                                text = if (installed) svc.description else "${svc.description} (not installed)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.Switch(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + svc.id else selectedIds - svc.id
                            }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = customCmd,
            onValueChange = { customCmd = it },
            label = { Text("Custom Startup Command (optional)") },
            placeholder = { Text("e.g. python3 -m http.server 9000") },
            singleLine = false,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedIds.isNotEmpty() || customCmd.isNotBlank()) {
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        onSaveProfile(selectedIds.toList(), customCmd)
                        onRunProfileNow()
                        onDismiss()
                    }
                ) {
                    Text("Run Now")
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    onSaveProfile(selectedIds.toList(), customCmd)
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DiskSpaceAnalyzerSheet(
    container: ContainerInstance,
    onAnalyzeStorage: suspend () -> com.devwithzachary.completelinuxinstaller.engine.DiskSpaceReport,
    onCleanCaches: suspend (Set<String>) -> com.devwithzachary.completelinuxinstaller.engine.CacheCleanupResult,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var report by remember { mutableStateOf<com.devwithzachary.completelinuxinstaller.engine.DiskSpaceReport?>(null) }
    var isScanning by remember { mutableStateOf(true) }
    var isCleaning by remember { mutableStateOf(false) }
    var selectedTargetIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cleanupBanner by remember { mutableStateOf<String?>(null) }

    fun applyReport(newReport: com.devwithzachary.completelinuxinstaller.engine.DiskSpaceReport) {
        report = newReport
        selectedTargetIds = newReport.cacheTargets
            .filter { it.defaultSelected && it.bytes > 0L }
            .map { it.id }
            .toSet()
    }

    androidx.compose.runtime.LaunchedEffect(container.id) {
        isScanning = true
        applyReport(onAnalyzeStorage())
        isScanning = false
    }

    val activeReport = report
    val selectedBytes = activeReport?.cacheTargets
        ?.filter { it.id in selectedTargetIds }
        ?.sumOf { it.bytes }
        ?: 0L

    LoaBottomSheet(
        onDismissRequest = onDismiss,
        title = "Disk Space & Cache Cleaner",
        subtitle = "${container.name} (${container.packageManager.displayName})"
    ) {
        if (isScanning && activeReport == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.size(12.dp))
                Text("Analyzing container storage...", style = MaterialTheme.typography.bodyMedium)
            }
        } else if (activeReport != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Total Used: ${com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.formatBytes(activeReport.totalBytes)}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Reclaimable: ${com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.formatBytes(activeReport.totalReclaimableBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        enabled = !isScanning && !isCleaning,
                        onClick = {
                            coroutineScope.launch {
                                isScanning = true
                                applyReport(onAnalyzeStorage())
                                isScanning = false
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh storage scan"
                        )
                    }
                }
            }

            if (!cleanupBanner.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = cleanupBanner!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeReport.categories.isNotEmpty()) {
                    item {
                        Text(
                            text = "Storage Breakdown",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(activeReport.categories, key = { it.id }) { cat ->
                        val ratio = if (activeReport.totalBytes > 0L) {
                            (cat.bytes.toFloat() / activeReport.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val pct = (ratio * 100f).toInt()
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.formatBytes(cat.bytes)} ($pct%)",
                                    style = LoaMonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Cache Cleaner",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(activeReport.cacheTargets, key = { it.id }) { target ->
                    val checked = target.id in selectedTargetIds
                    Surface(
                        onClick = {
                            if (!isCleaning) {
                                selectedTargetIds = if (checked) selectedTargetIds - target.id else selectedTargetIds + target.id
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = checked,
                                enabled = !isCleaning,
                                onCheckedChange = { isChecked ->
                                    selectedTargetIds = if (isChecked) selectedTargetIds + target.id else selectedTargetIds - target.id
                                }
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = target.title,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = target.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaMonospaceChip(
                                text = com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.formatBytes(target.bytes)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss, enabled = !isCleaning) {
                    Text("Close")
                }
                Button(
                    enabled = !isCleaning && !isScanning && selectedBytes > 0L,
                    onClick = {
                        coroutineScope.launch {
                            isCleaning = true
                            val res = onCleanCaches(selectedTargetIds)
                            applyReport(res.updatedReport)
                            cleanupBanner = "Reclaimed ${com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.formatBytes(res.bytesReclaimed)} (${res.filesRemoved} items removed)"
                            isCleaning = false
                        }
                    }
                ) {
                    Text(
                        if (isCleaning) {
                            "Cleaning..."
                        } else if (selectedBytes > 0L) {
                            "Clean (${com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.formatBytes(selectedBytes)})"
                        } else {
                            "Nothing Selected"
                        }
                    )
                }
            }
        }
    }
}
