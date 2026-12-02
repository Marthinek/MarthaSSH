package com.marthinek.marthassh.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import com.marthinek.marthassh.data.ServerProfile

@Composable
fun MarthaSSHApp() {
    var screen by remember { mutableStateOf<Screen>(Screen.Servers) }
    var selectedServer by remember { mutableStateOf<ServerProfile?>(null) }

    var servers by remember {
        mutableStateOf(
            listOf(
                ServerProfile(
                    id = "demo-pve",
                    name = "Proxmox",
                    host = "example.local",
                    username = "root"
                )
            )
        )
    }

    MaterialTheme {
        when (screen) {
            Screen.Servers -> ServerListScreen(
                servers = servers,
                onAdd = { screen = Screen.AddServer },
                onConnect = {
                    selectedServer = it
                    screen = Screen.Terminal
                }
            )

            Screen.AddServer -> AddServerScreen(
                onBack = { screen = Screen.Servers },
                onSave = { profile ->
                    servers = servers + profile.copy(
                        id = java.util.UUID.randomUUID().toString()
                    )
                    screen = Screen.Servers
                }
            )

            Screen.Terminal -> TerminalScreen(
                server = selectedServer,
                onBack = { screen = Screen.Servers }
            )
        }
    }
}

sealed interface Screen {
    data object Servers : Screen
    data object AddServer : Screen
    data object Terminal : Screen
}
