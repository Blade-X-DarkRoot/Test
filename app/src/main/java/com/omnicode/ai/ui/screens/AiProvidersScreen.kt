package com.omnicode.ai.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.omnicode.ai.runtime.LinuxRuntimeManager
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AiProvidersScreen(runtime: LinuxRuntimeManager) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("omnicode_keys", Context.MODE_PRIVATE) }
    val omniRunning by runtime.isOmniRouteRunning.collectAsState()
    val scope = rememberCoroutineScope()

    var showWebDashboard by remember { mutableStateOf(false) }
    var useLocalOmniRoute by remember { mutableStateOf(prefs.getBoolean("use_omniroute", true)) }
    var customEndpoint by remember { mutableStateOf(prefs.getString("custom_endpoint", "https://openrouter.ai/api/v1") ?: "") }
    var apiKey by remember { mutableStateOf(prefs.getString("api_key", "") ?: "") }
    var model by remember { mutableStateOf(prefs.getString("model", "auto/best-coding") ?: "auto/best-coding") }
    var statusMsg by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("OmniRoute & OpenCode", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { showWebDashboard = !showWebDashboard }) {
                Text(if (showWebDashboard) "Model Config" else "OmniRoute UI")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (showWebDashboard) {
            if (!omniRunning) {
                Button(onClick = { scope.launch { runtime.startOmniRoute() } }) {
                    Text("Start OmniRoute Server (:20128)")
                }
            }
            Button(onClick = {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("http://127.0.0.1:20128/dashboard"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }) {
                Text("Open in Browser")
            }
            AndroidView(
                factory = { ctx ->
                    WebView.setWebContentsDebuggingEnabled(true)
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        // Look like normal mobile Chrome instead of an embedded WebView.
                        settings.userAgentString = settings.userAgentString
                            .replace("; wv", "")
                            .replace(" Version/4.0", "")
                        runtime.appendServiceLog("[Dashboard] WebView: ${WebView.getCurrentWebViewPackage()?.versionName}")
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        // Show JavaScript and network errors in the app's Terminal logs.
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(m: ConsoleMessage?): Boolean {
                                if (m != null && m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                    runtime.appendServiceLog("[Dashboard JS] ${m.message()} (${m.sourceId()}:${m.lineNumber()})")
                                }
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                CookieManager.getInstance().flush()
                                runtime.appendServiceLog("[Dashboard] Loaded: $url")
                            }
                            override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                                runtime.appendServiceLog("[Dashboard] WebView crashed (crash=${detail?.didCrash()})")
                                return true
                            }
                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                runtime.appendServiceLog("[Dashboard Load Error] ${request?.url} -> ${error?.description}")
                            }
                            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                                runtime.appendServiceLog("[Dashboard HTTP ${errorResponse?.statusCode}] ${request?.url}")
                            }
                        }
                        loadUrl("http://localhost:20128/dashboard")
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = useLocalOmniRoute, onCheckedChange = { useLocalOmniRoute = it })
                    Text("Route OpenCode via Local OmniRoute (:20128)")
                }

                if (!useLocalOmniRoute) {
                    OutlinedTextField(
                        value = customEndpoint,
                        onValueChange = { customEndpoint = it },
                        label = { Text("OpenAI-Compatible Base URL (e.g. https://openrouter.ai/api/v1)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key (Leave blank for OmniRoute Free Models)") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model ID (e.g. auto/best-coding, auto/best-free)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        prefs.edit()
                            .putBoolean("use_omniroute", useLocalOmniRoute)
                            .putString("custom_endpoint", customEndpoint)
                            .putString("api_key", apiKey)
                            .putString("model", model)
                            .apply()
                        runtime.syncOpenCodeConfig()
                        statusMsg = "Saved & Synced to ~/.config/opencode/opencode.json!"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save & Sync OpenCode Config") }

                if (statusMsg.isNotEmpty()) {
                    Text(statusMsg, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}
