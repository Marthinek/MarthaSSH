package com.marthinek.marthassh.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.marthinek.marthassh.data.AuthMethod
import com.marthinek.marthassh.data.ServerProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerListScreen(
    servers: List<ServerProfile>,
    onAdd: () -> Unit,
    onConnect: (ServerProfile) -> Unit,
    onEdit: (ServerProfile) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MarthaSSH") },
                actions = {
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Default.Add, contentDescription = "Add server")
                    }
                }
            )
        }
    ) { padding ->
        if (servers.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("No servers saved yet.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(servers, key = { it.id }) { server ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onConnect(server) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Dns, contentDescription = null)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(server.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${server.username}@${server.host}:${server.port}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = when (server.authMethod) {
                                        AuthMethod.PASSWORD -> "Password authentication"
                                        AuthMethod.PRIVATE_KEY -> "SSH private key"
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { onEdit(server) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit server")
                            }
                        }
                    }
                }
            }
        }
    }
}
