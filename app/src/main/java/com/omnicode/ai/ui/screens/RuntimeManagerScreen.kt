package com.omnicode.ai.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnicode.ai.runtime.LinuxRuntimeManager
import com.omnicode.ai.runtime.RuntimeForegroundService
import kotlinx.coroutines.launch

@Composable
fun RuntimeManagerScreen(runtime: LinuxRuntimeManager) {
    val logs by runtime.terminalLogs.collectAsState()
    var commandInput by remember { mutableStateOf("") }
    var isRunningCmd by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(logs) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    fun runCommand() {
        val cmd = commandInput.trim()
        if (cmd.isEmpty() || isRunningCmd) return
        commandInput = ""
        scope.launch {
            isRunningCmd = true
            try {
                runtime.executeInUbuntu(cmd)
            } finally {
                isRunningCmd = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Android 16 PRoot Ubuntu Terminal", style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { RuntimeForegroundService.start(context) },
                modifier = Modifier.weight(1f)
            ) { Text("Start Background AI Runtime") }
            OutlinedButton(
                onClick = { RuntimeForegroundService.stop(context) },
                modifier = Modifier.weight(1f)
            ) { Text("Stop Runtime") }
        }
        Text("The foreground service manages both servers and keeps them alive when this screen/app is closed.", style = MaterialTheme.typography.bodySmall)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { runtime.clearTerminalLogs() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear Screen")
            }
            OutlinedButton(
                onClick = {
                    if (runtime.copyTerminalLogsToClipboard()) {
                        Toast.makeText(context, "Terminal logs copied!", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Copy Logs")
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0A0A0A), RoundedCornerShape(10.dp))
                .padding(10.dp)
                .verticalScroll(scrollState)
        ) {
            Text(
                text = logs,
                color = Color(0xFF4ADE80),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                placeholder = { Text("Ubuntu command (AI packages are already bundled)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { runCommand() }),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { runCommand() },
                enabled = !isRunningCmd,
                modifier = Modifier.alignByBaseline()
            ) {
                Text(if (isRunningCmd) "..." else "Exec")
            }
        }
    }
}
