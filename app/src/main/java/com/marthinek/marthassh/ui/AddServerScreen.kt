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
fun AddServerScreen(
    onBack: () -> Unit,
    onSave: (ServerProfile, ServerCredential) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("22") }
    var username by remember { mutableStateOf("") }
    var authMethod by remember { mutableStateOf(AuthMethod.PASSWORD) }
    var password by remember { mutableStateOf("") }
    var privateKey by remember { mutableStateOf("") }
    var privateKeyPassphrase by remember { mutableStateOf("") }
    var keyFileName by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    val keyPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val result = runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Unable to read the selected file.")
                require(bytes.size <= 256 * 1024) { "The private key file is unusually large." }
                val text = String(bytes, Charsets.UTF_8)
                require(text.contains("PRIVATE KEY")) { "The selected file does not look like a PEM private key." }
                text
            }
            result.onSuccess {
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
    val credentialIsValid = when (authMethod) {
        AuthMethod.PASSWORD -> password.isNotEmpty()
        AuthMethod.PRIVATE_KEY -> privateKey.isNotBlank()
    }
    val canSave = name.isNotBlank() &&
        host.isNotBlank() &&
        username.isNotBlank() &&
        parsedPort != null && parsedPort in 1..65535 &&
        credentialIsValid

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add server") },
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
                        onClick = { authMethod = method }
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
                        Text(if (keyFileName.isBlank()) "Choose private key file" else keyFileName)
                    }

                    OutlinedTextField(
                        value = privateKeyPassphrase,
                        onValueChange = { privateKeyPassphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Key passphrase (if required)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true
                    )

                    Text(
                        "The key is imported into the app's encrypted local storage. The original file is not modified.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            inputError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val profile = ServerProfile(
                        id = "",
                        name = name.trim(),
                        host = host.trim(),
                        port = parsedPort ?: 22,
                        username = username.trim(),
                        authMethod = authMethod
                    )
                    val credential = ServerCredential(
                        password = password.takeIf { authMethod == AuthMethod.PASSWORD },
                        privateKey = privateKey.takeIf { authMethod == AuthMethod.PRIVATE_KEY },
                        privateKeyPassphrase = privateKeyPassphrase.takeIf {
                            authMethod == AuthMethod.PRIVATE_KEY && it.isNotEmpty()
                        }
                    )
                    onSave(profile, credential)
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save server")
            }
        }
    }
}
