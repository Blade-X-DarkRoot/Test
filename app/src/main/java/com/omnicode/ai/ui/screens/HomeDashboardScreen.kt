package com.omnicode.ai.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.omnicode.ai.Screen
import com.omnicode.ai.runtime.LinuxRuntimeManager
import com.omnicode.ai.runtime.RuntimeForegroundService

@Composable
fun HomeDashboardScreen(runtime: LinuxRuntimeManager, navController: NavController) {
    val ubuntuReady by runtime.isUbuntuReady.collectAsState()
    val omniRouteRunning by runtime.isOmniRouteRunning.collectAsState()
    val openCodeRunning by runtime.isOpenCodeRunning.collectAsState()
    val progress by runtime.installProgress.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("OmniCode AI", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Android 16 Native PRoot + Ubuntu + OmniRoute + OpenCode", color = Color.Gray)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Core Environment Status", style = MaterialTheme.typography.titleMedium)
                StatusRow("Ubuntu + bundled Node/OmniRoute/OpenCode", ubuntuReady)
                StatusRow("OmniRoute Gateway (:20128)", omniRouteRunning)
                StatusRow("OpenCode Server (:4096)", openCodeRunning)

                if (progress.isNotEmpty()) {
                    Text(progress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                if (!ubuntuReady) {
                    Button(
                        onClick = {
                            RuntimeForegroundService.start(context)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Prepare & Start Background AI Runtime")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { RuntimeForegroundService.start(context) }, modifier = Modifier.weight(1f)) {
                            Text("Start Background Runtime")
                        }
                        OutlinedButton(onClick = { RuntimeForegroundService.stop(context) }, modifier = Modifier.weight(1f)) {
                            Text("Stop Runtime")
                        }
                    }
                }
            }
        }

        Button(
            onClick = { navController.navigate(Screen.Agent.route) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Open OpenCode AI Agent")
        }
    }
}

@Composable
fun StatusRow(name: String, active: Boolean) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name)
        Text(
            text = if (active) "● READY" else "○ OFFLINE",
            color = if (active) Color(0xFF3FB950) else Color(0xFFF85149),
            fontWeight = FontWeight.Bold
        )
    }
}
