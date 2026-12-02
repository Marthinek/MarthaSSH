package com.marthinek.marthassh.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.marthinek.marthassh.data.ServerProfile
import com.marthinek.marthassh.data.ServerRepository
import com.marthinek.marthassh.ssh.SshConnectResult
import com.marthinek.marthassh.ssh.SshSession

@Composable
fun TerminalScreen(
    server: ServerProfile?,
    repository: ServerRepository,
    onBack: () -> Unit
) {
    val background = Color.Black
    val foreground = Color(0xFFE6E6E6)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val scope = rememberCoroutineScope()
    val sshSession = remember(server?.id) { SshSession() }

    var connectionStatus by remember { mutableStateOf("Connecting…") }
    var isConnected by remember { mutableStateOf(false) }
    var terminalOutput by remember { mutableStateOf("") }
    var commandText by remember { mutableStateOf("") }
    var hostKeyPrompt by remember { mutableStateOf<SshConnectResult.HostKeyConfirmationRequired?>(null) }

    val outputScroll = rememberScrollState()

    val startConnection: () -> Unit = {
        val activeServer = server
        if (activeServer == null) {
            connectionStatus = "No server selected."
        } else {
            isConnected = false
            hostKeyPrompt = null
            connectionStatus = "Connecting to " + activeServer.host + "…"
            terminalOutput = "Connecting to " + activeServer.host + ":" + activeServer.port + "\n"

            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val credential = repository.loadCredential(activeServer.id)
                            ?: return@withContext SshConnectResult.Failed(
                                "No saved credentials. Remove this profile and add the server again."
                            )
                        val trustedFingerprint = repository.getTrustedFingerprint(activeServer)
                        sshSession.connect(activeServer, credential, trustedFingerprint)
                    }
                }.getOrElse {
                    SshConnectResult.Failed(it.message ?: it.javaClass.simpleName)
                }

                when (result) {
                    SshConnectResult.Connected -> {
                        isConnected = true
                        connectionStatus = "Connected"
                        terminalOutput += "SSH connection established.\n"
                        sshSession.startOutputReader { chunk ->
                            mainHandler.post {
                                terminalOutput = (terminalOutput + chunk).takeLast(MAX_OUTPUT_CHARACTERS)
                            }
                        }
                    }

                    is SshConnectResult.Failed -> {
                        connectionStatus = "Connection failed"
                        terminalOutput += "\n" + result.message + "\n"
                    }

                    is SshConnectResult.HostKeyConfirmationRequired -> {
                        connectionStatus = "Host key verification required"
                        hostKeyPrompt = result
                    }
                }
            }
        }
    }

    val sendToShell: (String) -> Unit = { text ->
        if (isConnected && text.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                runCatching { sshSession.send(text) }.onFailure { error ->
                    mainHandler.post {
                        connectionStatus = "Send failed: " + (error.message ?: "SSH error")
                        isConnected = false
                    }
                }
            }
        }
    }

    val submitCommand: () -> Unit = {
        val command = commandText
        if (command.isNotEmpty() && isConnected) {
            commandText = ""
            sendToShell(command + "\r")
        }
    }

    LaunchedEffect(server?.id) {
        startConnection()
    }

    LaunchedEffect(terminalOutput) {
        outputScroll.animateScrollTo(outputScroll.maxValue)
    }

    DisposableEffect(sshSession) {
        onDispose { sshSession.disconnect() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = server?.name ?: "SSH",
                color = foreground,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = connectionStatus,
                color = foreground.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodySmall
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(outputScroll)
                .padding(12.dp)
        ) {
            Text(
                text = terminalOutput,
                color = foreground,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp
                )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "ESC" to "\u001B",
                "TAB" to "\t",
                "CTRL+C" to "\u0003",
                "↑" to "\u001B[A",
                "↓" to "\u001B[B",
                "←" to "\u001B[D",
                "→" to "\u001B[C"
            ).forEach { (label, sequence) ->
                AssistChip(
                    onClick = { sendToShell(sequence) },
                    enabled = isConnected,
                    label = { Text(label) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                modifier = Modifier.weight(1f),
                enabled = isConnected,
                label = { Text("Terminal input") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitCommand() })
            )
            Button(
                onClick = submitCommand,
                enabled = isConnected && commandText.isNotEmpty()
            ) {
                Text("Send")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            if (!isConnected && hostKeyPrompt == null) {
                TextButton(onClick = startConnection) {
                    Text("Retry", color = foreground)
                }
            }
            TextButton(
                onClick = {
                    sshSession.disconnect()
                    onBack()
                }
            ) {
                Text("Disconnect", color = foreground)
            }
        }
    }

    hostKeyPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = {
                hostKeyPrompt = null
                connectionStatus = "Connection cancelled: host key not trusted"
            },
            title = { Text("Verify SSH host key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (prompt.previouslyTrustedFingerprint == null) {
                            "This is the first connection to this server. Compare the fingerprint with a trusted source before accepting it."
                        } else {
                            "The server is presenting a different host key than the one saved previously. This may indicate a legitimate key change or a security risk. Verify it before replacing the saved fingerprint."
                        }
                    )
                    Text("New fingerprint", style = MaterialTheme.typography.labelLarge)
                    Text(prompt.fingerprint, fontFamily = FontFamily.Monospace)
                    prompt.previouslyTrustedFingerprint?.let {
                        Text("Previously trusted fingerprint", style = MaterialTheme.typography.labelLarge)
                        Text(it, fontFamily = FontFamily.Monospace)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val activeServer = server
                        if (activeServer != null) {
                            repository.saveTrustedFingerprint(activeServer, prompt.fingerprint)
                            hostKeyPrompt = null
                            startConnection()
                        }
                    }
                ) {
                    Text(if (prompt.previouslyTrustedFingerprint == null) "Trust and connect" else "Replace and reconnect")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        hostKeyPrompt = null
                        connectionStatus = "Connection cancelled: host key not trusted"
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

private const val MAX_OUTPUT_CHARACTERS = 40000
