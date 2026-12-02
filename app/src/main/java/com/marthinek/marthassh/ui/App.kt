package com.marthinek.marthassh.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.marthinek.marthassh.data.ServerCredential
import com.marthinek.marthassh.data.ServerProfile
import com.marthinek.marthassh.data.ServerRepository
import java.util.UUID

@Composable
fun MarthaSSHApp() {
    val context = LocalContext.current.applicationContext
    val repository = remember { ServerRepository(context) }

    var screen by remember { mutableStateOf<Screen>(Screen.Servers) }
    var selectedServer by remember { mutableStateOf<ServerProfile?>(null) }
    var editingServer by remember { mutableStateOf<ServerProfile?>(null) }
    var servers by remember { mutableStateOf(repository.loadServers()) }

    MaterialTheme {
        when (screen) {
            Screen.Servers -> ServerListScreen(
                servers = servers,
                onAdd = { screen = Screen.AddServer },
                onConnect = {
                    selectedServer = it
                    screen = Screen.Terminal
                },
                onEdit = {
                    editingServer = it
                    screen = Screen.EditServer
                }
            )

            Screen.AddServer -> AddServerScreen(
                onBack = { screen = Screen.Servers },
                onSave = { profile: ServerProfile, credential: ServerCredential ->
                    val savedProfile = profile.copy(id = UUID.randomUUID().toString())
                    repository.saveServer(savedProfile, credential)
                    servers = repository.loadServers()
                    screen = Screen.Servers
                }
            )

            Screen.EditServer -> {
                val server = editingServer
                if (server == null) {
                    screen = Screen.Servers
                } else {
                    EditServerScreen(
                        server = server,
                        onBack = {
                            editingServer = null
                            screen = Screen.Servers
                        },
                        onSave = { profile, credential, authChanged ->
                            repository.updateServer(profile, credential, authChanged)
                            servers = repository.loadServers()
                            editingServer = null
                            screen = Screen.Servers
                        }
                    )
                }
            }

            Screen.Terminal -> TerminalScreen(
                server = selectedServer,
                repository = repository,
                onBack = {
                    selectedServer = null
                    screen = Screen.Servers
                }
            )
        }
    }
}

sealed interface Screen {
    data object Servers : Screen
    data object AddServer : Screen
    data object EditServer : Screen
    data object Terminal : Screen
}
