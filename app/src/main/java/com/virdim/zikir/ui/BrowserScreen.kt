package com.virdim.zikir.ui

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.virdim.zikir.importer.WebPageFetcher
import org.json.JSONTokener

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(vm: ImportViewModel, onBack: () -> Unit, onPreview: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    val startUrl = remember { WebPageFetcher.normalizeUrl(state.url) }

    BackHandler(enabled = canGoBack) { webView?.goBack() }

    Scaffold(
        topBar = { BackTopBar("Tarayıcı", onBack) },
        bottomBar = {
            Surface {
                Column(Modifier.navigationBarsPadding().padding(12.dp)) {
                    state.message?.let { Text(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !state.loading,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val view = webView ?: return@Button
                                val url = view.url.orEmpty()
                                view.evaluateJavascript("document.documentElement.outerHTML") { result ->
                                    // Sonuç JSON dizgesi olarak gelir; düz metne çevrilir.
                                    val html = runCatching { JSONTokener(result).nextValue() as String }
                                        .getOrDefault("")
                                    vm.importHtml(html, url)
                                }
                            }
                        ) { Text("Bu sayfayı içe aktar") }
                        OutlinedButton(enabled = state.drafts.isNotEmpty(), onClick = onPreview) {
                            Text("Önizleme (${state.drafts.size})")
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                // Yalnızca https sayfaları açılır; mağaza, telefon vb. bağlantılar engellenir.
                                return request.url.scheme != "https"
                            }

                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                canGoBack = view.canGoBack()
                            }
                        }
                        loadUrl(startUrl)
                        webView = this
                    }
                },
                onRelease = {
                    webView = null
                    it.destroy()
                }
            )
        }
    }
}
