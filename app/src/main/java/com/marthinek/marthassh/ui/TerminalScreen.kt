package com.marthinek.marthassh.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marthinek.marthassh.data.ServerProfile

@Composable
fun TerminalScreen(
    server: ServerProfile?,
    onBack: () -> Unit
) {
    val background = Color.Black
    val foreground = Color(0xFFE6E6E6)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = server?.name ?: "SSH",
                color = foreground,
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(onClick = onBack) {
                Text("Disconnect", color = foreground)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = "${server?.username ?: "user"}@${server?.host ?: "host"}:~$",
                color = foreground,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp
                )
            )
            Text(
                text = "MarthaSSH terminal is ready. SSH transport will be connected in the next step.",
                color = foreground.copy(alpha = 0.75f),
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp
                )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("ESC", "TAB", "CTRL", "ALT", "↑", "↓", "←", "→").forEach { key ->
                AssistChip(
                    onClick = { },
                    label = { Text(key) }
                )
            }
        }
    }
}
