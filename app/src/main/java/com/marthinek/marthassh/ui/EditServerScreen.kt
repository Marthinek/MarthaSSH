package com.marthinek.marthassh.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.marthinek.marthassh.data.AuthMethod
import com.marthinek.marthassh.data.ServerCredential
import com.marthinek.marthassh.data.ServerProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditServerScreen(
    server: ServerProfile,
    onBack: () -> Unit,
    onSave: (ServerProfile, ServerCredential?, Boolean) -> Unit
) {
    val context = LocalContext.current
    var name by remember(server.id) { mutableStateOf(server.name) }
    var host by remember(server.id) { mutableStateOf(server.host) }
    var port by remember(server.id) { mutableStateOf(server.port.toString()) }
    var username by remember(server.id) { mutableStateOf(server.username) }
    var authMethod by remember(server.id) { mutableStateOf(server.authMethod) }
    var password by remember { mutableStateOf("") }
    var privateKey by remember { mutableStateOf("") }
    var privateKeyPassphrase by remember { mutableStateOf("") }
    var keyFileName by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    val keyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to read the selected file.")
                require(bytes.size <= 256 * 1024) { "The private key file is unusually large." }
                val text = String(bytes, Charsets.UTF_8)
                require(text.contains("PRIVATE KEY")) { "The selected file does not look like a PEM private key." }
                text
            }.onSuccess {
                privateKey = it
                keyFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Private key selected"
                inputError = null
            }.onFailure {
                privateKey = ""
                keyFileName = ""
                inputError = it.message ?: "Could not read the private key."
            }
        }
    }

    val parsedPort = port.toIntOrNull()
    val canSave = name.isNotBlank() &&
        host.isNotBlank() &&
        username.isNotBlank() &&
        parsedPort != null && parsedPort in 1..65535 &&
        when (authMethod) {
            AuthMethod.PASSWORD -> true
            AuthMethod.PRIVATE_KEY -> true
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit server") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                singleLine = true
            )

            OutlinedTextField(
                value = host,
                onValueChange = { host = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Hostname or IP address") },
                singleLine = true
            )

            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Port") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Username") },
                singleLine = true
            )

            Text("Authentication", style = MaterialTheme.typography.titleSmall)

            AuthMethod.entries.forEach { method ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(
                        selected = authMethod == method,
                        onClick = {
                            authMethod = method
                            password = ""
                            privateKey = ""
                            privateKeyPassphrase = ""
                            keyFileName = ""
                        }
                    )
                    Text(
                        text = when (method) {
                            AuthMethod.PASSWORD -> "Password"
                            AuthMethod.PRIVATE_KEY -> "SSH private key"
                        }
                    )
                }
            }

            when (authMethod) {
                AuthMethod.PASSWORD -> {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password") },
                        placeholder = { Text("Leave blank to keep current password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true
                    )
                }

                AuthMethod.PRIVATE_KEY -> {
                    OutlinedButton(
                        onClick = { keyPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (keyFileName.isBlank()) "Replace private key (optional)" else keyFileName)
                    }

                    OutlinedTextField(
                        value = privateKeyPassphrase,
                        onValueChange = { privateKeyPassphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("New key passphrase (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true
                    )

                    Text(
                        "Leave the key file unchanged to keep the current private key. The existing key is never displayed.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            inputError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val profile = server.copy(
                        name = name.trim(),
                        host = host.trim(),
                        port = parsedPort ?: server.port,
                        username = username.trim(),
                        authMethod = authMethod
                    )
                    val credential = when (authMethod) {
                        AuthMethod.PASSWORD ->
                            password.takeIf { it.isNotEmpty() }?.let { ServerCredential(password = it) }
                        AuthMethod.PRIVATE_KEY ->
                            privateKey.takeIf { it.isNotBlank() }?.let {
                                ServerCredential(
                                    privateKey = it,
                                    privateKeyPassphrase = privateKeyPassphrase.takeIf(String::isNotEmpty)
                                )
                            }
                    }
                    val authChanged = authMethod != server.authMethod
                    onSave(profile, credential, authChanged)
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save changes")
            }
        }
    }
}
