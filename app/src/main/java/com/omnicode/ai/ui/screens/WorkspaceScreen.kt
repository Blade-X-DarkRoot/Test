package com.omnicode.ai.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.omnicode.ai.runtime.LinuxRuntimeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun WorkspaceScreen(runtime: LinuxRuntimeManager) {
    val rootDir = remember { runtime.workspaceDir.canonicalFile }
    var currentDir by remember { mutableStateOf(rootDir) }
    var selectedFile by remember { mutableStateOf<File?>(null) }
    var fileContent by remember { mutableStateOf("") }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun isInsideWorkspace(file: File): Boolean {
        val path = file.canonicalPath
        return path == rootDir.path || path.startsWith(rootDir.path + File.separator)
    }

    suspend fun loadFiles(dir: File) {
        val result = withContext(Dispatchers.IO) {
            if (!isInsideWorkspace(dir)) emptyList()
            else dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name })) ?: emptyList()
        }
        files = result
    }

    LaunchedEffect(currentDir) { loadFiles(currentDir) }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentDir.canonicalPath != rootDir.canonicalPath) {
                    IconButton(onClick = {
                        val parent = currentDir.parentFile?.canonicalFile
                        if (parent != null && isInsideWorkspace(parent)) currentDir = parent
                    }) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
                Text(currentDir.name, style = MaterialTheme.typography.titleLarge)
            }
            Row {
                IconButton(onClick = { scope.launch { loadFiles(currentDir) } }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
                Button(onClick = {
                    scope.launch {
                        busy = true
                        withContext(Dispatchers.IO) {
                            File(currentDir, "script_${System.currentTimeMillis()}.py")
                                .writeText("# OmniCode AI Workspace File\nprint('Hello from Ubuntu!')\n")
                        }
                        loadFiles(currentDir)
                        busy = false
                    }
                }, enabled = !busy) { Text("+ File") }
            }
        }

        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        if (selectedFile != null) {
            Text("Editing: ${selectedFile!!.name}", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = fileContent,
                onValueChange = { fileContent = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                enabled = !busy
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val target = selectedFile
                    if (target != null && isInsideWorkspace(target)) {
                        scope.launch {
                            busy = true
                            withContext(Dispatchers.IO) { target.writeText(fileContent) }
                            selectedFile = null
                            loadFiles(currentDir)
                            busy = false
                        }
                    }
                }, enabled = !busy) { Text("Save") }
                OutlinedButton(onClick = { selectedFile = null }, enabled = !busy) { Text("Close") }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(files, key = { it.absolutePath }) { file ->
                    ListItem(
                        headlineContent = { Text(file.name) },
                        leadingContent = { Icon(if (file.isDirectory) Icons.Default.Folder else Icons.Default.Code, null) },
                        trailingContent = {
                            IconButton(onClick = {
                                if (isInsideWorkspace(file) && file.canonicalPath != rootDir.path) {
                                    scope.launch {
                                        busy = true
                                        withContext(Dispatchers.IO) { file.deleteRecursively() }
                                        loadFiles(currentDir)
                                        busy = false
                                    }
                                }
                            }, enabled = !busy) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                        },
                        modifier = Modifier.clickable(enabled = !busy) {
                            val canon = file.canonicalFile
                            if (isInsideWorkspace(canon)) {
                                if (canon.isDirectory) currentDir = canon
                                else if (canon.length() <= 2 * 1024 * 1024) {
                                    scope.launch {
                                        busy = true
                                        val text = withContext(Dispatchers.IO) {
                                            runCatching { canon.readText() }.getOrElse { "Unable to open file: ${it.message}" }
                                        }
                                        selectedFile = canon
                                        fileContent = text
                                        busy = false
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
